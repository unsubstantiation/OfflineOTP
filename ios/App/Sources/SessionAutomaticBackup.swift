import Foundation
import OfflineOTPKit
import OfflineOTPPresentation

/// Foreground/session-only encrypted backups. UI ownership is main-queue confined; a Work token
/// transfers a detached document to a serial worker and cancels publication after lock/disable.
final class SessionAutomaticBackup {
    private final class Scope {
        private let lease: IosSecurityScopedLease
        init(_ url: URL) throws { lease = try IosBackupLocation().lease(url: url) }
        deinit { lease.close() }
    }
    private var scope: Scope?
    private struct Input {
        let document: String
        let password: String
        let vaultBytes: Data?
        var fileExtension: String { vaultBytes != nil ? "offlineotp" : "aes" }
        let scope: Scope
    }
    private final class Work {
        private let lock = NSLock()
        private var input: Input?
        private let delivery = AutomaticBackupHandoff()
        init(_ input: Input) { self.input = input }
        func take() -> Input? {
            lock.lock(); defer { lock.unlock() }
            guard delivery.take() else { return nil }
            let value = input; input = nil; return value
        }
        func cancel() { lock.lock(); delivery.cancel(); input = nil; lock.unlock() }
        func finish() -> Bool { lock.lock(); defer { lock.unlock() }; return delivery.finish() }
        func active() -> Bool { lock.lock(); defer { lock.unlock() }; return delivery.active() }
    }
    private static let worker = DispatchQueue(label: "OfflineOTP.automatic-backup", qos: .utility)
    private let enqueue: (@escaping () -> Void) -> Void
    private let seal: (String, String) throws -> Data
    private let schedule: (TimeInterval, @escaping () -> Void) -> (() -> Void)
    private var cancelTimer: (() -> Void)?
    private var timerEpoch = UUID()
    private let runtime = AutomaticBackupRuntime()
    private var generation: () -> Int = { 0 }
    private var admitted: () -> Bool = { false }
    init(enqueue: ((@escaping () -> Void) -> Void)? = nil,
         seal: ((String, String) throws -> Data)? = nil,
         schedule: ((TimeInterval, @escaping () -> Void) -> (() -> Void))? = nil) {
        self.enqueue = enqueue ?? { task in SessionAutomaticBackup.worker.async(execute: task) }
        self.seal = seal ?? { password, document in
            try EncryptedBackup.sealWithFreshParameters(crypto: SharedVaultCrypto.make(), password: password, plain: document, protocolPolicy: SharedVaultProtocolAdapter())
        }
        self.schedule = schedule ?? { delay, action in
            let timer = Timer.scheduledTimer(withTimeInterval: delay, repeats: false) { _ in action() }
            return { timer.invalidate() }
        }
    }
    private func stopTimer() { timerEpoch = UUID(); cancelTimer?(); cancelTimer = nil }
    private func scheduleNext(_ delay: TimeInterval) {
        stopTimer()
        let id = timerEpoch
        cancelTimer = schedule(delay) { [weak self] in
            guard let self = self, self.timerEpoch == id else { return }
            self.cancelTimer = nil; self.runNow()
        }
    }
    /// Coalesce successful saves without overlapping snapshots or extending the first-change delay.
    func vaultChanged() {
        apply(runtime.changed(generation: Int64(generation()), ready: admitted()))
    }

    private func apply(_ effect: AutomaticBackupRuntimeEffect) {
        switch effect.kind {
        case .schedule:
            scheduleNext(TimeInterval(effect.delayMillis) / 1000)
            changed?()
        case .stop:
            releaseResources()
        default: break
        }
    }
    private var password = ""
    var vaultCopy: Bool { vaultSnapshot != nil }
    private var vaultSnapshot: (() -> Data?)?
    private var directory: URL?
    private var retention = 10
    private var snapshot: (() -> String?)?
    private var changed: (() -> Void)?
    private var work: Work?
    var enabled: Bool { runtime.enabled }
    var busy: Bool { runtime.busy }
    var failed: Bool { runtime.failed }
    func dismissNotice() { runtime.dismissNotice(); changed?() }
    var message: String { runtime.message }

