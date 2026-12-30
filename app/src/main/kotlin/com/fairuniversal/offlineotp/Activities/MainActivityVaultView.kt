package com.fairuniversal.offlineotp.Activities

import android.widget.FrameLayout
import android.view.ViewGroup
import com.fairuniversal.offlineotp.View.AndroidIssuerArtwork
import com.fairuniversal.offlineotp.View.AndroidCardCommand
import com.fairuniversal.offlineotp.ui.host.vaultArtworkLoader
import com.fairuniversal.offlineotp.ui.host.vaultComposeView
import com.fairuniversal.offlineotp.ui.vault.VaultViewHost
import com.fairuniversal.offlineotp.ui.vault.VaultActions
import com.fairuniversal.offlineotp.ui.vault.VaultTool
import com.fairuniversal.offlineotp.ui.AndroidVaultSettingsSnapshot
import com.fairuniversal.offlineotp.ui.vault.HardwarePageAction
import com.fairuniversal.offlineotp.ui.AndroidEmailDialogStrings
import com.fairuniversal.offlineotp.ui.AndroidSharedThumbnailPickerStrings
import com.fairuniversal.offlineotp.ui.AndroidSharedEmailAccountStrings
import com.fairuniversal.offlineotp.ui.AndroidSshBossExportStrings
import com.fairuniversal.offlineotp.ui.AndroidSshBossImportStrings
import com.fairuniversal.offlineotp.ui.AndroidVaultStrings
import android.content.Intent
import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.View.EntryListPresentation
import com.fairuniversal.offlineotp.Utilities.VaultSession

    /** Rendering stays in the Activity; scheduling and teardown do not. */
    internal fun MainActivity.renderTokenTick() {
        adapter?.updateTimeBasedTokens()
        publishComposeVault()
    }


    internal fun MainActivity.showSharedCreation(type: Entry.OTPType = Entry.OTPType.TOTP) {
        publishComposeVault()
        adapter?.openSharedCreation(type)
    }


    /** Publish one shared frame. The existing Activity owns search/tabs/drawer and the tick. */
    internal fun MainActivity.publishComposeVault() {
        val container = findViewById<FrameLayout>(R.id.cardList) ?: return
        val controller = adapter ?: return
        // Every field the shared screen shows, from the resources that carry the translations; this
        // used to hand-copy sixteen of them and leave the rest English.
        val strings = AndroidVaultStrings.of(this)
        val published = controller.composeFrame(System.currentTimeMillis(), strings)
        if (published == null) {
            composeVaultView?.clear()
            composeVaultView = null
            composeVaultGeneration = -1L
            container.removeAllViews()
            return
        }
        val appearance = controller.composeAppearance()
        val generation = VaultSession.generation()
        var view = composeVaultView
        if (view == null || composeVaultGeneration != generation || composeVaultAppearance != appearance) {
            view?.clear()
            container.removeAllViews()
            val artwork = AndroidIssuerArtwork(this)
            view = VaultViewHost(
                strings, VaultActions(), appearance,
                artworkLoader = vaultArtworkLoader(artwork::load),
                emailStrings = AndroidEmailDialogStrings.of(this),
                sshBossStrings = AndroidSshBossExportStrings.of(this),
                sshBossImportStrings = AndroidSshBossImportStrings.of(this),
                emailAccountStrings = AndroidSharedEmailAccountStrings.of(this),
                pickerStrings = AndroidSharedThumbnailPickerStrings.of(this)
            )
            composeVaultView = view
            composeVaultGeneration = generation
            composeVaultAppearance = appearance
            // The vault is ordinary Compose content now: no per-screen View subclass, just a
            // ComposeView the shared host builds and the one shared VaultView inside it. The mount
            // stays in :ui because this module compiles without the Compose compiler plugin, and a
            // composable lambda written here would link to a signature the runtime does not have.
            container.addView(
                vaultComposeView(this, view),
                ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            )
        }
        deliverBackupFeedback()
        controller.attachComposeEditor(view)
        // One modal owner per app: an editor the vault raises retires the Activity's prompts
        // instead of leaving a settings dialog behind it, exactly as the desktop form does.
        controller.retireActivityPrompts = { retireSettingsPrompts() }
        val actions = VaultActions(
            onImportUri = { openUriImportDialog() },
            onAddOtpTool = { key ->
                when (key) {
                    com.fairuniversal.offlineotp.ui.portable.OtpAddOption.SCAN_QR.key -> scanQRCode()
                    com.fairuniversal.offlineotp.ui.portable.OtpAddOption.LOAD_QR_FILE.key ->
                        showOpenFileSelector(Constants.INTENT_MAIN_QR_OPEN_IMAGE)
                    com.fairuniversal.offlineotp.ui.portable.OtpAddOption.IMPORT_LINK.key -> openUriImportDialog()
                }
            },
            onImportPasswords = { choosePasswordImport() },
            onImportEmail = { chooseEmailImport() },
            onImportThunderbird = { chooseThunderbirdImport() },
            onImportSshBoss = { chooseSshBossImport() },
            onExportEncrypted = { launchBackupTool(Constants.INTENT_BACKUP_SAVE_DOCUMENT_CRYPT) },
            onRestoreEncrypted = { launchBackupTool(Constants.INTENT_BACKUP_OPEN_DOCUMENT_CRYPT) },
            onExportPreferences = { launchPreferencesTool(Constants.INTENT_SETTINGS_PREFERENCES_EXPORT) },
            onImportPreferences = { launchPreferencesTool(Constants.INTENT_SETTINGS_PREFERENCES_IMPORT) },
            onExportArchives = { openArchiveExportDialog() },
            onExportPasswords = { requestPasswordCsvExport(null) },
            onExportEmail = { chooseEmailExport() },
            onExportThunderbird = { chooseThunderbirdExport() },
            onExportSshBoss = { chooseSshBossExport() },
            onStorageLocation = { openStorageLocationDialog() },
            onConfigureLayout = { openCardDisplayDialog() },
            onConfigureSearchFields = { openSearchFieldsDialog() },
            onToggleHideIssuer = { toggleHideIssuer() },
            onConfigureAutoLock = { openAutoLockDialog() },
            onChangePassword = { openPasswordChangeDialog() },
            onToggleBackupTimestamp = { toggleBackupTimestamp() },
            onOpenAbout = { openAboutPage() },
            onOpenSettings = { openVaultRoute(com.fairuniversal.offlineotp.ui.portable.VaultRoute.SETTINGS) },
            // The backups row opens the page BackupActivity already is; a launch without a tool
            // action lands on its overview rather than on a picker.
            onOpenBackups = { openVaultRoute(com.fairuniversal.offlineotp.ui.portable.VaultRoute.BACKUPS) },
            onConfigureAppearance = { openAppearanceDialog() },
            onConfigureLanguage = { openLanguageDialog() },
            onAutomaticBackup = { openAutomaticBackupDialog() },
            onHardwareOath = { openHardwarePage(HardwarePageAction.LIST) },
            // The hardware page performs these; the bar opens it on the command it names.
            onEnrollHardwareUnlock = { openHardwarePage(HardwarePageAction.ENROLL) },
            onRemoveHardwareUnlock = { openHardwarePage(HardwarePageAction.REMOVE) },
            onHardwareCopy = { openHardwarePage(HardwarePageAction.COPY) },
            onLock = { authenticate(R.string.auth_msg_authenticate) },
            onQueryChange = { setFilterString(it) },
            onSelectCategory = { category -> controller.setCategory(category) },
            onClearFilters = { clearSharedFilters() },
            onAddEntry = { controller.openAddEntry() },
            onCopyToken = { published.perform(it.id, AndroidCardCommand.COPY) },
            onCopyAccount = { published.perform(it.id, AndroidCardCommand.COPY_ACCOUNT) },
            onCopyPassword = { published.perform(it.id, AndroidCardCommand.COPY_PASSWORD) },
            onViewEmailDetails = { published.perform(it.id, AndroidCardCommand.EMAIL_DETAILS) },
            onEditEntry = { published.perform(it.id, AndroidCardCommand.EDIT) },
            onDelete = { published.perform(it.id, AndroidCardCommand.DELETE) },
            onToggleReveal = { published.perform(it.id, AndroidCardCommand.TOGGLE_REVEAL) },
            onCardTap = { published.perform(it.id, AndroidCardCommand.SINGLE_TAP) },
            onCardDoubleTap = { published.perform(it.id, AndroidCardCommand.DOUBLE_TAP) },
            onNextCounter = { published.perform(it.id, AndroidCardCommand.NEXT_COUNTER) },
            onEditCounter = { published.perform(it.id, AndroidCardCommand.EDIT_COUNTER) },
            onEnterPin = { published.perform(it.id, AndroidCardCommand.ENTER_PIN) },
            onMoveUp = { published.perform(it.id, AndroidCardCommand.MOVE_UP) },
            onMoveDown = { published.perform(it.id, AndroidCardCommand.MOVE_DOWN) }
        ).guarded { VaultSession.isCurrent(generation) && VaultSession.getKey() != null && controller === adapter && !isFinishing() }
        // The tools menu is the shared snapshot projection (DV-09/C4): the frame's snapshot
        // states the facts the menu reads and, from these same actions, the page keys this host
        // cannot act on. Published with the frame, so the menu can never disagree with it.
        val snapshot = AndroidVaultSettingsSnapshot.of(
            this, settings!!, controller.totalEntryCount(),
            java.io.File(getFilesDir(), Constants.FILENAME_DATABASE).parent ?: getFilesDir().absolutePath,
            VaultTool.unavailablePageKeys(actions)
        )
        val surfaces = com.fairuniversal.offlineotp.ui.portable.VaultWordingResolver
            .of(com.fairuniversal.offlineotp.ui.AndroidLocale.of(this))
            .assignSettings(com.fairuniversal.offlineotp.ui.portable.VaultSettingsSurfaces())
        view.render(published.state, actions, snapshot, surfaces, settings!!.getIsAppendingDateTimeToBackups())
    }


    internal fun MainActivity.clearSharedFilters() {
        setFilterString("")
        adapter?.refreshSearch()
    }


    internal fun MainActivity.showEntryCategory(entry: Entry) {
        // One mapping for both clients: the shared category bar and the projection are built from
        // the same category list, so a new entry kind lands in its category without a second
        // lookup table.
        adapter?.setCategory(EntryListPresentation.categoryOf(entry))
    }



