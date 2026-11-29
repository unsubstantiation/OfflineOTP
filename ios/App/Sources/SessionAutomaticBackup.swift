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
        private var cancelled = false
        private var input: Input?
        private let delivery = InterchangeWorkflow(generation: 0)
        init(_ input: Input) { self.input = input; _ = delivery.preview(count: 1) }
        func take() -> Input? {
            lock.lock(); defer { lock.unlock() }
            guard !cancelled, delivery.consume(currentGeneration: 0, sessionReady: true) else { return nil }
            let value = input; input = nil; return value
        }
        func cancel() { lock.lock(); cancelled = true; delivery.cancel(); input = nil; lock.unlock() }
        func active() -> Bool { lock.lock(); defer { lock.unlock() }; return !cancelled && delivery.current(currentGeneration: 0, sessionReady: true) }
    }
    private static let worker = DispatchQueue(label: "OfflineOTP.automatic-backup", qos: .utility)
    private let enqueue: (@escaping () -> Void) -> Void
    private let seal: (String, String) throws -> Data
    private let schedule: (TimeInterval, @escaping () -> Void) -> (() -> Void)
    private var cancelTimer: (() -> Void)?
    private var timerEpoch = UUID()
    private let automation = AutomaticBackupSchedule()
    private var pendingChange: Bool { automation.pendingChange }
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
        guard enabled else { return }
        let delay = automation.changed(currentGeneration: Int64(generation()), ready: admitted())
        guard automation.enabled else { disable(); return }
        if delay >= 0 {
            scheduleNext(TimeInterval(delay) / 1000)
            message = "Vault saved. Automatic backup scheduled shortly."; changed?()
        }
    }
    private var password = ""
    var vaultCopy: Bool { vaultSnapshot != nil }
    private var vaultSnapshot: (() -> Data?)?
    private var directory: URL?
    private var interval: TimeInterval = 900
    private var retention = 10
    private var snapshot: (() -> String?)?
    private var changed: (() -> Void)?
    private var work: Work?
    private(set) var enabled = false
    private(set) var busy = false
    private(set) var failed = false
    func dismissNotice() { failed = false; changed?() }
    private(set) var message = "Disabled. Enable for this unlocked session."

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
            interval = TimeInterval(minutes * 60); retention = keep
            self.vaultSnapshot = vaultSnapshot
            self.snapshot = snapshot; self.changed = changed; self.generation = generation; self.admitted = admitted
            _ = automation.enable(generation: Int64(generation()), minutes: Int32(minutes)); enabled = true
            runNow()
            return true
        } catch { return false }
    }

    func disable() {
        stopTimer(); automation.disable(); admitted = { false }; generation = { 0 }
        work?.cancel(); work = nil
        vaultSnapshot = nil
        password = ""; directory = nil; snapshot = nil; scope = nil
        enabled = false; busy = false; failed = false
        message = "Disabled. Existing backups were kept."
        let notify = changed; changed = nil; notify?()
    }

    func runNow() {
        guard enabled, !busy, let directory = directory, let scope = scope else { return }
        guard admitted() else { disable(); return }
        let ticket = automation.begin(currentGeneration: Int64(generation()), ready: admitted())
        guard ticket != 0 else { return }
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
        let task = Work(Input(document: document, password: password, vaultBytes: bytes, scope: scope)); work = task; busy = true
        message = "Writing automatic backup…"; changed?()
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
                guard let self = self, self.work === task, task.active() else { return }
                self.work = nil; self.busy = false
                let delay = self.automation.complete(ticket: ticket, currentGeneration: Int64(self.generation()), ready: self.admitted(), success: succeeded)
                guard succeeded else { self.fail(); return }
                guard delay >= 0 else { self.disable(); return }
                self.message = self.pendingChange ? "Automatic backup saved. New changes pending; another backup is scheduled shortly."
                    : "Automatic backup saved. Next periodic backup in \(Int(self.interval / 60)) minutes."
                self.scheduleNext(TimeInterval(delay) / 1000)
                self.changed?()
            }
        }
    }

    func reportRestoreFailure() {
        let notify = changed
        disable(); failed = true
        message = "Saved automatic-backup configuration could not be opened or resumed. After a vault key/password change, re-enter its password and destination, or forget the saved configuration."
        notify?()
    }
    private func fail() {
        let notify = changed
        disable()
        failed = true
        message = "Automatic backup failed and was disabled. Existing backups were kept; check the destination before re-enabling."
        notify?()
    }

    static func prune(_ directory: URL, keep: Int, fileExtension: String = "aes") throws {
        try SharedAutomaticBackup.prune(directory, keep: keep, fileExtension: fileExtension)
    }

    deinit { cancelTimer?(); work?.cancel() }
}
