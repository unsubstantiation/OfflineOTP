package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.View.EntryListPresentation

/**
 * Everything a vault screen can ask its host to do.
 *
 * The screen never performs an action itself: copying, revealing, advancing an HOTP counter,
 * editing, changing the filter and locking are host decisions, because only the host owns the
 * session, the clipboard, the settings store and the persistence task. Callbacks take a
 * [VaultCardState] whose [VaultCardState.id] is the entry's stable list id, never a row position,
 * so a frame that arrives after a reorder, deletion or lock cannot act on a different account.
 */
class VaultActions(
    /** Copy the entry's current code; the host decides whether that is allowed. */
    val onCopyToken: (VaultCardState) -> Unit = {},
    /** Copy the entry's account/username even while concealed; null hides the button. */
    val onCopyAccount: ((VaultCardState) -> Unit)? = null,
    /** Copy the entry's password even while concealed; null hides the button. */
    val onCopyPassword: ((VaultCardState) -> Unit)? = null,
    /** Reveal or hide this row's protected content. */
    val onToggleReveal: (VaultCardState) -> Unit = {},
    /**
     * Advance an HOTP counter, then refresh the list. Null hides the action: a host that cannot
     * persist a counter yet must not offer a button that silently drops it.
     */
    val onNextCounter: ((VaultCardState) -> Unit)? = null,
    /**
     * Open the host's per-entry actions (edit, tags, thumbnail, delete, export). Null hides the
     * action, which is how a partially migrated host avoids advertising what it cannot do.
     */
    val onEntryActions: ((VaultCardState) -> Unit)? = null,
    /** Request a PIN for an mOTP account. Null hides the input action. */
    val onEnterPin: ((VaultCardState) -> Unit)? = null,
    /** Request confirmed deletion; null hides Delete for read-only hosts. */
    val onDelete: ((VaultCardState) -> Unit)? = null,
    val onTogglePrivacy: ((VaultCardState) -> Unit)? = null,
    val onCardTap: ((VaultCardState) -> Unit)? = null,
    val onCardDoubleTap: ((VaultCardState) -> Unit)? = null,
    val onEditCounter: ((VaultCardState) -> Unit)? = null,
    val onMoveUp: ((VaultCardState) -> Unit)? = null,
    val onMoveDown: ((VaultCardState) -> Unit)? = null,
    val onQueryChange: (String) -> Unit = {},
    val onSelectCategory: (EntryListPresentation.Category) -> Unit = {},
    val onToggleTag: (String) -> Unit = {},
    val onToggleUntagged: () -> Unit = {},
    val onCycleTagRule: (() -> Unit)? = null,
    val onClearFilters: () -> Unit = {},
    val onSelectSort: (Constants.SortMode) -> Unit = {},
    val onLock: () -> Unit = {},
    val onAddEntry: (() -> Unit)? = null,
    val onEditEntry: ((VaultCardState) -> Unit)? = null,
    val onConfigureAutoLock: (() -> Unit)? = null,
    val onExportEncrypted: (() -> Unit)? = null,
    val onRestoreEncrypted: (() -> Unit)? = null,
    val onImportUri: (() -> Unit)? = null,
    val onImportPasswords: (() -> Unit)? = null,
    val onImportEmail: (() -> Unit)? = null,
    val onImportThunderbird: (() -> Unit)? = null,
    val onViewEmailDetails: ((VaultCardState) -> Unit)? = null,
    val onConfigureLayout: (() -> Unit)? = null,
    val onConfigureSearchFields: (() -> Unit)? = null,
    /** Open the appearance switch. Null hides the row — a host that cannot reach the shared storage pair must not advertise it. */
    val onConfigureAppearance: (() -> Unit)? = null,
    /** Open the per-app language picker. Null hides the row on a host without the stored override. */
    val onConfigureLanguage: (() -> Unit)? = null,
    /** Flip the stored "hide issuer" preference. Null hides the row on a host that cannot persist it. */
    val onToggleHideIssuer: (() -> Unit)? = null,
    val onImportSshBoss: (() -> Unit)? = null,
    val onExportSshBoss: (() -> Unit)? = null,
    val onEnrollHardwareUnlock: (() -> Unit)? = null,
    val onRemoveHardwareUnlock: (() -> Unit)? = null,
    val onHardwareCopy: (() -> Unit)? = null,
    val onHardwareOath: (() -> Unit)? = null,
    val onStorageLocation: (() -> Unit)? = null,
    val onChangePassword: (() -> Unit)? = null,
    val onExportArchives: (() -> Unit)? = null,
    val onExportPasswords: (() -> Unit)? = null,
    val onExportEmail: (() -> Unit)? = null,
    val onExportThunderbird: (() -> Unit)? = null,
    val onExportPreferences: (() -> Unit)? = null,
    val onImportPreferences: (() -> Unit)? = null,
    val onToggleBackupTimestamp: (() -> Unit)? = null,
    val onOpenSettings: (() -> Unit)? = null,
    /** Open the backups page. Null hides the row: a host without that page must not advertise it. */
    val onOpenBackups: (() -> Unit)? = null,
    val onOpenAbout: (() -> Unit)? = null,
    val onAutomaticBackup: (() -> Unit)? = null
) {
    /**
     * Check host liveness at invocation time, not when callbacks are captured by a frame.
     * Optional actions remain null so unavailable features stay hidden.
     */
    fun guarded(isActive: () -> Boolean): VaultActions = VaultActions(
        onAutomaticBackup = onAutomaticBackup?.let { action -> { if (isActive()) action() } },
        onImportPreferences = onImportPreferences?.let { action -> { if (isActive()) action() } },
        onToggleBackupTimestamp = onToggleBackupTimestamp?.let { action -> { if (isActive()) action() } },
        onOpenSettings = onOpenSettings?.let { action -> { if (isActive()) action() } },
        onOpenBackups = onOpenBackups?.let { action -> { if (isActive()) action() } },
        onOpenAbout = onOpenAbout?.let { action -> { if (isActive()) action() } },
        onEnrollHardwareUnlock = onEnrollHardwareUnlock?.let { action -> { if (isActive()) action() } },
        onRemoveHardwareUnlock = onRemoveHardwareUnlock?.let { action -> { if (isActive()) action() } },
        onHardwareCopy = onHardwareCopy?.let { action -> { if (isActive()) action() } },
        onHardwareOath = onHardwareOath?.let { action -> { if (isActive()) action() } },
        onStorageLocation = onStorageLocation?.let { action -> { if (isActive()) action() } },
        onChangePassword = onChangePassword?.let { action -> { if (isActive()) action() } },
        onExportArchives = onExportArchives?.let { action -> { if (isActive()) action() } },
        onExportPasswords = onExportPasswords?.let { action -> { if (isActive()) action() } },
        onExportEmail = onExportEmail?.let { action -> { if (isActive()) action() } },
        onExportThunderbird = onExportThunderbird?.let { action -> { if (isActive()) action() } },
        onExportPreferences = onExportPreferences?.let { action -> { if (isActive()) action() } },
        onExportSshBoss = onExportSshBoss?.let { action -> { if (isActive()) action() } },
        onImportSshBoss = onImportSshBoss?.let { action -> { if (isActive()) action() } },
        onConfigureLayout = onConfigureLayout?.let { action -> { if (isActive()) action() } },
        onConfigureSearchFields = onConfigureSearchFields?.let { action -> { if (isActive()) action() } },
        onConfigureAppearance = onConfigureAppearance?.let { action -> { if (isActive()) action() } },
        onConfigureLanguage = onConfigureLanguage?.let { action -> { if (isActive()) action() } },
        onToggleHideIssuer = onToggleHideIssuer?.let { action -> { if (isActive()) action() } },
        onViewEmailDetails = onViewEmailDetails?.let { action -> { if (isActive()) action(it) } },
        onImportEmail = onImportEmail?.let { action -> { if (isActive()) action() } },
        onImportThunderbird = onImportThunderbird?.let { action -> { if (isActive()) action() } },
        onImportPasswords = onImportPasswords?.let { action -> { if (isActive()) action() } },
        onImportUri = onImportUri?.let { action -> { if (isActive()) action() } },
        onRestoreEncrypted = onRestoreEncrypted?.let { action -> { if (isActive()) action() } },
        onExportEncrypted = onExportEncrypted?.let { action -> { if (isActive()) action() } },
        onConfigureAutoLock = onConfigureAutoLock?.let { action -> { if (isActive()) action() } },
        onEditEntry = onEditEntry?.let { action -> { if (isActive()) action(it) } },
        onAddEntry = onAddEntry?.let { action -> { if (isActive()) action() } },
        onCopyToken = { if (isActive()) onCopyToken(it) },
        onCopyAccount = onCopyAccount?.let { action -> { if (isActive()) action(it) } },
        onCopyPassword = onCopyPassword?.let { action -> { if (isActive()) action(it) } },
        onToggleReveal = { if (isActive()) onToggleReveal(it) },
        onNextCounter = onNextCounter?.let { action -> { if (isActive()) action(it) } },
        onEntryActions = onEntryActions?.let { action -> { if (isActive()) action(it) } },
        onEnterPin = onEnterPin?.let { action -> { if (isActive()) action(it) } },
        onDelete = onDelete?.let { action -> { if (isActive()) action(it) } },
        onTogglePrivacy = onTogglePrivacy?.let { action -> { if (isActive()) action(it) } },
        onCardTap = onCardTap?.let { action -> { if (isActive()) action(it) } },
        onCardDoubleTap = onCardDoubleTap?.let { action -> { if (isActive()) action(it) } },
        onEditCounter = onEditCounter?.let { action -> { if (isActive()) action(it) } },
        onMoveUp = onMoveUp?.let { action -> { if (isActive()) action(it) } },
        onMoveDown = onMoveDown?.let { action -> { if (isActive()) action(it) } },
        onQueryChange = { if (isActive()) onQueryChange(it) },
        onSelectCategory = { if (isActive()) onSelectCategory(it) },
        onToggleTag = { if (isActive()) onToggleTag(it) },
        onToggleUntagged = { if (isActive()) onToggleUntagged() },
        onCycleTagRule = onCycleTagRule?.let { action -> { if (isActive()) action() } },
        onClearFilters = { if (isActive()) onClearFilters() },
        onSelectSort = { if (isActive()) onSelectSort(it) },
        onLock = { if (isActive()) onLock() }
    )

    // Lambdas close over host state; keep them out of any diagnostic text.
    override fun toString(): String = "VaultActions"
}
