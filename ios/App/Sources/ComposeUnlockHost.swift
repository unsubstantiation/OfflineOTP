import Combine
import UIKit
import OfflineOTPKit
import OfflineOTPPresentation

/// Lockscreen adapter. The form, its wording and all validation UI are shared Compose; this class
/// owns only authentication, biometric availability and native file selection for first-run restore.
final class UnlockCoordinator: NSObject, UnlockActions {
    let store: VaultStore
    let presentation = UnlockPresentation()
    private let onRestore: () -> Void
    var onAbout: (() -> Void)?
    private var subscription: AnyCancellable?
    private var attemptedBiometricAutoPrompt = false
    private var active = true
    private var foreground = UIApplication.shared.applicationState != .background
    private let hardware = HardwareFidoReader()
    private var hardwareVisible = false
    private var hardwareBusy = false
    private var hardwareError: String?
    private let hardwareAttempt = UnlockAttemptPolicy()

    init(store: VaultStore, onRestore: @escaping () -> Void) {
        self.store = store
        self.onRestore = onRestore
        super.init()
        NotificationCenter.default.addObserver(self, selector: #selector(suspendHardware), name: UIScene.didEnterBackgroundNotification, object: nil)
        NotificationCenter.default.addObserver(self, selector: #selector(resume), name: UIScene.didActivateNotification, object: nil)
        subscription = store.objectWillChange
            .receive(on: DispatchQueue.main)
            .sink { [weak self] _ in self?.render() }
    }

    private func render() {
        guard active else { return }
        presentation.updateHardware(available: store.hasHardwareUnlockRecord, visible: hardwareVisible, error: hardwareError,
            nfcAvailable: HardwareNativeOperation.supportsNFC, usbAvailable: HardwareNativeOperation.supportsUSBC)
        presentation.update(busy: hardwareBusy, error: store.message, creating: !store.hasVault,
                             quickUnlockLabel: store.canUnlockWithBiometrics
                                 ? UnlockWordingResolver.shared.biometricUnlockLabel(
                                     title: store.biometryTitle, locale: Locale.preferredLanguages.first) : nil,
                             hint: store.folderPath,
                             biometricEnrollAvailable: store.biometry.isAvailable && !store.biometricUnlockEnabled)
    }

    func refresh() {
        guard active else { return }
        store.refreshBiometry()
        render()
    }

    func unlock(password: String, enrollBiometric: Bool) {
        guard foreground else { return }
        guard active, !hardwareVisible, !hardwareBusy, !store.isUnlocked, store.hasVault else { return }
        store.unlock(password: password)
        // The lock screen's enrolment checkbox (chunk C15, the phone's existing affordance):
        // enrol only once the password has opened the vault, and the store re-verifies it
        // before saving the key — as on Android, never on the typed word alone.
        if enrollBiometric, store.isUnlocked {
            store.enableBiometricUnlock(password: password)
        }
        refresh()
    }

    func create(password: String, confirmation: String, enrollBiometric: Bool) {
        guard foreground else { return }
        guard active, !store.isUnlocked, !store.hasVault else { return }
        store.unlock(password: password, confirmation: confirmation, creating: true)
        if enrollBiometric, store.isUnlocked {
            store.enableBiometricUnlock(password: password)
        }
        refresh()
    }

    func quickUnlock() {
        guard foreground else { return }
        guard active, !hardwareVisible, !hardwareBusy, !store.isUnlocked, store.canUnlockWithBiometrics else { return }
        store.unlockWithBiometrics()
        refresh()
    }

    func restore() {
        guard foreground else { return }
        guard active, !store.hasVault, !store.isUnlocked else { return }
        onRestore()
    }

    func about() {
        guard foreground else { return }
        guard active, !store.isUnlocked else { return }
        onAbout?()
    }

    func attemptBiometricUnlockOnce() {
        guard foreground else { return }
        guard active, !hardwareVisible, !hardwareBusy, !attemptedBiometricAutoPrompt, !store.isUnlocked, store.canUnlockWithBiometrics else { return }
        attemptedBiometricAutoPrompt = true
        store.unlockWithBiometrics()
        refresh()
    }

    func hardwareUnlock() {
        guard foreground else { return }
        guard active, !hardwareVisible, !hardwareBusy, !store.isUnlocked, store.hasHardwareUnlockRecord else { return }
        hardwareVisible = true; hardwareBusy = false; hardwareError = nil; render()
    }
    func hardwareSubmit(pin: String, usb: Bool) {
        guard foreground else { return }
        guard active, hardwareVisible, !hardwareBusy, !store.isUnlocked else { return }
        let generation = store.generation
        let ticket = hardwareAttempt.start(generation: Int64(generation), permitted: active && foreground)
        guard ticket != 0 else { return }
        do {
            guard let envelope = try store.hardwareUnlockEnvelope() else { hardwareAttempt.cancel(); hardwareError = "No enrolled local record. Use the vault password."; render(); return }
            hardwareBusy = true; hardwareError = nil; render()
            hardware.unlock(transport: usb ? .usbC : .nfc, pin: pin, envelope: envelope) { [weak self] key, error in
                var key = key
                defer { if let count = key?.count { key?.resetBytes(in: 0..<count) } }
                guard let self = self, self.hardwareAttempt.current(ticket: ticket, generation: Int64(self.store.generation),
                    permitted: self.active && self.foreground && self.hardwareVisible && !self.store.isUnlocked) else { return }
                _ = self.hardwareAttempt.complete(ticket: ticket, generation: Int64(self.store.generation), permitted: true, authenticated: key != nil)
                self.hardwareBusy = false
                if let key = key {
                    if !self.store.unlockWithHardwareKey(key, expectedGeneration: generation) { self.hardwareError = self.store.message }
                } else { self.hardwareError = error }
                self.render()
            }
        } catch { hardwareAttempt.cancel(); hardwareBusy = false; hardwareError = "The local hardware record is unreadable. Use the vault password."; render() }
    }
    @objc private func suspendHardware() { foreground = false; store.cancelPendingUnlock(); hardwareCancel() }
    @objc private func resume() { foreground = true; refresh() }
    func hardwareCancel() {
        hardwareAttempt.cancel()
        hardware.cancel(); hardwareBusy = false; hardwareVisible = false; hardwareError = nil
        render()
    }
    deinit { NotificationCenter.default.removeObserver(self) }

    func close() {
        active = false
        hardwareAttempt.close(); store.cancelPendingUnlock()
        hardware.cancel(); hardwareBusy = false; hardwareVisible = false; hardwareError = nil
        onAbout = nil
        subscription?.cancel()
        subscription = nil
        presentation.close()
    }
}

/// UIKit host for the shared unlock/create screen. No SwiftUI view or fallback form exists.
final class UnlockComposeViewController: UIViewController {
    let coordinator: UnlockCoordinator

    init(store: VaultStore, onRestore: @escaping () -> Void) {
        coordinator = UnlockCoordinator(store: store, onRestore: onRestore)
        super.init(nibName: nil, bundle: nil)
    }

    required init?(coder: NSCoder) { fatalError("use init(store:onRestore:)") }

    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = HostAppearance.background
        coordinator.onAbout = { [weak self] in self?.presentAbout() }
        coordinator.refresh()
        // Written out because the two errors this call produced were the parameter's fault and this
        // line's: with `strings:` unresolved, `composed` had no type and `.flexibleWidth`/
        // `.flexibleHeight` below lost their contextual type too.
        let composed: UIViewController = coordinator.presentation.viewController(
            // The presentation carries the shared value's own wording: Swift cannot use Kotlin
            // default arguments, and naming members here is what broke this file twice.
            strings: coordinator.presentation.localizedStrings(locale: Locale.preferredLanguages.first),
            actions: coordinator)
        addChild(composed)
        composed.view.frame = view.bounds
        composed.view.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        view.addSubview(composed.view)
        composed.didMove(toParent: self)
    }

    override func viewDidAppear(_ animated: Bool) {
        super.viewDidAppear(animated)
        coordinator.attemptBiometricUnlockOnce()
    }

    func refresh() { coordinator.refresh() }

    /// Presents the shared About dialog prior to unlock, matching Desktop's AboutNavigation.
    func presentAbout() {
        guard presentedViewController == nil else { return }
        let buildVersion = (Bundle.main.object(forInfoDictionaryKey: "OfflineOTPBuildVersion") as? String)
            ?? (Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String)
            ?? VaultSentences.shared.preferenceStrings().buildUnavailable
        let about = AboutComposeViewController(version: buildVersion) { url in
            UIApplication.shared.open(url, options: [:], completionHandler: nil)
        }
        about.modalPresentationStyle = .overFullScreen
        present(about, animated: true)
    }

    /// Presents the shared full-restore form after the native picker returned bounded bytes.
    func restore(from data: Data, store: VaultStore) {
        let restore = RestoreComposeViewController(store: store, data: data)
        restore.modalPresentationStyle = .overFullScreen
        present(restore, animated: true)
    }

    override func didMove(toParent parent: UIViewController?) {
        super.didMove(toParent: parent)
        if parent == nil { coordinator.close() }
    }

    override func viewWillDisappear(_ animated: Bool) {
        super.viewWillDisappear(animated)
        if isMovingFromParent || isBeingDismissed || parent == nil {
            coordinator.close()
        }
    }
}

/// Native browser/lifecycle adapter for the shared pre-unlock About dialog.
final class AboutCoordinator: NSObject, AboutActions {
    let version: String
    let presentation = AboutPresentation()
    private let onOpenLink: (URL) -> Void
    var onDismiss: (() -> Void)?
    private var active = true

