"""Structural contracts for shared feedback; Kotlin gates separately type-check the hosts.

These do not execute Compose or assert runtime layout/accessibility behavior.
"""
from pathlib import Path
import unittest
from host_sources import read_main_activity

from host_sources import read_portable_surface_chain

ROOT = Path(__file__).resolve().parents[2]
UI = ROOT / "ui-foundation/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
FOUNDATION = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
HOST = ROOT / "ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host"


class SharedUiFeedbackTest(unittest.TestCase):
    def test_email_adapters_forward_host_error_text(self):
        for name in ("EmailSettingsDialog", "EmailPasswordDialog"):
            with self.subTest(name=name):
                text = (UI / (name + ".kt")).read_text()
                self.assertIn("errorText: String? = null", text)
                self.assertIn("errorText = errorText,", text)
        host = (ROOT / "ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt").read_text()
        for name in ("EmailSettingsComposeView", "EmailPasswordComposeView"):
            body = host.split("class " + name + "(", 1)[1].split("\n/**", 1)[0]
            self.assertIn("failed = errorText != null", body)
            self.assertIn("errorText = errorText", body)
            self.assertIn("else errorText = error", body)

    def test_desktop_notice_uses_shared_banner(self):
        screen = (UI / "VaultView.kt").read_text()
        self.assertIn("toast = toast,", screen)
        self.assertIn("onDismissToast = onDismissToast,", screen)
        host = (ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt").read_text()
        self.assertIn("toast = if (automaticBackup.failed) automaticBackup.message else copyNotice.orEmpty()", host)
        self.assertIn("automaticBackup.dismissNotice()", host)
        self.assertIn("onDismissToast = { if (automaticBackup.failed) automaticBackup.dismissNotice() else copyNotice = null }", host)
        self.assertNotIn('EntryConfirmationDialog(title = "Copy", message = message', host)

    def test_revealed_non_countdown_code_keeps_counter(self):
        text = (FOUNDATION / "SharedVaultComponents.kt").read_text()
        code_branch = text.split("displayedToken != null ->", 1)[1].split("pinRequired ->", 1)[0]
        self.assertIn("if (!showCountdown && tokenVisible && !counterText.isNullOrEmpty())", code_branch)
        self.assertIn("text = counterText", code_branch)

    def test_shared_tools_close_before_dispatch(self):
        # One tool surface for all three hosts: the bar closes its sheet, then dispatches, so a
        # native picker never opens behind an open menu. Android used to wrap this in a dialog.
        dialog = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/"
                          "SharedVaultToolsDialog.kt").read_text()
        bar = dialog.split("fun SharedVaultToolsBar(", 1)[1].split("fun SharedVaultToolsDialog(", 1)[0]
        self.assertIn("expanded = false\n                onSelectTool(key)", bar)
        self.assertIn("groups.filter { it.items.isNotEmpty() }", bar)
        self.assertNotIn("VaultToolsComposeView", (ROOT / "ui-foundation/src/androidMain/kotlin/com/fairuniversal/"
                                                          "offlineotp/ui/host/ComposeDialogViews.kt").read_text())
        self.assertIn("vaultToolGroups(actions, appearance, state, settingsSnapshot, settingsSurfaces, backupAppendDateTime)", (UI / "VaultView.kt").read_text())
        main = read_main_activity()
        # The hidden toolbar menu and the tools dialog it opened are gone: the shared tools bar is
        # the only tool surface, and it dispatches the same callbacks through the guarded frame.
        self.assertNotIn("id == R.id.action_tools", main)
        self.assertNotIn("openVaultToolsDialog", main)
        frame = main.split("val actions = VaultActions(", 1)[1].split("fun showEntryCategory", 1)[0]
        self.assertIn("onExportArchives = { openArchiveExportDialog() }", frame)
        self.assertIn("onImportUri = { openUriImportDialog() }", frame)
        self.assertIn(".guarded { VaultSession.isCurrent(generation)", frame)
        # The lock and destroy lifecycles share one teardown list now; the storage prompt rides it.
        self.assertEqual(1, main.count("storagePrompt?.dismiss()\n        storagePrompt = null"))
        teardown = main.split("private fun dismissTransientPrompts() {", 1)[1].split("override fun onVaultLocked", 1)[0]
        self.assertIn("storagePrompt?.dismiss()\n        storagePrompt = null", teardown)
        for lifecycle in ("override fun onVaultLocked() {", "override fun onDestroy() {"):
            self.assertIn("dismissTransientPrompts()",
                          main.split(lifecycle, 1)[1].split("\n    }", 1)[0],
                          lifecycle + " no longer runs the shared teardown")

    def test_archive_tool_is_independent_of_csv_and_rechecks_reveal(self):
        main = read_main_activity()
        body = main.split("fun MainActivity.openArchiveExportDialog()", 1)[1].split("fun MainActivity.openCardDisplayDialog(", 1)[0]
        self.assertNotIn("PasswordCsvExport", body)
        self.assertIn("it.isPasswordArchive() && current.isEntryRevealed(it)", body)
        self.assertIn("VaultSession.isCurrent(generation)", body)
        self.assertIn("current.isEntryRevealed(archive)", body)

    def test_tools_handoffs_are_fresh_only_and_allowlisted(self):
        base = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities"
        backup = (base / "BackupActivity.kt").read_text()
        settings = (base / "SettingsActivity.kt").read_text()
        self.assertIn("if (savedInstanceState == null) requestedVaultTool() else null", backup)
        self.assertIn("takeIf { backupTypeForPickerRequest(it) != null }", backup)
        self.assertIn("if (savedInstanceState == null) launchRequestedVaultTool()", settings)
        for host in (backup, settings):
            self.assertIn("VaultSession.isCurrent(generation)", host)
            self.assertIn("EXTRA_VAULT_TOOL_GENERATION)?.toLongOrNull()", host)
        main = read_main_activity()
        for callback in ("onExportEncrypted", "onRestoreEncrypted", "onExportPreferences", "onImportPreferences"):
            self.assertIn(callback + " = { launch", main)

    def test_preferences_export_disclosure_is_shared_by_all_builds(self):
        dialog = (FOUNDATION / "PreferencesExportDialog.kt").read_text()
        self.assertIn("allowBackupPassword: Boolean = false", dialog)
        self.assertIn("mutableStateOf(false)", dialog)
        self.assertIn("allowBackupPassword && includeBackupPassword", dialog)
        self.assertIn("includeBackupPassword = false", dialog)
        android = (ROOT / "ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt").read_text()
        self.assertIn("PreferencesExportDisclosureContent(", android)
        self.assertIn("PreferencesExportDisclosureContent(", android)
        disclosure = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidPreferencesExportDisclosure.kt").read_text()
        self.assertIn("override fun canExportSavedPassword() = true", disclosure)
        desktop = (ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt").read_text()
        self.assertIn("PreferencesExportDisclosureContent(", desktop)
        ios = read_portable_surface_chain()
        self.assertIn('"prefsExportConfirm" -> TransferSurfaceContent(TransferSurface.Preferences(', ios)
        swift = (ROOT / "ios/App/Sources/ComposeVaultHost.swift").read_text()
        routes = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableActionNavigation.kt").read_text()
        self.assertIn('"prefsExport" -> PortableActionRoute(surface = VaultSurfaceKeys.PREFS_EXPORT_CONFIRM)', routes)
        self.assertIn('if let surface = route.surface { openSurface(surface, keepDraft: route.keepDraft) }', swift)
        self.assertNotIn('case "prefsExport":', swift)
        self.assertIn("controller.confirmSurfaceAdmission(sessionGeneration: Int64(store.generation))", swift)
        controller = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableVaultController.kt").read_text()
        self.assertIn("VaultSurfaceKeys.PASSWORD_CHANGE, VaultSurfaceKeys.AUTO_LOCK, VaultSurfaceKeys.PREFS_EXPORT_CONFIRM,", controller)
        self.assertIn("VaultSurfaceKeys.PREFS_CONFIRM, VaultSurfaceKeys.RESTORE, VaultSurfaceKeys.BACKUP_EXPORT_DIALOG,", controller)

    def test_restore_mode_selection_is_shared_and_merge_by_default(self):
        mode = (FOUNDATION / "RestoreModeSelection.kt").read_text()
        # Merge is the default, and the state that decides it lives where the selection is
        # drawn: `EncryptedRestoreDialog`, not the standalone dialog nobody called.
        restore = (FOUNDATION / "EncryptedRestoreDialog.kt").read_text()
        self.assertIn("mutableStateOf(false)", restore)
        self.assertIn("strings.replaceWarning", mode)
        self.assertIn("if (!busy) onReplaceChange(true)", mode)
        for name in ("EncryptedRestoreDialog.kt",):
            form = (FOUNDATION / name).read_text()
            self.assertIn("RestoreModeSelection(replace = replace, busy = busy", form)
            self.assertNotIn("Selected: Replace all current entries", form)
        backup = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/BackupActivity.kt").read_text()
        self.assertIn("chooseRestoreSource(Constants.INTENT_BACKUP_OPEN_DOCUMENT_CRYPT)", backup)
        self.assertIn("chooseRestoreSource(requestedTool)", backup)
        self.assertNotIn("activeRestoreModeDialog", backup)
        self.assertIn("previewCount = workflow.count, strings = AndroidBackupDialogStrings.of(this)", backup)
        self.assertIn("Backup contains $count entries.", (FOUNDATION / "BackupDialogStrings.kt").read_text())
        self.assertIn("pendingRestoreWorkflow === workflow && workflow.beginInstall(authority, replace, workflow.count ?: 0)", backup)

    def test_backup_overview_is_visible_compose_with_shared_group_renderer(self):
        import xml.etree.ElementTree as ET
        backup = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/BackupActivity.kt").read_text()
        self.assertIn("VaultPageComposeView(this, VaultPageBody.BACKUPS, { key ->\n"
                      "            if (VaultSession.isCurrent(overviewGeneration)) dispatchBackupOverviewAction(key)\n"
                      "        })", backup)
        self.assertIn("VaultSession.isCurrent(overviewGeneration)", backup)
        self.assertIn("setContentView(overview)", backup)
        self.assertIn("finally { publishBackupOverview() }", backup)
        self.assertIn("!canOperate() || !allowExit || pendingPickerRequestCode != null", backup)
        # The page has no layout to hold hidden controls: the activity's whole content is the
        # shared Compose page it just built.
        self.assertFalse((ROOT / "app/src/main/res/layout/content_backup.xml").exists(),
                         "the backup page draws through the shared Compose body, not a layout")
        self.assertIn("setContentView(overview", backup)
        for gone in ("activity_container", "content_backup", "container_toolbar", "container_stub"):
            self.assertNotIn(gone, backup)
        for legacy in ("Spinner", "Button(", "performClick", "swReplace", "txtBackupLabel", "SwitchMaterial", "ProgressBar"):
            self.assertNotIn(legacy, backup)
        self.assertIn("private var replaceExisting = false", backup)
        self.assertIn("outState.putBoolean(STATE_REPLACE_MODE, replaceExisting)", backup)
        screen = (FOUNDATION / "SharedVaultToolsScreen.kt").read_text()
        tools = (FOUNDATION / "SharedVaultToolsDialog.kt").read_text()
        rows = (FOUNDATION / "SharedSurfaceRows.kt").read_text()
        # The overview is the shared page, and its groups are projected onto the one row list.
        self.assertIn("SurfaceSection(group.title, group.items.map { it.asSurfaceRow() })", screen)
        self.assertIn("SharedSurfaceBody(", tools)
        self.assertIn("if (busy) LinearProgressIndicator()", rows)

    def test_hardware_management_is_visible_compose_and_clears_credentials(self):
        import xml.etree.ElementTree as ET
        self.assertFalse((ROOT / "app/src/main/res/layout/activity_hardware_keys.xml").exists(),
                         "the hardware page is the activity's content, not a layout to hide controls in")
        screen = (FOUNDATION / "SharedHardwareKeysScreen.kt").read_text()
        self.assertIn("PasswordVisualTransformation()", screen)
        self.assertNotIn("rememberSaveable", screen)
        self.assertIn('password = ""', screen)
        self.assertIn("submitted.fill", screen)
        # The page frame is the shared one; the PIN field is the page's own slot inside it.
        self.assertIn("SharedSurfacePage(", screen)
        self.assertIn("fields = {", screen)
        self.assertIn("SurfaceSection(group.title, group.items.map { it.asSurfaceRow() })", screen)
        activity = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/HardwareKeyActivity.kt").read_text()
        self.assertIn("HardwareKeysComposeView(this, ::dispatchHardwarePageAction)", activity)
        self.assertIn("!sessionReady() || deviceBusy || composeDialog != null || dialog != null", activity)
        # The per-account keys come from the shared vocabulary (jvm-adapters HardwarePageAction), so the
        # row the page renders and the tap it dispatches cannot disagree about the format.
        projection = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/HardwarePageProjection.kt").read_text()
        self.assertIn("HardwarePageProjection.groups(listRevision, accounts, deviceBusy, words)", activity)
        self.assertIn("HardwarePageAction.accountKey(revision, index)", projection)
        self.assertIn("HardwarePageAction.parseAccountKey(key, listRevision)", activity)
        self.assertIn("hardwarePage?.close()", activity)
        self.assertIn("hardwarePage?.clear()", activity)

    def test_hardware_unlock_uses_desktop_form_with_android_transport_notice(self):
        import xml.etree.ElementTree as ET
        self.assertFalse((ROOT / "app/src/main/res/layout/activity_hardware_unlock.xml").exists())
        dialog = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/HardwareUnlockDialog.kt").read_text()
        self.assertIn("transportNotice: String? = null", dialog)
        self.assertIn("Text(text = transportNotice ?: strings.transportNotice)", dialog)
        self.assertIn("remember(inputKey)", dialog)
        self.assertNotIn("rememberSaveable", dialog)
        activity = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/HardwareUnlockActivity.kt").read_text()
        self.assertIn("HardwareUnlockComposeView(", activity)
        self.assertIn("R.string.hardware_connect", activity)
        self.assertIn("ownsAttempt && foreground && success", activity)
        self.assertIn("closeUnlockForm()", activity)
        self.assertIn("old?.close()", activity)
        self.assertIn("if (!foreground || !sessionReady()", activity)
        self.assertNotIn("putExtra(", activity)

    def test_settings_overview_is_the_only_settings_surface(self):
        import xml.etree.ElementTree as ET
        base = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities"
        settings = (base / "SettingsActivity.kt").read_text()
        self.assertIn("VaultPageComposeView(this, VaultPageBody.SETTINGS, ::dispatchSettingsOverviewAction)",
                      settings)
        self.assertNotIn("PreferenceFragment", settings)
        self.assertNotIn("getFragmentManager()", settings)
        self.assertNotIn("STATE_ADVANCED_SETTINGS", settings)
        self.assertNotIn("returnToSettingsOverview()", settings)
        self.assertIn("overviewGeneration = VaultSession.generation()", settings)
        self.assertIn("VaultSession.getKey() === encryptionKey", settings)
        for dialog in ("CardDisplayComposeView", "AutoLockComposeView", "ChoiceSettingsComposeView"):
            self.assertIn(dialog + "(", settings)
        self.assertIn("settingsOverview?.clear()", settings)
        self.assertIn("overviewPickerPending || settingsConfirmationPrompt != null", settings)
        self.assertFalse((ROOT / "app/src/main/res/layout/content_settings.xml").exists(),
                         "the settings page draws through the shared Compose body, not a layout")
        self.assertIn("setContentView(overview", settings)
        for gone in ("activity_container", "content_settings", "container_toolbar", "container_stub"):
            self.assertNotIn(gone, settings)
        screen = (FOUNDATION / "SharedVaultToolsScreen.kt").read_text()
        self.assertIn("fun SharedVaultToolsScreen(", screen)
        host = (ROOT / "ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt").read_text()
        page_host = host.split("class VaultPageComposeView(", 1)[1]
        # The host mounts the shared page content — the same composable the desktop draws in its
        # window — and the shared layer owns the frame and its Back row; the host supplies only the
        # on-back handler and the locale.
        self.assertIn("onBack = { navigateBack() },", page_host)
        self.assertIn("if (closed || busy", page_host)
        # One adapter serves both pages: the two near-identical Android views are one class, which
        # is also what keeps the shared page the only thing either activity mounts.
        self.assertNotIn("class SettingsOverviewComposeView(", host)
        self.assertNotIn("class BackupOverviewComposeView(", host)

    def test_tap_preferences_use_shared_single_choice_with_guarded_typed_persistence(self):
        settings = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt").read_text()
        section = settings.split("private fun showSharedChoiceSettings", 1)[1].split("private fun showSharedBooleanSettings", 1)[0]
        self.assertIn("ChoiceSettingsComposeView(", section)
        self.assertIn("AndroidChoiceSettings.flow(", section)
        self.assertIn("isOwned()", section)
        adapter = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidChoiceSettings.kt").read_text()
        self.assertIn("values.size != labels.size", adapter)
        self.assertIn("VaultSession.isCurrent(epoch)", adapter)
        self.assertIn("settings.applyTapAction(context, kind == ChoiceSettingsKind.DOUBLE_TAP, Constants.TapMode.valueOf(value))", adapter)
        projection = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/SettingsOverviewProjection.kt").read_text()
        for key in ("singleTap", "doubleTap"):
            self.assertIn('items["' + key + '"]', projection)
        shared = (FOUNDATION / "MultiChoiceSelectionDialog.kt").read_text()
        self.assertIn("fun SingleChoiceSelectionDialog(", shared)
        self.assertIn("remember(inputKey)", shared)
        self.assertIn("selected in items.indices", shared)
        host = (ROOT / "ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt").read_text().split("class SingleChoiceSelectionComposeView(", 1)[1]
        self.assertIn("consumed || dismissals > 0 || index !in choices.indices", host)

    def test_screen_privacy_uses_shared_form_without_changing_other_checklist_defaults(self):
        settings = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt").read_text()
        form = settings.split("private fun showSharedBooleanSettings", 1)[1].split("private fun showSharedSearchFields", 1)[0]
        for marker in ("BooleanSettingsComposeView(", "AndroidBooleanSettings.flow(",
                       "isOwned()", "applyScreenshotPolicyForForeground()"):
            self.assertIn(marker, form)
        self.assertNotIn("initialSelected", form)
        self.assertNotIn("MultiChoiceSelectionComposeView(", form)
        shared = (FOUNDATION / "MultiChoiceSelectionDialog.kt").read_text()
        self.assertIn("allowEmpty: Boolean = false", shared)
        self.assertIn("confirmEnabled = !busy && (allowEmpty || selected.isNotEmpty())", shared)
        adapter = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/AndroidPreferencesPort.kt").read_text()
        policy = adapter.split("fun Settings.applyScreenPrivacy", 1)[1].split("enum class AppearancePreference", 1)[0]
        for key in ("enable_screenshot", "hide_in_app_switcher", "relock_screen_off"):
            self.assertIn("R.string.settings_key_" + key, policy)
        self.assertEqual(1, policy.count(".commit()"))

    def test_shared_appearance_choices_preserve_wire_values_and_recreation_ownership(self):
        settings = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt").read_text()
        self.assertNotIn("private fun showSharedAppearance", settings)
        form = settings.split("private fun showSharedChoiceSettings", 1)[1].split("private fun showSharedBooleanSettings", 1)[0]
        self.assertIn("ChoiceSettingsComposeView(", form)
        self.assertIn("AndroidChoiceSettings.flow(", form)
        self.assertIn("onSaved = { recreateWindow ->", form)
        self.assertLess(form.index("closeHost()", form.index("onSaved =")), form.index("recreate()"))
        self.assertIn("appearanceWriteInProgress = true", form)
        self.assertIn("finally { appearanceWriteInProgress = false }", form)
        native = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidChoiceSettings.kt").read_text()
        self.assertIn("values.distinct().size != values.size", native)
        self.assertIn("appearanceWrite", native)
        projection_text = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/SettingsOverviewProjection.kt").read_text()
        for key in ("language", "appearance"):
            self.assertIn('PortableToolItem("' + key + '"', projection_text)
        # The theme rows are one shared switch now; the tools-bar theme keys do not exist here.
        for retired in ("themeMode", "blackAuto"):
            self.assertNotIn('items["' + retired + '"]', projection_text)
        adapter = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/AndroidPreferencesPort.kt").read_text()
        self.assertIn("value !in context.resources.getStringArray(preference.valuesId)", adapter)
        self.assertIn('putString(context.getString(preference.keyId), value)', adapter)
        # The allowlist holds exactly the one portable choice this adapter writes; the appearance
        # pair lives in applyPortableAppearance and the migration, never in this catalog.
        self.assertIn("LANGUAGE(R.string.settings_key_lang", adapter)
        self.assertNotIn("BLACK_AUTO(", adapter)

    def test_reveal_and_input_protection_use_shared_forms_with_platform_bounds(self):
        settings = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt").read_text()
        numeric = settings.split("private fun showSharedRevealTimeout", 1)[1].split("private fun showSharedChoiceSettings", 1)[0]
        for marker in ("NumericPreferenceComposeView(", "AndroidNumericSettings.revealTimeout(", "isOwned()"):
            self.assertIn(marker, numeric)
        native = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidNumericSettings.kt").read_text()
        self.assertIn("NumericSettingsSchema.REVEAL_TIMEOUT", native)
        self.assertIn("VaultSession.isCurrent(epoch)", native)
        self.assertIn("settings.applyRevealTimeout(context, value)", native)
        common = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/BooleanSettingsFlow.kt").read_text()
        for field in ("BLOCK_ACCESSIBILITY", "BLOCK_AUTOFILL", "AUTO_UNLOCK_AFTER_AUTOFILL"):
            self.assertIn("BooleanSetting." + field, common)
        self.assertNotIn("private fun showSharedInputProtection", settings)
        host = (ROOT / "ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt").read_text().split("class NumericPreferenceComposeView(", 1)[1]
        self.assertIn("SettingsFlowDialog.Numeric(flow)", host)
        renderer = (FOUNDATION / "SharedNumericSettingsFlow.kt").read_text()
        self.assertIn("EntryCounterDialog(", renderer)
        self.assertIn("clearOnSubmit = false", renderer)
        self.assertIn("isValid = flow::valid", renderer)
        self.assertIn("if (flow.submit(text)) onSaved()", host)

    def test_shared_backup_preferences_keep_retention_warning_and_platform_persistence(self):
        settings = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt").read_text()
        form = settings.split("private fun showSharedChoiceSettings", 1)[1].split("private fun showSharedBooleanSettings", 1)[0]
        for marker in ("ChoiceSettingsComposeView(", "AndroidChoiceSettings.flow(", "isOwned()"):
            self.assertIn(marker, form)
        native = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidChoiceSettings.kt").read_text()
        for marker in ("context.getString(R.string.settings_desc_auto_backup_keep)", "VaultSession.isCurrent(epoch)",
                       "settings.applyBackupRetention(context, value.toInt())"):
            self.assertIn(marker, native)
        common = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/BooleanSettingsFlow.kt").read_text()
        for field in ("APPEND_DATE_TIME", "ASK_FOR_DESTINATION"):
            self.assertIn("BooleanSetting." + field, common)
        self.assertNotIn("private fun showSharedBackupFiles", settings)
        adapter = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/AndroidPreferencesPort.kt").read_text()
        retention = adapter.split("fun Settings.applyBackupRetention", 1)[1]
        self.assertIn("keep !in BackupRetention.CHOICES", retention)
        self.assertIn(".putString(context.getString(R.string.settings_key_auto_backup_keep), keep.toString())", retention)
        self.assertNotIn(".delete", retention)
        shared = (FOUNDATION / "MultiChoiceSelectionDialog.kt").read_text().split("fun SingleChoiceSelectionDialog", 1)[1]
        self.assertIn('message: String = ""', shared)
        self.assertIn("if (message.isNotEmpty()) Text(text = message)", shared)

    def test_vault_behavior_and_tag_mode_use_shared_forms_and_typed_values(self):
        settings = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt").read_text()
        common = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/BooleanSettingsFlow.kt").read_text()
        for field in ("MINIMIZE_ON_COPY", "FOCUS_SEARCH_ON_START", "HIDE_GLOBAL_TIMEOUT"):
            self.assertIn("BooleanSetting." + field, common)
        self.assertNotIn("private fun showSharedVaultBehavior", settings)
        self.assertNotIn("showSharedTagBehavior", settings)
        adapter = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/AndroidPreferencesPort.kt").read_text()
        self.assertNotIn("TagFunctionality", adapter)
        for key in ("minimize_on_copy", "focus_search_on_start", "hide_global_timeout"):
            self.assertIn("R.string.settings_key_" + key, adapter)


    def test_auto_backup_mode_keeps_off_available_and_rechecks_readiness(self):
        settings = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt").read_text()
        self.assertNotIn("private fun showSharedAutoBackupMode", settings)
        form = settings.split("private fun showSharedChoiceSettings", 1)[1].split("private fun showSharedBooleanSettings", 1)[0]
        self.assertIn("ChoiceSettingsComposeView(", form)
        self.assertIn("AndroidChoiceSettings.flow(", form)
        flow = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/ChoiceSettingsFlow.kt").read_text()
        self.assertIn('value == "off" || automaticBackupReady', flow)
        self.assertIn('val ready = port.automaticBackupReady()', flow)
        native = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidChoiceSettings.kt").read_text()
        self.assertIn('override fun automaticBackupReady()', native)
        self.assertIn('BackupHelper.autoBackupType(context) == Constants.BackupType.ENCRYPTED', native)
        adapter = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/AndroidPreferencesPort.kt").read_text().split("fun Settings.applyAutoBackupMode", 1)[1]
        self.assertIn("ChoiceSettingsKind.AUTO_BACKUP_MODE.optionEnabled(mode.name.lowercase(Locale.ROOT), ready)", adapter)
        common = (FOUNDATION / "MultiChoiceSelectionDialog.kt").read_text().split("fun SingleChoiceSelectionDialog", 1)[1]
        self.assertIn("enabledIndices == null || selected in enabledIndices", common)
        host = (ROOT / "ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt").read_text().split("class SingleChoiceSelectionComposeView(", 1)[1]
        self.assertIn("permittedIndices != null && index !in permittedIndices", host)

    def test_policy_checklists_only_configure_allowlisted_future_actions(self):
        settings = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt").read_text()
        self.assertNotIn("private fun showSharedPolicyChecklist", settings)
        form = settings.split("private fun showSharedBooleanSettings", 1)[1].split("private fun showSharedSearchFields", 1)[0]
        for marker in ("BooleanSettingsComposeView(", "AndroidBooleanSettings.flow(",
                       "NotificationHelper.requestNotificationPermission(this)", "if (effects.requestNotificationPermission)"):
            self.assertIn(marker, form)
        native = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidBooleanSettings.kt").read_text()
        self.assertIn("values.toSet() != policy.allowed", native)
        self.assertIn("VaultSession.isCurrent(generation)", native)
        common = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/BooleanSettingsFlow.kt").read_text()
        self.assertIn("requestNotificationPermissionOnSave", common)
        self.assertIn("kind == BooleanSettingsKind.BACKUP_BROADCASTS", common)
        self.assertNotIn("wipeDatabase", form)
        self.assertNotIn("sendBroadcast", form)
        adapter = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/AndroidPreferencesPort.kt").read_text().split("fun Settings.applyPolicyChecklist", 1)[1]
        self.assertIn("values.any { it !in policy.allowed }", adapter)
        self.assertIn(".putStringSet", adapter)
        self.assertNotIn(".clear()", adapter)
        strings = (ROOT / "app/src/main/res/values/strings_settings.xml").read_text()
        self.assertIn("Saving does not run them now", strings)

    def test_setup_has_no_encryption_type_or_platform_backup_step(self):
        # Neither step exists any more: a new vault is always password-encrypted and Android cloud
        # backup is not supported, so the wizard cannot offer either as a choice. What the encryption
        # step used to explain now rides on the password step's own description.
        # The flow is the foundation's, so the guard reads the foundation: one wizard for every build.
        wizard = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/SharedSetupWizard.kt").read_text()
        for retired in ("ENCRYPTION", "SYNC", "syncEnabled", "syncSnapshot", "encryptionChoice", "cloudBackup"):
            self.assertNotIn(retired, wizard)
        self.assertIn("const val CREDENTIALS = 0", wizard)
        self.assertIn("const val COMPLETION = 1", wizard)
        self.assertIn("const val COUNT = 2", wizard)
        # The welcome paragraph and the password fields are one page, so the credential screen is the
        # branch that is not the completion step.
        credentials = wizard.split("SharedSetupSteps.COMPLETION ->", 1)[1]
        # No choice rows at all: an empty list is how this screen says there is no alternative.
        self.assertIn("emptyList(), -1, emptySet(),", credentials)
        self.assertIn("sectionTitle = strings.passwordTitle", credentials)
        self.assertIn("sectionDescription = strings.passwordDescription", credentials)
        # And no build may grow a step of its own beside it.
        hosts = (ROOT / "ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt").read_text()
        host = hosts.split("class SetupWizardComposeView(", 1)[1]
        self.assertNotIn("SharedSetupCredentialsScreen(", host)
        mapper = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidSetupWizardStrings.kt").read_text()
        for retired in ("settings_entries_auth", "settings_entries_encryption", "authEnabledChoices",
                        "syncTitle", "encryptionTitle"):
            self.assertNotIn(retired, mapper)
        self.assertIn("passwordDescription = res.getString(R.string.intro_slide2_desc_password)", mapper)
        # The form is always password-only now; there is no switch left to state it.
        self.assertIn("passwordLabel = res.getString(R.string.settings_hint_password)", mapper)
        shared = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/SharedSetupCompletionScreen.kt").read_text()
        self.assertIn("fun SharedSetupCompletionScreen(", shared)
        self.assertNotIn("android.", shared)
        # The welcome page was a paragraph and a Next button; it is gone, so no screen offers rows.
        self.assertNotIn("SharedSetupChoiceScreen", wizard)
    def test_setup_completion_uses_shared_body_and_releases_cancelled_restore(self):
        intro = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/IntroScreenActivity.kt").read_text()
        self.assertIn("R.string.intro_restore_cancelled_choose", intro)
        self.assertIn("R.string.intro_restore_cancelled_unchanged", intro)
        wizard = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/SharedSetupWizard.kt").read_text()
        step = wizard.split("SharedSetupSteps.COMPLETION ->", 1)[1].split("else ->", 1)[0]
        self.assertIn("SharedSetupCompletionScreen(", step)
        self.assertIn("state.pressCreate()", step)
        self.assertIn("state.pressRestore()", step)
        # One action per submission is the shared state's rule; the host only forwards the password.
        for action in ("fun pressCreate(): String? {", "fun pressRestore(): Boolean {"):
            body = wizard.split(action, 1)[1].split("\n    }", 1)[0]
            self.assertIn("if (closed || busy || completed) return", body)
        create = wizard.split("fun pressCreate(): String? {", 1)[1].split("fun pressRestore", 1)[0]
        self.assertLess(create.index("busy = true"), create.index("return password"))
        common = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/SharedSetupCompletionScreen.kt").read_text()
        self.assertIn("fun SharedSetupCompletionScreen(", common)
        self.assertIn("if (!completed)", common)
    def test_onboarding_credentials_are_shared_non_saved_and_disposed(self):
        intro = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/IntroScreenActivity.kt").read_text()
        self.assertIn("SetupWizardComposeView(", intro)
        saved = intro.split("override fun onSaveInstanceState", 1)[1].split("override fun onDestroy", 1)[0]
        self.assertNotIn("putString", saved)
        self.assertNotIn("putByteArray", saved)
        wizard = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/SharedSetupWizard.kt").read_text()
        self.assertIn("SharedSetupCredentialsScreen(", wizard)
        self.assertIn("fun clearCredentials() {", wizard)
        self.assertIn("if (closed || busy) return", wizard)
        self.assertIn("PortableInputBounds.MAX_TEXT_CHARS", wizard)
        self.assertIn("fun close() {\n        closed = true", wizard)
        close = wizard.split("fun close() {", 1)[1].split("fun goBack", 1)[0]
        self.assertIn("clearCredentials()", close)
        common = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/SharedSetupCredentialsScreen.kt").read_text()
        self.assertIn("fun SharedSetupCredentialsScreen(", common)
        self.assertIn("KeyboardType.Password", common)
        self.assertNotIn("rememberSaveable", common)
    def test_authentication_has_shared_layout_with_the_existing_native_input_adapter(self):
        import xml.etree.ElementTree as ET
        auth = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/AuthenticateActivity.kt").read_text()
        for marker in ("AuthenticationComposeView(", "setContentView(shared)", "publishAuthentication()",
                       "sharedAuthentication?.close()", "result.getOrNull()?.fill(0)",
                       "!authForeground || authTaskRunning || biometricPending || hardwarePending"):
            self.assertIn(marker, auth)
        for marker in ("blockAccessibility = settings!!.getBlockAccessibility()", "blockAutofill = settings!!.getBlockAutofill()",
                       "settings?.getAutoUnlockAfterAutofill() == true", "onUnlock = ::startAuthTask"):
            self.assertIn(marker, auth)
        common = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/SharedUnlockScreen.kt").read_text()
        self.assertIn("credentialInput: (@Composable () -> Unit)? = null", common)
        self.assertNotIn("password: String", common)
        host = (ROOT / "ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt").read_text().split("class AuthenticationComposeView(", 1)[1]
        self.assertIn("AndroidView(factory = { protectedContent })", host)
        self.assertIn("closed || !hostForeground || busy", host)
        # The Android screen is the shared one: it supplies the field and the words, and draws no
        # row, button or title of its own.
        body = host.split("@Composable override fun Content()", 1)[1].split("\n}/**", 1)[0]
        self.assertIn("StartupSurfaceContent(", body)
        self.assertIn("StartupSurface.Unlock(", body)
        self.assertIn("credentialInput = {", body)
        for own in ("Text(", "Button(", "Column(", "SharedAuthenticationScreen"):
            self.assertNotIn(own, body, own)
        self.assertFalse((ROOT / "app/src/main/res/layout/content_authenticate.xml").exists())
        self.assertIn("setContentView(shared)", auth)
        self.assertNotIn("inflate(", auth)
        self.assertIn("SharedCredentialInput(credential,", host)

    def test_backup_password_source_requires_consent_and_atomic_legacy_removal(self):
        settings = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt").read_text()
        source = settings.split("private fun showSharedBackupPasswordSource", 1)[1].split("private fun showSharedRevealTimeout", 1)[0]
        for marker in ("BackupSourceComposeView(", "AndroidBackupSourceSettings.flow(", "isOwned()"):
            self.assertIn(marker, source)
        self.assertNotIn("private fun confirmLegacyBackupPasswordRemoval", settings)
        common = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/BackupSourceFlow.kt").read_text()
        for marker in ("val legacy = try { port.hasLegacyPassword() }", "stage = BackupSourceStage.REMOVE_LEGACY",
                       "stage != BackupSourceStage.REMOVE_LEGACY", "persist(BackupPasswordSource.VAULT_PASSWORD, removeLegacy = true)"):
            self.assertIn(marker, common)
        native = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidBackupSourceSettings.kt").read_text()
        self.assertIn("VaultSession.isCurrent(epoch)", native)
        self.assertIn("LoginBackupPolicy.usesLoginPassword(context)", native)
        self.assertIn("settings.applyBackupPasswordSource(context, useLogin = true, removeLegacy = removeLegacy)", native)
        adapter = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/AndroidPreferencesPort.kt").read_text().split("fun Settings.applyBackupPasswordSource", 1)[1].split("fun Settings.applyVaultCopyBackupSource", 1)[0]
        self.assertIn("useLogin && hasLegacyBackupPassword(context) && !removeLegacy", adapter)
        self.assertIn("useLogin && removeLegacy", adapter)
        self.assertEqual(1, adapter.count(".commit()"))
        self.assertNotIn("settings_key_backup_password_enc", adapter)

    def test_separate_backup_password_uses_shared_shell_and_protected_input(self):
        settings = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt").read_text()
        form = settings.split("private fun showSharedSeparateBackupPassword()", 1)[1].split("private fun showSharedBackupPasswordSource", 1)[0]
        for marker in ("BackupPasswordComposeView(", "blockAccessibility = settings!!.getBlockAccessibility()",
                       "blockAutofill = settings!!.getBlockAutofill()", "AndroidBackupPasswordSettings.flow",
                       "isOwned() && canGoBack && overviewSessionReady()", "showTrackedSettingsPrompt"):
            self.assertIn(marker, form)
        self.assertNotIn("getBackupPasswordEnc()", form)
        native = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidBackupPasswordSettings.kt").read_text()
        for marker in ("VaultSession.isCurrent(epoch)", "synchronized(VaultSession.MutationLock)", "settings.applySeparateBackupPassword(context, value)"):
            self.assertIn(marker, native)
        adapter = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/AndroidPreferencesPort.kt").read_text().split("fun Settings.applySeparateBackupPassword", 1)[1]
        self.assertIn('if (value.isEmpty()) "" else', adapter)
        self.assertIn("EncryptionHelper.encrypt(pair.public, plain)", adapter)
        self.assertIn("finally { plain.fill(0) }", adapter)
        self.assertIn(".commit()", adapter)
        self.assertNotIn("settings_key_auto_backup_use_login", adapter)
        shared = (FOUNDATION / "SharedBackupPasswordFlow.kt").read_text()
        self.assertIn("protectedFields: @Composable () -> Unit", shared)
        self.assertIn("BackupPasswordPolicy::valid", shared)
        self.assertIn("if (saved) input.close()", shared)
        self.assertIn("fun close() { flow.close(); input.close() }", shared)

    def test_keystore_reset_has_one_guarded_shared_confirmation_for_both_routes(self):
        settings = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt").read_text()
        form = settings.split("private fun showSharedKeyStoreReset", 1)[1].split("private fun showSharedSeparateBackupPassword", 1)[0]
        for marker in ("KeyStoreResetComposeView(", "if (!flow.available) return", "ownsHost = isOwned",
                       "AndroidKeyStoreReset.flow", "clearKeyStore()"):
            self.assertIn(marker, form)
        common_reset = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/KeyStoreResetFlow.kt").read_text()
        for marker in ("port.specialFeaturesEnabled()", "port.encryption() == originalEncryption", "port.generation() == generation"):
            self.assertIn(marker, common_reset)
        reset_adapter = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidKeyStoreReset.kt").read_text()
        for marker in ("VaultSession.isCurrent(epoch)", "R.string.settings_dialog_msg_clear_keystore_password", "R.string.settings_dialog_msg_clear_keystore_keystore"):
            self.assertIn(marker, reset_adapter)
        self.assertNotIn("findPreference", settings)
        self.assertIn('"resetKeyStore" -> showSharedKeyStoreReset()', settings)
        self.assertNotIn("private fun showSharedSpecialFeatures", settings)
        adapter = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidChoiceSettings.kt").read_text()
        self.assertIn("ChoiceSettingsKind.SPECIAL_FEATURES -> context.getString(R.string.about_dialog_special_features)", adapter)
        self.assertIn("settings.applySpecialFeatures(context, value.toBooleanStrict())", adapter)
        common = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/ChoiceSettingsFlow.kt").read_text()
        self.assertIn('"specialFeatures" -> SPECIAL_FEATURES', common)

    def test_biometric_password_enrollment_rechecks_ownership_at_persistence(self):
        settings = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt").read_text()
        selection = settings.split("private fun showSharedBiometricSelection", 1)[1].split("private fun showSharedKeyStoreReset", 1)[0]
        for marker in ("BiometricDisableComposeView(", "ownsHost = isOwned", "flow.available", "AndroidBiometricDisable.flow(this)"):
            self.assertIn(marker, selection)
        adapter = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidBiometricDisable.kt").read_text()
        for marker in ("VaultSession.isCurrent(epoch)", "BiometricKeyStore.clear(context)", "synchronized(VaultSession.MutationLock)"):
            self.assertIn(marker, adapter)
        self.assertNotIn("BiometricKeyStore.save(", settings)
        enrollment = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/PasswordBiometricEnrollment.kt").read_text()
        for marker in ("key === verifiedKey", "!activity.isFinishing()", "!activity.isDestroyed()",
                       "VaultSession.isCurrent(generation)", "persist(activity, verifiedKey, { current() })", "if (key !== verifiedKey) return@persisted",
                       "owned.fill(0)", "check(!pending)"):
            self.assertIn(marker, enrollment)
        store = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/BiometricKeyStore.kt").read_text()
        guarded = store.split("vaultKey: ByteArray, permitted: () -> Boolean", 1)[1].split("fun load(", 1)[0]
        self.assertGreaterEqual(guarded.count("if (!permitted())"), 3)
        self.assertLess(guarded.rindex("if (!permitted())"), guarded.index(".putString(PREF_ENCRYPTED_KEY"))

    def test_visible_android_shell_and_remaining_routes_are_common(self):
        base = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities"
        main = read_main_activity()
        controller = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/View/AndroidVaultController.kt").read_text()
        self.assertIn("showControls = true", controller)
        # The native shell is deleted, not hidden: one frame, one Compose host, no second bar.
        # The frame is one FrameLayout built in the activity, carrying the id the vault mounts into.
        self.assertFalse((ROOT / "app/src/main/res/layout/activity_main.xml").exists())
        self.assertIn("content.id = R.id.cardList", main)
        for view in ("main_app_bar", "speedDialScroll", "speedDialOverlay", "speedDial", "fab_main_layout",
                     "entry_categories", "drawer_layout", "emptyListView"):
            self.assertNotIn(f"R.id.{view}", main, view)
        actions = main.split("val actions = VaultActions(", 1)[1].split("fun showEntryCategory", 1)[0]
        for callback in ("onOpenSettings", "onHardwareOath", "onLock", "onQueryChange", "onSelectCategory",
                         "onClearFilters"):
            self.assertIn(callback + " =", actions)
        self.assertIn(".guarded { VaultSession.isCurrent(generation)", actions)
        self.assertNotIn("AlertDialog.Builder", main)
        settings = (base / "SettingsActivity.kt").read_text()
        self.assertNotIn('PortableToolItem("advanced"', settings)
        projection = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/SettingsOverviewProjection.kt").read_text()
        for key in ("authentication", "encryption"):
            self.assertIn(f'items["{key}"]', projection)
        self.assertIn("pendingMigrationImport !== pending", main)
        about = (base / "AboutPageHost.kt").read_text()
        self.assertIn("AboutScreenComposeView(", about)
        for field in ("artifactVersion", "licenseContent", "website"):
            self.assertIn(field, about)
        self.assertNotIn("LibsBuilder", about)

    def test_setup_shell_and_scanner_controls_are_common_with_native_adapters(self):
        intro = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/IntroScreenActivity.kt").read_text()
        self.assertIn("SetupWizardComposeView(", intro)
        for retired in ("SetupShellComposeView(", ".fragment(", "addSlide(", "SimpleSlide.Builder()"):
            self.assertNotIn(retired, intro)
        shell = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/SharedSetupShell.kt").read_text()
        self.assertIn("content: @Composable () -> Unit", shell)
        scanner = (ROOT / "ios/App/Sources/QrCameraScanner.swift").read_text()
        self.assertIn("controls.viewController(actions: self)", scanner)
        self.assertNotIn("UIButton", scanner)
        self.assertIn("scanner?.stopScanning()", scanner)
    def test_busy_shared_pages_disable_controls_as_well_as_guarding_hosts(self):
        rows = (FOUNDATION / "SharedSurfaceRows.kt").read_text()
        # A row is active only when the page is and the row is; one statement, every kind of row.
        self.assertIn("val active = enabled && row.enabled", rows)
        self.assertIn(".clickable(active) { if (active) onAction(row.key) }", rows)
        self.assertIn("if (active) onAction(row.key)", rows)
        page = rows.split("fun SharedSurfacePage(", 1)[1].split("/** The inset", 1)[0]
        self.assertIn("enabled = !busy", page)
        for name in ("SharedVaultToolsScreen.kt", "SharedHardwareKeysScreen.kt"):
            self.assertIn("busy = busy", (FOUNDATION / name).read_text(), name)

    def test_setup_shell_busy_and_completion_state_reaches_buttons(self):
        intro = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/IntroScreenActivity.kt").read_text()
        self.assertIn("wizardView?.render(navigationBusy(), setupFinished)", intro)
        self.assertIn("activeTask != null || firstRunRestoreTask != null || firstRunPasswordDialog != null", intro)
        shell = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/SharedSetupShell.kt").read_text()
        self.assertIn("enabled = step > 0 && !busy && !completed", shell)
        self.assertIn("enabled = !busy && (step < count - 1 || completed)", shell)
        wizard = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/SharedSetupWizard.kt").read_text()
        back = wizard.split("fun goBack() {", 1)[1].split("\n    }", 1)[0]
        self.assertIn("if (closed || busy || completed || step == SharedSetupSteps.CREDENTIALS) return", back)
        forward = wizard.split("fun goNext(): SetupAdvance {", 1)[1].split("\n    }", 1)[0]
        self.assertIn("if (closed || busy) return SetupAdvance.BLOCKED", forward)
        self.assertIn("if (step == SharedSetupSteps.COMPLETION) return if (completed) SetupAdvance.FINISH", forward)
    def test_settings_policy_and_encryption_feedback_use_shared_banner(self):
        settings = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt").read_text()
        self.assertNotIn("Toast.makeText(this, R.string.settings_save_failed", settings)
        self.assertNotIn("Snackbar.make(snackbarAnchor(), R.string.settings_toast_encryption_", settings)
        self.assertIn("feedbackTimer.show(page, message)", settings)
        for marker in ("override fun onVaultLocked() {", "override fun onDestroy() {"):
            self.assertIn("clearSettingsFeedback()", settings.split(marker, 1)[1].split("\n    }", 1)[0])
        common = (FOUNDATION / "SharedVaultScreen.kt").read_text()
        self.assertIn("SharedFeedbackBanner(toast, onDismissToast)", common)
        self.assertIn("liveRegion = LiveRegionMode.Polite", common)
        bridge = (ROOT / "ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt").read_text()
        self.assertIn("revision == noticeRevision", bridge)
        self.assertIn("VaultWorkspacePage(", bridge)
        self.assertIn("onDismissNotice = { dismissNotice(revision) }", bridge)

    def test_settings_export_feedback_and_import_authority_are_host_guarded(self):
        settings = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt").read_text()
        export = settings.split("private fun startPreferencesExport(", 1)[1].split("private fun confirmPreferencesImport(", 1)[0]
        self.assertNotIn("Toast.makeText", export)
        self.assertIn("publishPreferencesExportCompletion", export)
        self.assertIn("preferencesExportFlow.save(uri.toString())", export)
        common = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PreferencesExportFlow.kt").read_text()
        self.assertIn("currentGeneration == epoch", common)
        self.assertIn("finally { pending.clear(); busy = false }", common)
        confirm = settings.split("private fun confirmPreferencesImport(", 1)[1].split("private fun completeSettingsDocumentPicker(", 1)[0]
        self.assertIn("ownsHost() && overviewSessionReady() && canGoBack", confirm)
        common_import = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PreferencesImportFlow.kt").read_text()
        self.assertLess(common_import.index("if (!admission.beginApply(port))"), common_import.index("val applying = bytes.copyOf()"))
        admission = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PreferencesImportAdmission.kt").read_text()
        self.assertIn("port.authorized() && port.generation() == generation && generation >= 0 && phase != Phase.CLOSED", admission)
        apply_gate = admission.split("fun beginApply(", 1)[1].split("fun complete(", 1)[0]
        self.assertIn("if (!live(port)) { close(); return false }", apply_gate)
        for marker in ("override fun onVaultLocked() {", "override fun onDestroy() {"):
            self.assertIn("clearPreferencesExport()", settings.split(marker, 1)[1].split("\n    }", 1)[0])

    def test_biometric_password_enrollment_pending_is_visible_and_failure_is_nonfatal(self):
        auth = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/AuthenticateActivity.kt").read_text()
        self.assertIn("biometricPending || passwordEnrollment.pending", auth)
        self.assertIn("sharedAuthentication?.enableBiometrics == true && canEnrollBiometrics()", auth)
        self.assertIn("passwordEnrollment.start(verified.key.takeBytes(), generation)", auth)
        enrollment = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/PasswordBiometricEnrollment.kt").read_text()
        for marker in ("settings_toast_biometric_turned_on", "settings_toast_biometric_cancelled",
                       "settings_toast_biometric_save_failed", "complete(true)"):
            self.assertIn(marker, enrollment)

    def test_import_completion_handoff_contains_only_metadata_and_checks_session(self):
        settings = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt").read_text()
        save = settings.split("private fun saveImportFeedback(", 1)[1].split("private fun restoreImportFeedback(", 1)[0]
        self.assertNotIn("putString", save)
        self.assertNotIn("putByteArray", save)
        self.assertIn("VaultSession.isCurrent(feedback.generation)", save)
        restore = settings.split("private fun restoreImportFeedback(", 1)[1].split("private companion object", 1)[0]
        self.assertIn("VaultSession.isCurrent(generation)", restore)
        self.assertIn("showSettingsFeedback(success + detail)", restore)
        self.assertIn("importFeedback = null", restore)
        imports = settings.split("private fun confirmPreferencesImport(", 1)[1].split("private fun completeSettingsDocumentPicker(", 1)[0]
        self.assertNotIn("Toast.makeText", imports)

    def test_active_settings_feedback_has_no_native_toast_or_snackbar(self):
        settings = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt").read_text()
        active = settings.split("open class SettingsFragment", 1)[0]
        self.assertNotIn("Toast.makeText", active)
        self.assertNotIn("Snackbar.make", active)
        validation = active.split("private fun confirmPreferencesImport(", 1)[1].split("private fun completeSettingsDocumentPicker(", 1)[0]
        self.assertEqual(validation.count("flow.readPreview()"), 1)
        self.assertNotIn("isReadablePreferences", validation)
        native_import = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidPreferencesImportFlow.kt").read_text()
        self.assertIn("WrongPlatformException", native_import)
        self.assertIn("R.string.preferences_import_wrong_platform else R.string.preferences_import_failed", validation)

    def test_settings_shared_callbacks_keep_feedback_and_live_guards_without_legacy_widgets(self):
        settings = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt").read_text()
        self.assertNotIn("Toast.makeText", settings)
        self.assertNotIn("Snackbar.make", settings)
        self.assertNotIn("setOnPreferenceChangeListener", settings)
        self.assertNotIn("findPreference", settings)
        login = settings.split("private fun showSharedBackupPasswordSource", 1)[1].split("private fun ", 1)[0]
        self.assertIn("AndroidBackupSourceSettings.flow(", login)
        self.assertIn("overviewSessionReady()", login)
        biometric = settings.split("private fun showSharedBiometric", 1)[1].split("private fun showSharedKeyStoreReset", 1)[0]
        self.assertIn("overviewSessionReady()", biometric)
        self.assertIn("ownsHost() && canGoBack && overviewSessionReady()", biometric)
        self.assertIn("AndroidBiometricDisable.flow(this)", biometric)
        self.assertNotIn("BiometricKeyStore.clear(this)", biometric)

    def test_backup_picker_failures_use_session_guarded_shared_feedback(self):
        backup = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/BackupActivity.kt").read_text()
        self.assertNotIn("Toast.makeText(this, R.string.backup_toast_file_selection_failed", backup)
        self.assertNotIn("Toast.makeText(this, R.string.backup_toast_no_location", backup)
        helper = backup.split("private fun showBackupFeedback(", 1)[1].split("private fun notifyBackupState(", 1)[0]
        self.assertIn("if (!canOperate()) return", helper)
        self.assertIn("feedbackTimer.show(page, message)", helper)
        for marker in ("override fun onVaultLocked() {", "override fun onDestroy() {"):
            self.assertIn("clearBackupFeedback()", backup.split(marker, 1)[1].split("\n    }", 1)[0])

    def test_backup_nonclosing_failures_and_provider_errors_use_shared_banner(self):
        backup = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/BackupActivity.kt").read_text()
        self.assertIn("showBackupFeedback(result.messageId.takeIf { it != 0 } ?: R.string.backup_toast_export_failed)", backup)
        self.assertIn('completedBackupNotice = "export_success"', backup)
        self.assertNotIn("notifyBackupState(successMessage, result.payload)", backup)

    def test_vault_picker_feedback_uses_live_frame_and_shared_banner(self):
        main = read_main_activity()
        self.assertNotIn("Toast.makeText(this, R.string.backup_toast_file_selection_failed", main)
        helper = main.split("internal fun showVaultFeedback(", 1)[1].split("override fun onVaultLocked", 1)[0]
        self.assertIn("adapter?.encryptionKey !== key", helper)
        self.assertIn("VaultSession.isCurrent(composeVaultGeneration)", helper)
        self.assertIn("feedbackTimer.show(page, message)", helper)
        bridge = (ROOT / "ui-foundation/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultView.kt").read_text()
        self.assertNotIn("SharedFeedbackPage(", bridge)
        self.assertIn("toast = notice", bridge)
        self.assertIn("onDismissToast = { dismissNotice(revision) }", bridge)
        self.assertIn('notice = ""', bridge.split("fun clear()", 1)[1])

    def test_backup_success_result_handoff_is_allowlisted_and_session_bound(self):
        backup = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/BackupActivity.kt").read_text()
        finish = backup.split("fun finishWithResult()", 1)[1].split("override fun onSupportNavigateUp", 1)[0]
        self.assertIn('data.putExtra("backup_feedback_kind", it)', finish)
        self.assertIn("if (canOperate())", finish)
        self.assertNotIn("payload", finish)
        main = read_main_activity()
        handoff = main.split("private fun acceptBackupFeedback(", 1)[1].split("private var pendingBiometricNotice", 1)[0]
        self.assertIn("VaultSession.isCurrent(generation)", handoff)
        self.assertIn('"export_success" -> R.string.backup_toast_export_success', handoff)
        self.assertIn("else -> return", handoff)
        delivery = main.split("internal fun deliverBackupFeedback() {", 1)[1].split("private var terminalAuthenticationFailure", 1)[0]
        self.assertIn("composeVaultGeneration != pending.first", delivery)
        self.assertIn("if (!feedbackForeground) return", delivery)
        self.assertLess(delivery.index("pendingBackupNotice = null // Consume before publishing"), delivery.index("showVaultFeedback(pending.second, pending.first)"))

    def test_vault_export_results_use_original_generation_and_shared_feedback(self):
        main = read_main_activity()
        self.assertIn("if (!feedbackForeground || !VaultSession.isCurrent(expectedGeneration)) return false", main)
        for prefix in ("email_export", "thunderbird_export", "sshboss_export", "password_export_csv"):
            # The staged payload and its generation travel as one shared take, not two fields.
            self.assertIn("completePendingExport(uri, staged.bytes, staged.generation,", main)
            self.assertIn(f"R.string.{prefix}_success, R.string.{prefix}_failed)", main)
            self.assertNotIn(f"Toast.makeText(this, if (saved) R.string.{prefix}_success", main)
        self.assertIn("showVaultFeedback(if (saved) successToast else failureToast, generation)", main)
        self.assertIn("showVaultFeedback(if (saved) R.string.password_export_success else R.string.password_export_failed, generation)", main)

    def test_import_completion_notices_and_email_retry_keep_original_session(self):
        main = read_main_activity()
        for kind in ("email", "password", "thunderbird", "sshboss"):
            self.assertIn(f"showVaultFeedback(R.string.{kind}_import_success, generation)", main)
            self.assertNotIn(f"Toast.makeText(this, R.string.{kind}_import_success", main)
        email = main.split("fun MainActivity.importEmailDocument(", 1)[1].split("fun MainActivity.saveEmailExport(", 1)[0]
        self.assertIn("emailImportPrompt !== pending.host", email)
        self.assertIn("emailImportBytes !== bytes", email)
        self.assertIn("current.encryptionKey !== VaultSession.getKey()", email)
        self.assertIn("importEmailBytes(bytes, password, generation)", email)
        self.assertIn("thunderbirdImportPrompt !== pending.host || thunderbirdImportPreview !== incoming", main)

    def test_migration_completion_and_no_data_notices_use_shared_feedback(self):
        main = read_main_activity()
        confirmation = main.split("fun MainActivity.showMigrationConfirmation(", 1)[1].split("\n    private fun ", 1)[0]
        self.assertNotIn("Toast.makeText", confirmation)
        self.assertIn("showVaultFeedback(R.string.google_import_save_failed, epoch)", confirmation)
        self.assertIn("outcome.added, outcome.skipped + issuerSelection.skipped), epoch)", confirmation)
        for prefix in ("email", "thunderbird", "sshboss"):
            self.assertIn(f"showVaultFeedback(R.string.{prefix}_export_empty)", main)
            self.assertNotIn(f"Toast.makeText(this, R.string.{prefix}_export_empty", main)

    def test_google_batch_progress_warnings_are_in_shared_modal_message(self):
        main = read_main_activity()
        batch = main.split("fun MainActivity.addMigrationQRCode(", 1)[1].split("fun MainActivity.migrationPreview(", 1)[0]
        self.assertNotIn("Toast.makeText", batch)
        for key, resource in (("payloadDuplicatePart", "already_scanned"),
                              ("payloadDifferentExport", "wrong_batch"),
                              ("payloadExpectedMigration", "expected_qr")):
            self.assertIn(f"{key} = getString(R.string.google_import_{resource})", batch)
        self.assertIn("showMigrationProgress(R.string.google_import_scan_failed)", batch)
        self.assertIn('feedbackId?.let { "\\n\\n" + getString(it) }', batch)
        self.assertIn("reportFailure = false", batch)
        self.assertIn("showMigrationProgress(R.string.backup_toast_file_selection_failed)", batch)

    def test_standalone_qr_and_batch_wrong_format_feedback_use_visible_shared_surface(self):
        main = read_main_activity()
        qr = main.split("fun MainActivity.addQRCode(", 1)[1].split("fun MainActivity.openUriImportDialog(", 1)[0]
        self.assertNotIn("Toast.makeText", qr)
        self.assertIn("showMigrationProgress(R.string.google_import_expected_qr)", qr)
        self.assertIn("showVaultFeedback(R.string.toast_invalid_qr_code, epoch)", qr)
        uri = main.split("fun MainActivity.openUriImportDialog(", 1)[1].split("\n    private fun ", 1)[0]
        self.assertNotIn("Toast.makeText", uri)
        self.assertIn("reportFailure = !handingOff", uri)
        save = main.split("fun MainActivity.saveImportedEntry(", 1)[1].split("private inner class", 1)[0]
        self.assertIn("showVaultFeedback(failureMessage, epoch)", save)

    def test_image_decoder_reports_failures_to_visible_shared_host(self):
        decoder = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/ScanQRCodeFromFile.kt").read_text()
        reporting = decoder.split("fun scanQRImageReporting(", 1)[1]
        self.assertNotIn("Toast.makeText", reporting)
        self.assertIn("onFailure(R.string.toast_file_load_error)", reporting)
        self.assertIn("onFailure(message)", reporting)
        main = read_main_activity()
        self.assertIn("scanQRImageReporting(this, intent.data) { scanFailure = it }", main)
        self.assertIn("showMigrationProgress(scanFailure)", main)
        self.assertIn("showVaultFeedback(it, scanGeneration)", main)

    def test_export_preparation_feedback_and_selector_ownership(self):
        main = read_main_activity()
        for method, owner in (("chooseEmailExport", "emailExportSelectionDialog"), ("chooseThunderbirdExport", "thunderbirdExportSelectionDialog")):
            section = main.split(f"fun MainActivity.{method}(", 1)[1].split("\n    internal fun ", 1)[0]
            self.assertIn("val owned = isOwned()", section)
            self.assertIn("if (!owned) return@CredentialExportSelectionComposeView", section)
            self.assertNotIn("Toast.makeText", section)
            self.assertIn(", selectionGeneration)", section)
        sshboss = main.split("fun MainActivity.prepareSshBossExport(", 1)[1].split("fun MainActivity.saveSshBossExport(", 1)[0]
        self.assertNotIn("Toast.makeText", sshboss)

    def test_remaining_transfer_read_and_csv_preparation_notices_are_shared(self):
        main = read_main_activity()
        for marker in ("fun MainActivity.requestPasswordCsvExport(", "fun MainActivity.importEmailDocument(", "fun MainActivity.openPasswordImportDialog(", "fun MainActivity.importThunderbirdDocument(", "fun MainActivity.importSshBossDocument("):
            section = main.split(marker, 1)[1].split("\n    internal fun ", 1)[0]
            self.assertNotIn("Toast.makeText", section)
        self.assertIn("showVaultFeedback(R.string.backup_timestamp_save_failed)", main)
        self.assertIn("showVaultFeedback(R.string.password_export_csv_failed, generation)", main)
        self.assertIn("showTerminalAuthenticationFailure()", main)
        self.assertNotIn("Toast.makeText", main)

    def test_android_hosts_share_one_timed_notice_helper(self):
        helper = (HOST / "TimedNotice.kt").read_text()
        contract = (ROOT / "ui-foundation/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/host/NoticePage.kt").read_text()
        self.assertIn("interface NoticePage {", contract)
        self.assertIn("fun showNotice(message: String): Long", contract)
        self.assertIn("fun dismissNotice(revision: Long)", contract)
        self.assertIn("class TimedNotice(private val handler: Handler = Handler(Looper.getMainLooper())) {", helper)
        self.assertIn("pending?.let(handler::removeCallbacks)", helper)
        self.assertIn("val revision = page.showNotice(message)", helper)
        self.assertIn("Runnable { page.dismissNotice(revision) }", helper)
        self.assertIn("handler.postDelayed(expiry, SharedFeedback.DURATION_MS)", helper)
        for page in ("ui-foundation/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultView.kt",):
            self.assertIn("NoticePage", (ROOT / page).read_text())
        dialogs = (ROOT / "ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt").read_text()
        self.assertEqual(dialogs.count(", NoticePage {"), 2)
        about = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/AboutPageHost.kt").read_text()
        self.assertNotIn("Handler(Looper.getMainLooper()", about)
        self.assertIn("clearFeedback()", about.split("fun close() {", 1)[1].split("private fun clearFeedback", 1)[0])

    def test_about_feedback_uses_shared_page_and_cleans_up(self):
        about = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/AboutPageHost.kt").read_text()
        self.assertNotIn("Toast.makeText", about)
        self.assertIn("feedbackTimer.show(host, message)", about)
        # The page leaves with the frame now: close() is the destruction path the activity had.
        destruction = about.split("fun close() {", 1)[1].split("private fun clearFeedback", 1)[0]
        self.assertIn("clearFeedback()", destruction)
        self.assertIn("page?.close()", destruction)
        self.assertIn("container.removeView(it)", destruction)

    def test_recoverable_biometric_authentication_feedback_is_shared(self):
        auth = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/AuthenticateActivity.kt").read_text()
        callback = auth.split("private fun triggerBiometricUnlock(", 1)[1].split("override fun cancelTaskOnScreenOff", 1)[0]
        self.assertNotIn("Toast.makeText", callback)
        self.assertIn("sharedAuthentication?.showFeedback(error.message(this))", callback)
        form = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/SharedUnlockScreen.kt").read_text()
        self.assertIn("error: String? = null", form)
        self.assertIn("SharedStatusMessage(error)", form)

    def test_authentication_native_retry_paths_clear_shared_feedback(self):
        auth = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/AuthenticateActivity.kt").read_text()
        for marker, end in (("private fun startAuthTask(", "override fun onTaskFailure"), ("private fun triggerBiometricUnlock(", "override fun cancelTaskOnScreenOff")):
            section = auth.split(marker, 1)[1].split(end, 1)[0]
            self.assertIn("sharedAuthentication?.clearFeedback()", section)
        hardware = auth.split("private fun triggerHardwareUnlock()", 1)[1].split("private fun shouldOfferBiometric", 1)[0]
        self.assertIn("sharedAuthentication?.clearFeedback()", hardware)

    def test_hardware_operation_feedback_uses_shared_status_with_live_session(self):
        hardware = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/HardwareKeyActivity.kt").read_text()
        self.assertNotIn("Toast.makeText", hardware)
        helper = hardware.split("private fun showHardwareStatus(", 1)[1].split("private fun showComposeDialog", 1)[0]
        self.assertIn("if (!sessionReady()) return", helper)
        self.assertIn("hardwareStatus = activity.getString(message)", helper)
        self.assertIn("publishHardwarePage()", helper)
        self.assertIn("activity.getString(R.string.hardware_copy_done)", hardware)
        self.assertIn("showHardwareStatus(R.string.hardware_enroll_done)", hardware)
        self.assertIn("showHardwareStatus(R.string.hardware_no_candidates)", hardware)
        self.assertIn("if (result.items.isEmpty()) R.string.hardware_empty else R.string.hardware_title", hardware)
        consent = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidHardwareConsent.kt").read_text()
        self.assertIn("HardwareConsentText.PASSWORD_REQUIRED -> R.string.hardware_enroll_password_only", consent)

    def test_persistent_status_is_shared_across_tools_authentication_and_secret_forms(self):
        tools = (FOUNDATION / "SharedVaultToolsDialog.kt").read_text()
        self.assertIn("fun SharedStatusMessage(", tools)
        self.assertIn("liveRegion = LiveRegionMode.Polite", tools)
        self.assertIn("SharedStatusMessage(message)", (FOUNDATION / "SharedSurfaceRows.kt").read_text())
        self.assertIn("if (!message.isNullOrEmpty())", tools)
        # The frame's status slot is the one renderer; BiometricEnableDialog composes its two
        # error sources into that slot instead of drawing a second line.
        for path, message in ((FOUNDATION / "BiometricEnableDialog.kt", "operationError ?: error"),
            (FOUNDATION.parent / "unlock/HardwareUnlockDialog.kt", "error")):
            self.assertIn(f"message = {message}", path.read_text())
        native = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/HardwareUnlockActivity.kt").read_text()
        self.assertNotIn("Toast.makeText", native)
        self.assertIn("unlockError = getString(R.string.hardware_failed)", native)

    def test_common_dialog_errors_use_one_status_renderer(self):
        # The renderer is the frame's now; a dialog only decides which words reach it.
        names = ("SharedPasswordImportDialog", "SharedPasswordEntryDialog", "SharedEntryPinDialog",
            "SharedManualEntryDialog", "SharedEmailSettingsDialog", "SharedEmailPasswordDialog", "SharedEmailEditDialog",
            "SharedEmailAccountDialog", "SharedCardLayoutDialog", "PreferencesImportDialog", "PreferencesExportDialog",
            "PasswordChangeDialog", "SshBossImportDialog", "SshBossExportDialog",
            "EntryConfirmationDialog", "EncryptedRestoreDialog", "EmailImportDialog", "AutoLockDialog", "EncryptedExportDialog")
        for name in names:
            body = (FOUNDATION / f"{name}.kt").read_text()
            self.assertIn("SharedDialogFrame(", body, name)
            self.assertIn("message =", body, name)
        frame = (FOUNDATION / "DialogComponents.kt").read_text().split("fun SharedDialogFrame(", 1)[1]
        self.assertIn("SharedStatusMessage(message)", frame)
        self.assertIn("liveRegion", (FOUNDATION / "SharedVaultToolsDialog.kt").read_text())

    def test_backup_closing_failure_uses_allowlisted_destination_feedback(self):
        backup = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/BackupActivity.kt").read_text()
        self.assertNotIn("notifyBackupState(", backup)
        self.assertIn('"export_failed" else "import_failed"', backup)
        main = read_main_activity()
        self.assertIn('"export_failed" -> R.string.backup_toast_file_creation_failed', main)
        self.assertIn('"import_failed" -> R.string.backup_toast_import_failed', main)

    def test_android_hybrid_hosts_own_system_and_keyboard_insets_once(self):
        helper = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/ActivityContentInsets.kt").read_text()
        self.assertIn("WindowCompat.setDecorFitsSystemWindows(activity.getWindow(), false)", helper)
        for kind in ("systemBars", "displayCutout", "ime"):
            self.assertIn(f"WindowInsetsCompat.Type.{kind}()", helper)
        self.assertIn("WindowInsetsCompat.CONSUMED", helper)
        self.assertLess(helper.index("val bottom = content.paddingBottom"), helper.index("setOnApplyWindowInsetsListener"))
        base = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/ThemedActivity.kt").read_text()
        self.assertIn("ActivityContentInsets.install(this)", base)
        # The wizard inherits the themed base, so it must not install the handler a second time.
        intro = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/IntroScreenActivity.kt").read_text()
        self.assertIn("open class IntroScreenActivity : ThemedActivity()", intro)
        self.assertNotIn("ActivityContentInsets.install(this)", intro)
    def test_desktop_camera_is_explicit_and_uses_existing_import_review(self):
        host = (ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt").read_text()
        self.assertIn("UriImportFlowContent(ImportSurface.Uri(", host)
        self.assertIn("CameraCaptureRequest(", host)
        self.assertIn("CameraCaptureDialog(", (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/UriImportFlow.kt").read_text())
        self.assertIn("DesktopQrCamera.capture(device, permitted)", host)
        self.assertIn("uriImporter.pending === importRequest", host)
        self.assertIn("cameraInput = cameraInput", host)
        camera = (ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/qr/DesktopQrCamera.kt").read_text()
        self.assertIn("TimeUnit.SECONDS.toNanos(10)", camera)
        self.assertIn("process.destroyForcibly()", camera)
        self.assertIn("bytes.fill(0)", camera)
        self.assertNotIn("Runtime.getRuntime().exec", camera)
