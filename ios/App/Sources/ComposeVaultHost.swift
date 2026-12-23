import CoreImage
import Combine
import UIKit
import OfflineOTPKit
import OfflineOTPPresentation

/// Hosts the one Compose composition for the unlocked vault. All vault visuals, including dialogs,
/// are shared Compose declarations; this object only adapts native services and session checks.
final class VaultComposeViewController: UIViewController {
    let coordinator: VaultCoordinator

    init(store: VaultStore, onExport: @escaping (Data, String) -> Void,
         onImport: @escaping (String) -> Void, onOpenLink: @escaping (URL) -> Void) {
        coordinator = VaultCoordinator(store: store, onExport: onExport,
                                       onImport: onImport, onOpenLink: onOpenLink)
        super.init(nibName: nil, bundle: nil)
    }

    required init?(coder: NSCoder) { fatalError("use init(store:onExport:onImport:onOpenLink:)") }

    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = IosHostPalette.shared.background
        coordinator.refresh()
        let composed = coordinator.presentation.viewController(
            vaultActions: coordinator, surfaceActions: coordinator)
        addChild(composed)
        composed.view.frame = view.bounds
        composed.view.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        view.addSubview(composed.view)
        composed.didMove(toParent: self)
    }

    func refresh() { coordinator.refresh() }

    override func didMove(toParent parent: UIViewController?) {
        super.didMove(toParent: parent)
        if parent == nil { coordinator.invalidate() }
    }

    override func viewWillDisappear(_ animated: Bool) {
        super.viewWillDisappear(animated)
        if isMovingFromParent || isBeingDismissed || parent == nil {
            coordinator.invalidate()
        }
    }
}

final class VaultCoordinator: NSObject, PortableVaultActions, PortableSurfaceActions, PortablePayloadImportPort, PortableFileArrivalPort, PortableAutomaticBackupResumePort, IosAutomaticBackupConfigurationPersistence {
    let store: VaultStore
    let presentation = PortableVaultPresentation()
    let onExport: (Data, String) -> Void
    let onImport: (String) -> Void
    let onOpenLink: (URL) -> Void
    // Native identity snapshots never enter display state; cleared on session/background teardown.
    private var cardIdentities: [Entry: Int64] = [:]
    private var displayedEntries: [Int: Entry] = [:]
    private var nextCardIdentity: Int64 = 0
    private var timer: Timer?
    private var sessionChanges: AnyCancellable?
    private var toast: String = ""
    private var toastExpiry: Date = .distantPast
    // Resolve the common catalogue once per vault session; untranslated keys fall back to English.
    private let wording = VaultWordingResolver.shared.of(locale: Locale.preferredLanguages.first)
    private lazy var controller = wording.assignController(to: PortableVaultController())
    private var surfaceNavigation: PortableSurfaceNavigation { controller.navigation }
    private lazy var preferenceSurfaces = wording.assignPreferences(to: VaultPreferenceSurfaces())
    private lazy var operationSurfaces = wording.assignOperations(to: VaultOperationSurfaces())
    private lazy var settingsSurfaces = wording.assignSettings(to: VaultSettingsSurfaces())
    private var surfaceKey: String { surfaceNavigation.key }
    private var draft: [String: String] {
        get { controller.draftSnapshot() }
        set { controller.replaceDraft(values: newValue) }
    }
    private var pendingImport = Data()
    private let fileArrival = PortableFileArrivalController()
    private let payloadImport = PortablePayloadImportController()
    private let hardwareReader = HardwareOathReader()
    private let hardwareWriter = HardwareOathWriter()
    private var hardwareCopyIndex: Int?
    private var hardwareCopyFields: String?
    private let hardwareFido = HardwareFidoReader()
    private let automaticBackup = IosSessionAutomaticBackup()
    private let automaticResume = PortableAutomaticBackupResumeController()
    private var backupChanges: AnyCancellable?
    private var automaticVaultCopyMode = true
    private var automaticFolder: URL?
    /// A folder pick the settings page's backupFolder row started (C5), as opposed to the
    /// automatic-backup form's own choose-folder row; cleared on delivery or revocation.
    private var backupFolderPickForSettings = false
    private var automaticMinutes = Int(BackupAutomationPolicy().defaultMinutes)
    private var automaticKeep = Int(BackupAutomationPolicy().defaultRetention)
    private var plaintextExportConsent: PlaintextExportConsent?
    private var preparePlaintextExport: (() -> (Data, String)?)?
    private var hardwareOathCommand: HardwareOathCommandFlow?
    private var hardwareEnrollment: HardwareEnrollmentFlow?
    private var hardwareSeedCopy: HardwareSeedCopyFlow?
    private var hardwareBusy: Bool { hardwareSeedCopy?.busy == true || hardwareOathCommand?.busy == true || hardwareEnrollment?.busy == true }
    private var hardwareRemoval: HardwareRemovalFlow?
    private var hardwareAccounts: [HardwareOathReader.Account] = []
    private var hardwareCode: String?
    private var hardwareCodeExpiry: Date?
    private var hardwareTransport: HardwareOathReader.Transport = .nfc
    private var hardwareMessage = ""
    private var passwordEditIndex: Int?
    private var openedFields: String?
    private var openedGeneration: Int?
    private var emailSecretsVisible = false
    private var sshBossCandidates: [Entry] = []
    private var sshBossPendingData = Data()
    private var sshBossMasterKeyData = Data()
    private var editorIndex: Int?
    private var editorKind: EntryKind = .totp
    private var active = true
    private var foreground = UIApplication.shared.applicationState != .background
    private var surfaceEpoch: Int? { surfaceKey.isEmpty ? nil : Int(surfaceNavigation.generation) }
    private(set) var nativeRequestID = UUID()
    func acceptsNativeResult(_ request: UUID) -> Bool {
        active && foreground && store.isUnlocked && nativeRequestID == request
    }

    init(store: VaultStore, onExport: @escaping (Data, String) -> Void,
         onImport: @escaping (String) -> Void, onOpenLink: @escaping (URL) -> Void) {
        self.store = store
        automaticVaultCopyMode = !store.hasAutomaticBackupConfiguration
        automaticKeep = store.backupRetentionDefault
        self.onExport = onExport
        self.onImport = onImport
        self.onOpenLink = onOpenLink
        super.init()
        _ = controller
        presentation.updateWording(wording: wording, locale: Locale.preferredLanguages.first)
        sessionChanges = store.$generation.dropFirst().sink { [weak self] generation in
            guard let self else { return }
            if self.controller.preservesExecutingRekey(nextGeneration: Int64(generation)) {
                self.revokeNativeCapabilities()
            } else {
                self.suspendSensitiveOperations()
            }
        }
        backupChanges = store.$persistedRevision.dropFirst().map { [weak store] _ in store?.generation }
            .receive(on: DispatchQueue.main).sink { [weak self] generation in
                guard let self = self, self.active, self.foreground, self.store.isUnlocked,
                      generation == self.store.generation else { return }
                self.automaticBackup.vaultChanged()
            }
        NotificationCenter.default.addObserver(self, selector: #selector(backgroundSensitiveOperations),
            name: UIScene.didEnterBackgroundNotification, object: nil)
        NotificationCenter.default.addObserver(self, selector: #selector(resumeSensitiveOperations),
            name: UIScene.didActivateNotification, object: nil)
        DispatchQueue.main.async { [weak self] in self?.restoreAutomaticBackups() }
        if store.cardLayout == "DEFAULT",
           let legacyLayout = UserDefaults.standard.string(forKey: "offlineotp.card_layout"),
           ["DEFAULT", "COMPACT", "FULL"].contains(legacyLayout) {
            store.setCardLayout(legacyLayout)
            UserDefaults.standard.removeObject(forKey: "offlineotp.card_layout")
        }
        presentation.registerArtworkXmlLoader { drawableFile in
            let url = Bundle.main.url(forResource: drawableFile, withExtension: "xml")
                ?? Bundle.main.url(forResource: drawableFile, withExtension: "xml", subdirectory: "drawable")
            guard let url else { return nil }
            return try? String(contentsOf: url, encoding: .utf8)
        }
        presentation.updateCardLayout(layout: store.cardLayout)
        timer = Timer.scheduledTimer(withTimeInterval: 1, repeats: true) { [weak self] _ in
            DispatchQueue.main.async { self?.refresh() }
        }
    }

    deinit { automaticBackup.disable(); timer?.invalidate(); NotificationCenter.default.removeObserver(self) }

    @objc private func backgroundSensitiveOperations() {
        foreground = false
        suspendSensitiveOperations()
    }
    @objc private func resumeSensitiveOperations() {
        foreground = true
        restoreAutomaticBackups()
        refresh()
    }

    @objc private func suspendSensitiveOperations() {
        closeSurface()
        revokeNativeCapabilities()
        draft["hardwareSeedConsent"] = "false"
        draft.removeValue(forKey: "hardwareSeedPassword")
        draft.removeValue(forKey: "hardwareFidoPIN")
        draft.removeValue(forKey: "hardwarePassword"); draft["hardwareCounterConsent"] = "false"
        controller.clearBackupCredentials()
        refresh()
    }

    private func revokeNativeCapabilities() {
        automaticResume.cancel()
        presentation.clearFrame()
        cardIdentities = [:]; displayedEntries = [:]
        nativeRequestID = UUID()
        cancelHardwareSeedCopy(); hardwareCopyIndex = nil; hardwareCopyFields = nil; cancelHardwareEnrollment(); cancelHardwareOath(); hardwareAccounts = []; hardwareCode = nil; hardwareCodeExpiry = nil
        automaticBackup.disable(); automaticFolder = nil; backupFolderPickForSettings = false
    }

    // MARK: - Frame

    func refresh() {
        guard active else { return }
        guard foreground, store.isUnlocked else {
            presentation.clearFrame()
            cardIdentities = [:]; displayedEntries = [:]
            cancelHardwareSeedCopy(); hardwareCopyIndex = nil; hardwareCopyFields = nil; cancelHardwareEnrollment(); cancelHardwareOath(); hardwareAccounts = []; hardwareCode = nil; hardwareCodeExpiry = nil
            automaticBackup.disable(); draft = [:]
            return
        }
        let now = Date()
        if let expires = hardwareCodeExpiry, expires <= now { hardwareCode = nil; hardwareCodeExpiry = nil }
        if toastExpiry < now { toast = "" }
        _ = store.expireRevealedEntries(now: now)
        presentation.updateVault(state: vaultState())
        if !surfaceKey.isEmpty {
            presentation.updateSurface(state: surfaceState(surfaceKey))
        }
    }