/** One route table for both hosts; this Activity supplies the window a route opens in. */
internal fun MainActivity.openVaultRoute(route: com.fairuniversal.offlineotp.ui.portable.VaultRoute) {
    if (isFinishing() || VaultSession.getKey() == null) return
    vaultPageNavigation.open(
        when (route) {
            com.fairuniversal.offlineotp.ui.portable.VaultRoute.SETTINGS -> com.fairuniversal.offlineotp.ui.vault.VaultSecondaryPage.SETTINGS
            com.fairuniversal.offlineotp.ui.portable.VaultRoute.BACKUPS -> com.fairuniversal.offlineotp.ui.vault.VaultSecondaryPage.BACKUPS
        }
    )
    val (destination, request) = when (route) {
        com.fairuniversal.offlineotp.ui.portable.VaultRoute.SETTINGS -> SettingsActivity::class.java to Constants.INTENT_MAIN_SETTINGS
        com.fairuniversal.offlineotp.ui.portable.VaultRoute.BACKUPS -> BackupActivity::class.java to Constants.INTENT_MAIN_BACKUP
    }
    val launch = Intent(this, destination)
    adapter?.let { launch.putExtra(Constants.EXTRA_VAULT_ENTRY_COUNT, it.totalEntryCount()) }
    startActivityForResult(launch, request)
}
