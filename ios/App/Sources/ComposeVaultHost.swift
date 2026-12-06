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
    // Every catalogue comes from one assignment, so a surface the contract builds cannot render
    // English by omission. See VaultHostWording in the contract.
    private let controller = VaultHostWording.shared.assignController(to: PortableVaultController())
    private var surfaceNavigation: PortableSurfaceNavigation { controller.navigation }
    private let preferenceSurfaces = VaultHostWording.shared.assignPreferences(to: VaultPreferenceSurfaces())
    private let operationSurfaces = VaultHostWording.shared.assignOperations(to: VaultOperationSurfaces())
    private let settingsSurfaces = VaultHostWording.shared.assignSettings(to: VaultSettingsSurfaces())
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
    private var automaticMinutes = Int(BackupAutomationPolicy().defaultMinutes)
    private var automaticKeep = Int(BackupAutomationPolicy().defaultRetention)
    private var hardwareBusy = false
    private var hardwareAccounts: [HardwareOathReader.Account] = []
    private var hardwareCode: String?
    private var hardwareCodeExpiry: Date?
    private var hardwareTransport: HardwareOathReader.Transport = .nfc
    private var hardwareMessage = ""
    private var passwordEditIndex: Int?
    private var openedFields: String?
    private var openedGeneration: Int?
    private var emailSecretsVisible = false
    private var linScpCandidates: [Entry] = []
    private var linScpPendingData = Data()
    private var linScpMasterKeyData = Data()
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
        self.onExport = onExport
        self.onImport = onImport
        self.onOpenLink = onOpenLink
        super.init()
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
        hardwareWriter.cancel(); hardwareCopyIndex = nil; hardwareCopyFields = nil; hardwareFido.cancel(); hardwareReader.cancel(); hardwareBusy = false; hardwareAccounts = []; hardwareCode = nil; hardwareCodeExpiry = nil
        automaticBackup.disable(); automaticFolder = nil
    }

    // MARK: - Frame

    func refresh() {
        guard active else { return }
        guard foreground, store.isUnlocked else {
            presentation.clearFrame()
            cardIdentities = [:]; displayedEntries = [:]
            hardwareWriter.cancel(); hardwareCopyIndex = nil; hardwareCopyFields = nil; hardwareFido.cancel(); hardwareReader.cancel(); hardwareBusy = false; hardwareAccounts = []; hardwareCode = nil; hardwareCodeExpiry = nil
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
            let pinRequired = entry.kind == .motp && entry.pin.isEmpty
            let code = try? SharedTokenAdapter().code(for: entry, unixTime: Int64(now.timeIntervalSince1970))
            let hasCode = entry.kind?.isOtp == true && code != nil && code != Entry.motpNoPinCode
            let canCopy: Bool = {
                if hasCode { return true }
                if entry.kind == .note { return !(entry.noteText ?? "").isEmpty }
                if entry.kind == .sshKey {
                    let keys = try? entry.sshKeys()
                    return !(keys?.publicKey ?? "").isEmpty || !(keys?.privateKey ?? "").isEmpty
                }
                return false
            }()
            let canCopyAccount = !entry.accountToCopy.isEmpty
            let canCopyPassword = !entry.passwordChoicesToCopy.isEmpty
            let previous: String
            if revealed, store.showPreviousToken, (entry.kind == .totp || entry.kind == .steam),
               let older = try? SharedTokenAdapter().code(for: entry, unixTime: Int64(now.timeIntervalSince1970) - Int64(entry.period)) {
                previous = PortableCodeFormat.shared.grouped(code: older, groupSize: Int32(store.tokenGroupSize))
            } else {
                previous = ""
            }
            let seconds = PortableCodeFormat.shared.secondsRemaining(kind: kind, period: Int32(entry.period), unixSeconds: Int64(now.timeIntervalSince1970))?.intValue ?? 0
            let nonDefaultPeriod = entry.kind == .motp || entry.period != 30
            let showCountdown = store.showIndividualTimeouts || nonDefaultPeriod
            let title = entry.issuer.isEmpty ? (entry.label.isEmpty ? "Untitled entry" : entry.label) : entry.issuer
            var metadata = kind
            if entry.kind?.isOtp == true && showCountdown && seconds > 0 { metadata += " · \(seconds)s" }
            if revealed, entry.kind == .hotp { metadata += " · counter \(entry.counter)" }
            if revealed, !entry.tags.isEmpty { metadata += " · " + entry.tags.joined(separator: ", ") }
            // The hidden label names the account and an SSH key falls back to its connection: the one
            // rule the phone and the desktop use. This host dropped the hidden label entirely.
            let detailLabel: String = PortableCardDetail.shared.detailLabel(
                hiddenLabel: entry.hiddenLabel,
                sshSummary: entry.kind == .sshKey ? (entry.sshConnection?.summary ?? "") : "")
            // The counter's own text: the shared card text builds the line ("Counter 42"), as it does
            // on the other two hosts.
            let counterLabel: String = (revealed && entry.kind == .hotp) ? "\(entry.counter)" : ""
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
                case .passwordArchive: return PortableCardDetail.shared.archiveContent(
                    bytes: Int32(clamping: entry.passwordArchiveBytes?.count ?? 0))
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
                subtitle: revealed && !entry.label.isEmpty && !entry.issuer.isEmpty ? entry.label : "",
                concealedTitle: entry.label.isEmpty ? "Concealed" : entry.label,
                code: PortableCodeFormat.shared.grouped(code: code ?? "", groupSize: Int32(store.tokenGroupSize)),
                previousCode: previous,
                metadata: metadata,
                secondsLeft: Int32(seconds),
                revealed: revealed,
                canStep: entry.kind == .hotp && revealed,
                hasCode: hasCode,
                mark: entry.thumbnail != ThumbnailCatalog.defaultName ? entry.thumbnail : title,
                tags: entry.tags,
                canReorder: store.canReorder,
                canCopy: canCopy,
                canCopyAccount: canCopyAccount,
                canCopyPassword: canCopyPassword,
                detailLabel: detailLabel,
                revealedContent: revealedContent,
                isNote: entry.kind == .note,
                isOtp: entry.kind?.isOtp == true,
                pinRequired: pinRequired,
                periodSeconds: Int32(entry.kind == .motp ? 10 : max(entry.period, 1)),
                showCountdown: showCountdown,
                counterLabel: counterLabel,
                isEmail: entry.kind == .email, stableId: identity)
        }
        let chips = store.tags(for: store.category).map { tag in
            PortableChip(label: tag, count: Int32(store.tagCounts(for: store.category)[tag] ?? 0),
                         selected: store.selectedTags.contains(tag))
        }
        let untagged = PortableChip(label: "Untagged", count: -1, selected: store.includeUntagged)
        let rule: String
        switch store.tagFunctionality {
        case .or: rule = "Any tag"
        case .and: rule = "All tags"
        case .single: rule = "One tag"
        }
        let totalEntries = store.entries.count
        let countLabel: String = {
            if totalEntries == 0 { return "" }
            if cards.count == totalEntries { return "\(cards.count) entries" }
            return "\(cards.count) / \(totalEntries) entries"
        }()
        let nowMillis = Int64((now.timeIntervalSince1970 * 1000.0).rounded())
        let modMillis = ((nowMillis % 30_000) + 30_000) % 30_000
        let remainingMillis = 30_000 - modMillis
        let globalProgress: Float = totalEntries == 0 ? 0 : Float(remainingMillis) / 30_000.0
        let globalExpiring = totalEntries > 0 && remainingMillis <= 8_000
        return PortableVaultState(
            tabs: EntryCategory.allCases.map {
                PortableChip(label: $0.title, count: Int32(store.entryCount(for: $0)), selected: $0 == store.category)
            },
            query: store.query,
            tags: chips + [untagged],
            includeUntagged: store.includeUntagged,
            tagRule: rule,
            cards: cards,
            sortLabel: store.sortMode.title,
            toast: automaticBackup.failed ? automaticBackup.message : toast,
            hiddenTitleEnabled: store.hideIssuer,
            countLabel: countLabel,
            sortOptions: SortMode.allCases.map {
                PortableChip(label: $0.title, count: -1, selected: $0 == store.sortMode)
            },
            labelDisplayName: store.labelDisplay,
            showThumbnails: store.showThumbnails,
            labelSizeSp: Int32(store.labelSizeSp),
            highlightExpiringTokens: store.highlightToken,
            tapSingleName: store.tapSingle,
            tapDoubleName: store.tapDouble,
            globalProgress: globalProgress,
            globalExpiring: globalExpiring,
            hideGlobalTimeout: store.hideGlobalTimeout,
            customThumbnailSizeDp: Int32(store.thumbnailSizeDp),
            focusSearchOnStart: store.focusSearchOnStart,
            toolGroups: settingsSurfaces.toolGroups(state: settingsSnapshot(), appendDateTime: store.backupAppendDateTime))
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

    func toggleTag(tag: String) {
        guard active, store.isUnlocked else { return }
        noteActivity()
        if tag == "Untagged" { store.toggleUntagged() }
        else { store.toggleTag(tag) }
        refresh()
    }

    func clearTags() {
        guard active, store.isUnlocked else { return }
        noteActivity()
        store.clearFilters()
        refresh()
    }

    func toggleTagRule() {
        guard active, store.isUnlocked else { return }
        noteActivity()
        switch store.tagFunctionality {
        case .or: store.setTagFunctionality(.and)
        case .and: store.setTagFunctionality(.single)
        case .single: store.setTagFunctionality(.or)
        }
        refresh()
    }

    func tool(action: String) {
        guard active, store.isUnlocked else { return }
        noteActivity()
        switch action {
        case "lock": closeSurface(); store.lock()
        case "add":
            if store.category == .emails {
                openEmailEditor(index: nil)
            } else if store.category == .passwords {
                openPasswordCreator()
            } else {
                openEditor(index: nil, kind: categoryKind())
            }
        case "sort": openSurface("sort")
        case "tagRule": toggleTagRule()
        case "backups": openSurface("backups")
        case "settings": openSurface("settings")
        case "dismissToast":
            if automaticBackup.failed { automaticBackup.dismissNotice() } else { toast = "" }
            refresh()
        default:
            if action.hasPrefix("sortIndex:"),
               let sortIdx = Int(action.dropFirst("sortIndex:".count)),
               SortMode.allCases.indices.contains(sortIdx) {
                applySortMode(SortMode.allCases[sortIdx], announce: false)
                refresh()
            } else {
                _ = surfaceAction(action)
            }
        }
    }

    private func applySortMode(_ mode: SortMode, announce: Bool) {
        store.setSortMode(mode)
        if announce {
            message("Sorted by \(mode.title.lowercased())")
        }
        if (mode == .lastUsed || mode == .mostUsed) && !store.usedTokensDialogShown {
            openSurface("usedTokensNotice")
        } else if surfaceKey == "sort" {
            closeSurface()
        }
    }

    func card(index: Int32, action: String) {
        guard active, foreground, store.isUnlocked else { return }
        let position = Int(index)
        guard store.entries.indices.contains(position), displayedEntries[position] == store.entries[position] else { return }
        let entry = store.entries[position]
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
        case "pin":
            if entry.kind == .motp {
                editorIndex = position
                openedFields = entry.compact()
                draft = ["pin": entry.pin]
                openSurface("pinEdit", keepDraft: true)
            }
        case "step":
            if store.advanceCounter(at: position) { message("Counter stepped. Copy the new code for this step.") }
            else { message(store.message ?? "This entry has no counter to step.") }
        case "counter":
            if entry.kind == .hotp, store.isRevealed(entry) {
                editorIndex = position
                openedFields = entry.compact()
                draft = ["counter": String(entry.counter)]
                openSurface("counterEdit", keepDraft: true)
            }
        case "details":
            if store.isRevealed(entry) { openDetails(at: position) }
        case "emailDetails":
            if entry.kind == .email, store.isRevealed(entry) { openDetails(at: position) }
        case "edit":
            if store.isRevealed(entry) { openEntryEdit(at: position) }
        case "delete":
            editorIndex = position
            openedFields = entry.compact()
            openSurface("delete", keepDraft: true)
        case "moveUp", "moveDown":
            guard let origin = store.visibleIndices.firstIndex(of: position) else { return }
            let destination = origin + (action == "moveUp" ? -1 : 1)
            if store.moveDisplayed(from: origin, to: destination) {
                message("Entry moved.")
            } else {
                message(store.message ?? "This entry cannot be moved here.")
            }
        default: break
        }
        refresh()
    }

    func showQrUnavailable() {
        message("The camera is not available here. Import a QR image or paste a link instead.")
    }

    private func categoryKind() -> EntryKind {
        switch store.category {
        case .otp: return .totp
        case .notes: return .note
        case .sshKeys: return .sshKey
        default: return .totp
        }
    }

    private func noteActivity() { store.noteUserActivity() }

    private func message(_ text: String) {
        toast = text
        toastExpiry = Date().addingTimeInterval(2.5)
        refresh()
    }

    private func copyCredential(at index: Int) {
        guard store.entries.indices.contains(index) else { return }
        let entry = store.entries[index]
        if entry.kind?.isOtp == true {
            copyCode(at: index)
            return
        }
        if entry.kind == .note {
            if let note = entry.noteText, !note.isEmpty {
                copySecret(note, label: "Note", at: index)
            }
            return
        }
        if entry.kind == .password, let fields = try? entry.passwordFields() {
            let password = fields.value("password")
            let username = fields.value(PasswordCsvExport.fieldUsername)
            if !password.isEmpty && username.isEmpty {
                copySecret(password, label: "Password", at: index)
                return
            }
        }
        openSurface("copySelect:\(index)")
    }

    private func copyAccount(at index: Int) {
        guard store.entries.indices.contains(index) else { return }
        let value = store.entries[index].accountToCopy
        guard !value.isEmpty else { return }
        copySecret(value, label: "Account", at: index)
    }

    private func copyEntryPassword(at index: Int) {
        guard store.entries.indices.contains(index) else { return }
        let choices = store.entries[index].passwordChoicesToCopy
        guard !choices.isEmpty else { return }
        let uniqueSecrets = Set(choices.map(\.secret))
        if uniqueSecrets.count == 1, let first = choices.first {
            copySecret(first.secret, label: "Password", at: index)
            return
        }
        openSurface("copySelect:password:\(index)")
    }

    private func copyCode(at index: Int) {
        guard store.entries.indices.contains(index),
              let fresh = try? SharedTokenAdapter().code(for: store.entries[index], unixTime: Int64(Date().timeIntervalSince1970)),
              fresh != Entry.motpNoPinCode else { return }
        guard store.recordUse(at: index), store.isUnlocked else {
            message(store.message ?? "Token not copied: the vault could not be saved.")
            return
        }
        IosClipboard.shared.writeCode(code: fresh)
        message("Token copied — the clipboard clears in \(Int(IosClipboard.shared.expirySeconds)) s")
    }

    private func copySecret(_ secret: String, label: String, at index: Int) {
        guard store.recordUse(at: index), store.isUnlocked else {
            message(store.message ?? "Not copied: the vault could not be saved.")
            return
        }
        IosClipboard.shared.writeCode(code: secret)
        message("\(label) copied — the clipboard clears in \(Int(IosClipboard.shared.expirySeconds)) s")
    }

    // MARK: - Shared dialogs

    private func clearAutomaticBackupDraftSecrets() {
        controller.clearBackupCredentials()
    }

    private func openSurface(_ key: String, keepDraft: Bool = false) {
        let cleanup = surfaceNavigation.cleanup(nextKey: key, dismissing: false)
        if cleanup.cancelRestore { store.cancelPendingRestore() }
        nativeRequestID = UUID()
        if cleanup.clearBackupSecrets { clearAutomaticBackupDraftSecrets() }
        if cleanup.cancelHardware {
            hardwareWriter.cancel(); hardwareCopyIndex = nil; hardwareCopyFields = nil; hardwareFido.cancel(); hardwareReader.cancel(); hardwareBusy = false; hardwareAccounts = []; hardwareCode = nil; hardwareCodeExpiry = nil; hardwareMessage = ""
        }
        if cleanup.cancelMigrationImport {
            store.cancelMigrationImport()
            payloadImport.cancel()
        }
        if cleanup.clearLinScpImport {
            linScpPendingData = Data()
            linScpMasterKeyData = Data()
            linScpCandidates = []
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
        if cleanup.cancelRestore { store.cancelPendingRestore() }
        nativeRequestID = UUID()
        if cleanup.clearBackupSecrets {
            clearAutomaticBackupDraftSecrets()
        }
        if cleanup.cancelHardware {
            hardwareWriter.cancel(); hardwareCopyIndex = nil; hardwareCopyFields = nil; hardwareFido.cancel(); hardwareReader.cancel(); hardwareBusy = false; hardwareAccounts = []; hardwareCode = nil; hardwareCodeExpiry = nil; hardwareMessage = ""
        }
        if cleanup.cancelMigrationImport {
            store.cancelMigrationImport()
            payloadImport.cancel()
        }
        if cleanup.clearLinScpImport {
            linScpPendingData = Data()
            linScpMasterKeyData = Data()
            linScpCandidates = []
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
        if entry.kind == .email {
            openEmailFullEditor(index: index)
        } else if entry.kind == .password || entry.kind == .passwordArchive {
            openPasswordEditor(index: index)
        } else {
            openEditor(index: index, kind: entry.kind ?? .totp)
        }
    }

    private func openEmailFullEditor(index: Int) {
        guard store.entries.indices.contains(index),
              store.isRevealed(store.entries[index]),
              let initial = try? SharedEmailEntryAdapter.editInput(store.entries[index]) else { return }
        editorIndex = index
        openedFields = store.entries[index].compact()
        openedGeneration = store.generation
        draft = [
            "issuer": initial.issuer,
            "label": initial.label,
            "hiddenLabel": initial.hiddenLabel,
            "tags": initial.tags,
            "thumbnail": initial.thumbnail
        ]
        for (fIdx, field) in initial.account.enumerated() {
            draft["acctVal:\(fIdx)"] = field.value
        }
        for (idIdx, fields) in initial.identities.enumerated() {
            for (fIdx, field) in fields.enumerated() {
                draft["idVal:\(idIdx):\(fIdx)"] = field.value
            }
        }
        openSurface("emailEdit", keepDraft: true)
    }

    private func openEmailPasswordEditor(index: Int) {
        guard store.entries.indices.contains(index),
              store.isRevealed(store.entries[index]),
              let initial = try? SharedEmailEntryAdapter.passwordInput(store.entries[index]) else { return }
        editorIndex = index
        openedFields = store.entries[index].compact()
        openedGeneration = store.generation
        draft = ["identityCount": String(initial.outgoing.count)]
        openSurface("emailPasswordEdit", keepDraft: true)
    }

    private func openEmailSettingsEditor(index: Int) {
        guard store.entries.indices.contains(index),
              store.isRevealed(store.entries[index]),
              let initial = try? SharedEmailEntryAdapter.settingsInput(store.entries[index]) else { return }
        editorIndex = index
        openedFields = store.entries[index].compact()
        openedGeneration = store.generation
        draft = [
            "accountName": initial.accountName ?? "",
            "protocol": String(initial.protocolMode),
            "inHost": initial.incoming.host,
            "inPort": initial.incoming.port,
            "inEnc": String(initial.incoming.encryption),
            "inUser": initial.incoming.username,
            "inAuth": initial.incoming.authentication ?? "0",
            "identityCount": String(initial.outgoing.count),
            "removableIndices": initial.removableIdentities.sorted().map(String.init).joined(separator: ",")
        ]
        for (idx, conn) in initial.outgoing.enumerated() {
            draft["outHost:\(idx)"] = conn.host
            draft["outPort:\(idx)"] = conn.port
            draft["outEnc:\(idx)"] = String(conn.encryption)
            draft["outUser:\(idx)"] = conn.username
            draft["outAuth:\(idx)"] = conn.authentication ?? "0"
        }
        if let senders = initial.identities {
            for (idx, sender) in senders.enumerated() {
                draft["outName:\(idx)"] = sender.name
                draft["outAddr:\(idx)"] = sender.address
            }
        }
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
        draft = [
            "issuer": entry.issuer,
            "label": entry.label,
            "tags": entry.tags.joined(separator: "\n"),
            "thumbnail": entry.thumbnail,
            "archiveMode": isArchive ? "true" : "false",
            "customColumnsMode": (!isArchive && !commonEdit) ? "true" : "false",
            "archiveSizeBytes": String(entry.passwordArchiveBytes?.count ?? 0),
            "url": (try? entry.passwordFields().value(PasswordCsvExport.fieldURL)) ?? "",
            "username": (try? entry.passwordFields().value(PasswordCsvExport.fieldUsername)) ?? "",
            "password": ""
        ]
        if !isArchive, let fields = try? entry.passwordFields() {
            let coreNames: Set<String> = ["url", "username", "password"]
            let pwNames: Set<String> = ["password", "pass", "login_password", "passphrase", "pwd", "secret"]
            var extraIdx = 0
            for item in fields.items {
                let norm = item.name.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
                if commonEdit && coreNames.contains(norm) { continue }
                let secret = !commonEdit && pwNames.contains(norm)
                draft["pwColVal:\(extraIdx)"] = secret ? "" : item.value
                extraIdx += 1
            }
        }
        openSurface("passwordEdit:\(index)", keepDraft: true)
    }

    private func openPasswordCreator() {
        editorIndex = nil
        passwordEditIndex = nil
        openedFields = nil
        openedGeneration = nil
        draft = [
            "issuer": "",
            "url": "",
            "username": "",
            "password": "",
            "note": "",
            "tags": "",
            "thumbnail": ""
        ]
        openSurface("passwordCreate", keepDraft: true)
    }

    private func openEmailEditor(index: Int?) {
        editorIndex = index
        draft = [:]
        if let index, store.entries.indices.contains(index),
           let account = try? store.entries[index].emailAccount() {
            let entry = store.entries[index]
            openedFields = entry.compact()
            let primary = account.identities.first ?? [:]
            draft["name"] = account.account["name"]?.stringValue ?? ""
            draft["address"] = account.address
            draft["inHost"] = account.account["host"]?.stringValue ?? ""
            draft["inPort"] = String(account.account["port"]?.intValue ?? 993)
            draft["inEnc"] = String(account.account["encryption"]?.intValue ?? 0)
            draft["inProto"] = String(account.account["protocol"]?.intValue ?? 0)
            draft["inAuth"] = String(account.account["auth_type"]?.intValue ?? 1)
            draft["inUser"] = account.account["user"]?.stringValue ?? ""
            draft["inPass"] = ""
            draft["outHost"] = primary["host"]?.stringValue ?? ""
            draft["outPort"] = String(primary["port"]?.intValue ?? 465)
            draft["outEnc"] = String(primary["encryption"]?.intValue ?? 0)
            draft["outAuth"] = String(primary["auth_type"]?.intValue ?? 1)
            draft["outUser"] = primary["user"]?.stringValue ?? ""
            draft["outPass"] = ""
            draft["tags"] = entry.tags.joined(separator: ", ")
            draft["thumbnail"] = entry.thumbnail
        } else {
            draft["name"] = ""
            draft["address"] = ""
            draft["inHost"] = ""
            draft["inPort"] = "993"
            draft["inEnc"] = "0"
            draft["inProto"] = "0"
            draft["inAuth"] = "1"
            draft["inUser"] = ""
            draft["inPass"] = ""
            draft["outHost"] = ""
            draft["outPort"] = "465"
            draft["outEnc"] = "0"
            draft["outAuth"] = "1"
            draft["outUser"] = ""
            draft["outPass"] = ""
            draft["tags"] = ""
            draft["thumbnail"] = ""
        }
        openSurface("emailEditor", keepDraft: true)
    }

    private func openEditor(index: Int?, kind: EntryKind) {
        editorIndex = index
        editorKind = kind
        draft = [:]
        let entry = index.flatMap { store.entries.indices.contains($0) ? store.entries[$0] : nil }
        openedFields = entry?.compact()
        draft["type"] = kind.rawValue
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
        draft["digits"] = entry.map { String($0.digits) } ?? "6"
        draft["period"] = entry.map { String($0.period) } ?? "30"
        draft["counter"] = entry.map { String($0.counter) } ?? "0"
        draft["algorithm"] = entry?.algorithm.rawValue ?? "SHA1"
        draft["pin"] = entry?.pin ?? ""
        draft["tags"] = entry?.tags.joined(separator: ", ") ?? ""
        draft["thumbnail"] = entry?.thumbnail ?? ""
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
            return copyPasswordSelectSurface(at: position)
        }
        if key.hasPrefix("copySelect:") {
            let position = Int(String(key.dropFirst("copySelect:".count))) ?? -1
            return copySelectSurface(at: position)
        }
        if key == "linScpImport" {
            return controller.linScpImportSurface(keySelected: !linScpMasterKeyData.isEmpty)
        }
        if key == "linScpExport" {
            return controller.linScpExportSurface()
        }
        if key.hasPrefix("passwordEdit:") {
            let position = Int(String(key.dropFirst("passwordEdit:".count))) ?? -1
            return passwordEditSurface(at: position)
        }
        if key == "passwordCreate" {
            return operationSurfaces.passwordCreate(draft: draft, catalog: ThumbnailCatalog.names)
        }
        if key == "emailEditor" {
            return controller.emailAccountSurface(editing: editorIndex != nil, catalog: ThumbnailCatalog.names)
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
        case "usedTokensNotice":
            return preferenceSurfaces.tokenUsageNotice(dontShowAgain: draft["dontShowAgain"] == "true")
        case "searchIncludes":
            return controller.searchSurface(currentSelected: store.searchIncludes.map { $0.rawValue })
        case "sort":
            return preferenceSurfaces.sortEntries(selected: store.sortMode.rawValue)
        case "settings": return settingsSurfaces.settings(state: settingsSnapshot())
        case "backups": return settingsSurfaces.backups(appendDateTime: store.backupAppendDateTime, message: store.message ?? "")
        case "automaticBackup":
            return controller.automaticBackupSurface(state: automaticBackupState())
        case "hardwareSeedCopy":
            var rows = [row("hardwareSeedInfo", "Export an OTP seed to a security key", kind: "info",
                detail: "The seed leaves this vault and is stored on the connected key. No existing ID is overwritten. This does not remove the vault entry. HOTP copies start at the vault counter but will advance independently; avoid using both copies.")]
            if let index = hardwareCopyIndex, store.entries.indices.contains(index) {
                let entry = store.entries[index]
                rows += [row("hardwareSeedSelected", "Selected account", value: hardwareCopyName(entry), kind: "info"),
                    row("hardwareSeedPassword", "OATH password (not FIDO PIN)", value: draft["hardwareSeedPassword"] ?? "", kind: "secure", enabled: !hardwareBusy),
                    row("hardwareSeedTouch", "Require touch for codes", value: draft["hardwareSeedTouch"] ?? "true", kind: "toggle", checked: draft["hardwareSeedTouch"] != "false", enabled: !hardwareBusy),
                    row("hardwareSeedConsent", "I authorize exporting this account's seed to the connected key", value: draft["hardwareSeedConsent"] ?? "false", kind: "toggle", checked: draft["hardwareSeedConsent"] == "true", enabled: !hardwareBusy),
                    row("hardwareSeedNFC", "Copy seed using NFC", enabled: !hardwareBusy && HardwareNativeOperation.supportsNFC),
                    row("hardwareSeedUSB", "Copy seed using USB-C", enabled: !hardwareBusy && HardwareNativeOperation.supportsUSBC)]
            } else {
                // Same shape as the vault frame above: a multi-line closure that returns nil where it
                // skips an entry has to say what it returns, or Swift infers a non-optional result.
                rows += store.entries.enumerated().compactMap { index, entry -> PortableRow? in
                    guard let kind = entry.kind,
                          OathCopyPolicy().names(kind: kind.rawValue, digits: Int32(entry.digits),
                      period: Int64(entry.period), counter: entry.counter, issuer: entry.issuer, account: entry.label) != nil else { return nil }
                    return row("hardwareSeedSelect:\(index)", hardwareCopyName(entry))
                }
                if rows.count == 1 { rows.append(row("hardwareSeedEmpty", "No compatible TOTP/HOTP accounts in this vault.", kind: "info")) }
            }
            return surface(key: key, title: "Copy account to security key", sections: [PortableSection(title: "", rows: rows)],
                confirmLabel: "Done", dismissLabel: "Close / cancel", showConfirm: false,
                message: hardwareBusy ? "Copying to key… Cancellation cannot undo a completed write." : hardwareTransportStatus + hardwareMessage)
        case "hardwareEnroll":
            return surface(key: key, title: "Enroll hardware vault unlock", sections: [PortableSection(title: "", rows: [
                row("hardwareEnrollInfo", "Creates a FIDO2 PRF credential and replaces this vault's local unlock record.", kind: "info",
                    detail: "Keep the vault password and a verified backup. Old copied records are not revoked. Failed/cancelled enrollment may leave a credential on the key. Requires user verification; FIDO PIN is not the OATH password."),
                row("hardwareFidoPIN", "FIDO PIN (optional for built-in UV)", value: draft["hardwareFidoPIN"] ?? "", kind: "secure", enabled: !hardwareBusy),
                row("hardwareEnrollNFC", "Enroll using NFC", enabled: !hardwareBusy && HardwareNativeOperation.supportsNFC),
                row("hardwareEnrollUSB", "Enroll using USB-C", enabled: !hardwareBusy && HardwareNativeOperation.supportsUSBC)] )],
                confirmLabel: "Done", dismissLabel: "Close / cancel", showConfirm: false,
                message: hardwareBusy ? "Waiting for key and user verification…" : hardwareTransportStatus + hardwareMessage)
        case "hardwareRemove":
            return surface(key: key, title: "Remove local hardware unlock?", sections: [PortableSection(title: "", rows: [
                row("hardwareRemoveInfo", "Only removes the unlock record on this device. Does not reset the key, delete OATH/FIDO credentials, revoke copied records, or change the vault password.", kind: "info"),
                row("hardwareRemoveConfirm", "Remove local record")])], confirmLabel: "Done", dismissLabel: "Cancel", showConfirm: false,
                message: hardwareMessage)
        case "hardwareOath":
            var rows = [
                row("hardwareInfo", "OATH accounts on your security key", kind: "info", detail: "Read accounts, then explicitly calculate one code. HOTP advances the key counter and requires consent. Deleting an account requires typed confirmation and OATH password re-entry. No seed export or key reset; vault unchanged."),
                row("hardwarePassword", "OATH password (if set, enter for each operation)", value: draft["hardwarePassword"] ?? "", kind: "secure", enabled: !hardwareBusy),
                row("hardwareCounterConsent", "Allow one HOTP calculation to advance the key counter", value: draft["hardwareCounterConsent"] ?? "false", kind: "toggle", checked: draft["hardwareCounterConsent"] == "true", enabled: !hardwareBusy),
                row("hardwareNFC", "Read with NFC", enabled: !hardwareBusy && HardwareNativeOperation.supportsNFC),
                row("hardwareUSB", "Read with USB-C", enabled: !hardwareBusy && HardwareNativeOperation.supportsUSBC)]
            rows += hardwareAccounts.enumerated().map { index, account in
                row("hardwareCalculate:\(index)", "Calculate: \(account.label)",
                    enabled: !hardwareBusy, detail: account.counterBased ? "HOTP — advances the key counter" : "Time-based code; may require touch")
            }
            rows += hardwareAccounts.enumerated().map { index, account in
                row("hardwareDeleteSelect:\(index)", "Delete from key: \(account.label)", enabled: !hardwareBusy)
            }
            rows += hardwareAccounts.enumerated().map { index, account in
                row("hardwareRenameSelect:\(index)", "Rename on key: \(account.label)", enabled: !hardwareBusy && account.canRename,
                    detail: account.canRename ? "Requires OATH rename support (YubiKey 5.3 or later)" : "Noncanonical hardware ID cannot safely use this SDK rename API")
            }
            if let selected = draft["hardwareRenameIndex"].flatMap(Int.init), hardwareAccounts.indices.contains(selected) {
                rows.append(row("hardwareRenameWarning", "Rename \(hardwareAccounts[selected].label) on the key only. Enter full new names; blank issuer removes it. Vault, seed, period and counter unchanged. Existing IDs are refused, never overwritten. A started command may finish after cancellation.", kind: "info"))
                rows.append(row("hardwareRenameIssuer", "New issuer (optional)", value: draft["hardwareRenameIssuer"] ?? "", kind: "text", enabled: !hardwareBusy))
                rows.append(row("hardwareRenameName", "New account name", value: draft["hardwareRenameName"] ?? "", kind: "text", enabled: !hardwareBusy))
                rows.append(row("hardwareRenameConfirmation", "Type RENAME to confirm this account", value: draft["hardwareRenameConfirmation"] ?? "", kind: "text", enabled: !hardwareBusy))
                rows.append(row("hardwareRenameConfirm", "Rename selected account on key", enabled: !hardwareBusy && draft["hardwareRenameConfirmation"] == "RENAME"))
            }
            if let selected = draft["hardwareDeleteIndex"].flatMap(Int.init), hardwareAccounts.indices.contains(selected) {
                rows.append(row("hardwareDeleteWarning", "Permanently delete \(hardwareAccounts[selected].label) from this key? This cannot be undone. Vault unchanged.", kind: "info"))
                rows.append(row("hardwareDeleteConfirmation", "Type DELETE to confirm this account", value: draft["hardwareDeleteConfirmation"] ?? "", kind: "text", enabled: !hardwareBusy))
                rows.append(row("hardwareDeleteConfirm", "Permanently delete selected account", enabled: !hardwareBusy && draft["hardwareDeleteConfirmation"] == "DELETE"))
            }
            if let code = hardwareCode, let expires = hardwareCodeExpiry, expires > Date() {
                rows.append(row("hardwareCode", "Code", value: code, kind: "info"))
                rows.append(row("hardwareCopy", "Copy code", enabled: !hardwareBusy))
            }
            return surface(key: key, title: "Security-key OATH accounts", sections: [PortableSection(title: "", rows: rows)],
                confirmLabel: "Done", dismissLabel: "Close", showConfirm: false,
                message: hardwareBusy ? "Waiting for security key… Close to cancel." : hardwareTransportStatus + hardwareMessage)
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
                cameraSupported: true, migrationNotice: store.openMigrationImport?.message)
        case "prefsExportConfirm":
            return surface(key: key, title: "Export preferences", sections: [],
                confirmLabel: "Choose destination", dismissLabel: "Cancel")
        case "prefsConfirm":
            var rows = [row("info", "The vault, its password and its accounts are never included.", kind: "info")]
            var errorMessage = ""
            do {
                let preview = try SharedPreferences.inspect(pendingImport)
                rows.append(row("count", "Settings", value: String(preview.applied), kind: "info"))
                rows.append(row("skipped", "Skipped", value: String(preview.unknownKeys.count + preview.refusedKeys.count), kind: "info"))
            } catch PreferencesExport.PreferencesError.wrongPlatform(let source, _) {
                errorMessage = "That preferences file was exported from \(source) and cannot be imported on iOS."
            } catch {
                errorMessage = "That file is not an OfflineOTP preferences file this version can read."
            }
            return surface(key: key, title: "Import preferences?",
                sections: [PortableSection(title: "Portable iOS display, sort order and auto-lock settings.", rows: rows)],
                confirmLabel: "Apply", dismissLabel: "Cancel", message: errorMessage)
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
        case "tagEdit":
            return controller.tagsSurface(entryTags: store.entries.map { $0.tags })
        case "qr", "qrFromEdit": return qrSurface(key: key)
        case "fairEmailExportSelect", "thunderbirdExportSelect":
            return controller.emailExportSurface()
        case "thunderbirdConfirm":
            return operationSurfaces.thunderbirdImport(previewCount: draft["previewCount"])
        case "passwordExport":
            let plan = store.passwordExportPlan()
            var rows: [PortableRow] = [
                row("foreign", "Foreign", value: String(plan.foreignPasswords), kind: "info"),
                row("archives", "Archives", value: String(plan.archives), kind: "info")
            ]
            for (idx, group) in plan.groups.enumerated() {
                rows.append(row("pwGroup:\(idx)",
                    "Group \(idx + 1): \(group.dialect.browserName) — \(group.indices.count) records"))
            }
            return surface(key: key, title: "Export browser passwords (plaintext)",
                sections: [PortableSection(title: "", rows: rows)],
                confirmLabel: "Export", dismissLabel: "Cancel", showConfirm: false)
        case "thumbnailEdit":
            let current = editorIndex.flatMap { store.entries.indices.contains($0) ? store.entries[$0].thumbnail : nil } ?? ""
            let resolvedDefault = editorIndex.flatMap {
                store.entries.indices.contains($0) ? ThumbnailCatalog.resolveName(store.entries[$0].issuer) : nil
            } ?? ThumbnailCatalog.defaultName
            return controller.artworkSurface(selected: current, defaultName: resolvedDefault, catalog: ThumbnailCatalog.names)
        case "archiveExport":
            let rows = store.entries.enumerated().compactMap { idx, entry -> PortableRow? in
                guard entry.kind == .passwordArchive else { return nil }
                let label = AccountName.shared.named(issuer: entry.issuer, account: entry.label,
                                                     unnamed: "Password archive")
                return row("archiveExportSelect:\(idx)", label)
            }
            return surface(key: key, title: "Export password archive",
                sections: [PortableSection(title: "", rows: rows)],
                confirmLabel: "Export", dismissLabel: "Cancel", showConfirm: false)
        case "storageLocation":
            return operationSurfaces.storage(directory: store.folderPath, vaultFile: VaultStore.vaultFilename,
                backupFile: VaultStore.backupFilename, preferencesFile: VaultStore.settingsFilename)
        default:
            return surface(key: key, title: "Action",
                sections: [PortableSection(title: "", rows: [])], confirmLabel: "Done",
                dismissLabel: "Close", showConfirm: false)
        }
    }

    private func surface(key: String, title: String, sections: [PortableSection],
                         confirmLabel: String = "Save", dismissLabel: String = "Cancel",
                         showConfirm: Bool = true, message: String = "",
                         busy: Bool = false) -> PortableSurfaceState {
        PortableSurfaceState(key: key, title: title, sections: sections, confirmLabel: confirmLabel,
                             dismissLabel: dismissLabel, showConfirm: showConfirm, message: message,
                             busy: busy)
    }

    /// Host copy for an entry that carries neither an issuer nor a label: the phone's
    /// `hardware_unnamed` resource and the desktop client's `DesktopHardwareCopy.UNNAMED`.
    private static let hardwareUnnamedAccount = "Unnamed account"

    /// The name a seed-export row offers: the shared rule the phone and the desktop client already
    /// use, which drops an issuer that repeats the label, removes the invisible characters a name from
    /// a key, a QR or an import can carry, and bounds the result — a Swift join showed such a name
    /// verbatim. `type` is the entry's own protocol token (`TOTP`, `HOTP`), never a translated
    /// string, because an HOTP copy advances its counter independently of the vault copy and the
    /// person is choosing between rows that may otherwise look alike.
    private func hardwareCopyName(_ entry: Entry) -> String {
        AccountName.shared.forCopy(issuer: entry.issuer, account: entry.label,
                                   type: entry.kind?.rawValue ?? "",
                                   unnamed: VaultCoordinator.hardwareUnnamedAccount)
    }

    private func row(_ key: String, _ title: String, value: String = "", kind: String = "button",
                     checked: Bool = false, enabled: Bool = true, detail: String = "") -> PortableRow {
        PortableRow(key: key, title: title, value: value, kind: kind, checked: checked,
                    enabled: enabled, detail: detail)
    }

    private func passwordEditSurface(at index: Int) -> PortableSurfaceState {
        guard store.entries.indices.contains(index) else {
            return surface(key: "passwordEdit:\(index)", title: "Edit password",
                sections: [], message: "This entry cannot be edited here.")
        }
        let entry = store.entries[index]
        let isArchive = entry.kind == .passwordArchive
        guard isArchive || entry.kind == .password else {
            return surface(key: "passwordEdit:\(index)", title: "Edit password",
                sections: [], message: "This entry cannot be edited here.")
        }
        let commonEdit = !isArchive && SharedPasswordEntryAdapter.supportsCommonEdit(entry)
        var rows: [PortableRow] = [
            row("issuer", "Issuer", value: draft["issuer"] ?? entry.issuer, kind: "text"),
            row("label", "Account", value: draft["label"] ?? entry.label, kind: "text"),
            row("tags", "Tags", value: draft["tags"] ?? entry.tags.joined(separator: "\n"), kind: "text"),
            row("thumbnail", "Artwork", value: draft["thumbnail"] ?? entry.thumbnail, kind: "info"),
            row("thumbnailCatalog", "Catalog", value: ThumbnailCatalog.names.joined(separator: ","), kind: "info"),
            row("archiveMode", "Archive", value: isArchive ? "true" : "false", kind: "info"),
            row("customColumnsMode", "Custom", value: (!isArchive && !commonEdit) ? "true" : "false", kind: "info"),
            row("archiveSizeBytes", "Archive size", value: String(entry.passwordArchiveBytes?.count ?? 0), kind: "info")
        ]
        if !isArchive, let fields = try? entry.passwordFields() {
            rows.append(row("url", "URL", value: draft["url"] ?? fields.value(PasswordCsvExport.fieldURL), kind: "text"))
            rows.append(row("username", "Username", value: draft["username"] ?? fields.value(PasswordCsvExport.fieldUsername), kind: "text"))
            rows.append(row("password", "New password (blank keeps the stored one)", value: draft["password"] ?? "", kind: "secure"))
            let coreNames: Set<String> = ["url", "username", "password"]
            let pwNames: Set<String> = ["password", "pass", "login_password", "passphrase", "pwd", "secret"]
            var extraIdx = 0
            for item in fields.items {
                let norm = item.name.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
                if commonEdit && coreNames.contains(norm) { continue }
                let secret = !commonEdit && pwNames.contains(norm)
                let kindTag = secret ? "SECRET" : "TEXT"
                rows.append(row("pwCol:\(extraIdx):\(kindTag):\(item.name)", item.name,
                                value: draft["pwColVal:\(extraIdx)"] ?? (secret ? "" : item.value),
                                kind: secret ? "secure" : "text"))
                extraIdx += 1
            }
        }
        return surface(key: "passwordEdit:\(index)", title: isArchive ? "Edit password archive" : "Edit password",
            sections: [PortableSection(title: "Notes, GUIDs, timestamps and other stored columns are kept as they are.", rows: rows)],
            confirmLabel: "Save", dismissLabel: "Cancel",
            message: controller.submitError)
    }

    private func emailEditSurface() -> PortableSurfaceState {
        guard let index = editorIndex, store.entries.indices.contains(index),
              let portable = try? SharedEmailEntryAdapter.portableEditInput(store.entries[index]) else {
            return surface(key: "emailEdit", title: "Edit email entry", sections: [],
                confirmLabel: "Save", dismissLabel: "Cancel", message: "The email entry changed. Close and reopen the editor.")
        }
        return controller.emailEditSurface(initial: portable, catalog: ThumbnailCatalog.names)
    }

    private func settingsSnapshot() -> VaultSettingsSnapshot {
        VaultSettingsSnapshot(biometricAvailable: store.biometry.isAvailable,
            biometricEnabled: store.biometricUnlockEnabled, biometricTitle: store.biometryTitle,
            inactivitySeconds: Int64(store.inactivityLockSeconds), cardLayout: store.cardLayout,
            searchFields: store.searchIncludes.map { $0.rawValue }, hideIssuer: store.hideIssuer,
            entryCount: Int32(store.entries.count), folderPath: store.folderPath,
            hardwareUnlockAvailable: store.hasHardwareUnlockRecord, message: store.message ?? "")
    }

    private func editorSurface() -> PortableSurfaceState {
        let kind = EntryKind(rawValue: draft["type"] ?? "") ?? editorKind
        var rows: [PortableRow] = [
            row("type", "Type", value: kind.rawValue, kind: "action"),
            row("issuer", "Issuer / title", value: draft["issuer"] ?? "", kind: "text"),
            row("label", "Account", value: draft["label"] ?? "", kind: "text"),
            row("hiddenLabel", "Password", value: draft["hiddenLabel"] ?? "", kind: "text")
        ]
        if kind == .sshKey {
            rows.append(row("publicKey", "Public key", value: draft["publicKey"] ?? "", kind: "text"))
            rows.append(row("privateKey", "Private key", value: draft["privateKey"] ?? "", kind: "secure"))
            rows.append(row("sshHost", "SSH host", value: draft["sshHost"] ?? "", kind: "text"))
            rows.append(row("sshPort", "SSH port", value: draft["sshPort"] ?? "", kind: "text"))
            rows.append(row("sshUsername", "SSH user name", value: draft["sshUsername"] ?? "", kind: "text"))
            rows.append(row("sshPassword", "SSH password", value: draft["sshPassword"] ?? "", kind: "secure"))
        } else {
            rows.append(row("secret", kind == .note ? "Note" : "Secret", value: draft["secret"] ?? "",
                            kind: kind == .note ? "text" : "secure"))
        }
        if kind != .note && kind != .sshKey {
            rows.append(row("digits", "Digits", value: draft["digits"] ?? "6", kind: "text"))
        }
        if kind == .totp || kind == .steam || kind == .hotp {
            rows.append(row(kind == .hotp ? "counter" : "period",
                            kind == .hotp ? "Counter" : "Period (seconds)",
                            value: kind == .hotp ? (draft["counter"] ?? "0") : (draft["period"] ?? "30"),
                            kind: "text"))
            rows.append(row("algorithm", "Algorithm", value: draft["algorithm"] ?? "SHA1", kind: "info"))
        }
        if kind == .motp {
            rows.append(row("pin", "PIN", value: draft["pin"] ?? "", kind: "text"))
        }
        rows.append(row("tags", "Tags (comma separated)", value: draft["tags"] ?? "", kind: "text"))
        rows.append(row("thumbnail", "Artwork", value: draft["thumbnail"] ?? "", kind: "info"))
        rows.append(row("thumbnailCatalog", "Artwork catalog",
                        value: ThumbnailCatalog.names.joined(separator: ","), kind: "info"))
        if let index = editorIndex {
            rows.append(row("canShowQr", "QR", value: store.otpUri(for: index) != nil ? "true" : "false", kind: "info"))
            if draft["showingQr"] == "true", let payload = store.otpUri(for: index), let matrix = qrMatrix(for: payload) {
                rows.append(row("showingQr", "Showing QR", value: "true", kind: "info"))
                rows.append(row("qrMatrixSize", "Size", value: String(matrix.size), kind: "info"))
                rows.append(row("qrMatrixBits", "Bits", value: matrix.bits, kind: "info"))
            }
        }
        return surface(key: "editor", title: editorIndex == nil ? "Add entry" : "Edit entry",
            sections: [PortableSection(title: "", rows: rows)], confirmLabel: "Save",
            dismissLabel: "Cancel", message: controller.submitError)
    }

    private func qrSurface(key: String = "qr") -> PortableSurfaceState {
        let payload = editorIndex.flatMap { store.otpUri(for: $0) } ?? ""
        var rows = [row("info", payload, kind: "info")]
        if let matrix = qrMatrix(for: payload) {
            rows.append(row("matrixSize", "Size", value: String(matrix.size), kind: "info"))
            rows.append(row("matrixBits", "Bits", value: matrix.bits, kind: "info"))
        }
        return surface(key: key, title: "QR code",
            sections: [PortableSection(title: "Link", rows: rows)],
            confirmLabel: "Done", dismissLabel: "Close", showConfirm: false)
    }

    private func qrMatrix(for payload: String) -> (size: Int, bits: String)? {
        guard !payload.isEmpty,
              let filter = CIFilter(name: "CIQRCodeGenerator") else { return nil }
        filter.setValue(Data(payload.utf8), forKey: "inputMessage")
        filter.setValue("M", forKey: "inputCorrectionLevel")
        guard let output = filter.outputImage else { return nil }
        let width = Int(output.extent.width)
        let height = Int(output.extent.height)
        guard width > 0, width == height, width <= 256 else { return nil }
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
        var chars = String()
        chars.reserveCapacity(width * height)
        for idx in 0..<(width * height) {
            chars.append(pixels[idx * 4] < 128 ? "1" : "0")
        }
        return (width, chars)
    }

    private func actionSurface(at index: Int) -> PortableSurfaceState {
        guard store.entries.indices.contains(index) else {
            return surface(key: "more:", title: "Entry", sections: [], confirmLabel: "Done",
                           dismissLabel: "Close", showConfirm: false)
        }
        let entry = store.entries[index]
        let revealed = store.isRevealed(entry)
        var rows: [PortableRow] = []
        if entry.kind?.isOtp == true {
            rows.append(row("copy:\(index)", "Copy token"))
        }
        if !entry.accountToCopy.isEmpty {
            rows.append(row("copyAccount:\(index)", "Copy account"))
        }
        if !entry.passwordChoicesToCopy.isEmpty {
            rows.append(row("copyEntryPassword:\(index)", "Copy password"))
        }
        rows.append(row("reveal:\(index)", "Reveal or hide"))
        if revealed {
            rows.append(row("edit:\(index)", "Edit entry"))
            rows.append(row("details:\(index)", "Details"))
        }
        rows.append(row("tags:\(index)", "Edit tags"))
        if entry.kind != .sshKey && entry.kind != .passwordArchive {
            rows.append(row("thumbnail:\(index)", "Change artwork…"))
        }
        if revealed, store.otpUri(for: index) != nil {
            rows.append(row("qr:\(index)", "Show QR code"))
        }
        if entry.kind == .hotp {
            rows.append(row("step:\(index)", "Advance counter"))
            if revealed {
                rows.append(row("counter:\(index)", "Set counter…"))
            }
        }
        if entry.kind == .motp {
            rows.append(row("pin:\(index)", "Set PIN…"))
        }
        if let note = entry.noteText, !note.isEmpty { rows.append(row("copyNote:\(index)", "Copy note")) }
        if let keys = try? entry.sshKeys() {
            if !keys.publicKey.isEmpty { rows.append(row("copyPublic:\(index)", "Copy public key")) }
            if !keys.privateKey.isEmpty { rows.append(row("copyPrivate:\(index)", "Copy private key")) }
        }
        if let sshPass = entry.sshConnection?.password, !sshPass.isEmpty {
            rows.append(row("copySshPassword:\(index)", "Copy SSH password"))
        }
        if entry.kind == .password, revealed,
           case .exportable(let dialect) = SharedPasswordEntryAdapter.support(entry) {
            rows.append(row("exportPasswordCsv:\(index)", "Export as \(dialect.browserName) CSV…"))
        }
        if entry.kind == .passwordArchive {
            rows.append(row("exportArchive:\(index)", "Export password file…"))
        }
        if entry.kind == .email, let account = try? entry.emailAccount() {
            if !(account.account["password"]?.stringValue ?? "").isEmpty {
                rows.append(row("copyImapPassword:\(index)", "Copy incoming password"))
            }
            if !(account.identities.first?["password"]?.stringValue ?? "").isEmpty {
                rows.append(row("copySmtpPassword:\(index)", "Copy outgoing password"))
            }
        }
        rows.append(row("delete:\(index)", "Delete entry"))
        return surface(key: "more:\(index)", title: "Entry actions",
            sections: [PortableSection(title: "", rows: rows)], confirmLabel: "Done",
            dismissLabel: "Close", showConfirm: false)
    }

    private func copyPasswordSelectSurface(at index: Int) -> PortableSurfaceState {
        guard store.entries.indices.contains(index) else {
            return surface(key: "copySelect:password:\(index)", title: "Choose password to copy", sections: [],
                           confirmLabel: "Done", dismissLabel: "Cancel", showConfirm: false)
        }
        let choices = store.entries[index].passwordChoicesToCopy
        let rows: [PortableRow] = choices.enumerated().map { choiceIdx, item in
            row("copyPasswordChoice:\(index):\(choiceIdx)", item.label)
        }
        return surface(key: "copySelect:password:\(index)", title: "Choose password to copy",
            sections: [PortableSection(title: "", rows: rows)], confirmLabel: "Done",
            dismissLabel: "Cancel", showConfirm: false)
    }

    private func copySelectSurface(at index: Int) -> PortableSurfaceState {
        guard store.entries.indices.contains(index) else {
            return surface(key: "copySelect:\(index)", title: "Choose field to copy", sections: [],
                           confirmLabel: "Done", dismissLabel: "Cancel", showConfirm: false)
        }
        let entry = store.entries[index]
        var rows: [PortableRow] = []
        switch entry.kind {
        case .sshKey:
            if let keys = try? entry.sshKeys() {
                if !keys.publicKey.isEmpty { rows.append(row("copyPublic:\(index)", "Public key")) }
                if !keys.privateKey.isEmpty { rows.append(row("copyPrivate:\(index)", "Private key")) }
            }
            if let sshPass = entry.sshConnection?.password, !sshPass.isEmpty {
                rows.append(row("copySshPassword:\(index)", "Connection password"))
            }
        case .password:
            if let fields = try? entry.passwordFields() {
                if !fields.value("password").isEmpty { rows.append(row("copyPassword:\(index)", "Password")) }
                if !fields.value(PasswordCsvExport.fieldUsername).isEmpty {
                    rows.append(row("copyUsername:\(index)", "Username"))
                }
            }
        case .email:
            if let account = try? entry.emailAccount() {
                if !(account.account["password"]?.stringValue ?? "").isEmpty {
                    rows.append(row("copyImapPassword:\(index)", "Incoming password"))
                }
                for (idIdx, identity) in account.identities.enumerated()
                    where !(identity["password"]?.stringValue ?? "").isEmpty {
                    if idIdx == 0 {
                        rows.append(row("copySmtpPassword:\(index)", "Outgoing password"))
                    } else {
                        rows.append(row("copySmtpPasswordIdx:\(index):\(idIdx)", "Outgoing #\(idIdx + 1) password"))
                    }
                }
            }
        default:
            break
        }
        return surface(key: "copySelect:\(index)", title: "Choose field to copy",
            sections: [PortableSection(title: "", rows: rows)], confirmLabel: "Done",
            dismissLabel: "Cancel", showConfirm: false)
    }

    private func detailsSurface(at index: Int) -> PortableSurfaceState {
        guard store.entries.indices.contains(index) else {
            return surface(key: "details:\(index)", title: "Details", sections: [],
                           confirmLabel: "Done", dismissLabel: "Close", showConfirm: false)
        }
        let entry = store.entries[index]
        var rows: [PortableRow] = []
        var fields: [(String, String)] = [
            ("Type", entry.kind?.rawValue ?? "ENTRY"), ("Issuer", entry.issuer), ("Account", entry.label)
        ]
        if store.isRevealed(entry) {
            fields.append(("Password", entry.hiddenLabel))
            if entry.kind == .totp || entry.kind == .hotp {
                fields.append(("Algorithm", entry.algorithm.rawValue))
            }
            if entry.kind?.isOtp == true {
                fields.append(("Digits", String(entry.digits)))
                if entry.kind == .hotp {
                    fields.append(("Counter", String(entry.counter)))
                } else {
                    fields.append(("Period", "\(entry.period) s"))
                }
            }
            if let note = entry.noteText { fields.append(("Note", note)) }
            if let connection = entry.sshConnection {
                fields.append(("Destination", connection.summary ?? ""))
            }
            if entry.kind == .passwordArchive, let bytes = entry.passwordArchiveBytes {
                fields.append(("Archive size", "\(bytes.count) bytes"))
            }
        }
        fields.append(("Tags", entry.tags.joined(separator: ", ")))
        for (name, value) in fields where !value.isEmpty {
            rows.append(row("info:\(name)", name, value: value, kind: "info"))
        }
        if entry.kind == .password, let material = try? entry.passwordFields() {
            if store.isRevealed(entry) {
                for (idx, item) in material.items.enumerated() where !item.value.isEmpty {
                    rows.append(row("pwField:\(idx)", item.name, value: item.value, kind: "info"))
                }
            }
            rows.append(row("copyPassword:\(index)", "Copy password", detail: "\(material.items.count) columns"))
            rows.append(row("copyUsername:\(index)", "Copy user name"))
        }
        if entry.kind == .email {
            let detailRows = SharedEmailEntryAdapter.details(entry, revealSecrets: emailSecretsVisible)
            for (idx, detail) in detailRows.enumerated() where !detail.value.isEmpty {
                rows.append(row("emailDetail:\(idx)", detail.label, value: detail.value, kind: "info"))
            }
            rows.append(row("toggleEmailSecrets:\(index)",
                            emailSecretsVisible ? "Hide passwords" : "Show passwords",
                            kind: "action"))
        }
        rows.append(row("edit:\(index)", "Edit entry"))
        rows.append(row("delete:\(index)", "Delete entry"))
        return surface(key: "details:\(index)", title: "Details",
            sections: [PortableSection(title: "", rows: rows)], confirmLabel: "Done",
            dismissLabel: "Close", showConfirm: false)
    }

    private func openDetails(at index: Int) {
        guard store.entries.indices.contains(index) else { return }
        emailSecretsVisible = false
        openSurface("details:\(index)")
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
        guard active, foreground, store.isUnlocked else { return "The vault is locked or backgrounded. Close and try again." }
        noteActivity()
        defer { if active { refresh() } }
        if key == "dismiss" {
            if surfaceKey == "qrFromEdit" {
                openSurface("editor", keepDraft: true)
                return nil
            }
            closeSurface()
            return nil
        }
        if key == "confirm" {
            // A dialog opened in one session must never apply to a later one. Flow-specific
            // surfaces keep their own epoch when they stage files or candidate lists.
            if let epoch = surfaceEpoch,
               ["passwordChange", "autoLock", "prefsExportConfirm", "prefsConfirm", "restore", "backupExportDialog",
                "editor", "passwordCreate", "emailEditor", "emailEdit", "emailPasswordEdit", "emailSettingsEdit",
                "delete", "tagEdit", "pinEdit", "counterEdit",
                "biometricEnable", "uriImport", "fairEmailImport",
                "fairEmailExportSelect", "thunderbirdExportSelect", "thunderbirdConfirm",
                "cardLayout", "searchIncludes", "passwordImportChoice", "thumbnailEdit"].contains(surfaceKey),
               store.generation != epoch {
                closeSurface()
                return "The vault session changed. Close and reopen this dialog."
            }
            return confirmSurface()
        }
        if key.hasPrefix("sort:") {
            let raw = String(key.dropFirst("sort:".count))
            if let mode = SortMode(rawValue: raw) {
                applySortMode(mode, announce: true)
            }
            return nil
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
        case "tagEdit":
            let selectedIndex = editorIndex ?? -1
            let entryMatches = store.entries.indices.contains(selectedIndex)
                && (openedFields == nil || store.entries[selectedIndex].compact() == openedFields)
            guard let request = controller.beginTags(entryIndex: Int64(selectedIndex), entryMatches: entryMatches,
                    sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked) else {
                return controller.submitError.isEmpty ? nil : controller.submitError
            }
            presentation.updateSurface(state: controller.tagsSurface(entryTags: store.entries.map { $0.tags }))
            let saved = store.setTags(at: Int(request.entryIndex), tags: request.tags)
            let completion = controller.completeTags(request: request, saved: saved, safeError: store.message,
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
                catalog: ThumbnailCatalog.names, sessionGeneration: Int64(store.generation),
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
            guard let request = controller.beginAutoLock(currentRelock: store.relockOnBackground,
                    sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked) else {
                return controller.submitError.isEmpty ? nil : controller.submitError
            }
            presentation.updateSurface(state: controller.autoLockSurface(
                currentSeconds: Int64(store.inactivityLockSeconds), currentRelock: store.relockOnBackground))
            let outcome: String
            do {
                try store.saveAutoLockSettings(seconds: Int(request.seconds), relockOnBackground: request.relockOnBackground)
                outcome = "saved"
            } catch VaultCryptoError.invalidParameters {
                outcome = "invalid"
            } catch {
                outcome = "failed"
            }
            let completion = controller.completeAutoLock(request: request, outcome: outcome,
                sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked)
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
        case "linScpImport":
            return submitLinScpImport()
        case "linScpExport":
            return exportLinScpSelection()
        case "fairEmailExportSelect", "thunderbirdExportSelect":
            return submitEmailExport()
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
        case "restore":
            return submitRestore()
        case "cardLayout", "searchIncludes", "usedTokensNotice":
            return submitPreferences()
        case "passwordImportChoice":
            return submitFileImport()
        default: closeSurface(); return nil
        }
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
        guard let request = controller.beginPreferences(sessionGeneration: Int64(store.generation),
                authorized: active && foreground && store.isUnlocked, hasImportData: !pendingImport.isEmpty) else {
            return controller.submitError.isEmpty ? nil : controller.submitError
        }
        presentation.updateSurface(state: surfaceState(surfaceKey))
        var exported: Data?
        var importedCount: Int64 = 0
        let outcome: String
        do {
            switch request.operation {
            case "cardLayout": try store.saveCardDisplaySettings(request.values)
            case "searchIncludes":
                store.setSearchIncludes(Set(request.selection.compactMap { SearchInclude(rawValue: $0) }))
            case "usedTokensNotice":
                if request.rememberNotice { store.setUsedTokensDialogShown(true) }
            case "prefsExportConfirm": exported = try SharedPreferences.export(store.preferencesPort).bytes
            case "prefsConfirm":
                let result = try SharedPreferences.apply(pendingImport, into: store.preferencesPort)
                importedCount = Int64(result.applied)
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
        let completion = controller.completePreferences(request: request, outcome: outcome, importedCount: importedCount,
            sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked)
        guard completion.accepted else { return nil }
        if completion.refreshDisplay {
            store.reloadInactivityLock()
            presentation.updateCardLayout(layout: store.cardLayout)
        }
        if completion.clearImport { pendingImport = Data() }
        if completion.offerExport, let exported { onExport(exported, request.exportFilename) }
        if !completion.message.isEmpty, completion.closeSurface { message(completion.message) }
        if completion.closeSurface { closeSurface(); return nil }
        return completion.message
    }

    private func readLinScpImport() -> String? {
        guard let request = controller.beginLinScpRead(hasFile: !linScpPendingData.isEmpty, keyByteCount: Int64(linScpMasterKeyData.count),
            sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked) else {
            linScpCandidates = []
            return controller.submitError.isEmpty ? nil : controller.submitError
        }
        linScpCandidates = []
        presentation.updateSurface(state: controller.linScpImportSurface(keySelected: !linScpMasterKeyData.isEmpty))
        var candidates: [Entry] = []
        var decoded = false
        if let password = request.takePassword(), active && foreground && store.isUnlocked && request.authority == Int64(store.generation) {
            let typedPassword = password.isEmpty ? nil : password
            let masterKey: Data? = SharedLinScp.needsSessionMasterKey(linScpPendingData)
                ? (!linScpMasterKeyData.isEmpty ? linScpMasterKeyData : typedPassword.map { Data($0.utf8) }) : nil
            do {
                candidates = try SharedLinScp.importData(linScpPendingData, password: typedPassword, masterKeyData: masterKey)
                decoded = true
            } catch { /* Common controller publishes a sanitized decode error. */ }
        }
        let completion = controller.completeLinScpRead(request: request, candidates: candidates.enumerated().map {
            PortableInterchangeCandidate(index: Int32($0.offset), kind: $0.element.kind?.rawValue ?? "", label: $0.element.label)
        }, decoded: decoded, sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked)
        guard completion.accepted else { return nil }
        if completion.message.isEmpty { linScpCandidates = candidates }
        return completion.message.isEmpty ? nil : completion.message
    }

    private func submitLinScpImport() -> String? {
        guard let request = controller.beginLinScpImport(candidateCount: Int64(linScpCandidates.count),
            sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked) else {
            return controller.submitError.isEmpty ? nil : controller.submitError
        }
        presentation.updateSurface(state: controller.linScpImportSurface(keySelected: !linScpMasterKeyData.isEmpty))
        let indices = request.indices.compactMap { Int($0) }
        var plan: RestorePlan?
        if active && foreground && store.isUnlocked && request.authority == Int64(store.generation) &&
            indices.count == request.indices.count && indices.allSatisfy({ linScpCandidates.indices.contains($0) }) {
            plan = store.importLinScpSelection(indices.map { linScpCandidates[$0] })
        }
        let completion = controller.completeLinScpImport(request: request, saved: plan != nil, addedCount: Int64(plan?.added ?? -1),
            safeError: store.message, sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked)
        guard completion.accepted else { return nil }
        if completion.closeSurface {
            linScpCandidates = []
            linScpPendingData = Data()
            linScpMasterKeyData = Data()
            closeSurface()
            message(completion.message)
            return nil
        }
        return completion.message
    }

    private func exportLinScpSelection() -> String? {
        let eligible = store.entries.indices.filter { store.entries[$0].kind == .sshKey || store.entries[$0].kind == .password }.map(String.init)
        guard let request = controller.beginLinScpExport(currentRevision: Int64(store.persistedRevision), eligibleIndices: eligible,
            sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked) else {
            return controller.submitError.isEmpty ? nil : controller.submitError
        }
        presentation.updateSurface(state: controller.linScpExportSurface())
        let indices = request.indices.compactMap { Int($0) }
        var result: VaultStore.ExportedBackup?
        if let password = request.takePassword(), active && foreground && store.isUnlocked &&
            request.authority == Int64(store.generation) && request.revision == Int64(store.persistedRevision) &&
            indices.count == request.indices.count && indices.allSatisfy({ store.entries.indices.contains($0) && eligible.contains(String($0)) }) {
            result = store.exportLinScpVault(password: password, selected: indices.map { store.entries[$0] }, plainText: request.plainText)
        }
        let completion = controller.completeLinScpExport(request: request, generated: result != nil, safeError: store.message,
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
                    username: fields["username"] ?? "", password: fields["password"] ?? "", note: fields["note"] ?? "",
                    tags: request.tags, thumbnail: request.thumbnail)
            } else {
                guard let entry else { throw EntryError.invalidParameters }
                let replacement = try SharedPasswordEntryAdapter.edit(entry, draft: fields,
                    tags: request.tags, thumbnail: request.thumbnail)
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
                saved = store.addEmailAccount(account, tags: request.tags, thumbnail: request.thumbnail)
            } else {
                guard let entry else { throw EntryError.invalidParameters }
                let account = try SharedEmailEntryAdapter.manualAccount(existing: entry, draft: fields)
                var built = try SharedEntryDraftAdapter.email(account: account, tags: request.tags)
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
        presentation.updateSurface(state: controller.emailExportSurface())
        let indices = request.indices.compactMap { Int($0) }
        var backup: VaultStore.ExportedBackup?
        if active && foreground && store.isUnlocked && Int64(store.generation) == request.authority &&
                Int64(store.persistedRevision) == request.revision && indices.count == request.indices.count &&
                indices.allSatisfy({ store.entries.indices.contains($0) }) {
            let selected = indices.map { store.entries[$0] }
            backup = request.operation == "fairEmailExportSelect" ? store.exportFairEmailBackup(selected: selected)
                : store.exportThunderbirdBackup(selected: selected)
        }
        let completion = controller.completeEmailExport(request: request, generated: backup != nil, safeError: store.message,
            currentRevision: Int64(store.persistedRevision), sessionGeneration: Int64(store.generation),
            authorized: active && foreground && store.isUnlocked)
        guard completion.accepted else { return nil }
        if completion.closeSurface, let backup {
            onExport(backup.data, backup.name)
            closeSurface()
            return nil
        }
        return completion.message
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
                format: request.format, andOtpVariant: request.variant)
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
        let plan = store.restore(encrypted: pendingImport, replace: request.replace, format: request.format, andOtpVariant: request.variant)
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
            let built = try SharedEntryDraftAdapter.submit(existing: entry, kind: request.kind, fields: fields,
                tags: request.tags, thumbnail: request.thumbnail)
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
        let index = parts.count > 1 ? Int(parts[1]) : (editorIndex ?? passwordEditIndex)
        if command == "linScpExportSelect", let index {
            _ = controller.toggleLinScpExport(index: Int64(index))
            return nil
        }
        if command == "copyPasswordChoice", parts.count > 1 {
            let subparts = parts[1].split(separator: ":").compactMap { Int($0) }
            guard subparts.count == 2,
                  store.entries.indices.contains(subparts[0]) else {
                return "The entry changed."
            }
            let choices = store.entries[subparts[0]].passwordChoicesToCopy
            guard choices.indices.contains(subparts[1]) else {
                return "That password choice is no longer available."
            }
            let item = choices[subparts[1]]
            guard !item.secret.isEmpty else { return "This entry has no password to copy." }
            copySecret(item.secret, label: item.label, at: subparts[0])
            closeSurface()
            return nil
        }
        if command == "copyAccount", let index {
            guard store.entries.indices.contains(index) else { return "The entry changed." }
            copyAccount(at: index)
            closeSurface()
            return nil
        }
        if command == "copyEntryPassword", let index {
            guard store.entries.indices.contains(index) else { return "The entry changed." }
            let choices = store.entries[index].passwordChoicesToCopy
            guard !choices.isEmpty else { return "This entry has no password to copy." }
            if Set(choices.map(\.secret)).count == 1, let first = choices.first {
                copySecret(first.secret, label: "Password", at: index)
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
                return "The entry changed."
            }
            let secret = account.identities[subparts[1]]["password"]?.stringValue ?? ""
            guard !secret.isEmpty else { return "This identity has no outgoing password to copy." }
            copySecret(secret, label: "Outgoing #\(subparts[1] + 1) password", at: subparts[0])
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
            guard let archive = store.exportPasswordArchive(at: index) else {
                return store.message ?? "The password archive could not be exported."
            }
            onExport(archive.data, archive.name)
            closeSurface()
            return nil
        }
        if command == "exportPasswordCsv", let index {
            guard store.entries.indices.contains(index),
                  case .exportable(let dialect) = SharedPasswordEntryAdapter.support(store.entries[index]),
                  let exported = store.exportBrowserPasswordsCsvGroup(indices: [index], dialect: dialect) else {
                return store.message ?? "The browser password CSV could not be written."
            }
            onExport(exported.data, exported.name)
            closeSurface()
            return nil
        }
        if command == "pwGroup", let index {
            let plan = store.passwordExportPlan()
            guard plan.groups.indices.contains(index) else {
                return "The password export group changed. Reopen the export dialog."
            }
            let group = plan.groups[index]
            guard let exported = store.exportBrowserPasswordsCsvGroup(indices: group.indices, dialect: group.dialect) else {
                return store.message ?? "The browser password CSV could not be written."
            }
            onExport(exported.data, exported.name)
            closeSurface()
            return nil
        }
        if command == "passwordImportMode", parts.count > 1 {
            _ = controller.change(field: "passwordImportMode", value: String(parts[1]), active: active, hardwareBusy: hardwareBusy)
            return submitFileImport()
        }
        if command == "link", parts.count > 1 {
            let allowedIds = ["website", "releases", "changelog", "license", "source", "issues",
                              "author1", "author2", "originalAuthor", "originalApp", "contributors", "support"]
            guard allowedIds.contains(where: { AboutInfo.shared.url(id: $0) == parts[1] }),
                  let url = URL(string: parts[1]),
                  ["http", "https"].contains(url.scheme ?? "") else {
                return "Unsupported link."
            }
            onOpenLink(url)
            return nil
        }
        if command == "aboutLink", parts.count > 1,
           ["website", "issues"].contains(parts[1]),
           let url = URL(string: AboutInfo.shared.url(id: parts[1])),
           ["http", "https"].contains(url.scheme ?? "") {
            onOpenLink(url)
            return nil
        }
        switch command {
        case "about", "autoLock", "passwordChange", "settings", "backups", "uriImport", "storageLocation", "cardLayout", "searchIncludes":
            openSurface(command)
            return nil
        case "automaticBackup":
            openSurface("automaticBackup")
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
            hardwareWriter.cancel(); hardwareCopyIndex = nil; hardwareCopyFields = nil
            hardwareBusy = false; hardwareMessage = ""
            openSurface("hardwareSeedCopy")
            return nil
        case "hardwareSeedSelect":
            guard surfaceKey == "hardwareSeedCopy", !hardwareBusy, surfaceEpoch == store.generation,
                  let index = index, store.entries.indices.contains(index),
                  let kind = store.entries[index].kind,
                  OathCopyPolicy().names(kind: kind.rawValue, digits: Int32(store.entries[index].digits),
                      period: Int64(store.entries[index].period), counter: store.entries[index].counter, issuer: store.entries[index].issuer, account: store.entries[index].label) != nil else { return "Reopen account selection." }
            hardwareCopyIndex = index; hardwareCopyFields = store.entries[index].compact()
            draft["hardwareSeedConsent"] = "false"; draft["hardwareSeedTouch"] = "true"
            return nil
        case "hardwareSeedNFC", "hardwareSeedUSB":
            guard surfaceKey == "hardwareSeedCopy", !hardwareBusy, surfaceEpoch == store.generation,
                  let index = hardwareCopyIndex, store.entries.indices.contains(index),
                  store.entries[index].compact() == hardwareCopyFields else { return "The account changed. Reopen selection." }
            guard draft["hardwareSeedConsent"] == "true" else { return "Explicit seed-export authorization is required." }
            draft["hardwareSeedConsent"] = "false"
            let password = draft.removeValue(forKey: "hardwareSeedPassword") ?? ""
            let touch = draft["hardwareSeedTouch"] != "false"
            let generation = store.generation
            hardwareBusy = true; hardwareMessage = ""
            hardwareWriter.copy(store.entries[index], transport: command == "hardwareSeedNFC" ? .nfc : .usbC,
                password: password, requireTouch: touch) { [weak self] error in
                guard let self = self, self.active, self.store.isUnlocked, self.store.generation == generation,
                      self.surfaceKey == "hardwareSeedCopy" else { return }
                self.hardwareBusy = false
                self.hardwareMessage = error ?? "Account copied. The vault entry was not removed. Verify codes on the key; HOTP counters are independent."
                self.refresh()
            }
            return nil
        case "hardwareEnroll", "hardwareRemove":
            hardwareWriter.cancel(); hardwareCopyIndex = nil; hardwareCopyFields = nil; hardwareFido.cancel(); hardwareReader.cancel(); hardwareBusy = false; hardwareMessage = ""
            openSurface(command)
            return nil
        case "hardwareEnrollNFC", "hardwareEnrollUSB":
            guard surfaceKey == "hardwareEnroll", !hardwareBusy, surfaceEpoch == store.generation else { return "Reopen enrollment for this vault session." }
            let pin = draft.removeValue(forKey: "hardwareFidoPIN") ?? ""
            let generation = store.generation
            do {
                var ownedKey = try store.hardwareEnrollmentKey()
                defer { ownedKey.resetBytes(in: 0..<ownedKey.count) }
                hardwareBusy = true; hardwareMessage = ""
                hardwareFido.enroll(transport: command == "hardwareEnrollNFC" ? .nfc : .usbC, pin: pin, vaultKey: ownedKey) { [weak self] envelope, error in
                    guard let self = self, self.active, self.store.isUnlocked, self.store.generation == generation,
                          self.surfaceKey == "hardwareEnroll" else { return }
                    self.hardwareBusy = false
                    if let envelope = envelope {
                        do { try self.store.installHardwareUnlockEnvelope(envelope); self.hardwareMessage = "Hardware unlock enrolled. Keep your vault password. Lock and test the enrolled key." }
                        catch { self.hardwareMessage = "Key enrollment completed, but the local record could not be saved. Do not assume hardware unlock is enabled." }
                    } else { self.hardwareMessage = error ?? "Enrollment failed." }
                    self.refresh()
                }
            } catch { return "The vault key is unavailable. Unlock with its password and try again." }
            return nil
        case "hardwareRemoveConfirm":
            guard surfaceKey == "hardwareRemove", surfaceEpoch == store.generation else { return "Reopen this operation." }
            do { try store.removeHardwareUnlockEnvelope(); hardwareMessage = "Local unlock record removed. Use the vault password." }
            catch { return "Could not remove the local record. Do not assume hardware unlock was disabled." }
            return nil
        case "hardwareOath":
            hardwareWriter.cancel(); hardwareCopyIndex = nil; hardwareCopyFields = nil; hardwareFido.cancel(); hardwareReader.cancel(); hardwareBusy = false; hardwareAccounts = []; hardwareCode = nil; hardwareCodeExpiry = nil; hardwareMessage = ""
            openSurface("hardwareOath")
            return nil
        case "hardwareNFC", "hardwareUSB":
            return runHardware(command == "hardwareNFC" ? .nfc : .usbC)
        case "hardwareRenameSelect":
            guard surfaceKey == "hardwareOath", !hardwareBusy, let index = index,
                  hardwareAccounts.indices.contains(index), hardwareAccounts[index].canRename else { return "Read the key again." }
            draft.removeValue(forKey: "hardwareDeleteIndex")
            draft.removeValue(forKey: "hardwareDeleteConfirmation")
            clearHardwareRenameDraft()
            draft["hardwareRenameIndex"] = String(index)
            draft.removeValue(forKey: "hardwarePassword")
            hardwareCode = nil; hardwareCodeExpiry = nil
            return nil
        case "hardwareRenameConfirm":
            guard surfaceKey == "hardwareOath", !hardwareBusy,
                  draft["hardwareRenameConfirmation"] == "RENAME",
                  let selected = draft["hardwareRenameIndex"].flatMap(Int.init),
                  hardwareAccounts.indices.contains(selected) else { return "Select an account and type RENAME." }
            let issuer = draft["hardwareRenameIssuer"] ?? ""
            let name = draft["hardwareRenameName"] ?? ""
            guard hardwareAccounts[selected].permitsRename(issuer: issuer, account: name) else {
                return "Use an unambiguous account/issuer fitting the 64-byte hardware ID limit, including period prefix. No controls or colon in issuer."
            }
            return runHardware(hardwareTransport, account: hardwareAccounts[selected], rename: .init(issuer: issuer, account: name))
        case "hardwareDeleteSelect":
            guard surfaceKey == "hardwareOath", !hardwareBusy, let index = index,
                  hardwareAccounts.indices.contains(index) else { return "Read the key again." }
            clearHardwareRenameDraft()
            draft["hardwareDeleteIndex"] = String(index)
            draft.removeValue(forKey: "hardwareDeleteConfirmation")
            draft.removeValue(forKey: "hardwarePassword")
            hardwareCode = nil; hardwareCodeExpiry = nil
            return nil
        case "hardwareDeleteConfirm":
            guard surfaceKey == "hardwareOath", !hardwareBusy,
                  draft["hardwareDeleteConfirmation"] == "DELETE",
                  let selected = draft["hardwareDeleteIndex"].flatMap(Int.init),
                  hardwareAccounts.indices.contains(selected) else { return "Select an account and type DELETE." }
            return runHardware(hardwareTransport, account: hardwareAccounts[selected], deleteConfirmed: true)
        case "hardwareCalculate":
            guard let index = index, hardwareAccounts.indices.contains(index) else { return "Read the key again." }
            return runHardware(hardwareTransport, account: hardwareAccounts[index])
        case "hardwareCopy":
            guard surfaceKey == "hardwareOath", !hardwareBusy,
                  let code = hardwareCode, let expires = hardwareCodeExpiry, expires > Date() else { return "Code expired." }
            guard IosClipboard.shared.writeCodeUntil(code: code, expiresAtEpochSeconds: expires.timeIntervalSince1970) else { return "Code expired." }
            hardwareMessage = "Code copied. Clipboard clears automatically."
            return nil
        case "hideIssuer":
            store.setHideIssuer(!store.hideIssuer)
            message(store.hideIssuer ? "Issuer titles hidden while concealed." : "Issuer titles shown while concealed.")
            return nil
        case "backupTimestamp":
            store.setBackupAppendDateTime(!store.backupAppendDateTime)
            message(store.backupAppendDateTime ? "Backup filenames will include timestamps." : "Backup filenames will omit timestamps.")
            return nil
        case "passwordImportPreview":
            return previewFileImport()
        case "archiveExport":
            guard store.entries.contains(where: { $0.kind == .passwordArchive }) else {
                return "There are no stored password archives in this vault."
            }
            openSurface("archiveExport")
            return nil
        case "switchToManualEditor":
            openEditor(index: nil, kind: .totp)
            return nil
        case "switchToPasswordEditor":
            openPasswordCreator()
            return nil
        case "switchToEmailEditor":
            openEmailEditor(index: nil)
            return nil
        case "switchToUriImport":
            payloadImport.cancel()
            openSurface("uriImport")
            return nil
        case "type":
            let offerable = SharedEntryDraftAdapter.offerableKinds
            let current = EntryKind(rawValue: draft["type"] ?? "") ?? editorKind
            let next = offerable[((offerable.firstIndex(of: current) ?? 0) + 1) % offerable.count]
            draft["type"] = next.rawValue
            return nil
        case "emailCycleProto":
            let current = Int(draft["inProto"] ?? "0") ?? 0
            draft["inProto"] = current == 1 ? "0" : "1"
            return nil
        case "emailCycleInEnc":
            let current = Int(draft["inEnc"] ?? "0") ?? 0
            draft["inEnc"] = String((current + 1) % 3)
            return nil
        case "emailCycleOutEnc":
            let current = Int(draft["outEnc"] ?? "0") ?? 0
            draft["outEnc"] = String((current + 1) % 3)
            return nil
        case "toggleEmailSecrets":
            emailSecretsVisible.toggle()
            return nil
        case "prefsExport":
            openSurface("prefsExportConfirm")
            return nil
        case "biometric":
            if store.biometricUnlockEnabled { store.disableBiometricUnlock(); closeSurface() }
            else { openSurface("biometricEnable") }
            return nil
        case "aboutLink":
            return nil

        case "linScpImport":
            closeSurface(); onImport("linScp"); return nil
        case "linScpExport":
            guard store.entries.contains(where: { $0.kind == .sshKey || $0.kind == .password }) else {
                return "There are no SSH keys or password entries in this vault."
            }
            closeSurface()
            controller.openLinScpExport(candidates: store.entries.enumerated().map {
                PortableInterchangeCandidate(index: Int32($0.offset), kind: $0.element.kind?.rawValue ?? "", label: $0.element.label)
            }, revision: Int64(store.persistedRevision), generation: Int64(store.generation))
            presentation.updateSurface(state: controller.linScpExportSurface())
            return nil
        case "linScpKey":
            guard controller.acceptsLinScpSource(sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked) else { return nil }
            onImport("linScpKey")
            return nil
        case "linScpClearKey":
            guard controller.invalidateLinScpRead() else { return nil }
            linScpMasterKeyData = Data()
            linScpCandidates = []
            return nil
        case "linScpRead":
            return readLinScpImport()
        case "linScpPlain":
            _ = controller.change(field: "linScpPlain", value: draft["linScpPlain"] == "true" ? "false" : "true",
                active: active && foreground && store.isUnlocked, hardwareBusy: hardwareBusy)
            return nil
        case "restorePreview":
            return previewRestore()
        case "fairEmailPreview":
            return previewFileImport()
        case "qrCamera":
            if surfaceKey != "uriImport" {
                closeSurface()
            }
            onImport("qrCamera")
            return nil
        case "qrImageFromTools":
            payloadImport.cancel()
            openSurface("uriImport")
            onImport("qrImage")
            return nil
        case "qrImage":
            payloadImport.cancel()
            onImport("qrImage")
            return nil
        case "qrImageDiscard":
            payloadImport.cancel()
            return nil
        case "qrImageImport":
            return publishPayloadCompletion(payloadImport.submitImage(port: self, allowAdditional: draft["allowAdditional"] == "true"))
        case "backupImport", "csvImport", "importPasswordsCsv", "prefsImport",
             "fairEmailImport", "thunderbirdImport":
            // File selection stays native; the shared compose form asks for credentials.
            closeSurface()
            let kind: String
            switch command {
            case "prefsImport": kind = "preferences"
            case "importPasswordsCsv": kind = "passwordsCsv"
            case "fairEmailImport": kind = "fairEmail"
            case "thunderbirdImport": kind = "thunderbird"
            default: kind = "backup"
            }
            onImport(kind)
            return nil
        case "fairEmailExport":
            openEmailExport(operation: "fairEmailExportSelect")
            return nil
        case "thunderbirdExport":
            openEmailExport(operation: "thunderbirdExportSelect")
            return nil
        case "migrateVaultSnapshot":
            guard surfaceKey == "backupExportDialog" else { return "Open the backup form first." }
            let password = draft.removeValue(forKey: "migrationPassword") ?? ""
            guard let snapshot = store.migrateAndExportVaultSnapshot(password: password) else {
                return store.message ?? "Migration requires the current vault recovery password."
            }
            onExport(snapshot.data, snapshot.name)
            closeSurface()
            return nil
        case "vaultSnapshot":
            guard surfaceKey == "backupExportDialog", let snapshot = store.exportVaultSnapshot() else {
                return store.message ?? "Open the backup form and unlock the vault first."
            }
            draft.removeValue(forKey: "backupPassword"); draft.removeValue(forKey: "backupConfirm")
            onExport(snapshot.data, snapshot.name)
            closeSurface()
            return nil
        case "backupExport":
            draft = [:]
            openSurface("backupExportDialog", keepDraft: true)
            return nil
        case "csvExport":
            let plan = store.passwordExportPlan()
            if !plan.groups.isEmpty || plan.foreignPasswords > 0 || plan.archives > 0 {
                draft = [:]
                openSurface("passwordExport", keepDraft: true)
                return nil
            }
            guard let csv = store.exportBrowserPasswordsCsv() else {
                return store.message ?? "No browser passwords could be exported."
            }
            onExport(csv.data, "passwords.csv")
            closeSurface()
            return nil
        case "copy", "copyNote", "copyPublic", "copyPrivate", "copySshPassword",
             "copyPassword", "copyUsername", "copyImapPassword", "copySmtpPassword":
            guard let index, store.entries.indices.contains(index) else { return "The entry changed." }
            let entry = store.entries[index]
            if command == "copy" {
                copyCode(at: index)
                closeSurface()
                return nil
            }
            var secret = ""
            var label = "Value"
            switch command {
            case "copyNote": secret = entry.noteText ?? ""; label = "Note"
            case "copyPublic": secret = (try? entry.sshKeys().publicKey) ?? ""; label = "Public key"
            case "copyPrivate": secret = (try? entry.sshKeys().privateKey) ?? ""; label = "Private key"
            case "copySshPassword": secret = entry.sshConnection?.password ?? ""; label = "SSH password"
            case "copyImapPassword":
                secret = (try? entry.emailAccount().account["password"]?.stringValue) ?? ""
                label = "Incoming password"
            case "copySmtpPassword":
                secret = (try? entry.emailAccount().identities.first?["password"]?.stringValue) ?? ""
                label = "Outgoing password"
            case "copyPassword", "copyUsername":
                if let fields = try? entry.passwordFields() {
                    let wanted = command == "copyPassword" ? "password" : PasswordCsvExport.fieldUsername
                    secret = fields.items.first { $0.name.lowercased() == wanted.lowercased() }?.value ?? ""
                }
                label = command == "copyPassword" ? "Password" : "User name"
            default: break
            }
            guard !secret.isEmpty else { return "This entry has no \(label.lowercased()) to copy." }
            copySecret(secret, label: label, at: index)
            closeSurface()
            return nil
        case "reveal":
            guard let index else { return "The entry changed." }
            store.toggleReveal(at: index)
            closeSurface()
            return nil
        case "step":
            guard let index else { return "The entry changed." }
            if store.advanceCounter(at: index) { message("Counter stepped. Copy the new code.") }
            else { return store.message ?? "This entry has no counter." }
            closeSurface()
            return nil
        case "details":
            guard let index, store.entries.indices.contains(index),
                  store.isRevealed(store.entries[index]) else {
                return "The entry changed."
            }
            passwordEditIndex = nil
            openDetails(at: index)
            return nil
        case "tags":
            guard let index, store.entries.indices.contains(index) else { return "The entry changed." }
            passwordEditIndex = nil
            editorIndex = index
            openedFields = store.entries[index].compact()
            draft = ["tags": store.entries[index].tags.joined(separator: ", ")]
            openSurface("tagEdit", keepDraft: true)
            return nil
        case "thumbnail":
            guard let index, store.entries.indices.contains(index) else { return "The entry changed." }
            editorIndex = index
            openedFields = store.entries[index].compact()
            draft = ["thumbnail": store.entries[index].thumbnail]
            openSurface("thumbnailEdit", keepDraft: true)
            return nil
        case "pin":
            guard let index, store.entries.indices.contains(index),
                  store.entries[index].kind == .motp else { return "The entry changed." }
            editorIndex = index
            openedFields = store.entries[index].compact()
            draft = ["pin": store.entries[index].pin]
            openSurface("pinEdit", keepDraft: true)
            return nil
        case "counter":
            guard let index, store.entries.indices.contains(index),
                  store.entries[index].kind == .hotp else { return "The entry changed." }
            editorIndex = index
            openedFields = store.entries[index].compact()
            draft = ["counter": String(store.entries[index].counter)]
            openSurface("counterEdit", keepDraft: true)
            return nil
        case "qr":
            guard let index, store.otpUri(for: index) != nil else { return "This entry has no QR link." }
            editorIndex = index
            openSurface("qr", keepDraft: true)
            return nil
        case "qrFromEdit":
            guard let index = editorIndex, store.otpUri(for: index) != nil else { return "This entry has no QR link." }
            draft["showingQr"] = "true"
            return nil
        case "closeQrFromEdit":
            draft.removeValue(forKey: "showingQr")
            return nil
        case "edit":
            guard let index, store.entries.indices.contains(index) else { return "The entry changed." }
            openEntryEdit(at: index)
            return nil
        case "delete":
            guard let index, store.entries.indices.contains(index) else { return "The entry changed." }
            editorIndex = index
            openedFields = store.entries[index].compact()
            openSurface("delete", keepDraft: true)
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
        case .duplicateEntry, .rejected:
            return PortablePayloadImportReply(status: "failed", safeMessage: store.message)
        }
    }

    func confirmPayloadMigration(generation: Int64) -> PortablePayloadImportReply {
        guard active, foreground, store.isUnlocked, generation == Int64(store.generation) else {
            return PortablePayloadImportReply(status: "failed", safeMessage: nil)
        }
        let result = store.confirmPendingMigrationImport()
        switch result {
        case .imported: return PortablePayloadImportReply(status: "migration-imported", safeMessage: result.message)
        case .saveFailed, .locked: return PortablePayloadImportReply(status: "failed", safeMessage: result.message)
        }
    }

    func cancelPayloadMigration() { store.cancelMigrationImport() }

    private func publishPayloadCompletion(_ result: PortablePayloadImportCompletion) -> String? {
        guard result.accepted else { return result.message.isEmpty ? nil : result.message }
        if result.closeSurface {
            closeSurface()
            message(result.message)
            return nil
        }
        return result.message.isEmpty ? nil : result.message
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
        if let notice = publishPayloadCompletion(payloadImport.submit(port: self, text: text, allowAdditional: false)) {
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
        if kind == "linScpKey" {
            guard controller.acceptsLinScpSource(sessionGeneration: Int64(store.generation), authorized: active && foreground && store.isUnlocked),
                controller.invalidateLinScpRead() else { return }
            noteActivity()
            linScpCandidates = []
            linScpMasterKeyData = data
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
        if result.destination == "linScpImport" {
            linScpPendingData = pendingImport
            pendingImport = Data()
            linScpMasterKeyData = Data()
            linScpCandidates = []
            controller.openLinScpImport(generation: Int64(store.generation))
            presentation.updateSurface(state: controller.linScpImportSurface(keySelected: false))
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
                      let data = self.store.exportVaultSnapshot()?.data, data.count <= InputPolicy.maxDocumentBytes else { return nil }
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
        guard active, foreground, store.isUnlocked, surfaceKey == "automaticBackup", surfaceEpoch == store.generation,
              !controller.submitting, !automaticBackup.enabled, url.isFileURL else { return }
        automaticFolder = url
        refresh()
    }

    private var hardwareTransportStatus: String {
        let nfc = HardwareNativeOperation.supportsNFC ? "available" : "unavailable"
        let usb = HardwareNativeOperation.supportsUSBC ? "available" : "unavailable"
        return "NFC: \(nfc). USB-C smart-card: \(usb). Connected-key protocol support is checked separately. "
    }

    private func clearHardwareRenameDraft() {
        for key in ["hardwareRenameIndex", "hardwareRenameIssuer", "hardwareRenameName", "hardwareRenameConfirmation"] {
            draft.removeValue(forKey: key)
        }
    }

    private func runHardware(_ transport: HardwareOathReader.Transport, account: HardwareOathReader.Account? = nil, deleteConfirmed: Bool = false, rename: HardwareOathReader.Rename? = nil) -> String? {
        guard active, store.isUnlocked, surfaceKey == "hardwareOath", !hardwareBusy else { return nil }
        let consent = draft["hardwareCounterConsent"] == "true"
        guard rename != nil || deleteConfirmed || account?.counterBased != true || consent else { return "Allow counter advancement before calculating HOTP." }
        let password = draft.removeValue(forKey: "hardwarePassword") ?? ""
        draft.removeValue(forKey: "hardwareDeleteIndex")
        draft.removeValue(forKey: "hardwareDeleteConfirmation")
        clearHardwareRenameDraft()
        draft["hardwareCounterConsent"] = "false" // One operation, never sticky permission.
        let generation = store.generation
        hardwareTransport = transport
        hardwareBusy = true; hardwareCode = nil; hardwareCodeExpiry = nil; hardwareMessage = ""
        hardwareReader.start(transport, password: password, account: account, allowCounterAdvance: consent, deleteConfirmed: deleteConfirmed, rename: rename) { [weak self] result, error in
            guard let self = self, self.active, self.store.isUnlocked,
                self.store.generation == generation, self.surfaceKey == "hardwareOath" else { return }
            self.hardwareBusy = false
            if let result = result {
                self.hardwareAccounts = result.accounts
                self.hardwareCode = result.code; self.hardwareCodeExpiry = result.expires
            }
            if deleteConfirmed { self.hardwareAccounts = [] }
            if rename != nil { self.hardwareAccounts = [] }
            self.hardwareMessage = error ?? (rename != nil ? "Account renamed on key. Vault unchanged. Read accounts again before another operation." : deleteConfirmed ? "Account deleted from key. Vault unchanged. Read accounts again before another operation." : result?.accounts.isEmpty == true ? "No OATH accounts on this key." : "Ready. Codes are cleared on expiry or close.")
            self.refresh()
        }
        return nil
    }

    private func close() {
        automaticResume.cancel()
        closeSurface()
        nativeRequestID = UUID()
        active = false
        cardIdentities = [:]; displayedEntries = [:]
        automaticBackup.disable(); automaticFolder = nil
        hardwareWriter.cancel(); hardwareCopyIndex = nil; hardwareCopyFields = nil; hardwareFido.cancel(); hardwareReader.cancel(); hardwareBusy = false; hardwareAccounts = []; hardwareCode = nil; hardwareCodeExpiry = nil; hardwareMessage = ""
        backupChanges?.cancel(); backupChanges = nil
        sessionChanges?.cancel(); sessionChanges = nil
        draft = [:]
        timer?.invalidate()
        pendingImport = Data()
        payloadImport.cancel()
        linScpPendingData = Data()
        linScpMasterKeyData = Data()
        linScpCandidates = []
        presentation.close()
    }

    func invalidate() { close() }
}