    @discardableResult
    func configure(directory: URL, password: String, confirmation: String, minutes: Int, keep: Int,
                   snapshot: @escaping () -> String?, changed: @escaping () -> Void, beforeEnable: () throws -> Void = {},
                   admitted: @escaping () -> Bool = { true }, generation: @escaping () -> Int = { 0 },
                   vaultSnapshot: (() -> Data?)? = nil) -> Bool {
        guard let boundedMinutes = Int32(exactly: minutes), let boundedKeep = Int32(exactly: keep),
              BackupAutomationPolicy().timing(minutes: boundedMinutes, keep: boundedKeep),
              password.utf16.count <= InputPolicy.maxTextChars else { return false }
        let valid: Bool
        if vaultSnapshot != nil {
            valid = password.isEmpty && confirmation.isEmpty
        } else {
            valid = BackupAutomationPolicy().valid(minutes: Int32(minutes), keep: Int32(keep),
                passwordUnits: Int32(password.utf16.count), passwordsMatch: password == confirmation)
        }
        guard !busy, admitted(), valid else { return false }
        do {
            let scope = try Scope(directory)
            let root = directory.standardizedFileURL.resolvingSymlinksInPath()
            let managed = try SharedAutomaticBackup.prepareDirectory(root)
            if let vaultSnapshot { guard vaultSnapshot() != nil else { return false } }
            try beforeEnable()
            guard admitted() else { return false }
            disable()
            self.scope = scope
            self.directory = managed; self.password = password
            retention = keep
            self.vaultSnapshot = vaultSnapshot
            self.snapshot = snapshot; self.changed = changed; self.generation = generation; self.admitted = admitted
            guard runtime.enable(generation: Int64(generation()), minutes: Int32(minutes)) else { releaseResources(); return false }
            runNow()
            return true
        } catch { return false }
    }

    func disable() { apply(runtime.disable()) }

    private func releaseResources() {
        stopTimer(); admitted = { false }; generation = { 0 }
        work?.cancel(); work = nil
        vaultSnapshot = nil
        password = ""; directory = nil; snapshot = nil; scope = nil
        let notify = changed; changed = nil; notify?()
    }

    func runNow() {
        guard enabled, !busy, let directory = directory, let scope = scope else { return }
        let effect = runtime.begin(generation: Int64(generation()), ready: admitted())
        guard effect.kind == .start else { apply(effect); return }
        let ticket = effect.ticket
        stopTimer()
        let bytes: Data?
        let document: String
        if let vaultSnapshot {
            guard let saved = vaultSnapshot() else { fail(); return }
            bytes = saved; document = ""
        } else {
            guard let serialized = snapshot?() else { fail(); return }
            document = serialized; bytes = nil
        }
        let keep = retention
        let task = Work(Input(document: document, password: password, vaultBytes: bytes, scope: scope)); work = task
        changed?()
        let seal = self.seal
        enqueue { [weak self] in
            guard let input = task.take() else { return }
            defer { withExtendedLifetime(input.scope) {} }
            guard task.active() else { return }
            var success = false
            do {
                var encrypted: Data
                if let vaultBytes = input.vaultBytes { encrypted = vaultBytes }
                else { encrypted = try seal(input.password, input.document) }
                defer { encrypted.resetBytes(in: 0..<encrypted.count) }
                guard task.active() else { return }
                try SharedAutomaticBackup.write(directory: directory, encrypted: encrypted,
                    keep: keep, fileExtension: input.fileExtension, active: { task.active() })
                success = true
            } catch { /* No raw paths, passwords or crypto diagnostics in presentation. */ }
            let succeeded = success
            DispatchQueue.main.async { [weak self] in
                guard let self = self, self.work === task, task.finish() else { return }
                self.work = nil
                self.apply(self.runtime.complete(ticket: ticket, generation: Int64(self.generation()), ready: self.admitted(), success: succeeded))
            }
        }
    }

    func reportRestoreFailure() { apply(runtime.restoreFailed()) }
    private func fail() { apply(runtime.fail()) }

    static func prune(_ directory: URL, keep: Int, fileExtension: String = "aes") throws {
        try SharedAutomaticBackup.prune(directory, keep: keep, fileExtension: fileExtension)
    }

    deinit { cancelTimer?(); work?.cancel() }
}