    private func vaultState(at now: Date = Date()) -> PortableVaultState {
        let indices = store.visibleIndices
        let previousIdentities = cardIdentities
        cardIdentities = [:]; displayedEntries = [:]
        // The result type is written out because this body is long enough that Swift infers the
        // closure from its returns instead of from `compactMap`: it decided this closure returns
        // `PortableCard` and rejected `return nil` ("'nil' is not compatible with closure result type
        // 'PortableCard'"), which is what the iOS build reported. `-> PortableCard?` is the whole fix.
        let cards: [PortableCard] = indices.compactMap { index -> PortableCard? in
            guard store.entries.indices.contains(index) else { return nil }
            let entry = store.entries[index]
            let identity: Int64
            if let previous = previousIdentities[entry] { identity = previous }
            else { nextCardIdentity += 1; identity = nextCardIdentity }
            cardIdentities[entry] = identity; displayedEntries[index] = entry
            let revealed = store.isRevealed(entry)
            let kind = entry.kind?.rawValue ?? "ENTRY"
            let pinRequired = VaultCardPolicy.shared.pinRequired(kind: kind, hasPin: !entry.pin.isEmpty)
            let code = try? SharedTokenAdapter().code(for: entry, unixTime: Int64(now.timeIntervalSince1970))
            let hasCode = VaultCardPolicy.shared.hasCode(kind: kind, codeAvailable: code != nil && code != Entry.motpNoPinCode, requiresPin: pinRequired)
            let sshKeys = entry.kind == .sshKey ? (try? entry.sshKeys()) : nil
            let canCopy = VaultCardPolicy.shared.copyable(kind: kind, codeAvailable: hasCode, tokenCopyable: hasCode,
                noteAvailable: !(entry.noteText ?? "").isEmpty,
                sshMaterialAvailable: !(sshKeys?.publicKey ?? "").trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ||
                    !(sshKeys?.privateKey ?? "").trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
            let canCopyAccount = !entry.accountToCopy.isEmpty
            let canCopyPassword = !entry.passwordChoicesToCopy.isEmpty
            let previous: String
            if VaultCardPolicy.shared.previousAllowed(kind: kind, enabled: store.showPreviousToken, revealed: revealed),
               let older = try? SharedTokenAdapter().code(for: entry, unixTime: Int64(now.timeIntervalSince1970) - Int64(entry.period)) {
                previous = PortableCodeFormat.shared.grouped(code: older, groupSize: Int32(store.tokenGroupSize))
            } else {
                previous = ""
            }
            let seconds = PortableCodeFormat.shared.secondsRemaining(kind: kind, period: Int32(entry.period), unixSeconds: Int64(now.timeIntervalSince1970))?.intValue ?? 0
            let showCountdown = VaultCardPolicy.shared.showCountdown(kind: kind, period: Int32(entry.period),
                individual: store.showIndividualTimeouts, revealed: revealed, hideWhenMasked: false)
            // The title rule, the untitled word and the concealed word are the contract's now.
            let title = PortableVaultWording.shared.cardTitle(issuer: entry.issuer, label: entry.label)
            let metadata = VaultCardPolicy.shared.metadata(kind: kind, secondsLeft: Int32(seconds),
                countdown: showCountdown, revealed: revealed, counter: entry.counter)
            // The hidden label names the account and an SSH key falls back to its connection: the one
            // rule the phone and the desktop use. This host dropped the hidden label entirely.
            let detailLabel: String = PortableCardDetail.shared.detailLabel(
                hiddenLabel: entry.hiddenLabel,
                sshSummary: entry.kind == .sshKey ? (entry.sshConnection?.summary ?? "") : "")
            // The counter's own text: the shared card text builds the line ("Counter 42"), as it does
            // on the other two hosts.
            let counterLabel = VaultCardPolicy.shared.counterLabel(kind: kind, counter: entry.counter, revealed: revealed)
            // The non-code line a revealed card may print, decided by the shared rule: a public key's
            // first line only, a password entry's site from any of its usual columns, a mail address with
            // the account name as the fallback, an archive's size. This host had its own four answers.
            let revealedContent: String = {
                guard revealed else { return "" }
                switch entry.kind {
                case .note: return entry.noteText ?? ""
                case .sshKey: return PortableCardDetail.shared.sshContent(
                    publicKey: (try? entry.sshKeys().publicKey) ?? "")
                case .password:
                    guard let fields = try? entry.passwordFields() else { return "" }
                    return PortableCardDetail.shared.passwordContent(
                        url: fields.value(PasswordCsvExport.fieldURL),
                        host: fields.value("host"), site: fields.value("site"),
                        columns: fields.items.map { $0.name }.joined(separator: ", "))
                case .passwordArchive: return PortableCardDetail.shared.archiveContentWithStrings(
                    bytes: Int32(clamping: entry.passwordArchiveBytes?.count ?? 0), strings: wording.surface.card)
                case .email:
                    let account = try? entry.emailAccount()
                    return PortableCardDetail.shared.emailContent(address: account?.address ?? "",
                                                                  name: account?.name ?? "")
                default: return ""
                }
            }()
            return PortableCard(
                index: Int32(index),
                title: title,
                subtitle: VaultCardPolicy.shared.subtitle(issuer: entry.issuer, label: entry.label, revealed: revealed),
                concealedTitle: PortableVaultWording.shared.concealedTitle(label: entry.label),
                code: PortableCodeFormat.shared.grouped(code: code ?? "", groupSize: Int32(store.tokenGroupSize)),
                previousCode: previous,
                metadata: metadata,
                secondsLeft: Int32(seconds),
                revealed: revealed,
                canStep: VaultCardPolicy.shared.canStep(kind: kind, revealed: revealed),
                hasCode: hasCode,
                mark: entry.thumbnail != ThumbnailCatalog.shared.defaultName ? entry.thumbnail : title,
                canReorder: store.canReorder,
                canCopy: canCopy,
                canCopyAccount: canCopyAccount,
                canCopyPassword: canCopyPassword,
                detailLabel: detailLabel,
                revealedContent: revealedContent,
                isNote: entry.kind == .note,
                pinRequired: pinRequired,
                periodSeconds: entry.kind == .motp ? Int32(OtpTiming.shared.motpStepSeconds()) : Int32(max(entry.period, 1)),
                showCountdown: showCountdown,
                counterLabel: counterLabel,
                isEmail: entry.kind == .email, stableId: identity,
                isOtp: VaultCardPolicy.shared.isOtp(kind: kind),
                canEdit: entry.kind != .password && entry.kind != .passwordArchive || SharedPasswordEntryAdapter.supportsCommonEdit(entry))
        }
        let totalEntries = store.entries.count
        let nowMillis = Int64((now.timeIntervalSince1970 * 1000.0).rounded())
        let rollover = VaultRolloverProjection.shared.project(nowMillis: nowMillis,
            hasEntries: totalEntries > 0, warningMillis: OtpTiming.shared.warningMillis())
        return PortableVaultState(
            tabs: EntryCategory.allCases.map {
                PortableChip(label: $0.title, count: Int32(store.entryCount(for: $0)), selected: $0 == store.category,
                    categoryId: $0.rawValue)
            },
            query: store.query,
            cards: cards,
            toast: automaticBackup.failed ? automaticBackup.message : toast,
            hiddenTitleEnabled: store.hideIssuer,
            labelDisplayName: store.labelDisplay,
            showThumbnails: store.showThumbnails,
            labelSizeSp: Int32(store.labelSizeSp),
            highlightExpiringTokens: store.highlightToken,
            tapSingleName: store.tapSingle,
            tapDoubleName: store.tapDouble,
            globalProgress: rollover.progress,
            globalExpiring: rollover.expiring,
            hideGlobalTimeout: store.hideGlobalTimeout,
            customThumbnailSizeDp: Int32(store.thumbnailSizeDp),
            focusSearchOnStart: store.focusSearchOnStart,
            toolGroups: settingsSurfaces.toolGroups(state: settingsSnapshot(), appendDateTime: store.backupAppendDateTime, locale: Locale.preferredLanguages.first),
            strings: wording.surface.emptyState)
    }

    // MARK: - Vault actions

    func selectTab(position: Int32) {
        guard active, store.isUnlocked else { return }
        let categories = EntryCategory.allCases
        let resolved = Int(position)
        guard categories.indices.contains(resolved) else { return }
        store.category = categories[resolved]
        noteActivity()
        refresh()
    }

    func search(text: String) {
        guard active, store.isUnlocked else { return }
        store.query = text
        noteActivity()
        refresh()
    }



    func clearFilters() {
        guard active, store.isUnlocked else { return }
        noteActivity()
        store.clearFilters()
        refresh()
    }



    func tool(action: String) {
        guard active, store.isUnlocked else { return }
        noteActivity()
        switch action {
        case "lock": closeSurface(); store.lock()
        case "add":
            openCreator(EntryEditorRouting.shared.creation(category: store.category.rawValue))
        case "dismissToast":
            if automaticBackup.failed { automaticBackup.dismissNotice() } else { toast = "" }
            refresh()
        default:
            _ = surfaceAction(action)
        }
    }

    func card(index: Int32, action: String) {
        guard active, foreground, store.isUnlocked else { return }
        let position = Int(index)
        guard store.entries.indices.contains(position), displayedEntries[position] == store.entries[position] else { return }
        noteActivity()
        switch action {
        case "reveal":
            store.toggleReveal(at: position)
        case "copy":
            copyCredential(at: position)
        case "copyAccount":
            copyAccount(at: position)
        case "copyPassword":
            copyEntryPassword(at: position)
        case "pin", "counter", "details", "emailDetails", "edit", "delete":
            _ = openEntryModal(action: action, index: position)
        case "step":
            if store.advanceCounter(at: position) { message(wording.surface.operations.counterStepped) }
            else { message(store.message ?? wording.surface.operations.counterUnavailable) }
        case "moveUp", "moveDown":
            guard let origin = store.visibleIndices.firstIndex(of: position) else { return }
            let destination = origin + (action == "moveUp" ? -1 : 1)
            if store.moveDisplayed(from: origin, to: destination) {
                message(wording.surface.operations.entryMoved)
            } else {
                message(store.message ?? wording.surface.operations.entryMoveFailed)
            }
        default: break
        }
        refresh()
    }

    func showQrUnavailable() {
        message(wording.surface.operations.cameraUnavailable)
    }

    private func noteActivity() { store.noteUserActivity() }

    private func message(_ text: String) {
        toast = text
        // One lifetime for a notice, stated by the shared contract rather than chosen here.
        toastExpiry = Date().addingTimeInterval(SharedFeedback.shared.durationSeconds)
        refresh()
    }

    private func copyCredential(at index: Int) {
        guard store.entries.indices.contains(index) else { return }
        let entry = store.entries[index]
        let fields = entry.kind == .password ? (try? entry.passwordFields()) : nil
        let password = fields?.value("password") ?? ""
        let username = fields?.value(PasswordCsvExport.fieldUsername) ?? ""
        let note = entry.noteText ?? ""
        let route = CredentialCopyPresentation.shared.route(kind: entry.kind?.rawValue ?? "",
            hasPassword: !password.isEmpty, hasUsername: !username.isEmpty, hasNote: !note.isEmpty)
        let words = wording.surface.operations
        switch route {
        case .token: copyCode(at: index)
        case .note: copySecret(note, label: words.note, at: index)
        case .password: copySecret(password, label: words.password, at: index)
        case .username: copySecret(username, label: words.userName, at: index)
        case .passwordChooser, .sshChooser, .emailChooser: openSurface("copySelect:\(index)")
        default: return
        }
    }

    private func copyAccount(at index: Int) {
        guard store.entries.indices.contains(index) else { return }
        let value = store.entries[index].accountToCopy
        guard !value.isEmpty else { return }
        copySecret(value, label: wording.surface.operations.account, at: index)
    }

    private func copyEntryPassword(at index: Int) {
        guard store.entries.indices.contains(index) else { return }
        let choices = store.entries[index].passwordChoicesToCopy
        guard !choices.isEmpty else { return }
        // The route enum stays Kotlin's: its `copyFirst` entry is in Objective-C's `copy` family, so
        // Kotlin/Native exports it under a different Swift name than the source spelling.
        if PasswordCopyPresentation.shared.copiesFirstValue(choiceCount: Int32(choices.count),
            allValuesEqual: choices.allSatisfy { $0.secret == choices.first?.secret }),
           let first = choices.first {
            copySecret(first.secret, label: wording.surface.operations.password, at: index)
            return
        }
        openSurface("copySelect:password:\(index)")
    }

    private func copyCode(at index: Int) {
        guard store.entries.indices.contains(index),
              let fresh = try? SharedTokenAdapter().code(for: store.entries[index], unixTime: Int64(Date().timeIntervalSince1970)),
              fresh != Entry.motpNoPinCode else { return }
        guard store.recordUse(at: index), store.isUnlocked else {
            message(store.message ?? wording.controller.copyNotSaved)
            return
        }
        IosClipboard.shared.writeCode(code: fresh)
        message(EntryCopyPresentation.shared.confirmation(label: wording.surface.operations.tokenLabel,
            expirySeconds: IosClipboard.shared.expirySeconds, words: wording.surface.operations))
    }

    private func copySecret(_ secret: String, label: String, at index: Int) {
        guard store.recordUse(at: index), store.isUnlocked else {
            message(store.message ?? wording.controller.copyNotSaved)
            return
        }
        IosClipboard.shared.writeCode(code: secret)
        message(EntryCopyPresentation.shared.confirmation(label: label,
            expirySeconds: IosClipboard.shared.expirySeconds, words: wording.surface.operations))
    }

    // MARK: - Shared dialogs

    private func clearAutomaticBackupDraftSecrets() {
        controller.clearBackupCredentials()
    }

    private func openSurface(_ key: String, keepDraft: Bool = false) {
        let cleanup = surfaceNavigation.cleanup(nextKey: key, dismissing: false)
        if cleanup.clearPlaintextExport {
            plaintextExportConsent?.close(); plaintextExportConsent = nil; preparePlaintextExport = nil
        }
        if cleanup.cancelRestore { store.cancelPendingRestore() }
        nativeRequestID = UUID()
        if cleanup.clearBackupSecrets { clearAutomaticBackupDraftSecrets() }
        if cleanup.cancelHardware {
            hardwareRemoval?.close(); hardwareRemoval = nil
            cancelHardwareSeedCopy(); hardwareCopyIndex = nil; hardwareCopyFields = nil; cancelHardwareEnrollment(); cancelHardwareOath(); hardwareAccounts = []; hardwareCode = nil; hardwareCodeExpiry = nil; hardwareMessage = ""
        }
        if cleanup.cancelMigrationImport {
            store.cancelMigrationImport()
            payloadImport.cancel()
        }
        if cleanup.clearSshBossImport {
            sshBossPendingData = Data()
            sshBossMasterKeyData = Data()
            sshBossCandidates = []
        }
        if cleanup.clearPendingImport {
            fileArrival.cancel()
            pendingImport = Data()
        }
        controller.open(key: key, generation: Int64(store.generation), keepDraft: keepDraft)
        if !keepDraft {
            editorIndex = nil
        }
        presentation.updateSurface(state: surfaceState(key))
    }

    func closeSurface() {
        fileArrival.cancel()
        let cleanup = surfaceNavigation.cleanup(nextKey: "", dismissing: true)
        if cleanup.clearPlaintextExport {
            plaintextExportConsent?.close(); plaintextExportConsent = nil; preparePlaintextExport = nil
        }
        if cleanup.cancelRestore { store.cancelPendingRestore() }
        nativeRequestID = UUID()
        if cleanup.clearBackupSecrets {
            clearAutomaticBackupDraftSecrets()
        }
        if cleanup.cancelHardware {
            hardwareRemoval?.close(); hardwareRemoval = nil
            cancelHardwareSeedCopy(); hardwareCopyIndex = nil; hardwareCopyFields = nil; cancelHardwareEnrollment(); cancelHardwareOath(); hardwareAccounts = []; hardwareCode = nil; hardwareCodeExpiry = nil; hardwareMessage = ""
        }
        if cleanup.cancelMigrationImport {
            store.cancelMigrationImport()
            payloadImport.cancel()
        }
        if cleanup.clearSshBossImport {
            sshBossPendingData = Data()
            sshBossMasterKeyData = Data()
            sshBossCandidates = []
        }
        if cleanup.clearPendingImport {
            pendingImport = Data()
        }
        controller.close()
        editorIndex = nil
        passwordEditIndex = nil
        openedFields = nil
        openedGeneration = nil
        emailSecretsVisible = false
        presentation.updateSurface(state: nil)
    }

    private func openEntryEdit(at index: Int) {
        guard store.entries.indices.contains(index) else { return }
        let entry = store.entries[index]
        switch EntryEditorRouting.shared.edit(isEmail: entry.kind == .email,
                isPassword: entry.kind == .password || entry.kind == .passwordArchive,
                emailSettings: false, emailPasswords: false) {
        case .emailAccount: openEmailFullEditor(index: index)
        case .password: openPasswordEditor(index: index)
        default: openEditor(index: index, kind: entry.kind ?? .totp)
        }
    }

    private func openEmailFullEditor(index: Int) {
        guard store.entries.indices.contains(index),
              store.isRevealed(store.entries[index]) else { return }
        editorIndex = index
        openedFields = store.entries[index].compact()
        openedGeneration = store.generation
        guard let portable = try? SharedEmailEntryAdapter.portableEditInput(store.entries[index]) else { return }
        draft = EditorDraftSeeds.shared.emailEdit(initial: portable)
        openSurface("emailEdit", keepDraft: true)
    }

    private func openEmailPasswordEditor(index: Int) {
        guard store.entries.indices.contains(index),
              store.isRevealed(store.entries[index]),
              let initial = try? SharedEmailEntryAdapter.passwordInput(store.entries[index]) else { return }
        editorIndex = index
        openedFields = store.entries[index].compact()
        openedGeneration = store.generation
        draft = EditorDraftSeeds.shared.emailPasswords(identityCount: Int32(initial.outgoing.count))
        openSurface("emailPasswordEdit", keepDraft: true)
    }

    private func openEmailSettingsEditor(index: Int) {
        guard store.entries.indices.contains(index), store.isRevealed(store.entries[index]),
              let initial = try? SharedEmailEntryAdapter.portableSettingsInput(store.entries[index]) else { return }
        editorIndex = index
        openedFields = store.entries[index].compact()
        openedGeneration = store.generation
        draft = EditorDraftSeeds.shared.emailSettings(initial: initial)
        openSurface("emailSettingsEdit", keepDraft: true)
    }

    private func openPasswordEditor(index: Int) {
        guard store.entries.indices.contains(index) else { return }
        let entry = store.entries[index]
        editorIndex = index
        passwordEditIndex = index
        openedFields = entry.compact()
        openedGeneration = store.generation
        let isArchive = entry.kind == .passwordArchive
        let commonEdit = !isArchive && SharedPasswordEntryAdapter.supportsCommonEdit(entry)
        let fields = (try? entry.passwordFields().items) ?? []
        draft = EditorDraftSeeds.shared.passwordSnapshot(metadata: [
            "issuer": entry.issuer, "label": entry.label, "thumbnail": entry.thumbnail,
            "url": (try? entry.passwordFields().value(PasswordCsvExport.fieldURL)) ?? "",
            "username": (try? entry.passwordFields().value(PasswordCsvExport.fieldUsername)) ?? ""
        ], fields: fields.map { PortableEmailField(name: $0.name, value: $0.value, kind: "TEXT") },
            commonEdit: commonEdit, archive: isArchive, archiveBytes: Int32(entry.passwordArchiveBytes?.count ?? 0))
        openSurface("passwordEdit:\(index)", keepDraft: true)
    }

    private func openCreator(_ defaults: EntryCreationDefaults) {
        switch defaults.mode {
        case .email: openEmailCreator()
        case .password: openPasswordCreator()
        default: openEditor(index: nil, kind: EntryKind(rawValue: defaults.kind) ?? .totp)
        }
    }

    private func openPasswordCreator() {
        editorIndex = nil
        passwordEditIndex = nil
        openedFields = nil
        openedGeneration = nil
        draft = EditorDraftSeeds.shared.passwordCreate()
        openSurface("passwordCreate", keepDraft: true)
    }

    private func openEmailCreator() {
        editorIndex = nil
        passwordEditIndex = nil
        openedFields = nil
        openedGeneration = nil
        draft = EditorDraftSeeds.shared.emailCreate()
        openSurface("emailEditor", keepDraft: true)
    }

    private func openEditor(index: Int?, kind: EntryKind) {
        editorIndex = index
        editorKind = kind
        draft = [:]
        let entry = index.flatMap { store.entries.indices.contains($0) ? store.entries[$0] : nil }
        openedFields = entry?.compact()
        openedGeneration = entry == nil ? nil : store.generation
        draft["issuer"] = entry?.issuer ?? ""
        draft["label"] = entry?.label ?? ""
        draft["hiddenLabel"] = entry?.hiddenLabel ?? ""
        switch kind {
        case .note:
            draft["secret"] = entry?.noteText ?? ""
        case .motp:
            draft["secret"] = entry?.rawSecretText ?? ""
        case .sshKey:
            let keys = try? entry?.sshKeys()
            draft["publicKey"] = keys?.publicKey ?? ""
            draft["privateKey"] = ""
            draft["sshHost"] = entry?.sshHost ?? ""
            draft["sshPort"] = entry?.sshPort.map { $0 > 0 ? String($0) : "" } ?? ""
            draft["sshUsername"] = entry?.sshUsername ?? ""
            draft["sshPassword"] = ""
        default:
            draft["secret"] = entry?.secretBase32 ?? ""
        }
        if let entry {
            draft["digits"] = String(entry.digits)
            draft["period"] = String(entry.period)
            draft["counter"] = String(entry.counter)
            draft["algorithm"] = entry.algorithm.rawValue
        }
        draft["pin"] = entry?.pin ?? ""
        draft["thumbnail"] = entry?.thumbnail ?? ""
        draft = EditorDraftSeeds.shared.manual(kind: kind.rawValue, values: draft)
        openSurface("editor", keepDraft: true)
    }

    private func surfaceState(_ key: String) -> PortableSurfaceState {
        controller.withSubmissionState(state: buildSurfaceState(key))
    }

    private func buildSurfaceState(_ key: String) -> PortableSurfaceState {
        if key.hasPrefix("details:") {
            let position = Int(String(key.dropFirst("details:".count))) ?? -1
            return detailsSurface(at: position)
        }
        if key.hasPrefix("more:") {
            let position = Int(String(key.dropFirst("more:".count))) ?? -1
            return actionSurface(at: position)
        }
        if key.hasPrefix("copySelect:password:") {
            let position = Int(String(key.dropFirst("copySelect:password:".count))) ?? -1
            return selectPasswordCopySurface(at: position)
        }
        if key.hasPrefix("copySelect:") {
            let position = Int(String(key.dropFirst("copySelect:".count))) ?? -1
            return selectCopySurface(at: position)
        }
        if key == "sshBossImport" {
            return controller.sshBossImportSurface(keySelected: !sshBossMasterKeyData.isEmpty)
        }
        if key == "sshBossExport" {
            return controller.sshBossExportSurface()
        }
        if key.hasPrefix("passwordEdit:") {
            let position = Int(String(key.dropFirst("passwordEdit:".count))) ?? -1
            return passwordEditSurface(at: position)
        }
        if key == "passwordCreate" {
            return operationSurfaces.passwordCreate(draft: draft, catalog: ThumbnailCatalog.shared.names)
        }
        if key == "emailEditor" {
            return controller.emailAccountSurface(editing: editorIndex != nil, catalog: ThumbnailCatalog.shared.names)
        }
        if key == "emailEdit" {
            return emailEditSurface()
        }
        if key == "emailPasswordEdit" {
            return controller.emailPasswordSurface()
        }
        if key == "emailSettingsEdit" {
            return controller.emailSettingsSurface()
        }
        if key == "passwordImportChoice" {
            return preferenceSurfaces.passwordImportChoice(previewCount: draft["previewCount"])
        }
        switch key {
        case "appearance":
            return preferenceSurfaces.appearance(current: draft["theme"] ?? store.theme,
                blackAuto: (draft["blackInAuto"] ?? (store.themeBlackAuto ? "true" : "false")) == "true")
        case "cardLayout":
            return preferenceSurfaces.cardDisplay(current: [
                "layout": store.cardLayout, "labelDisplay": store.labelDisplay,
                "labelSizeSp": String(store.labelSizeSp), "hideIssuer": String(store.hideIssuer),
                "showPreviousToken": String(store.showPreviousToken),
                "showIndividualTimeouts": String(store.showIndividualTimeouts),
                "showThumbnails": String(store.showThumbnails), "thumbnailSizeDp": String(store.thumbnailSizeDp),
                "highlightToken": String(store.highlightToken), "tapSingle": store.tapSingle,
                "tapDouble": store.tapDouble, "hideGlobalTimeout": String(store.hideGlobalTimeout),
                "tapToRevealTimeoutSeconds": String(store.tapToRevealTimeoutSeconds),
                "tokenGroupSize": String(store.tokenGroupSize), "focusSearchOnStart": String(store.focusSearchOnStart)
            ], draft: draft)
        case "backupRetention":
            return preferenceSurfaces.backupRetention(currentKeep: Int32(currentBackupKeep()), draft: draft)
        case "searchIncludes":
            return controller.searchSurface(currentSelected: store.searchIncludes.map { $0.rawValue })
        case "settings": return settingsSurfaces.settings(state: settingsSnapshot())
        case "backups": return settingsSurfaces.backups(appendDateTime: store.backupAppendDateTime, message: store.message ?? "")
        case "automaticBackup":
            return controller.automaticBackupSurface(state: automaticBackupState())
        case "hardwareSeedCopy":
            return controller.hardwareSeedCopySurface(summary: hardwareSummary())
        case "hardwareEnroll":
            return controller.hardwareEnrollSurface(summary: hardwareSummary())
        case "hardwareRemove":
            return controller.hardwareRemoveSurface(summary: hardwareSummary())
        case "hardwareOath":
            return controller.hardwareOathSurface(summary: hardwareSummary())
        case "editor": return editorSurface()
        case "autoLock":
            return controller.autoLockSurface(currentSeconds: Int64(store.inactivityLockSeconds),
                currentRelock: store.relockOnBackground)
        case "passwordChange":
            return controller.rekeySurface()
        case "about":
            return preferenceSurfaces.about(
                version: Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String ?? "",
                build: Bundle.main.object(forInfoDictionaryKey: "OfflineOTPBuildVersion") as? String)
        case "fairEmailImport":
            return operationSurfaces.fairEmailImport(draft: draft)
        case "uriImport":
            return payloadImport.surface(link: draft["uri"] ?? "", collecting: store.openMigrationImport != nil,
                cameraSupported: true, migrationNotice: store.openMigrationImport?.message,
                allowAdditional: draft["allowAdditional"] == "true")
        case "migrationReview":
            return operationSurfaces.migrationReview(preview: store.pendingMigrationPreview)
        case "prefsExportConfirm":
            return controller.preferencesExportSurface()
        case "prefsConfirm":
            // Reading the file and explaining why it cannot be read is the host's: it owns the bytes
            // and the platform they came from. The rows and the words are the contract's.
            let summary = PortableExportSummary()
            do {
                let preview = try SharedPreferences.inspect(pendingImport)
                summary.preferencesApplied = Int32(preview.applied)
                summary.preferencesSkipped = Int32(preview.unknownKeys.count + preview.refusedKeys.count)
            } catch PreferencesExport.PreferencesError.wrongPlatform(let source, _) {
                summary.preferencesFailure = .wrongPlatform
                summary.preferencesSourcePlatform = source
                summary.preferencesTargetPlatform = "iOS"
            } catch {
                summary.preferencesFailure = .invalid
            }
            return controller.preferencesImportSurface(summary: summary)
        case "plaintextExportConfirm":
            return PlaintextExportPresentation.companion.defaultConsentSurface(consent: plaintextExportConsent)
        case "backupExportDialog":
            return controller.backupExportSurface()
        case "restore":
            return controller.restoreSurface()
        case "biometricEnable":
            return controller.biometricSurface()
        case "delete":
            let entry = editorIndex.flatMap { store.entries.indices.contains($0) ? store.entries[$0] : nil }
            return controller.deleteSurface(issuer: entry?.issuer, label: entry?.label ?? "")
        case "pinEdit":
            return controller.otpFieldSurface(entryIndex: Int64(editorIndex ?? -1))
        case "counterEdit":
            return controller.otpFieldSurface(entryIndex: Int64(editorIndex ?? -1))
        case "qr", "qrFromEdit": return qrSurface(key: key)
        case "fairEmailExportSelect", "thunderbirdExportSelect":
            return controller.emailExportSurface()
        case "thunderbirdConfirm":
            return operationSurfaces.thunderbirdImport(previewCount: draft["previewCount"])
        case "passwordExport":
            let plan = store.passwordExportPlan()
            let summary = PortableExportSummary()
            summary.foreignPasswords = Int32(plan.foreignPasswords)
            summary.archives = Int32(plan.archives)
            summary.passwordGroups = plan.groups.map { group in
                PortableExportGroup(dialect: CredentialPresentationCodec().browserName(dialect: group.dialect.rawValue), records: Int32(group.indices.count))
            }
            return controller.passwordExportSurface(summary: summary)
        case "thumbnailEdit":
            let current = editorIndex.flatMap { store.entries.indices.contains($0) ? store.entries[$0].thumbnail : nil } ?? ""
            let resolvedDefault = editorIndex.flatMap {
                store.entries.indices.contains($0) ? ThumbnailCatalog.shared.resolveName(issuer: store.entries[$0].issuer) : nil
            } ?? ThumbnailCatalog.shared.defaultName
            return controller.artworkSurface(selected: current, defaultName: resolvedDefault, catalog: ThumbnailCatalog.shared.names)
        case "archiveExport":
            let summary = PortableExportSummary()
            summary.archiveCandidates = store.entries.enumerated().compactMap { index, entry -> PortableExportCandidate? in
                guard entry.kind == .passwordArchive else { return nil }
                let label = AccountName.shared.named(issuer: entry.issuer, account: entry.label,
                                                     unnamed: wording.surface.operations.passwordArchiveLabel)
                return PortableExportCandidate(index: Int32(index), name: label)
            }
            return controller.archiveExportSurface(summary: summary)
        case "storageLocation":
            return operationSurfaces.storage(directory: store.folderPath, vaultFile: VaultStore.vaultFilename,
                backupFile: VaultStore.backupFilename, preferencesFile: VaultStore.settingsFilename)
        default:
            return controller.unsupportedSurface(key: key)
        }
    }

    /// The name a seed-export row offers: the shared rule the phone and the desktop client already
    /// use, which drops an issuer that repeats the label, removes the invisible characters a name from
    /// a key, a QR or an import can carry, and bounds the result — a Swift join showed such a name
    /// verbatim. `type` is the entry's own protocol token (`TOTP`, `HOTP`), never a translated
    /// string, because an HOTP copy advances its counter independently of the vault copy and the
    /// person is choosing between rows that may otherwise look alike.
    private func hardwareCopyName(_ entry: Entry) -> String {
        AccountName.shared.forCopy(issuer: entry.issuer, account: entry.label,
                                   type: entry.kind?.rawValue ?? "",
                                   unnamed: wording.surface.hardware.unnamedAccount)
    }

    /// What the contract needs to draw one entry: values, flags and indexes, never a title or an order.
    ///
    /// Everything the action sheet, the details page, the copy pickers, the password editor and the QR
    /// overlay show is built from this by `VaultOperationSurfaces`, so those five exist once for every
    /// platform instead of once per host. An entry that is not in the list leaves it empty and the
    /// contract answers with its own empty surface.
    private func entrySummary(at index: Int) -> PortableEntrySummary {
        let summary = PortableEntrySummary()
        guard store.entries.indices.contains(index) else { return summary }
        let entry = store.entries[index]
        let revealed = store.isRevealed(entry)
        summary.index = Int32(index)
        summary.kind = entry.kind?.rawValue ?? ""
        summary.issuer = entry.issuer
        summary.label = entry.label
        summary.hiddenLabel = revealed ? entry.hiddenLabel : ""
        summary.thumbnail = entry.thumbnail
        summary.algorithm = entry.algorithm.rawValue
        summary.digits = Int32(entry.digits)
        summary.counter = entry.counter
        summary.period = Int32(entry.period)
        summary.note = entry.noteText ?? ""
        summary.sshDestination = entry.sshConnection?.summary ?? ""
        let keys = try? entry.sshKeys()
        summary.sshPublicKey = keys?.publicKey ?? ""
        summary.hasSshPrivateKey = !(keys?.privateKey ?? "").isEmpty
        summary.hasSshPassword = !(entry.sshConnection?.password ?? "").isEmpty
        summary.sshPrivateKey = revealed ? (keys?.privateKey ?? "") : ""
        summary.sshPassword = revealed ? (entry.sshConnection?.password ?? "") : ""
        summary.revealed = revealed
        summary.hasOtpUri = store.otpUri(for: index) != nil
        summary.accountToCopy = entry.accountToCopy
        summary.passwordChoices = entry.passwordChoicesToCopy.map { $0.label }
        let columns = (try? entry.passwordFields())?.items ?? []
        summary.hasPasswordValue = !(columns.first { $0.name.trimmingCharacters(in: .whitespacesAndNewlines).lowercased() == "password" }?.value ?? "").isEmpty
        summary.hasUsernameValue = !(columns.first { $0.name.trimmingCharacters(in: .whitespacesAndNewlines).lowercased() == "username" }?.value ?? "").isEmpty
        summary.passwordColumns = columns.map { column in
            PortableEntryColumn(name: column.name, value: revealed ? column.value : "")
        }
        if entry.kind == .password, revealed,
           case .exportable(let dialect) = SharedPasswordEntryAdapter.support(entry) {
            summary.exportPasswordCsvDialect = CredentialPresentationCodec().browserName(dialect: dialect.rawValue)
        }
        summary.archiveBytes = Int32(entry.passwordArchiveBytes?.count ?? 0)
        summary.archiveMode = entry.kind == .passwordArchive
        summary.commonPasswordEdit = !summary.archiveMode && SharedPasswordEntryAdapter.supportsCommonEdit(entry)
        if let account = try? entry.emailAccount() {
            summary.emailIncomingSecret = !(account.account["password"]?.stringValue ?? "").isEmpty
            summary.emailOutgoingIdentities = account.identities.enumerated()
                .filter { !($0.element["password"]?.stringValue ?? "").isEmpty }
                .map { KotlinInt(int: Int32($0.offset)) }
        }
        if entry.kind == .email {
            summary.emailDetails = SharedEmailEntryAdapter.details(entry, revealSecrets: emailSecretsVisible)
                .map { PortableDetailRow(label: $0.label, value: $0.value) }
        }
        return summary
    }

    /// What the contract needs for the two hardware screens that change the vault's relationship with
    /// the key: the capability flags, the running operation's status and the typed FIDO PIN. The
    /// reader, the transport and the FIDO call stay in the host.
    private func hardwareSummary() -> PortableHardwareSummary {
        let summary = PortableHardwareSummary()
        summary.supportedNfc = HardwareNativeOperation.supportsNFC
        summary.supportedUsb = HardwareNativeOperation.supportsUSBC
        summary.busy = hardwareBusy
        summary.enrollmentPhase = hardwareEnrollment?.phase ?? .input
        summary.copyPhase = hardwareSeedCopy?.phase ?? .select
        summary.removalPhase = hardwareRemoval?.phase ?? .confirm
        summary.fidoPin = draft["hardwareFidoPIN"] ?? ""
        summary.showTransportAvailability = true
        summary.message = hardwareMessage
        summary.copyIndex = Int32(hardwareCopyIndex ?? -1)
        summary.copyName = hardwareCopyIndex.flatMap { store.entries.indices.contains($0) ? store.entries[$0] : nil }
            .map { hardwareCopyName($0) } ?? ""
        // Which entries can go to a key is the copy policy's answer, not the screen's.
        summary.copyCandidates = store.entries.enumerated().compactMap { index, entry -> PortableHardwareCandidate? in
            guard let kind = entry.kind,
                  OathCopyPolicy().names(kind: kind.rawValue, digits: Int32(entry.digits),
                      period: Int64(entry.period), counter: entry.counter, issuer: entry.issuer,
                      account: entry.label) != nil else { return nil }
            return PortableHardwareCandidate(index: Int32(index), name: hardwareCopyName(entry))
        }
        summary.copyPassword = draft["hardwareSeedPassword"] ?? ""
        summary.copyTouch = draft["hardwareSeedTouch"] != "false"
        summary.copyConsent = draft["hardwareSeedConsent"] == "true"
        summary.oathPassword = draft["hardwarePassword"] ?? ""
        summary.counterConsent = draft["hardwareCounterConsent"] == "true"
        summary.accounts = hardwareAccounts.map { account in
            PortableHardwareAccount(label: account.label, counterBased: account.counterBased,
                canRename: account.canRename)
        }
        summary.renameIndex = draft["hardwareRenameIndex"].flatMap(Int32.init) ?? -1
        summary.renameIssuer = draft["hardwareRenameIssuer"] ?? ""
        summary.renameName = draft["hardwareRenameName"] ?? ""
        summary.renameConfirmation = draft["hardwareRenameConfirmation"] ?? ""
        summary.deleteIndex = draft["hardwareDeleteIndex"].flatMap(Int32.init) ?? -1
        summary.deleteConfirmation = draft["hardwareDeleteConfirmation"] ?? ""
        // A code that has expired is not a code: the host decides, because only it holds the clock.
        if let code = hardwareCode, let expires = hardwareCodeExpiry, expires > Date() { summary.code = code }
        return summary
    }

    private func passwordEditSurface(at index: Int) -> PortableSurfaceState {
        controller.passwordEditSurface(summary: entrySummary(at: index), catalog: ThumbnailCatalog.shared.names)
    }

    private func actionSurface(at index: Int) -> PortableSurfaceState {
        controller.entryActionsSurface(summary: entrySummary(at: index))
    }

    private func selectCopySurface(at index: Int) -> PortableSurfaceState {
        controller.selectCopySurface(summary: entrySummary(at: index))
    }

    private func selectPasswordCopySurface(at index: Int) -> PortableSurfaceState {
        controller.selectPasswordCopySurface(summary: entrySummary(at: index))
    }

    private func detailsSurface(at index: Int) -> PortableSurfaceState {
        controller.entryDetailsSurface(summary: entrySummary(at: index), secretsVisible: emailSecretsVisible)
    }

    private func emailEditSurface() -> PortableSurfaceState {
        guard let index = editorIndex, store.entries.indices.contains(index),
              let portable = try? SharedEmailEntryAdapter.portableEditInput(store.entries[index]) else {
            return controller.staleEmailEditSurface()
        }
        return controller.emailEditSurface(initial: portable, catalog: ThumbnailCatalog.shared.names)
    }

    // C5 wired the backup-policy facets that live in the automatic-backup configuration
    // (separateBackupPassword, autoBackupMode, backupRetention, backupFolder). The rest stay
    // unavailable with the recorded reasons in docs/ui-convergence-plan.md (DV-10 appendix).
    /// Shared settings-page rows this host cannot act on yet. They are drawn, disabled, in the same
    /// places as on Android and the desktop.
    private static let unavailableSettingsRows: Set<String> = [
        "authentication", "encryption", "panicActions", "screenPrivacy", "inputProtection",
        "vaultBehavior", "backupBroadcasts", "backupPasswordSource",
        "backupFiles", "language",
        "specialFeatures", "resetKeyStore"]

    private func settingsSnapshot() -> VaultSettingsSnapshot {
        VaultSettingsSnapshot(biometricAvailable: store.biometry.isAvailable,
            biometricEnabled: store.biometricUnlockEnabled, biometricTitle: store.biometryTitle,
            inactivitySeconds: Int64(store.inactivityLockSeconds), cardLayout: store.cardLayout,
            searchFields: store.searchIncludes.map { $0.rawValue }, hideIssuer: store.hideIssuer,
            entryCount: Int32(store.entries.count), folderPath: store.folderPath,
            hardwareUnlockAvailable: store.hasHardwareUnlockRecord, message: store.message ?? "",
            themeMode: store.theme, revealTimeoutSeconds: Int32(store.tapToRevealTimeoutSeconds),
            unavailable: Self.unavailableSettingsRows)
    }

    /// The entry form is the contract's surface: it owns the rows, their order and the edit/create mode, so
    /// this host supplies only the values it holds — including the QR matrix, which is a CoreImage call.
    private func editorSurface() -> PortableSurfaceState {
        let index = editorIndex
        let payload = index.flatMap { store.otpUri(for: $0) }
        var qrSize = 0
        var qrBits = ""
        if let payload = payload, draft["showingQr"] == "true", let matrix = qrMatrix(for: payload) {
            qrSize = matrix.size
            qrBits = matrix.bits
        }
        return controller.manualEntrySurface(editing: index != nil, catalog: ThumbnailCatalog.shared.names,
            canShowQr: payload != nil, qrSize: Int32(qrSize), qrBits: qrBits)
    }

    private func qrSurface(key: String = "qr") -> PortableSurfaceState {
        let payload = editorIndex.flatMap { store.otpUri(for: $0) } ?? ""
        let matrix = qrMatrix(for: payload)
        return controller.qrSurface(payload: payload, matrixSize: Int32(matrix?.size ?? 0),
            matrixBits: matrix?.bits ?? "", key: key)
    }

    /// The shared QR contract, the same one zxing emits on the phone and the desktop: error
    /// correction level L, and a quiet zone of four blank modules on every side. CoreImage emits
    /// the bare code, so the border is added here; a code without it is not what the shared
    /// `QrCodeDialog` expects, and scanners cannot rely on margin they cannot see.
    static let qrQuietZoneModules = 4

    private func qrMatrix(for payload: String) -> (size: Int, bits: String)? {
        guard !payload.isEmpty,
              let filter = CIFilter(name: "CIQRCodeGenerator") else { return nil }
        filter.setValue(Data(payload.utf8), forKey: "inputMessage")
        filter.setValue("L", forKey: "inputCorrectionLevel")
        guard let output = filter.outputImage else { return nil }
        let width = Int(output.extent.width)
        let height = Int(output.extent.height)
        let quiet = Self.qrQuietZoneModules
        guard width > 0, width == height, width <= 256 - quiet * 2 else { return nil }
        var pixels = [UInt8](repeating: 255, count: width * height * 4)
        let context = CIContext(options: [.useSoftwareRenderer: true])
        context.render(
            output,
            toBitmap: &pixels,
            rowBytes: width * 4,
            bounds: output.extent,
            format: .RGBA8,
            colorSpace: CGColorSpaceCreateDeviceRGB()
        )
        let side = width + quiet * 2
        var chars = String()
        chars.reserveCapacity(side * side)
        for row in 0..<side {
            for col in 0..<side {
                let inCode = row >= quiet && row < quiet + width && col >= quiet && col < quiet + width
                if !inCode {
                    chars.append("0")
                    continue
                }
                let idx = (row - quiet) * width + (col - quiet)
                chars.append(pixels[idx * 4] < 128 ? "1" : "0")
            }
        }
        return (side, chars)
    }

    private func editorEntryMatches(_ index: Int) -> Bool {
        store.entries.indices.contains(index) && store.entries[index].compact() == openedFields && openedGeneration == store.generation
    }

    private func returnFromEditorChild() -> Bool {
        guard controller.returnFromEditorChild(entryMatches: editorIndex.map(editorEntryMatches) ?? false,
                sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked) else { return false }
        emailSecretsVisible = false
        presentation.updateSurface(state: surfaceState(surfaceKey))
        return true
    }

    private func openEditorChild(_ action: EntryEditorAction, index: Int) -> Bool {
        guard store.entries.indices.contains(index) else { return false }
        guard controller.openEditorChild(action: action, entryIndex: Int64(index), entryMatches: editorEntryMatches(index),
                sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked && store.isRevealed(store.entries[index])) else { return false }
        emailSecretsVisible = false
        presentation.updateSurface(state: surfaceState(surfaceKey))
        return true
    }

    /// Native identity and value extraction only; common policy selects modal/retained-child routing.
    private func openEntryModal(action: String, index: Int) -> Bool {
        guard store.entries.indices.contains(index),
              PortableActionNavigation.shared.admitted(currentSurface: surfaceKey,
                authorized: active && foreground && store.isUnlocked, submitting: controller.submitting,
                surfaceGeneration: surfaceNavigation.generation, sessionGeneration: Int64(store.generation)) else { return false }
        let entry = store.entries[index]
        guard let plan = EntryModalPresentation.shared.plan(action: action, index: Int64(index),
            kind: entry.kind?.rawValue ?? "", revealed: store.isRevealed(entry), hasQr: store.otpUri(for: index) != nil,
            inEditor: controller.activeEditorKind != nil, authorized: active && foreground && store.isUnlocked,
            submitting: controller.submitting) else { return false }
        // `EntryModalEffect.DELETE` exports as `delete`, a C++ keyword the Objective-C++ framework
        // header cannot offer Swift, so the host reads `effectWord` instead of the entry names.
        switch plan.effectWord {
        case "editorChild":
            guard let child = plan.childAction else { return false }
            return openEditorChild(child, index: index)
        case "edit":
            openEntryEdit(at: index)
        case "details":
            emailSecretsVisible = false
            passwordEditIndex = nil
            openSurface(plan.surface)
        case "qr":
            editorIndex = index
            openSurface(plan.surface, keepDraft: true)
        case "pin", "counter", "thumbnail", "delete":
            editorIndex = index
            openedFields = entry.compact()
            switch plan.effectWord {
            case "pin": draft = ["pin": entry.pin]
            case "counter": draft = ["counter": String(entry.counter)]
            case "thumbnail": draft = ["thumbnail": entry.thumbnail]
            default: break
            }
            openSurface(plan.surface, keepDraft: true)
        default: return false
        }
        return true
    }

    // MARK: - Shared dialog callbacks

    func change(key: String, value: String) {
        guard active else { return }
        noteActivity()
        let change = controller.change(field: key, value: value, active: active, hardwareBusy: hardwareBusy)
        if change.invalidateCredentialWork {
            nativeRequestID = UUID()
        }
        guard change.accepted else { return }
        if change.invalidatesRestorePreview { store.cancelPendingRestore() }
        refresh()
    }

    func action(key: String) -> String? {
        guard active, foreground, store.isUnlocked else { return wording.controller.vaultLockedOrBackgrounded }
        noteActivity()
        defer { if active { refresh() } }
        if key == "dismiss" {
            if returnFromEditorChild() { return nil }
            closeSurface()
            return nil
        }
        if key == "confirm" {
            if returnFromEditorChild() { return nil }
            let admission = controller.confirmSurfaceAdmission(sessionGeneration: Int64(store.generation))
            guard admission.accepted else {
                if admission.closeSurface { closeSurface() }
                return admission.message.isEmpty ? nil : admission.message
            }
            return confirmSurface()
        }
        return surfaceAction(key)
    }

    private func confirmSurface() -> String? {
        switch surfaceKey {
        case "editor": return submitEntry()
        case "passwordCreate": return submitPasswordEntry()
        case "emailEditor": return submitEmailAccount()
        case "emailEdit": return submitEmailEdit()
        case "emailPasswordEdit": return submitEmailPasswords()
        case "emailSettingsEdit": return submitEmailSettings()
        case "delete":
            let selectedIndex = editorIndex ?? -1
            let entryMatches = store.entries.indices.contains(selectedIndex)
                && openedFields != nil && store.entries[selectedIndex].compact() == openedFields
            let submission = controller.beginDelete(entryIndex: Int64(selectedIndex), entryMatches: entryMatches,
                sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked)
            guard let request = submission.request else {
                if submission.closeSurface { closeSurface() }
                return submission.message.isEmpty ? nil : submission.message
            }
            let entry = store.entries[Int(request.entryIndex)]
            presentation.updateSurface(state: controller.deleteSurface(issuer: entry.issuer, label: entry.label))
            let saved = store.remove(at: Int(request.entryIndex))
            let completion = controller.completeDelete(request: request, saved: saved, safeError: store.message,
                sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked)
            guard completion.accepted else { return nil }
            if completion.closeSurface {
                message(completion.message)
                closeSurface()
                return nil
            }
            return completion.message
        case "thumbnailEdit":
            let selectedIndex = editorIndex ?? -1
            let entryMatches = store.entries.indices.contains(selectedIndex)
                && openedFields != nil && store.entries[selectedIndex].compact() == openedFields
            let submission = controller.beginArtwork(entryIndex: Int64(selectedIndex), entryMatches: entryMatches,
                catalog: ThumbnailCatalog.shared.names, sessionGeneration: Int64(store.generation),
                authorized: active && foreground && store.isUnlocked)
            guard let request = submission.request else {
                if submission.closeSurface { closeSurface() }
                return submission.message.isEmpty ? nil : submission.message
            }
            presentation.updateSurface(state: surfaceState(surfaceKey))
            let saved = store.setThumbnail(at: Int(request.entryIndex), name: request.name)
            let completion = controller.completeArtwork(request: request, saved: saved, safeError: store.message,
                sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked)
            guard completion.accepted else { return nil }
            if completion.closeSurface {
                message(completion.message)
                closeSurface()
                return nil
            }
            return completion.message
        case "thunderbirdConfirm":
            return submitFileImport()
        case "pinEdit", "counterEdit":
            return submitOtpField()
        case "biometricEnable":
            guard let request = controller.beginBiometric(sessionGeneration: Int64(store.generation),
                    authorized: active && foreground && store.isUnlocked) else {
                return controller.submitError.isEmpty ? nil : controller.submitError
            }
            presentation.updateSurface(state: controller.biometricSurface())
            let saved = request.takePassword().map { password in store.enableBiometricUnlock(password: password) } ?? false
            let completion = controller.completeBiometric(request: request, saved: saved, safeError: store.message,
                sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked)
            guard completion.accepted else { return nil }
            if completion.closeSurface {
                message(completion.message)
                closeSurface()
                return nil
            }
            return completion.message
        case "autoLock":
            let port = SharedAutoLockPort(store: store, isAuthorized: { [weak self] in
                self?.active == true && self?.foreground == true
            })
            let completion = AutoLockSubmission.shared.submit(controller: controller,
                currentRelock: store.relockOnBackground, port: port)
            guard completion.accepted else { return nil }
            if completion.closeSurface {
                message(completion.message)
                closeSurface()
                return nil
            }
            return completion.message
        case "passwordChange":
            return submitRekey()
        case "prefsExportConfirm", "prefsConfirm":
            return submitPreferences()
        case let key where key.hasPrefix("passwordEdit:"):
            return submitPasswordEntry()
        case "fairEmailImport":
            return submitFileImport()
        case "sshBossImport":
            return submitSshBossImport()
        case "sshBossExport":
            return exportSshBossSelection()
        case "fairEmailExportSelect", "thunderbirdExportSelect":
            return submitEmailExport()
        case "plaintextExportConfirm":
            return submitPlaintextExport()
        case "backupExportDialog":
            guard let request = controller.beginBackupExport(sessionGeneration: Int64(store.generation),
                    authorized: active && foreground && store.isUnlocked) else {
                return controller.submitError.isEmpty ? nil : controller.submitError
            }
            presentation.updateSurface(state: controller.backupExportSurface())
            let backup = request.takePassword().flatMap { password in store.exportBackup(password: password) }
            let completion = controller.completeBackupExport(request: request, generated: backup != nil, safeError: store.message,
                sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked)
            guard completion.accepted else { return nil }
            if completion.closeSurface, let backup {
                onExport(backup.data, backup.name)
                closeSurface()
                return nil
            }
            return completion.message
        case "uriImport":
            let raw = draft["uri"] ?? ""
            let allowAdditional = draft["allowAdditional"] == "true"
            draft["uri"] = ""
            return publishPayloadCompletion(payloadImport.submit(port: self, text: raw, allowAdditional: allowAdditional))
        case "migrationReview":
            return confirmPendingMigrationReview()
        case "restore":
            return submitRestore()
        case "appearance", "cardLayout", "searchIncludes", "backupRetention":
            return submitPreferences()
        case "passwordImportChoice":
            return submitFileImport()
        default: closeSurface(); return nil
        }
    }

    private func submitBackupSnapshot(migrating: Bool) -> String? {
        guard let request = controller.beginBackupSnapshot(migrating: migrating,
                sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked) else {
            return controller.submitError.isEmpty ? nil : controller.submitError
        }
        presentation.updateSurface(state: controller.backupExportSurface())
        let snapshot: VaultStore.ExportedBackup?
        if request.mode == .migrateVaultCopy {
            snapshot = request.takePassword().flatMap { store.migrateAndExportVaultSnapshot(password: $0) }
        } else {
            snapshot = store.exportVaultSnapshot()
        }
        let completion = controller.completeBackupExport(request: request, generated: snapshot != nil,
            safeError: store.message, sessionGeneration: Int64(store.generation),
            authorized: active && foreground && store.isUnlocked)
        guard completion.accepted else { return nil }
        if completion.closeSurface, let snapshot {
            onExport(snapshot.data, snapshot.name)
            closeSurface()
            return nil
        }
        return completion.message
    }

    private func openPlaintextExport(kind: PlaintextExportKind, count: Int, position: Int = 1,
                                     consent: PlaintextExportConsent? = nil, prepare: @escaping () -> (Data, String)?) {
        openSurface("plaintextExportConfirm")
        plaintextExportConsent?.close()
        plaintextExportConsent = consent ?? PlaintextExportConsent(kind: kind, generation: Int64(store.generation),
            revision: Int64(store.persistedRevision), count: Int32(count), selectedPosition: Int32(position), allAccounts: false)
        preparePlaintextExport = prepare
        refresh()
    }

    private func submitPlaintextExport() -> String? {
        guard let consent = plaintextExportConsent, let prepare = preparePlaintextExport else { return nil }
        let generation = store.generation
        let revision = store.persistedRevision
        var payload: (Data, String)?
        func current() -> Bool {
            active && foreground && store.isUnlocked && store.generation == generation &&
                store.persistedRevision == revision && surfaceKey == "plaintextExportConfirm" && plaintextExportConsent === consent
        }
        let port = SharedPlaintextExportHandoffPort(generation: { Int64(self.store.generation) },
            revision: { Int64(self.store.persistedRevision) }, authorized: {
                self.store.checkInactivityAutoLock()
                return current()
            }, prepare: {
                guard current() else { return false }
                payload = prepare()
                return payload != nil
            }, handoff: {
                guard current(), let exported = payload else { return false }
                self.onExport(exported.0, exported.1)
                return true // Native handoff only, not a successful save claim.
            }, release: { payload = nil })
        let completion = consent.execute(port: port)
        if completion.closeSurface, plaintextExportConsent === consent { closeSurface() }
        return nil
    }

    private func submitOtpField() -> String? {
        let selectedIndex = editorIndex ?? -1
        let current = store.entries.indices.contains(selectedIndex) ? store.entries[selectedIndex] : nil
        let entryMatches = current != nil && openedFields != nil && current?.compact() == openedFields
        guard let request = controller.beginOtpField(entryIndex: Int64(selectedIndex), entryMatches: entryMatches,
                entryKind: current?.kind?.rawValue ?? "", sessionGeneration: Int64(store.generation),
                authorized: active && foreground && store.isUnlocked) else {
            return controller.submitError.isEmpty ? nil : controller.submitError
        }
        presentation.updateSurface(state: controller.otpFieldSurface(entryIndex: request.entryIndex))
        var saved = false
        var safeError: String?
        do {
            guard let current else { throw EntryError.invalidParameters }
            let documents = SharedEntryDocumentAdapter()
            let document = try documents.encode([current])
            let result: EntryMutationResult
            if request.operation == "pinEdit" {
                guard let pin = request.takePin() else { throw EntryError.invalidParameters }
                result = EntryMutationCodec().setPin(document: document, pin: pin)
            } else {
                result = EntryMutationCodec().setCounter(document: document, counter: request.counter)
            }
            guard result.error == nil, let json = result.json, let updated = try documents.decode(json).first else {
                throw EntryError.invalidParameters
            }
            saved = store.update(at: Int(request.entryIndex), with: updated)
            if !saved { safeError = store.message }
        } catch {
            // Kotlin maps capability refusal to the flow-specific safe error.
        }
        let completion = controller.completeOtpField(request: request, saved: saved, safeError: safeError,
            sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked)
        guard completion.accepted else { return nil }
        if completion.closeSurface {
            message(completion.message)
            closeSurface()
            return nil
        }
        return completion.message
    }

    private func admitsFileRequest(source: String, authority: Int64) -> Bool {
        active && foreground && store.isUnlocked && !pendingImport.isEmpty &&
            authority == Int64(store.generation) && source == nativeRequestID.uuidString
    }

    private func previewFileImport() -> String? {
        guard let request = controller.beginFilePreview(source: nativeRequestID.uuidString, hasData: !pendingImport.isEmpty,
            sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked) else {
            return controller.submitError.isEmpty ? nil : controller.submitError
        }
        presentation.updateSurface(state: surfaceState(surfaceKey))
        guard admitsFileRequest(source: request.source, authority: request.authority) else {
            _ = controller.completeFilePreview(request: request, count: -1, safeError: nil, source: nativeRequestID.uuidString,
                sessionGeneration: Int64(store.generation), authorized: false)
            return nil
        }
        let count: Int?
        switch request.operation {
        case "fairEmailImport": count = store.previewFairEmailBackupCount(data: pendingImport, password: request.takePassword())
        case "passwordImportChoice": count = store.previewBrowserPasswordsCount(filename: "passwords.csv", data: pendingImport,
            mode: request.archive ? .archive : .individual)
        default: count = nil
        }
        let completion = controller.completeFilePreview(request: request, count: Int64(count ?? -1), safeError: store.message,
            source: nativeRequestID.uuidString, sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked)
        guard completion.accepted else { return nil }
        return completion.message.isEmpty ? nil : completion.message
    }

    private func submitFileImport() -> String? {
        guard let request = controller.beginFileImport(sessionGeneration: Int64(store.generation),
                authorized: active && foreground && store.isUnlocked, hasData: !pendingImport.isEmpty, source: nativeRequestID.uuidString) else {
            return controller.submitError.isEmpty ? nil : controller.submitError
        }
        presentation.updateSurface(state: surfaceState(surfaceKey))
        guard admitsFileRequest(source: request.source, authority: request.authority) else {
            _ = controller.completeFileImport(request: request, saved: false, addedCount: -1, safeError: nil,
                sessionGeneration: Int64(store.generation), authorized: false)
            return nil
        }
        let plan: RestorePlan?
        switch request.operation {
        case "fairEmailImport": plan = store.importFairEmailBackup(data: pendingImport, password: request.takePassword())
        case "thunderbirdConfirm": plan = store.importThunderbirdBackup(data: pendingImport)
        case "passwordImportChoice":
            plan = store.importBrowserPasswords(filename: request.filename, data: pendingImport,
                mode: request.archive ? .archive : .individual)
        default: plan = nil
        }
        let completion = controller.completeFileImport(request: request, saved: plan != nil,
            addedCount: Int64(plan?.added ?? 0), safeError: store.message,
            sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked)
        guard completion.accepted else { return nil }
        if completion.closeSurface {
            pendingImport = Data()
            message(completion.message)
            closeSurface()
            return nil
        }
        return completion.message
    }


    private func submitPreferences() -> String? {
        if surfaceKey == "appearance" {
            let port = SharedAppearancePort(store: store, isAuthorized: { [weak self] in
                self?.active == true && self?.foreground == true
            })
            let completion = AppearanceSubmission.shared.submit(controller: controller, port: port)
            guard completion.accepted else { return nil }
            if completion.closeSurface {
                store.publishAppearance()
                closeSurface()
                openSurface("settings")
                return nil
            }
            return completion.message
        }
        if surfaceKey == "cardLayout" {
            let port = SharedCardDisplayPort(store: store, isAuthorized: { [weak self] in
                self?.active == true && self?.foreground == true
            })
            let completion = CardDisplaySubmission.shared.submit(controller: controller, port: port)
            guard completion.accepted else { return nil }
            if completion.closeSurface {
                store.reloadInactivityLock()
                presentation.updateCardLayout(layout: store.cardLayout)
                message(completion.message)
                closeSurface()
                return nil
            }
            return completion.message
        }
        if surfaceKey == "prefsExportConfirm" || surfaceKey == "prefsConfirm" {
            let port = SharedPreferencesTransferPort(store: store, input: pendingImport, isAuthorized: { [weak self] in
                self?.active == true && self?.foreground == true
            })
            let completion = PreferencesTransferSubmission.shared.submit(controller: controller, port: port)
            guard completion.accepted else { return nil }
            if completion.refreshDisplay {
                store.reloadInactivityLock()
                presentation.updateCardLayout(layout: store.cardLayout)
            }
            if completion.clearImport { pendingImport = Data() }
            if completion.offerExport, let exported = port.exported {
                onExport(exported, PreferencesTransferSubmission.shared.exportFilename())
            }
            if !completion.message.isEmpty, completion.closeSurface { message(completion.message) }
            if completion.closeSurface { closeSurface(); return nil }
            return completion.message
        }
        guard let request = controller.beginPreferences(sessionGeneration: Int64(store.generation),
                authorized: active && foreground && store.isUnlocked, hasImportData: !pendingImport.isEmpty) else {
            return controller.submitError.isEmpty ? nil : controller.submitError
        }
        presentation.updateSurface(state: surfaceState(surfaceKey))
        let outcome: String
        do {
            switch request.operation {
            case "searchIncludes":
                try store.persistSearchIncludes(selection: request.selection)
            case "backupRetention":
                guard let raw = request.values["keep"], let keep = Int(raw),
                      applyBackupRetention(keep) else { throw VaultCryptoError.invalidParameters }
            default: throw VaultCryptoError.invalidParameters
            }
            outcome = "saved"
        } catch VaultCryptoError.invalidParameters {
            outcome = "invalid"
        } catch is PreferencesExport.PreferencesError {
            outcome = "invalid"
        } catch {
            outcome = "failed"
        }
        let completion = controller.completePreferences(request: request, outcome: outcome, importedCount: 0,
            sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked)
        guard completion.accepted else { return nil }
        if completion.refreshDisplay {
            store.reloadInactivityLock()
            presentation.updateCardLayout(layout: store.cardLayout)
        }
        if completion.clearImport { pendingImport = Data() }
        if !completion.message.isEmpty, completion.closeSurface { message(completion.message) }
        if completion.closeSurface {
            closeSurface()
            return nil
        }
        return completion.message
    }

    private func readSshBossImport() -> String? {
        guard let request = controller.beginSshBossRead(hasFile: !sshBossPendingData.isEmpty, keyByteCount: Int64(sshBossMasterKeyData.count),
            sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked) else {
            sshBossCandidates = []
            return controller.submitError.isEmpty ? nil : controller.submitError
        }
        sshBossCandidates = []
        presentation.updateSurface(state: controller.sshBossImportSurface(keySelected: !sshBossMasterKeyData.isEmpty))
        var candidates: [Entry] = []
        var decoded = false
        if let password = request.takePassword(), active && foreground && store.isUnlocked && request.authority == Int64(store.generation) {
            let typedPassword = password.isEmpty ? nil : password
            do {
                candidates = try SharedSshBoss.importData(sshBossPendingData, password: typedPassword)
                decoded = true
            } catch { /* Common controller publishes a sanitized decode error. */ }
        }
        let completion = controller.completeSshBossRead(request: request, candidates: candidates.enumerated().map {
            PortableInterchangeCandidate(index: Int32($0.offset), kind: $0.element.kind?.rawValue ?? "", label: $0.element.label)
        }, decoded: decoded, sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked)
        guard completion.accepted else { return nil }
        if completion.message.isEmpty { sshBossCandidates = candidates }
        return completion.message.isEmpty ? nil : completion.message
    }

    private func submitSshBossImport() -> String? {
        guard let request = controller.beginSshBossImport(candidateCount: Int64(sshBossCandidates.count),
            sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked) else {
            return controller.submitError.isEmpty ? nil : controller.submitError
        }
        presentation.updateSurface(state: controller.sshBossImportSurface(keySelected: !sshBossMasterKeyData.isEmpty))
        let indices = request.indices.compactMap { Int($0) }
        var plan: RestorePlan?
        if active && foreground && store.isUnlocked && request.authority == Int64(store.generation) &&
            indices.count == request.indices.count && indices.allSatisfy({ sshBossCandidates.indices.contains($0) }) {
            plan = store.importSshBossSelection(indices.map { sshBossCandidates[$0] })
        }
        let completion = controller.completeSshBossImport(request: request, saved: plan != nil, addedCount: Int64(plan?.added ?? -1),
            safeError: store.message, sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked)
        guard completion.accepted else { return nil }
        if completion.closeSurface {
            sshBossCandidates = []
            sshBossPendingData = Data()
            sshBossMasterKeyData = Data()
            closeSurface()
            message(completion.message)
            return nil
        }
        return completion.message
    }

    private func exportSshBossSelection() -> String? {
        let eligible = store.entries.indices.filter { store.entries[$0].kind == .sshKey || store.entries[$0].kind == .password }.map(String.init)
        guard let request = controller.beginSshBossExport(currentRevision: Int64(store.persistedRevision), eligibleIndices: eligible,
            sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked) else {
            return controller.submitError.isEmpty ? nil : controller.submitError
        }
        presentation.updateSurface(state: controller.sshBossExportSurface())
        let indices = request.indices.compactMap { Int($0) }
        var result: VaultStore.ExportedBackup?
        if let password = request.takePassword(), active && foreground && store.isUnlocked &&
            request.authority == Int64(store.generation) && request.revision == Int64(store.persistedRevision) &&
            indices.count == request.indices.count && indices.allSatisfy({ store.entries.indices.contains($0) && eligible.contains(String($0)) }) {
            result = store.exportSshBossVault(password: password, selected: indices.map { store.entries[$0] }, plainText: request.plainText)
        }
        let completion = controller.completeSshBossExport(request: request, generated: result != nil, safeError: store.message,
            currentRevision: Int64(store.persistedRevision), sessionGeneration: Int64(store.generation),
            authorized: active && foreground && store.isUnlocked)
        guard completion.accepted else { return nil }
        if completion.closeSurface, let result {
            onExport(result.data, result.name)
            closeSurface()
            return nil
        }
        return completion.message
    }

    private func submitPasswordEntry() -> String? {
        let selectedIndex = passwordEditIndex ?? -1
        let entry = store.entries.indices.contains(selectedIndex) ? store.entries[selectedIndex] : nil
        let entryMatches = entry != nil && entry?.compact() == openedFields && openedGeneration == store.generation
        guard let request = controller.beginPasswordEntry(entryIndex: Int64(selectedIndex), entryMatches: entryMatches,
                revealed: entry.map { store.isRevealed($0) } ?? false,
                sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked) else {
            return controller.submitError.isEmpty ? nil : controller.submitError
        }
        presentation.updateSurface(state: surfaceState(surfaceKey))
        var safeError: String?
        let outcome: String
        do {
            guard let fields = request.takeFields() else { throw EntryError.invalidParameters }
            let saved: Bool
            if request.creating {
                saved = store.addPasswordEntry(issuer: fields["issuer"] ?? "", url: fields["url"] ?? "",
                    username: fields["username"] ?? "", password: fields["password"] ?? "", note: fields["note"] ?? "", thumbnail: request.thumbnail)
            } else {
                guard let entry else { throw EntryError.invalidParameters }
                let replacement = try SharedPasswordEntryAdapter.edit(entry, draft: fields, thumbnail: request.thumbnail)
                saved = store.update(at: Int(request.entryIndex), with: replacement)
            }
            if !saved { safeError = store.message }
            outcome = saved ? "saved" : "failed"
        } catch {
            outcome = "invalid"
        }
        let completion = controller.completePasswordEntry(request: request, outcome: outcome, safeError: safeError,
            sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked)
        guard completion.accepted else { return nil }
        if completion.closeSurface {
            message(completion.message)
            closeSurface()
            return nil
        }
        return completion.message
    }

    private func submitEmailEdit() -> String? {
        let index = editorIndex ?? -1
        let entry = store.entries.indices.contains(index) ? store.entries[index] : nil
        let entryMatches = entry != nil && entry?.compact() == openedFields && openedGeneration == store.generation
        let initial = entry.flatMap { try? SharedEmailEntryAdapter.portableEditInput($0) }
        guard let request = controller.beginEmailEdit(entryIndex: Int64(index), entryMatches: entryMatches,
                revealed: entry.map { store.isRevealed($0) } ?? false, initial: initial,
                sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked) else {
            return controller.submitError.isEmpty ? nil : controller.submitError
        }
        presentation.updateSurface(state: surfaceState(surfaceKey))
        var safeError: String?
        let outcome: String
        do {
            guard let entry, let input = request.takeInput() else { throw EntryError.invalidParameters }
            let replacement = try SharedEmailEntryAdapter.edit(entry, portable: input)
            let saved = store.update(at: Int(request.entryIndex), with: replacement)
            if !saved { safeError = store.message }
            outcome = saved ? "saved" : "failed"
        } catch {
            outcome = "invalid"
        }
        let completion = controller.completeEmailEdit(request: request, outcome: outcome, safeError: safeError,
            sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked)
        guard completion.accepted else { return nil }
        if completion.closeSurface {
            message(completion.message)
            closeSurface()
            return nil
        }
        return completion.message
    }

    private func submitEmailPasswords() -> String? {
        let index = editorIndex ?? -1
        let entry = store.entries.indices.contains(index) ? store.entries[index] : nil
        let entryMatches = entry != nil && entry?.compact() == openedFields && openedGeneration == store.generation
        let identityCount = entry.flatMap { try? SharedEmailEntryAdapter.passwordInput($0).outgoing.count } ?? 0
        guard let request = controller.beginEmailPasswords(entryIndex: Int64(index), entryMatches: entryMatches,
                revealed: entry.map { store.isRevealed($0) } ?? false, identityCount: Int32(identityCount),
                sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked) else {
            return controller.submitError.isEmpty ? nil : controller.submitError
        }
        presentation.updateSurface(state: surfaceState(surfaceKey))
        var safeError: String?
        let outcome: String
        do {
            guard let entry, let credentials = request.takeCredentials() else { throw EntryError.invalidParameters }
            let replacement = try SharedEmailEntryAdapter.passwords(entry,
                input: EmailPasswordInput(incoming: credentials.incoming, outgoing: credentials.outgoing))
            let saved = store.update(at: Int(request.entryIndex), with: replacement)
            if !saved { safeError = store.message }
            outcome = saved ? "saved" : "failed"
        } catch {
            outcome = "invalid"
        }
        let completion = controller.completeEmailPasswords(request: request, outcome: outcome, safeError: safeError,
            sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked)
        guard completion.accepted else { return nil }
        if completion.closeSurface {
            message(completion.message)
            closeSurface()
            return nil
        }
        return completion.message
    }

    private func submitEmailSettings() -> String? {
        let index = editorIndex ?? -1
        let entry = store.entries.indices.contains(index) ? store.entries[index] : nil
        let entryMatches = entry != nil && entry?.compact() == openedFields && openedGeneration == store.generation
        let initial = entry.flatMap { try? SharedEmailEntryAdapter.portableSettingsInput($0) }
        guard let request = controller.beginEmailSettings(entryIndex: Int64(index), entryMatches: entryMatches,
                revealed: entry.map { store.isRevealed($0) } ?? false, initial: initial,
                sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked) else {
            return controller.submitError.isEmpty ? nil : controller.submitError
        }
        presentation.updateSurface(state: surfaceState(surfaceKey))
        var safeError: String?
        let outcome: String
        do {
            guard let entry, let input = request.takeInput() else { throw EntryError.invalidParameters }
            let replacement = try SharedEmailEntryAdapter.settings(entry, portable: input)
            let saved = store.update(at: Int(request.entryIndex), with: replacement)
            if !saved { safeError = store.message }
            outcome = saved ? "saved" : "failed"
        } catch {
            outcome = "invalid"
        }
        let completion = controller.completeEmailSettings(request: request, outcome: outcome, safeError: safeError,
            sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked)
        guard completion.accepted else { return nil }
        if completion.closeSurface {
            message(completion.message)
            closeSurface()
            return nil
        }
        return completion.message
    }

    private func submitEmailAccount() -> String? {
        let index = editorIndex ?? -1
        let entry = store.entries.indices.contains(index) ? store.entries[index] : nil
        let entryMatches = entry != nil && entry?.compact() == openedFields && openedGeneration == store.generation
        guard let request = controller.beginEmailAccount(editing: editorIndex != nil, entryIndex: Int64(index),
                entryMatches: entryMatches, revealed: entry.map { store.isRevealed($0) } ?? false,
                sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked) else {
            return controller.submitError.isEmpty ? nil : controller.submitError
        }
        presentation.updateSurface(state: surfaceState(surfaceKey))
        var safeError: String?
        let outcome: String
        do {
            guard let fields = request.takeFields() else { throw EntryError.invalidParameters }
            let saved: Bool
            if request.creating {
                let account = try SharedEmailEntryAdapter.manualAccount(draft: fields)
                saved = store.addEmailAccount(account, thumbnail: request.thumbnail)
            } else {
                guard let entry else { throw EntryError.invalidParameters }
                let account = try SharedEmailEntryAdapter.manualAccount(existing: entry, draft: fields)
                var built = try SharedEntryDraftAdapter.email(account: account)
                built = try SharedEntryDraftAdapter.preservingMetadata(of: entry, in: built)
                if !request.thumbnail.isEmpty {
                    built = try SharedEntryMutationAdapter.setThumbnail(built, name: request.thumbnail)
                }
                saved = store.update(at: Int(request.entryIndex), with: built)
            }
            if !saved { safeError = store.message }
            outcome = saved ? "saved" : "failed"
        } catch {
            outcome = "invalid"
        }
        let completion = controller.completeEmailAccount(request: request, outcome: outcome, safeError: safeError,
            sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked)
        guard completion.accepted else { return nil }
        if completion.closeSurface {
            message(completion.message)
            closeSurface()
            return nil
        }
        return completion.message
    }

    private func emailExportIndices(operation: String) -> [Int] {
        store.entries.indices.filter { index in
            operation == "fairEmailExportSelect" ? store.entries[index].kind == .email
                : SharedEmailEntryAdapter.thunderbirdExportable(store.entries[index])
        }
    }

    private func openEmailExport(operation: String) {
        closeSurface()
        let choices = emailExportIndices(operation: operation).map { index in
            PortableEmailExportChoice(entryIndex: Int64(index), issuer: store.entries[index].issuer, label: store.entries[index].label)
        }
        controller.openEmailExport(operation: operation, choices: choices, revision: Int64(store.persistedRevision), generation: Int64(store.generation))
        presentation.updateSurface(state: controller.emailExportSurface())
    }

    private func submitEmailExport() -> String? {
        let eligible = emailExportIndices(operation: surfaceKey).map(String.init)
        guard let request = controller.beginEmailExport(currentRevision: Int64(store.persistedRevision), eligibleIndices: eligible,
                sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked) else {
            return controller.submitError.isEmpty ? nil : controller.submitError
        }
        guard let consent = controller.confirmEmailExportSelection(request: request,
                currentRevision: Int64(store.persistedRevision), sessionGeneration: Int64(store.generation),
                authorized: active && foreground && store.isUnlocked) else {
            return controller.submitError.isEmpty ? nil : controller.submitError
        }
        let indices = request.indices.compactMap { Int($0) }
        openPlaintextExport(kind: consent.kind, count: indices.count, consent: consent) { [weak self] in
            guard let self, self.active && self.foreground && self.store.isUnlocked,
                    Int64(self.store.generation) == request.authority,
                    Int64(self.store.persistedRevision) == request.revision,
                    indices.count == request.indices.count,
                    indices.allSatisfy({ self.store.entries.indices.contains($0) }) else { return nil }
            let selected = indices.map { self.store.entries[$0] }
            let backup = request.operation == "fairEmailExportSelect" ? self.store.exportFairEmailBackup(selected: selected)
                : self.store.exportThunderbirdBackup(selected: selected)
            return backup.map { ($0.data, $0.name) }
        }
        return nil
    }

    private func previewRestore() -> String? {
        guard let request = controller.beginRestorePreview(hasFile: !pendingImport.isEmpty,
                sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked) else {
            if !controller.submitting { store.cancelPendingRestore() }
            return controller.submitError.isEmpty ? nil : controller.submitError
        }
        store.cancelPendingRestore()
        presentation.updateSurface(state: controller.restoreSurface())
        let count = request.takePassword().flatMap { password in
            store.previewEncryptedBackupCount(encrypted: pendingImport, password: password,
                format: request.format)
        }
        let completion = controller.completeRestorePreview(request: request, count: Int64(count ?? -1), safeError: store.message,
            sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked)
        guard completion.accepted else { store.cancelPendingRestore(); return nil }
        return completion.message.isEmpty ? nil : completion.message
    }

    private func submitRestore() -> String? {
        guard let request = controller.beginRestore(hasFile: !pendingImport.isEmpty,
                previewReady: store.hasRestorePreview(encrypted: pendingImport),
                sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked) else {
            if !controller.submitting { store.cancelPendingRestore() }
            return controller.submitError.isEmpty ? nil : controller.submitError
        }
        presentation.updateSurface(state: controller.restoreSurface())
        let plan = store.restore(encrypted: pendingImport, replace: request.replace, format: request.format)
        let completion = controller.completeRestore(request: request, saved: plan != nil, addedCount: Int64(plan?.added ?? -1),
            resultCount: Int64(plan?.entries.count ?? -1), safeError: store.message,
            sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked)
        guard completion.accepted else { return nil }
        if completion.discardPreview { store.cancelPendingRestore() }
        if completion.clearFile { pendingImport = Data() }
        if completion.closeSurface {
            message(completion.message)
            closeSurface()
            return nil
        }
        return completion.message
    }

    private func submitRekey() -> String? {
        guard let request = controller.beginRekey(sessionGeneration: Int64(store.generation),
                authorized: active && foreground && store.isUnlocked) else {
            return controller.submitError.isEmpty ? nil : controller.submitError
        }
        presentation.updateSurface(state: controller.rekeySurface())
        guard let credentials = request.takeCredentials() else { return nil }
        let saved = store.changePassword(currentPassword: credentials.current, newPassword: credentials.next,
            confirmation: credentials.next)
        let outcome = saved ? "saved" : (store.isUnlocked ? "failed" : "uncertain")
        let completion = controller.completeRekey(request: request, outcome: outcome, safeError: store.message,
            sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked)
        guard completion.accepted else { return nil }
        if completion.invalidateRememberedBackups && store.hasAutomaticBackupConfiguration { automaticBackup.reportRestoreFailure() }
        if completion.closeSurface {
            // The capability retains recovery guidance in store.message across the lock transition.
            message(completion.message)
            closeSurface()
            return nil
        }
        return completion.message
    }

    private func submitEntry() -> String? {
        let index = editorIndex ?? -1
        let entry = store.entries.indices.contains(index) ? store.entries[index] : nil
        let entryMatches = entry != nil && entry?.compact() == openedFields && openedGeneration == store.generation
        guard let request = controller.beginEntry(editing: editorIndex != nil, entryIndex: Int64(index),
                entryMatches: entryMatches, revealed: entry.map { store.isRevealed($0) } ?? false,
                existingKind: entry?.kind?.rawValue, defaultKind: editorKind.rawValue,
                sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked) else {
            return controller.submitError.isEmpty ? nil : controller.submitError
        }
        presentation.updateSurface(state: surfaceState(surfaceKey))
        var safeError: String?
        var saved = false
        do {
            guard let fields = request.takeFields() else { throw EntryError.invalidParameters }
            let built = try SharedEntryDraftAdapter.submit(existing: entry, kind: request.kind, fields: fields, thumbnail: request.thumbnail)
            if request.creating {
                saved = store.add(built)
            } else {
                saved = store.update(at: Int(request.entryIndex), with: built)
            }
            if !saved { safeError = store.message }
        } catch let error as EntryDraftError {
            safeError = error.message
        } catch {
            safeError = nil
        }
        let completion = controller.completeEntry(request: request, saved: saved, safeError: safeError,
            sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked)
        guard completion.accepted else { return nil }
        if completion.closeSurface {
            message(completion.message)
            closeSurface()
            return nil
        }
        return completion.message
    }

    private func surfaceAction(_ key: String) -> String? {
        let parts = key.split(separator: ":", maxSplits: 1).map(String.init)
        guard let command = parts.first else { return nil }
        if let route = PortableActionNavigation.shared.route(action: command, currentSurface: surfaceKey,
            authorized: active && foreground && store.isUnlocked, submitting: controller.submitting,
            surfaceGeneration: surfaceNavigation.generation, sessionGeneration: Int64(store.generation)) {
            if route.cancelPayload { payloadImport.cancel() }
            if route.closeCurrent { closeSurface() }
            if route.clearDraft { draft = [:] }
            if let surface = route.surface { openSurface(surface, keepDraft: route.keepDraft) }
            if let picker = route.picker { onImport(picker) }
            return nil
        }
        if ExportSelectionPresentation.shared.handles(action: command) {
            let snapshot = store.passwordExportPlan()
            let sshCandidates = store.entries.filter { $0.kind == .sshKey || $0.kind == .password }.count
            let selection = ExportSelectionPresentation.shared.plan(action: command,
                browserGroups: Int32(snapshot.groups.count), foreignPasswords: Int32(snapshot.foreignPasswords),
                archives: Int32(snapshot.archives), sshBossCandidates: Int32(sshCandidates),
                authorized: active && foreground && store.isUnlocked, submitting: controller.submitting,
                currentSurface: surfaceKey, surfaceGeneration: surfaceNavigation.generation,
                sessionGeneration: Int64(store.generation), words: wording.surface.exports)
            guard selection.accepted, let surface = selection.surface else {
                return selection.message.isEmpty ? nil : selection.message
            }
            if selection.requiresSshBossSnapshot {
                closeSurface()
                controller.openSshBossExport(candidates: store.entries.enumerated().map {
                    PortableInterchangeCandidate(index: Int32($0.offset), kind: $0.element.kind?.rawValue ?? "",
                        label: SshBossCandidatePresentation.shared.name(issuer: $0.element.issuer, account: $0.element.label))
                }, revision: Int64(store.persistedRevision), generation: Int64(store.generation))
                presentation.updateSurface(state: controller.sshBossExportSurface())
            } else {
                openSurface(surface)
            }
            return nil
        }
        if let creation = EntryEditorRouting.shared.creationAction(action: command) {
            guard PortableActionNavigation.shared.admitted(currentSurface: surfaceKey,
                authorized: active && foreground && store.isUnlocked, submitting: controller.submitting,
                surfaceGeneration: surfaceNavigation.generation, sessionGeneration: Int64(store.generation)) else { return nil }
            openCreator(creation)
            return nil
        }
        let index = parts.count > 1 ? Int(parts[1]) : (editorIndex ?? passwordEditIndex)
        if EntryModalPresentation.shared.handles(action: command) {
            guard let index else { return wording.surface.operations.entryChanged }
            return openEntryModal(action: command, index: index) ? nil : wording.surface.operations.entryChanged
        }
        if command == "sshBossExportSelect", let index {
            _ = controller.toggleSshBossExport(index: Int64(index))
            return nil
        }
        if command == "copyPasswordChoice", parts.count > 1 {
            let subparts = parts[1].split(separator: ":").compactMap { Int($0) }
            guard subparts.count == 2,
                  store.entries.indices.contains(subparts[0]) else {
                return wording.surface.operations.entryChanged
            }
            let choices = store.entries[subparts[0]].passwordChoicesToCopy
            guard choices.indices.contains(subparts[1]) else {
                return wording.surface.operations.passwordChoiceUnavailable
            }
            let item = choices[subparts[1]]
            guard !item.secret.isEmpty else { return wording.surface.operations.noPasswordToCopy }
            copySecret(item.secret, label: item.label, at: subparts[0])
            closeSurface()
            return nil
        }
        if command == "copyAccount", let index {
            guard store.entries.indices.contains(index) else { return wording.surface.operations.entryChanged }
            copyAccount(at: index)
            closeSurface()
            return nil
        }
        if command == "copyEntryPassword", let index {
            guard store.entries.indices.contains(index) else { return wording.surface.operations.entryChanged }
            let choices = store.entries[index].passwordChoicesToCopy
            guard !choices.isEmpty else { return wording.surface.operations.noPasswordToCopy }
            if PasswordCopyPresentation.shared.copiesFirstValue(choiceCount: Int32(choices.count),
                allValuesEqual: choices.allSatisfy { $0.secret == choices.first?.secret }),
               let first = choices.first {
                copySecret(first.secret, label: wording.surface.operations.password, at: index)
                closeSurface()
            } else {
                openSurface("copySelect:password:\(index)")
            }
            return nil
        }
        if command == "copySmtpPasswordIdx", parts.count > 1 {
            let subparts = parts[1].split(separator: ":").compactMap { Int($0) }
            guard subparts.count == 2,
                  store.entries.indices.contains(subparts[0]),
                  let account = try? store.entries[subparts[0]].emailAccount(),
                  account.identities.indices.contains(subparts[1]) else {
                return wording.surface.operations.entryChanged
            }
            let secret = account.identities[subparts[1]]["password"]?.stringValue ?? ""
            guard !secret.isEmpty else { return wording.surface.operations.noOutgoingPasswordToCopy }
            copySecret(secret, label: EntryCopyPresentation.shared.outgoingLabel(position: Int32(subparts[1] + 1), words: wording.surface.operations), at: subparts[0])
            closeSurface()
            return nil
        }
        if command == "editEmailSettings", let index {
            openEmailSettingsEditor(index: index)
            return nil
        }
        if command == "editEmailPasswords", let index {
            openEmailPasswordEditor(index: index)
            return nil
        }
        if command == "archiveExportSelect" || command == "exportArchive", let index {
            guard store.entries.indices.contains(index) else { return wording.surface.operations.entryChanged }
            openPlaintextExport(kind: .archive, count: 1, position: index + 1) { [weak self] in
                guard let exported = self?.store.exportPasswordArchive(at: index) else { return nil }
                return (exported.data, exported.name)
            }
            return nil
        }
        if command == "exportPasswordCsv", let index {
            guard store.entries.indices.contains(index),
                  case .exportable(let dialect) = SharedPasswordEntryAdapter.support(store.entries[index]) else {
                return wording.surface.operations.entryChanged
            }
            openPlaintextExport(kind: .passwords, count: 1) { [weak self] in
                guard let exported = self?.store.exportBrowserPasswordsCsvGroup(indices: [index], dialect: dialect) else { return nil }
                return (exported.data, exported.name)
            }
            return nil
        }
        if command == "pwGroup", let index {
            let plan = store.passwordExportPlan()
            guard plan.groups.indices.contains(index) else {
                return wording.surface.operations.exportGroupChanged
            }
            let group = plan.groups[index]
            openPlaintextExport(kind: .passwords, count: group.indices.count, position: index + 1) { [weak self] in
                guard let exported = self?.store.exportBrowserPasswordsCsvGroup(indices: group.indices, dialect: group.dialect) else { return nil }
                return (exported.data, exported.name)
            }
            return nil
        }
        if command == "passwordImportMode", parts.count > 1 {
            _ = controller.change(field: "passwordImportMode", value: String(parts[1]), active: active, hardwareBusy: hardwareBusy)
            return submitFileImport()
        }
        if command == "link", parts.count > 1 {
            // The catalog is the whole truth about where an About link may lead.
            guard AboutLinkTrust.shared.isKnownLink(url: parts[1]), let url = URL(string: parts[1]) else {
                return wording.surface.operations.unsupportedLink
            }
            onOpenLink(url)
            return nil
        }
        if command == "aboutLink", parts.count > 1,
           ["website", "issues"].contains(parts[1]),
           AboutLinkTrust.shared.isKnownLink(url: AboutInfo.shared.url(id: parts[1])),
           let url = URL(string: AboutInfo.shared.url(id: parts[1])) {
            onOpenLink(url)
            return nil
        }
        switch command {
        case "autoBackupMode", "separateBackupPassword":
            // C5: on this host both facets live in the one automatic-backup configuration,
            // whose shared form turns the mode on/off and takes a separate password when
            // (re)configuring — the same form the desktop opens for these rows when no
            // configuration exists yet. The shared session backs up on any persisted
            // change, so new_entries and all_edits are one behaviour here, as on desktop.
            openSurface("automaticBackup")
            return nil
        case "backupFolder":
            backupFolderPickForSettings = true
            onImport("automaticBackupFolder")
            return nil
        case "automaticEnable":
            return submitAutomaticBackup(action: "enable")
        case "automaticChooseFolder":
            guard controller.automaticBackupActionAllowed(action: "chooseFolder", state: automaticBackupState(),
                sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked) else { return nil }
            onImport("automaticBackupFolder")
            return nil
        case "automaticDisable":
            return submitAutomaticBackup(action: "disable")
        case "automaticRun":
            guard controller.automaticBackupActionAllowed(action: "run", state: automaticBackupState(),
                sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked) else { return nil }
            automaticBackup.runNow()
            return nil
        case "hardwareSeedCopy":
            cancelHardwareSeedCopy(); hardwareCopyIndex = nil; hardwareCopyFields = nil
            hardwareMessage = ""
            openSurface("hardwareSeedCopy")
            hardwareSeedCopy = HardwareSeedCopyFlow(generation: Int64(store.generation), candidateCount: Int32(store.entries.count))
            return nil
        case "hardwareSeedSelect":
            guard surfaceKey == "hardwareSeedCopy", !hardwareBusy, surfaceEpoch == store.generation,
                  let index, store.entries.indices.contains(index),
                  let flow = hardwareSeedCopy,
                  flow.select(port: seedCopyAuthority(flow, index: index), index: Int32(index)) else { return wording.surface.hardware.reopenSeedSelection }
            hardwareCopyIndex = index; hardwareCopyFields = store.entries[index].compact()
            draft["hardwareSeedConsent"] = "false"; draft["hardwareSeedTouch"] = "true"
            return nil
        case "hardwareSeedNFC", "hardwareSeedUSB":
            guard surfaceKey == "hardwareSeedCopy", !hardwareBusy, surfaceEpoch == store.generation,
                  let index = hardwareCopyIndex, store.entries.indices.contains(index),
                  store.entries[index].compact() == hardwareCopyFields,
                  let flow = hardwareSeedCopy else { return wording.surface.hardware.seedAccountChanged }
            let password = draft.removeValue(forKey: "hardwareSeedPassword") ?? ""
            let authority = seedCopyAuthority(flow, index: index)
            guard flow.beginWrite(port: authority, passwordLength: Int32(password.utf16.count),
                    consent: draft["hardwareSeedConsent"] == "true") else { return wording.surface.hardware.seedAuthorizationRequired }
            draft["hardwareSeedConsent"] = "false"
            let touch = draft["hardwareSeedTouch"] != "false"
            guard flow.start(port: authority) else { return nil }
            hardwareMessage = ""
            hardwareWriter.copy(store.entries[index], transport: command == "hardwareSeedNFC" ? .nfc : .usbC,
                password: password, requireTouch: touch) { [weak self] error in
                guard let self, self.hardwareSeedCopy === flow,
                      flow.complete(port: authority, outcome: error == nil ? .copied : .uncertain) else { return }
                self.hardwareMessage = flow.completionMessage(nativeError: error, words: self.wording.surface.hardware) ?? ""
                self.refresh()
            }
            return nil
        case "hardwareEnroll", "hardwareRemove":
            hardwareRemoval?.close()
            cancelHardwareSeedCopy(); hardwareCopyIndex = nil; hardwareCopyFields = nil; cancelHardwareEnrollment(); cancelHardwareOath(); hardwareMessage = ""
            openSurface(command)
            hardwareRemoval = command == "hardwareRemove" ? HardwareRemovalFlow(generation: Int64(store.generation)) : nil
            refresh()
            return nil
        case "hardwareEnrollNFC", "hardwareEnrollUSB":
            guard surfaceKey == "hardwareEnroll", !hardwareBusy, surfaceEpoch == store.generation else { return wording.surface.hardware.reopenEnrollment }
            let pin = draft.removeValue(forKey: "hardwareFidoPIN") ?? ""
            let flow = hardwareEnrollment ?? HardwareEnrollmentFlow(generation: Int64(store.generation))
            hardwareEnrollment = flow
            let authority = SharedHardwareCommandAuthority(generation: { [weak self] in Int64(self?.store.generation ?? -1) }, authorized: { [weak self] in
                guard let self else { return false }
                self.store.checkInactivityAutoLock()
                return self.active && self.foreground && self.store.isUnlocked && self.surfaceKey == "hardwareEnroll" && self.hardwareEnrollment === flow
            })
            let ticket = flow.reserve(port: authority, pinLength: Int32(pin.utf16.count))
            guard ticket != 0 else { return wording.surface.hardware.reopenEnrollment }
            do {
                var ownedKey = try store.hardwareEnrollmentKey()
                defer { ownedKey.resetBytes(in: 0..<ownedKey.count) }
                guard flow.start(ticket: ticket, currentGeneration: Int64(store.generation), permitted: authority.authorized()) else { return nil }
                hardwareMessage = ""
                hardwareFido.enroll(transport: command == "hardwareEnrollNFC" ? .nfc : .usbC, pin: pin, vaultKey: ownedKey) { [weak self] envelope, error in
                    guard let self, self.hardwareEnrollment === flow,
                          flow.beginCompletion(ticket: ticket, port: authority) else { return }
                    let saved: Bool
                    if let envelope {
                        do { try self.store.installHardwareUnlockEnvelope(envelope); saved = true }
                        catch { saved = false }
                    } else { saved = false }
                    guard flow.complete(ticket: ticket, port: authority, success: saved) else { return }
                    self.hardwareMessage = flow.completionMessage(envelopeReceived: envelope != nil, nativeError: error,
                        words: self.wording.surface.hardware)
                    self.refresh()
                }
            } catch {
                _ = flow.fail(ticket: ticket)
                return wording.surface.hardware.vaultKeyUnavailable
            }
            return nil
        case "hardwareRemoveConfirm":
            guard let removal = hardwareRemoval,
                  removal.beginSnapshot(currentGeneration: Int64(store.generation), permitted:
                      active && store.isUnlocked && surfaceKey == "hardwareRemove" &&
                          !hardwareBusy && surfaceEpoch == store.generation) else { return wording.surface.hardware.reopenOperation }
            let success: Bool
            do { try store.removeHardwareUnlockEnvelope(); success = true }
            catch { success = false }
            guard removal.complete(success: success, currentGeneration: Int64(store.generation),
                permitted: active && store.isUnlocked && surfaceKey == "hardwareRemove") else { return nil }
            hardwareMessage = removal.message(words: wording.surface.hardware)
            return success ? nil : hardwareMessage
        case "hardwareOath":
            cancelHardwareSeedCopy(); hardwareCopyIndex = nil; hardwareCopyFields = nil; cancelHardwareEnrollment(); cancelHardwareOath(); hardwareAccounts = []; hardwareCode = nil; hardwareCodeExpiry = nil; hardwareMessage = ""
            openSurface("hardwareOath")
            return nil
        case "hardwareNFC", "hardwareUSB":
            return runHardware(command == "hardwareNFC" ? .nfc : .usbC)
        case "hardwareRenameSelect":
            guard surfaceKey == "hardwareOath", !hardwareBusy, let index = index,
                  hardwareAccounts.indices.contains(index), hardwareAccounts[index].canRename else { return wording.surface.hardware.readAgain }
            draft.removeValue(forKey: "hardwareDeleteIndex")
            draft.removeValue(forKey: "hardwareDeleteConfirmation")
            clearHardwareRenameDraft()
            draft["hardwareRenameIndex"] = String(index)
            draft.removeValue(forKey: "hardwarePassword")
            hardwareCode = nil; hardwareCodeExpiry = nil
            return nil
        case "hardwareRenameConfirm":
            guard surfaceKey == "hardwareOath", !hardwareBusy,
                  let selected = draft["hardwareRenameIndex"].flatMap(Int.init),
                  hardwareAccounts.indices.contains(selected) else { return wording.surface.hardware.renameConfirmationRequired }
            let issuer = draft["hardwareRenameIssuer"] ?? ""
            let name = draft["hardwareRenameName"] ?? ""
            guard HardwareInteractionPolicy.shared.canRename(busy: hardwareBusy,
                capable: hardwareAccounts[selected].canRename, name: name,
                confirmation: draft["hardwareRenameConfirmation"] ?? "") else {
                return wording.surface.hardware.renameConfirmationRequired
            }
            guard hardwareAccounts[selected].permitsRename(issuer: issuer, account: name) else {
                return wording.surface.hardware.renameRefused
            }
            return runHardware(hardwareTransport, account: hardwareAccounts[selected], rename: .init(issuer: issuer, account: name))
        case "hardwareDeleteSelect":
            guard surfaceKey == "hardwareOath", !hardwareBusy, let index = index,
                  hardwareAccounts.indices.contains(index) else { return wording.surface.hardware.readAgain }
            clearHardwareRenameDraft()
            draft["hardwareDeleteIndex"] = String(index)
            draft.removeValue(forKey: "hardwareDeleteConfirmation")
            draft.removeValue(forKey: "hardwarePassword")
            hardwareCode = nil; hardwareCodeExpiry = nil
            return nil
        case "hardwareDeleteConfirm":
            guard surfaceKey == "hardwareOath", !hardwareBusy,
                  let selected = draft["hardwareDeleteIndex"].flatMap(Int.init),
                  hardwareAccounts.indices.contains(selected) else { return wording.surface.hardware.deleteConfirmationRequired }
            guard HardwareInteractionPolicy.shared.canDelete(busy: hardwareBusy,
                confirmation: draft["hardwareDeleteConfirmation"] ?? "") else {
                return wording.surface.hardware.deleteConfirmationRequired
            }
            return runHardware(hardwareTransport, account: hardwareAccounts[selected], deleteConfirmed: true)
        case "hardwareCalculate":
            guard let index = index, hardwareAccounts.indices.contains(index) else { return wording.surface.hardware.readAgain }
            return runHardware(hardwareTransport, account: hardwareAccounts[index])
        case "hardwareCopy":
            guard surfaceKey == "hardwareOath", !hardwareBusy,
                  let code = hardwareCode, let expires = hardwareCodeExpiry, expires > Date() else { return wording.surface.hardware.codeExpired }
            guard IosClipboard.shared.writeCodeUntil(code: code, expiresAtEpochSeconds: expires.timeIntervalSince1970) else { return wording.surface.hardware.codeExpired }
            hardwareMessage = wording.surface.hardware.codeCopied
            return nil
        case "hideIssuer", "backupTimestamp":
            let current = command == "hideIssuer" ? store.hideIssuer : store.backupAppendDateTime
            guard let plan = PreferenceTogglePresentation.shared.plan(action: command, currentValue: current) else { return nil }
            let saved = command == "hideIssuer" ? store.setHideIssuer(plan.nextValue) : store.setBackupAppendDateTime(plan.nextValue)
            message(plan.completion(saved: saved, words: wording.surface.preferences))
            return nil
        case "passwordImportPreview":
            return previewFileImport()
        case "type", "emailCycleProto", "emailCycleInEnc", "emailCycleOutEnc":
            _ = controller.cycleEditorOption(action: command, fallbackKind: editorKind.rawValue,
                sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked)
            return nil
        case "toggleEmailSecrets":
            emailSecretsVisible.toggle()
            return nil
        case "biometricUnlock":
            if store.biometricUnlockEnabled { store.disableBiometricUnlock(); closeSurface() }
            else { openSurface("biometricEnable") }
            return nil
        case "aboutLink":
            return nil

        case "sshBossKey":
            guard controller.acceptsSshBossSource(sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked) else { return nil }
            onImport("sshBossKey")
            return nil
        case "sshBossClearKey":
            guard controller.invalidateSshBossRead() else { return nil }
            sshBossMasterKeyData = Data()
            sshBossCandidates = []
            return nil
        case "sshBossRead":
            return readSshBossImport()
        case "sshBossPlain":
            _ = controller.change(field: "sshBossPlain", value: draft["sshBossPlain"] == "true" ? "false" : "true",
                active: active && foreground && store.isUnlocked, hardwareBusy: hardwareBusy)
            return nil
        case "restorePreview":
            return previewRestore()
        case "fairEmailPreview":
            return previewFileImport()
        case "qrImageImport":
            return publishPayloadCompletion(payloadImport.submitImage(port: self, allowAdditional: draft["allowAdditional"] == "true"))
        case "fairEmailExport":
            openEmailExport(operation: "fairEmailExportSelect")
            return nil
        case "thunderbirdExport":
            openEmailExport(operation: "thunderbirdExportSelect")
            return nil
        case "migrateVaultSnapshot":
            return submitBackupSnapshot(migrating: true)
        case "vaultSnapshot":
            return submitBackupSnapshot(migrating: false)
        case "copy", "copyNote", "copyPublic", "copyPrivate", "copySshPassword",
             "copyPassword", "copyUsername", "copyImapPassword", "copySmtpPassword":
            guard let index, store.entries.indices.contains(index) else { return wording.surface.operations.entryChanged }
            let entry = store.entries[index]
            if command == "copy" {
                copyCode(at: index)
                closeSurface()
                return nil
            }
            var secret = ""
            guard let label = EntryCopyPresentation.shared.label(command: command,
                words: wording.surface.operations) else { return nil }
            switch command {
            case "copyNote": secret = entry.noteText ?? ""
            case "copyPublic": secret = (try? entry.sshKeys().publicKey) ?? ""
            case "copyPrivate": secret = (try? entry.sshKeys().privateKey) ?? ""
            case "copySshPassword": secret = entry.sshConnection?.password ?? ""
            case "copyImapPassword":
                secret = (try? entry.emailAccount().account["password"]?.stringValue) ?? ""
            case "copySmtpPassword":
                secret = (try? entry.emailAccount().identities.first?["password"]?.stringValue) ?? ""
            case "copyPassword", "copyUsername":
                if let fields = try? entry.passwordFields() {
                    let wanted = command == "copyPassword" ? "password" : PasswordCsvExport.fieldUsername
                    secret = fields.items.first { $0.name.lowercased() == wanted.lowercased() }?.value ?? ""
                }
            default: break
            }
            guard !secret.isEmpty else { return EntryCopyPresentation.shared.unavailable(label: label, words: wording.surface.operations) }
            copySecret(secret, label: label, at: index)
            closeSurface()
            return nil
        case "reveal":
            guard let index else { return wording.surface.operations.entryChanged }
            store.toggleReveal(at: index)
            closeSurface()
            return nil
        case "step":
            guard let index else { return wording.surface.operations.entryChanged }
            if store.advanceCounter(at: index) { message(wording.surface.operations.counterStepped) }
            else { return store.message ?? wording.surface.operations.counterUnavailable }
            closeSurface()
            return nil
        case "closeQrFromEdit":
            _ = returnFromEditorChild()
            return nil
        default: return nil
        }
    }

    /// Native parser/persistence capabilities. Common code owns outcomes and migration confirmation sequencing.
    func payloadContext() -> PortablePayloadImportContext {
        PortablePayloadImportContext(generation: Int64(store.generation), permitted: active && foreground && store.isUnlocked)
    }

    func executePayload(request: PortablePayloadImportRequest) -> PortablePayloadImportReply {
        guard active, foreground, store.isUnlocked, request.generation == Int64(store.generation), let text = request.takePayload() else {
            return PortablePayloadImportReply(status: "failed", safeMessage: nil)
        }
        presentation.updateSurface(state: surfaceState("uriImport"))
        switch store.importPayload(text, allowDuplicateIssuer: request.allowAdditional) {
        case .added: return PortablePayloadImportReply(status: "added", safeMessage: nil)
        case .duplicateIssuer: return PortablePayloadImportReply(status: "duplicate-issuer", safeMessage: nil)
        case .migration(let step):
            return PortablePayloadImportReply(status: step.entries == nil ? "migration-progress" : "migration-ready", safeMessage: step.message)
        case .duplicateEntry: return PortablePayloadImportReply(status: "duplicate-entry", safeMessage: nil)
        case .rejected: return PortablePayloadImportReply(status: "failed", safeMessage: store.message)
        }
    }

    func confirmPayloadMigration(generation: Int64) -> PortablePayloadImportReply {
        guard active, foreground, store.isUnlocked, generation == Int64(store.generation),
              store.pendingMigrationPreview != nil else {
            return PortablePayloadImportReply(status: "failed", safeMessage: nil)
        }
        // This capability admits and routes a completed batch; only the separate review surface may
        // consume the one-use workflow ticket and commit the imported entries.
        return PortablePayloadImportReply(status: "migration-confirmation", safeMessage: nil)
    }

    func cancelPayloadMigration() { store.cancelMigrationImport() }

    private func publishPayloadCompletion(_ result: PortablePayloadImportCompletion) -> String? {
        guard result.accepted else { return result.message.isEmpty ? nil : result.message }
        if result.closeSurface {
            if store.pendingMigrationPreview != nil {
                openSurface("migrationReview")
            } else {
                closeSurface()
                message(result.message)
            }
            return nil
        }
        return result.message.isEmpty ? nil : result.message
    }

    private func confirmPendingMigrationReview() -> String? {
        guard active, foreground, store.isUnlocked, surfaceKey == "migrationReview",
              store.pendingMigrationPreview != nil else {
            closeSurface()
            return wording.controller.confirmationSessionChanged
        }
        let result = store.confirmPendingMigrationImport()
        message(result.message)
        closeSurface()
        return nil
    }

    /// Receives decoded image data without exposing secret links in display state.
    func importedQrImagePayload(_ payload: String?) {
        guard active, foreground, store.isUnlocked else { return }
        if surfaceKey != "uriImport" { openSurface("uriImport", keepDraft: true) }
        payloadImport.imageDecoded(payload: payload)
        refresh()
    }

    func importUriPayload(_ text: String) {
        guard active, foreground, store.isUnlocked, !text.isEmpty else { return }
        if surfaceKey != "uriImport" { openSurface("uriImport", keepDraft: true) }
        if let notice = publishPayloadCompletion(payloadImport.submit(port: self, text: text,
                allowAdditional: draft["allowAdditional"] == "true")) {
            message(notice)
        }
        refresh()
    }

    /// Surfaces a safe file-selection error (empty, oversized, or unreadable document).
    func reportImportFileFailure(_ text: String) {
        guard active, store.isUnlocked else { return }
        message(text)
    }

    /// Native document pickers hand bytes to the shared restore dialog. Nothing is applied here.
    func imported(data: Data, kind: String) {
        guard active, foreground, store.isUnlocked, !data.isEmpty else { return }
        if kind == "sshBossKey" {
            guard controller.acceptsSshBossSource(sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked),
                controller.invalidateSshBossRead() else { return }
            noteActivity()
            sshBossCandidates = []
            sshBossMasterKeyData = data
            refresh()
            return
        }
        closeSurface()
        noteActivity()
        pendingImport = data
        let source = nativeRequestID
        let result = fileArrival.submit(port: self, kind: kind)
        guard nativeRequestID == source else { return }
        guard result.accepted else { pendingImport = Data(); return }
        if result.clearSource { pendingImport = Data() }
        if result.destination == "sshBossImport" {
            sshBossPendingData = pendingImport
            pendingImport = Data()
            sshBossMasterKeyData = Data()
            sshBossCandidates = []
            controller.openSshBossImport(generation: Int64(store.generation))
            presentation.updateSurface(state: controller.sshBossImportSurface(keySelected: false))
        } else if !result.destination.isEmpty {
            draft = result.draft
            openSurface(result.destination, keepDraft: true)
            controller.bindFileImportSource(source: nativeRequestID.uuidString, previewCount: result.previewCount)
        }
        if !result.message.isEmpty { message(result.message) }
    }

    func fileArrivalContext() -> PortableFileArrivalContext {
        PortableFileArrivalContext(generation: Int64(store.generation), source: nativeRequestID.uuidString,
            permitted: active && foreground && store.isUnlocked, hasFile: !pendingImport.isEmpty)
    }

    private func admitsFileArrival(_ request: PortableFileArrivalRequest) -> Bool {
        active && foreground && store.isUnlocked && !pendingImport.isEmpty &&
            request.generation == Int64(store.generation) && request.source == nativeRequestID.uuidString
    }

    func inspectArrivingFile(request: PortableFileArrivalRequest) -> PortableFileInspection {
        guard admitsFileArrival(request) else { return PortableFileInspection(requiresPassword: true, previewCount: -1, safeError: nil) }
        switch request.kind {
        case "fairEmail":
            return PortableFileInspection(requiresPassword: store.needsFairEmailPassword(pendingImport), previewCount: -1, safeError: nil)
        case "thunderbird":
            let count = store.previewThunderbirdBackupCount(data: pendingImport)
            return PortableFileInspection(requiresPassword: false, previewCount: Int64(count ?? -1), safeError: store.message)
        default:
            return PortableFileInspection(requiresPassword: false, previewCount: -1, safeError: nil)
        }
    }

    func importArrivingPlainEmail(request: PortableFileArrivalRequest) -> PortableFileAutoImport {
        guard request.kind == "fairEmail", admitsFileArrival(request) else { return PortableFileAutoImport(saved: false, addedCount: -1) }
        let plan = store.importFairEmailBackup(data: pendingImport, password: nil)
        return PortableFileAutoImport(saved: plan != nil, addedCount: Int64(plan?.added ?? -1))
    }

    private func automaticBackupState() -> PortableAutomaticBackupState {
        PortableAutomaticBackupState(enabled: automaticBackup.enabled, workerBusy: automaticBackup.busy,
            vaultCopy: automaticBackup.enabled ? automaticBackup.vaultCopy : automaticVaultCopyMode,
            minutes: Int64(automaticMinutes), keep: Int64(automaticKeep), folder: automaticFolder?.path ?? store.folderPath,
            status: automaticBackup.message, remembered: store.hasAutomaticBackupConfiguration)
    }

    private func submitAutomaticBackup(action: String) -> String? {
        let destination = automaticFolder ?? URL(fileURLWithPath: store.folderPath, isDirectory: true)
        guard let request = controller.beginAutomaticBackup(action: action, state: automaticBackupState(),
            sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked) else {
            return controller.submitError.isEmpty ? nil : controller.submitError
        }
        automaticResume.cancel()
        presentation.updateSurface(state: controller.automaticBackupSurface(state: automaticBackupState()))
        var succeeded = false
        if active && foreground && store.isUnlocked && request.authority == Int64(store.generation) {
            if request.action == "enable", let password = request.takePassword() {
                succeeded = configureAutomaticBackups(destination: destination, password: password, confirmation: password,
                    minutes: Int(request.minutes), keep: Int(request.keep), remember: true, vaultCopy: request.vaultCopy)
            } else if request.action == "disable" {
                nativeRequestID = UUID()
                automaticBackup.disable()
                do {
                    try store.forgetAutomaticBackupConfiguration()
                    automaticFolder = nil
                    automaticMinutes = Int(BackupAutomationPolicy().defaultMinutes)
                    automaticKeep = Int(BackupAutomationPolicy().defaultRetention)
                    automaticVaultCopyMode = true
                    succeeded = true
                } catch { automaticBackup.reportRestoreFailure() }
            }
        }
        let completion = controller.completeAutomaticBackup(request: request, succeeded: succeeded, enabled: automaticBackup.enabled,
            sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked)
        guard completion.accepted else { return nil }
        return completion.message.isEmpty ? nil : completion.message
    }

    @objc private func restoreAutomaticBackups() {
        _ = automaticResume.restore(port: self)
        refresh()
    }

    func backupResumeContext() -> PortableAutomaticBackupResumeContext {
        PortableAutomaticBackupResumeContext(generation: Int64(store.generation), permitted: active && foreground && store.isUnlocked,
            enabled: automaticBackup.enabled, failed: automaticBackup.failed, remembered: store.hasAutomaticBackupConfiguration,
            settingsBusy: controller.submitting)
    }

    private final class AutomaticBackupResumeCapability: NSObject, PortableAutomaticBackupResumeConfiguration {
        private var action: ((Int64) -> Bool)?
        init(action: @escaping (Int64) -> Bool) { self.action = action }
        func resume(generation: Int64) -> Bool {
            let execute = action
            action = nil
            return execute?(generation) ?? false
        }
        func discard() { action = nil }
    }

    func loadBackupResumeConfiguration(generation: Int64) -> PortableAutomaticBackupResumeLoad {
        guard active, foreground, store.isUnlocked, generation == Int64(store.generation) else {
            return PortableAutomaticBackupResumeLoad(configuration: nil, failed: false)
        }
        do {
            guard let config = try store.loadAutomaticBackupConfiguration() else {
                return PortableAutomaticBackupResumeLoad(configuration: nil, failed: false)
            }
            let request = nativeRequestID
            let capability = AutomaticBackupResumeCapability { [weak self] authority in
                guard let self, self.acceptsNativeResult(request), authority == Int64(self.store.generation) else { return false }
                self.automaticVaultCopyMode = config.vaultCopy
                do {
                    return self.configureAutomaticBackups(destination: try IosAutomaticBackupCredentials().destination(configuration: config), password: config.password,
                        confirmation: config.password, minutes: Int(config.minutes), keep: Int(config.keep), remember: false, vaultCopy: config.vaultCopy)
                } catch { return false }
            }
            return PortableAutomaticBackupResumeLoad(configuration: capability, failed: false)
        } catch { return PortableAutomaticBackupResumeLoad(configuration: nil, failed: true) }
    }

    func reportBackupResumeFailure() { automaticBackup.reportRestoreFailure() }

    func rememberBackupConfiguration(configuration: AutomaticBackupConfigurationRecord, admission: BackupWorkAdmission) throws {
        let request = nativeRequestID
        try store.saveAutomaticBackupConfiguration(configuration, admitted: { [weak self] in
            guard let self else { return false }
            return admission.active() && self.acceptsNativeResult(request)
        })
    }

    private func configureAutomaticBackups(destination: URL, password: String, confirmation: String,
                                           minutes: Int, keep: Int, remember: Bool, vaultCopy: Bool = false) -> Bool {
        guard active, foreground, store.isUnlocked, let boundedMinutes = Int32(exactly: minutes),
              let boundedKeep = Int32(exactly: keep) else { return false }
        let generation = store.generation
        let request = nativeRequestID
        let configured = automaticBackup.configure(directory: destination,
            settings: AutomaticBackupSessionSettings(password: password, confirmation: confirmation, minutes: boundedMinutes,
                keep: boundedKeep, vaultCopy: vaultCopy, remember: remember),
            sessionContext: { [weak self] in
                guard let self else { return AutomaticBackupSessionContext(generation: -1, permitted: false) }
                return AutomaticBackupSessionContext(generation: Int64(self.store.generation),
                    permitted: self.active && self.foreground && self.store.isUnlocked)
            }, requestContext: { [weak self] in
                guard let self else { return AutomaticBackupSessionContext(generation: -1, permitted: false) }
                return AutomaticBackupSessionContext(generation: Int64(self.store.generation), permitted: self.acceptsNativeResult(request))
            }, documentSnapshot: { [weak self] in
                guard let self, self.active, self.foreground, self.store.isUnlocked, self.store.generation == generation else { return nil }
                return try? SharedEntryDocumentAdapter().encode(self.store.entries)
            }, vaultSnapshot: vaultCopy ? { [weak self] in
                guard let self, self.active, self.foreground, self.store.isUnlocked, self.store.generation == generation,
                      let data = self.store.exportVaultSnapshot()?.data, data.count <= Int(PortableInputLimits.shared.maxDocumentBytes) else { return nil }
                let bytes = KotlinByteArray(size: Int32(data.count))
                for (index, value) in data.enumerated() { bytes.set(index: Int32(index), value: Int8(bitPattern: value)) }
                return bytes
            } : nil, notifyHost: { [weak self] in self?.refresh() }, persistence: remember ? self : nil)
        if configured {
            automaticVaultCopyMode = vaultCopy
            automaticFolder = destination; automaticMinutes = minutes; automaticKeep = keep
        }
        return configured
    }

    func selectedAutomaticBackupFolder(_ url: URL) {
        guard active, foreground, store.isUnlocked, url.isFileURL, !controller.submitting else { return }
        if backupFolderPickForSettings {
            backupFolderPickForSettings = false
            guard surfaceEpoch == store.generation else { return }
            applyBackupFolder(url)
            refresh()
            return
        }
        guard surfaceKey == "automaticBackup", surfaceEpoch == store.generation,
              !automaticBackup.enabled else { return }
        automaticFolder = url
        refresh()
    }

    /// The keep count the retention surface offers: the remembered configuration's, else
    /// the pre-configuration default the next configuration starts from (C5).
    private func currentBackupKeep() -> Int {
        let loaded = try? store.loadAutomaticBackupConfiguration()
        if let config = loaded ?? nil { return Int(config.keep) }
        return automaticKeep
    }

    /// A remembered configuration with one field rewritten. The record is the only store
    /// these facets have on this host, so a settings-row change is a re-remembered record
    /// plus a session restart under the same admission the resume path uses.
    private func rememberedBackupConfiguration(mutate: (AutomaticBackupConfigurationRecord) throws -> AutomaticBackupConfigurationRecord) -> AutomaticBackupConfigurationRecord? {
        let loaded = try? store.loadAutomaticBackupConfiguration()
        guard let config = loaded ?? nil, active, foreground, store.isUnlocked,
              let created = try? mutate(config) else { return nil }
        let request = nativeRequestID
        do {
            try store.saveAutomaticBackupConfiguration(created, admitted: { [weak self] in
                guard let self else { return false }
                return self.acceptsNativeResult(request)
            })
            return created
        } catch { return nil }
    }

    private func restartAutomaticBackup(with config: AutomaticBackupConfigurationRecord, destination: URL) {
        guard automaticBackup.enabled else { return }
        _ = configureAutomaticBackups(destination: destination, password: config.password,
            confirmation: config.password, minutes: Int(config.minutes), keep: Int(config.keep),
            remember: false, vaultCopy: config.vaultCopy)
    }

    /// Applies a validated retention choice (C5), mirroring the desktop's applyKeep:
    /// rewrite the remembered configuration when one exists, otherwise persist the
    /// pre-configuration default. A live session restarts under the new count.
    private func applyBackupRetention(_ keep: Int) -> Bool {
        // No submitting check here: this runs inside submitPreferences, while the
        // controller's pending request is exactly what admitted the write.
        guard active, foreground, store.isUnlocked else { return false }
        let loaded = try? store.loadAutomaticBackupConfiguration()
        guard let config = loaded ?? nil else {
            guard store.setBackupRetentionDefault(keep) else { return false }
            automaticKeep = keep
            return true
        }
        guard let created = rememberedBackupConfiguration(mutate: { existing in
            try IosAutomaticBackupCredentials().createConfiguration(
                folder: try IosAutomaticBackupCredentials().destination(configuration: existing),
                password: existing.password, minutes: existing.minutes,
                keep: Int32(keep), vaultCopy: existing.vaultCopy)
        }) else { return false }
        automaticKeep = keep
        restartAutomaticBackup(with: created,
            destination: (try? IosAutomaticBackupCredentials().destination(configuration: created)) ?? URL(fileURLWithPath: created.folder))
        return true
    }

    /// Applies a folder picked on the settings page (C5): rewrite the remembered
    /// configuration's destination, or remember the folder for the next configuration
    /// when none exists yet.
    private func applyBackupFolder(_ url: URL) {
        guard let created = rememberedBackupConfiguration(mutate: { existing in
            try IosAutomaticBackupCredentials().createConfiguration(
                folder: url, password: existing.password, minutes: existing.minutes,
                keep: existing.keep, vaultCopy: existing.vaultCopy)
        }) else {
            let loaded = try? store.loadAutomaticBackupConfiguration()
            if (loaded ?? nil) == nil { automaticFolder = url }
            else { message(wording.surface.preferences.settingSaveFailed) }
            return
        }
        automaticFolder = url
        restartAutomaticBackup(with: created, destination: url)
    }

    private func clearHardwareRenameDraft() {
        for key in ["hardwareRenameIndex", "hardwareRenameIssuer", "hardwareRenameName", "hardwareRenameConfirmation"] {
            draft.removeValue(forKey: key)
        }
    }

    private func seedCopyAuthority(_ flow: HardwareSeedCopyFlow, index: Int) -> SharedHardwareCommandAuthority {
        SharedHardwareCommandAuthority(generation: { [weak self] in Int64(self?.store.generation ?? -1) }, authorized: { [weak self] in
            guard let self, self.active, self.foreground, self.store.isUnlocked,
                  self.surfaceKey == "hardwareSeedCopy", self.hardwareSeedCopy === flow,
                  self.store.entries.indices.contains(index), let kind = self.store.entries[index].kind else { return false }
            let entry = self.store.entries[index]
            if flow.selected == Int32(index) && entry.compact() != self.hardwareCopyFields { return false }
            return OathCopyPolicy().names(kind: kind.rawValue, digits: Int32(entry.digits), period: Int64(entry.period),
                counter: entry.counter, issuer: entry.issuer, account: entry.label) != nil
        })
    }

    private func cancelHardwareSeedCopy() {
        let interrupted = hardwareSeedCopy?.close(words: wording.surface.hardware)
        hardwareSeedCopy = nil
        hardwareWriter.cancel()
        if let interrupted {
            toast = interrupted
            toastExpiry = Date().addingTimeInterval(SharedFeedback.shared.durationSeconds)
        }
    }

    private func cancelHardwareEnrollment() {
        hardwareEnrollment?.close()
        hardwareEnrollment = nil
        hardwareFido.cancel()
    }

    private func cancelHardwareOath() {
        let interrupted = hardwareOathCommand?.close(words: wording.surface.hardware)
        hardwareOathCommand = nil
        hardwareReader.cancel()
        if let interrupted {
            hardwareMessage = interrupted
            toast = interrupted
            toastExpiry = Date().addingTimeInterval(SharedFeedback.shared.durationSeconds)
        }
    }

    private func runHardware(_ transport: HardwareOathReader.Transport, account: HardwareOathReader.Account? = nil, deleteConfirmed: Bool = false, rename: HardwareOathReader.Rename? = nil) -> String? {
        guard active, foreground, store.isUnlocked, surfaceKey == "hardwareOath", !hardwareBusy else { return nil }
        let consent = draft["hardwareCounterConsent"] == "true"
        let operation = HardwareOathOperationPolicy.shared.operation(renaming: rename != nil, deleting: deleteConfirmed)
        let flow = hardwareOathCommand ?? HardwareOathCommandFlow(generation: Int64(store.generation))
        hardwareOathCommand = flow
        let authority = SharedHardwareCommandAuthority(generation: { [weak self] in Int64(self?.store.generation ?? -1) }, authorized: { [weak self] in
            guard let self else { return false }
            self.store.checkInactivityAutoLock()
            return self.active && self.foreground && self.store.isUnlocked && self.surfaceKey == "hardwareOath" && self.hardwareOathCommand === flow
        })
        let password = draft.removeValue(forKey: "hardwarePassword") ?? ""
        let ticket = flow.begin(port: authority, operation: operation, counterBased: account?.counterBased == true,
            counterConsent: consent, passwordLength: Int32(password.utf16.count))
        guard ticket != 0 else { return wording.surface.hardware.oathConsentRequired }
        draft.removeValue(forKey: "hardwareDeleteIndex")
        draft.removeValue(forKey: "hardwareDeleteConfirmation")
        clearHardwareRenameDraft()
        draft["hardwareCounterConsent"] = "false"
        hardwareTransport = transport
        hardwareCode = nil; hardwareCodeExpiry = nil; hardwareMessage = ""
        if flow.retireAccounts { hardwareAccounts = [] }
        hardwareReader.start(transport, password: password, account: account, allowCounterAdvance: consent, deleteConfirmed: deleteConfirmed, rename: rename) { [weak self] result, error in
            guard let self, self.hardwareOathCommand === flow else { return }
            let completion = flow.complete(ticket: ticket, port: authority,
                outcome: result != nil && error == nil ? .success : .failed,
                accountsEmpty: result?.accounts.isEmpty == true, nativeError: error,
                words: self.wording.surface.hardware)
            guard completion.accepted else {
                // A rejected old ticket must not touch a newer listing. The common owner only
                // asks for retirement when this exact in-flight result lost its authority.
                if completion.clearAccounts {
                    self.hardwareAccounts = []; self.hardwareCode = nil; self.hardwareCodeExpiry = nil
                    self.hardwareMessage = completion.message ?? ""
                    self.refresh()
                }
                return
            }
            if let result {
                self.hardwareAccounts = completion.clearAccounts ? [] : result.accounts
                self.hardwareCode = completion.publishCode ? result.code : nil
                self.hardwareCodeExpiry = completion.publishCode ? result.expires : nil
            } else {
                self.hardwareAccounts = []; self.hardwareCode = nil; self.hardwareCodeExpiry = nil
            }
            self.hardwareMessage = completion.message ?? ""
            self.refresh()
        }
        return nil
    }

    private func close() {
        automaticResume.cancel()
        closeSurface()
        nativeRequestID = UUID()
        active = false
        hardwareRemoval?.close(); hardwareRemoval = nil
        cardIdentities = [:]; displayedEntries = [:]
        automaticBackup.disable(); automaticFolder = nil
        cancelHardwareSeedCopy(); hardwareCopyIndex = nil; hardwareCopyFields = nil; cancelHardwareEnrollment(); cancelHardwareOath(); hardwareAccounts = []; hardwareCode = nil; hardwareCodeExpiry = nil; hardwareMessage = ""
        backupChanges?.cancel(); backupChanges = nil
        sessionChanges?.cancel(); sessionChanges = nil
        draft = [:]
        timer?.invalidate()
        pendingImport = Data()
        payloadImport.cancel()
        sshBossPendingData = Data()
        sshBossMasterKeyData = Data()
        sshBossCandidates = []
        presentation.close()
    }

    func invalidate() { close() }
}