    init(version: String, onOpenLink: @escaping (URL) -> Void) {
        self.version = version
        self.onOpenLink = onOpenLink
    }

    func openLink(url: String) -> Bool {
        guard active else { return false }
        // The catalog is the whole truth about where an About link may lead (generated from the
        // same content.json the dialog renders); anything else is refused.
        guard AboutLinkTrust.shared.isKnownLink(url: url), let target = URL(string: url) else { return false }
        onOpenLink(target)
        return true
    }

    func dismiss() {
        close()
        onDismiss?()
    }

    func close() {
        active = false
        onDismiss = nil
        presentation.close()
    }
}

final class AboutComposeViewController: UIViewController {
    let coordinator: AboutCoordinator

    init(version: String, onOpenLink: @escaping (URL) -> Void) {
        coordinator = AboutCoordinator(version: version, onOpenLink: onOpenLink)
        super.init(nibName: nil, bundle: nil)
    }

    required init?(coder: NSCoder) { fatalError("use init(version:onOpenLink:)") }

    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = HostAppearance.scrim
        coordinator.onDismiss = { [weak self] in
            self?.dismiss(animated: false)
        }
        let composed = coordinator.presentation.viewController(version: coordinator.version, actions: coordinator)
        addChild(composed)
        composed.view.frame = view.bounds
        composed.view.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        view.addSubview(composed.view)
        composed.didMove(toParent: self)
    }

    override func viewWillDisappear(_ animated: Bool) {
        super.viewWillDisappear(animated)
        if isMovingFromParent || isBeingDismissed || parent == nil {
            coordinator.close()
        }
    }
}

/// Native vault/store adapter for the shared first-run restore dialog.
final class RestoreCoordinator: NSObject, NewVaultRestoreActions {
    let store: VaultStore
    private var data: Data
    let presentation = NewVaultRestorePresentation(
        backupName: BackupDialogWording.shared.of(locale: Locale.preferredLanguages.first).selectedBackupName)
    var onDismiss: (() -> Void)?
    private var active = true

    init(store: VaultStore, data: Data) {
        self.store = store
        self.data = data
        super.init()
        NotificationCenter.default.addObserver(self, selector: #selector(backgrounded),
            name: UIScene.didEnterBackgroundNotification, object: nil)
    }
    deinit { NotificationCenter.default.removeObserver(self) }
    @objc private func backgrounded() { dismiss(message: nil) }

    func context() -> PortableNewVaultRestoreContext {
        PortableNewVaultRestoreContext(generation: Int64(store.generation), hasVault: store.hasVault,
            unlocked: store.isUnlocked, hasFile: !data.isEmpty, permitted: active && UIApplication.shared.applicationState != .background)
    }

    func execute(request: PortableNewVaultRestoreRequest) -> PortableNewVaultRestoreResult {
        guard active, UIApplication.shared.applicationState != .background, !store.hasVault, !store.isUnlocked, !data.isEmpty,
              Int64(store.generation) == request.generation, let credentials = request.takeCredentials() else {
            return PortableNewVaultRestoreResult(saved: false, recoveryRequired: false, safeError: VaultSentences.shared.controllerStrings().newVaultReopen)
        }
        let saved = store.restoreNewVault(encrypted: data, backupPassword: credentials.backupPassword,
            newPassword: credentials.vaultPassword, confirmation: credentials.vaultPassword,
            format: request.format)
        return PortableNewVaultRestoreResult(saved: saved, recoveryRequired: !saved && store.hasVault, safeError: store.message)
    }

    func dismiss(message: String?) {
        if let message { store.reportFirstRunRestoreResult(message) }
        close()
        onDismiss?()
    }
    func close() { active = false; data = Data(); presentation.close() }
}

final class RestoreComposeViewController: UIViewController {
    let coordinator: RestoreCoordinator

    init(store: VaultStore, data: Data) {
        coordinator = RestoreCoordinator(store: store, data: data)
        super.init(nibName: nil, bundle: nil)
    }

    required init?(coder: NSCoder) { fatalError("use init(store:data:)") }

    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = HostAppearance.scrim
        coordinator.onDismiss = { [weak self] in
            self?.dismiss(animated: false)
        }
        let composed = coordinator.presentation.viewController(actions: coordinator)
        addChild(composed)
        composed.view.frame = view.bounds
        composed.view.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        view.addSubview(composed.view)
        composed.didMove(toParent: self)
    }

    override func viewWillDisappear(_ animated: Bool) {
        super.viewWillDisappear(animated)
        if isMovingFromParent || isBeingDismissed || parent == nil {
            coordinator.close()
        }
    }
}
