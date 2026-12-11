"""Structural contracts for shared feedback; Kotlin gates separately type-check the hosts.

These do not execute Compose or assert runtime layout/accessibility behavior.
"""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
UI = ROOT / "ui/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
FOUNDATION = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
HOST = ROOT / "ui/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host"


class SharedUiFeedbackTest(unittest.TestCase):
    def test_email_adapters_forward_host_error_text(self):
        for name in ("EmailSettingsDialog", "EmailPasswordDialog"):
            with self.subTest(name=name):
                text = (UI / (name + ".kt")).read_text()
                self.assertIn("errorText: String? = null", text)
                self.assertIn("errorText = errorText,", text)
        host = (ROOT / "ui/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt").read_text()
        for name in ("EmailSettingsComposeView", "EmailPasswordComposeView"):
            body = host.split("class " + name + "(", 1)[1].split("\n/**", 1)[0]
            self.assertIn("failed = errorText != null", body)
            self.assertIn("errorText = errorText", body)
            self.assertIn("else errorText = error", body)

    def test_desktop_notice_uses_shared_banner(self):
        screen = (UI / "VaultScreen.kt").read_text()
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
        self.assertNotIn("VaultToolsComposeView", (ROOT / "ui/src/androidMain/kotlin/com/fairuniversal/"
                                                          "offlineotp/ui/host/ComposeDialogViews.kt").read_text())
        self.assertIn("vaultToolGroups(actions, strings)", (UI / "VaultToolsBar.kt").read_text())
        main = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/MainActivity.kt").read_text()
        # The hidden toolbar menu and the tools dialog it opened are gone: the shared tools bar is
        # the only tool surface, and it dispatches the same callbacks through the guarded frame.
        self.assertNotIn("id == R.id.action_tools", main)
        self.assertNotIn("openVaultToolsDialog", main)
        frame = main.split("view.render(published.state, VaultActions(", 1)[1].split("fun showEntryCategory", 1)[0]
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
        main = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/MainActivity.kt").read_text()
        body = main.split("private fun openArchiveExportDialog()", 1)[1].split("private fun openCardDisplayDialog(", 1)[0]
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
        main = (base / "MainActivity.kt").read_text()
        for callback in ("onExportEncrypted", "onRestoreEncrypted", "onExportPreferences", "onImportPreferences"):
            self.assertIn(callback + " = { launch", main)

    def test_preferences_export_disclosure_is_shared_by_all_builds(self):
        dialog = (FOUNDATION / "PreferencesExportDialog.kt").read_text()
        self.assertIn("allowBackupPassword: Boolean = false", dialog)
        self.assertIn("mutableStateOf(false)", dialog)
        self.assertIn("allowBackupPassword && includeBackupPassword", dialog)
        self.assertIn("includeBackupPassword = false", dialog)
        android = (ROOT / "ui/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt").read_text()
        self.assertIn("PreferencesExportDialog(", android)
        self.assertIn("allowBackupPassword = true", android)
        desktop = (ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt").read_text()
        self.assertIn("PreferencesExportDialog(", desktop)
        ios = (ROOT / "ui-foundation/src/iosMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PortableVaultViewController.kt").read_text()
        self.assertIn('"prefsExportConfirm" -> PreferencesExportDialog(', ios)
        swift = (ROOT / "ios/App/Sources/ComposeVaultHost.swift").read_text()
        action = swift.split('case "prefsExport":', 1)[1].split('case "biometric":', 1)[0]
        self.assertIn('openSurface("prefsExportConfirm")', action)
        self.assertNotIn("PreferencesExport.export", action)
        self.assertIn('"autoLock", "prefsExportConfirm", "prefsConfirm"', swift)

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
        self.assertIn("Backup contains ${workflow.count} entries", backup)
        self.assertIn("pendingRestoreWorkflow === workflow && workflow.confirm(ticket, VaultSession.generation(), canOperate(), replace)", backup)

    def test_backup_overview_is_visible_compose_with_shared_group_renderer(self):
        import xml.etree.ElementTree as ET
        backup = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/BackupActivity.kt").read_text()
        self.assertIn("VaultPageComposeView(this, VaultPageBody.BACKUPS_ANDROID, { key ->\n"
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
        self.assertIn("SharedSurfacePage(", screen)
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
        # The per-account keys come from the shared vocabulary (ui-model HardwarePageAction), so the
        # row the page renders and the tap it dispatches cannot disagree about the format.
        self.assertIn("HardwarePageAction.accountKey(listRevision, index)", activity)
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
        self.assertIn("VaultPageComposeView(this, VaultPageBody.SETTINGS_ANDROID, ::dispatchSettingsOverviewAction)",
                      settings)
        self.assertNotIn("PreferenceFragment", settings)
        self.assertNotIn("getFragmentManager()", settings)
        self.assertNotIn("STATE_ADVANCED_SETTINGS", settings)
        self.assertNotIn("returnToSettingsOverview()", settings)
        self.assertIn("overviewGeneration = VaultSession.generation()", settings)
        self.assertIn("VaultSession.getKey() === encryptionKey", settings)
        for dialog in ("CardDisplayComposeView", "AutoLockComposeView", "MultiChoiceSelectionComposeView"):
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
        host = (ROOT / "ui/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt").read_text()
        page_host = host.split("class VaultPageComposeView(", 1)[1]
        # The host mounts the shared page content — the same composable the desktop draws in its
        # window — and the shared layer owns the frame and its Back row; the host supplies only the
        # on-back handler and the locale.
        self.assertIn("VaultSecondaryPageContent(", page_host)
        self.assertIn("onBack = { navigateBack() },", page_host)
        self.assertIn("if (closed || busy", page_host)
        # One adapter serves both pages: the two near-identical Android views are one class, which
        # is also what keeps the shared page the only thing either activity mounts.
        self.assertNotIn("class SettingsOverviewComposeView(", host)
        self.assertNotIn("class BackupOverviewComposeView(", host)

    def test_tap_preferences_use_shared_single_choice_with_guarded_typed_persistence(self):
        settings = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt").read_text()
        section = settings.split("private fun showSharedTapAction", 1)[1].split("private fun showSharedSearchFields", 1)[0]
        self.assertIn("SingleChoiceSelectionComposeView(", section)
        self.assertIn("labels.size != modes.size", section)
        self.assertIn("VaultSession.isCurrent(generation)", section)
        self.assertIn("applyTapAction(this, doubleTap, modes[index])", section)
        for key in ("singleTap", "doubleTap"):
            self.assertIn('PortableToolItem("' + key + '"', settings)
        shared = (FOUNDATION / "MultiChoiceSelectionDialog.kt").read_text()
        self.assertIn("fun SingleChoiceSelectionDialog(", shared)
        self.assertIn("remember(inputKey)", shared)
        self.assertIn("selected in items.indices", shared)
        host = (ROOT / "ui/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt").read_text().split("class SingleChoiceSelectionComposeView(", 1)[1]
        self.assertIn("consumed || dismissals > 0 || index !in choices.indices", host)

    def test_screen_privacy_uses_shared_form_without_changing_other_checklist_defaults(self):
        settings = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt").read_text()
        form = settings.split("private fun showSharedScreenPrivacy", 1)[1].split("private fun showSharedTapAction", 1)[0]
        for marker in ("MultiChoiceSelectionComposeView(", "allowEmpty = true", "indices.all { it in 0..2 }",
                       "isOwned()", "VaultSession.isCurrent(generation)",
                       "applyScreenPrivacy(this, ScreenPrivacySelection(", "applyScreenshotPolicyForForeground()"):
            self.assertIn(marker, form)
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
        form = settings.split("private fun showSharedAppearance", 1)[1].split("private fun showSharedScreenPrivacy", 1)[0]
        for marker in ("SingleChoiceSelectionComposeView(", "labels.size != values.size", "values.distinct()",
                       "VaultSession.isCurrent(generation)", "applyAppearanceValue(this, preference, values[index])"):
            self.assertIn(marker, form)
        self.assertLess(form.index("closeHost()", form.index("onConfirm =")), form.index("applyAppearanceValue"))
        for key in ("language", "themeMode", "theme", "blackAuto"):
            self.assertIn('PortableToolItem("' + key + '"', settings)
        adapter = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/AndroidPreferencesPort.kt").read_text()
        self.assertIn("value !in context.resources.getStringArray(preference.valuesId)", adapter)
        self.assertIn('editor.putBoolean(context.getString(preference.keyId), value == "true")', adapter)

    def test_reveal_and_input_protection_use_shared_forms_with_platform_bounds(self):
        settings = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt").read_text()
        numeric = settings.split("private fun showSharedRevealTimeout", 1)[1].split("private fun showSharedInputProtection", 1)[0]
        for marker in ("NumericPreferenceComposeView(", "R.integer.settings_min_tap_to_reveal_timeout",
                       "R.integer.settings_max_tap_to_reveal_timeout", "VaultSession.isCurrent(generation)",
                       "applyRevealTimeout(this, seconds)"):
            self.assertIn(marker, numeric)
        protection = settings.split("private fun showSharedInputProtection", 1)[1].split("private fun showSharedAppearance", 1)[0]
        for marker in ("MultiChoiceSelectionComposeView(", "allowEmpty = true", "indices.all { it in 0..2 }",
                       "VaultSession.isCurrent(generation)", "InputProtectionSelection(0 in indices, 1 in indices, 2 in indices)"):
            self.assertIn(marker, protection)
        host = (ROOT / "ui/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt").read_text().split("class NumericPreferenceComposeView(", 1)[1]
        self.assertIn("EntryCounterDialog(", host)
        self.assertIn("text.toIntOrNull() ?: return", host)
        self.assertIn("consumed || dismissals > 0 || value !in minimum..maximum", host)

    def test_shared_backup_preferences_keep_retention_warning_and_platform_persistence(self):
        settings = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt").read_text()
        form = settings.split("private fun showSharedBackupRetention", 1)[1].split("private fun showSharedRevealTimeout", 1)[0]
        for marker in ("SingleChoiceSelectionComposeView(", "message = getString(R.string.settings_desc_auto_backup_keep)",
                       "VaultSession.isCurrent(generation)", "applyBackupRetention(this, requireNotNull(values[index]))"):
            self.assertIn(marker, form)
        files = settings.split("private fun showSharedBackupFiles", 1)[1].split("private fun showSharedBackupRetention", 1)[0]
        self.assertIn("allowEmpty = true", files)
        self.assertIn("indices.all { it in 0..1 }", files)
        self.assertIn("BackupFileSelection(0 in indices, 1 in indices)", files)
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
        behavior = settings.split("private fun showSharedVaultBehavior", 1)[1].split("private fun showSharedTagBehavior", 1)[0]
        for marker in ("MultiChoiceSelectionComposeView(", "allowEmpty = true", "indices.all { it in 0..2 }",
                       "VaultSession.isCurrent(generation)", "VaultBehaviorSelection(0 in indices, 1 in indices, 2 in indices)"):
            self.assertIn(marker, behavior)
        tags = settings.split("private fun showSharedTagBehavior", 1)[1].split("private fun showSharedBackupFiles", 1)[0]
        for marker in ("SingleChoiceSelectionComposeView(", "Constants.TagFunctionality.values().firstOrNull",
                       "values.any { it == null }", "VaultSession.isCurrent(generation)", "applyTagBehavior(this, requireNotNull(values[index]))"):
            self.assertIn(marker, tags)
        adapter = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/AndroidPreferencesPort.kt").read_text()
        self.assertIn("mode: Constants.TagFunctionality", adapter)
        for key in ("minimize_on_copy", "focus_search_on_start", "hide_global_timeout"):
            self.assertIn("R.string.settings_key_" + key, adapter)


    def test_auto_backup_mode_keeps_off_available_and_rechecks_readiness(self):
        settings = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt").read_text()
        form = settings.split("private fun showSharedAutoBackupMode", 1)[1].split("private fun showSharedVaultBehavior", 1)[0]
        self.assertIn("SingleChoiceSelectionComposeView(", form)
        self.assertIn("ready || values[it] == Constants.AutoBackup.OFF", form)
        self.assertIn("VaultSession.isCurrent(generation)", form)
        adapter = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/AndroidPreferencesPort.kt").read_text().split("fun Settings.applyAutoBackupMode", 1)[1]
        self.assertIn("mode != Constants.AutoBackup.OFF && BackupHelper.autoBackupType(context) != Constants.BackupType.ENCRYPTED", adapter)
        common = (FOUNDATION / "MultiChoiceSelectionDialog.kt").read_text().split("fun SingleChoiceSelectionDialog", 1)[1]
        self.assertIn("enabledIndices == null || selected in enabledIndices", common)
        host = (ROOT / "ui/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt").read_text().split("class SingleChoiceSelectionComposeView(", 1)[1]
        self.assertIn("permittedIndices != null && index !in permittedIndices", host)

    def test_policy_checklists_only_configure_allowlisted_future_actions(self):
        settings = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt").read_text()
        form = settings.split("private fun showSharedPolicyChecklist", 1)[1].split("private fun showSharedAutoBackupMode", 1)[0]
        for marker in ("MultiChoiceSelectionComposeView(", "values.toSet() != policy.allowed", "allowEmpty = true",
                       "VaultSession.isCurrent(generation)", "NotificationHelper.requestNotificationPermission(this)",
                       "else if (!panic && chosen.isNotEmpty())"):
            self.assertIn(marker, form)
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
        hosts = (ROOT / "ui/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt").read_text()
        host = hosts.split("class SetupWizardComposeView(", 1)[1]
        self.assertIn("SharedSetupWizardScreen(state, strings, chrome,", host)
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
        for marker in ("AuthenticationComposeView(", "legacy.removeView(field)", "publishAuthentication()",
                       "sharedAuthentication?.close()", "result.getOrNull()?.fill(0)",
                       "!authForeground || authTaskRunning || biometricPending || hardwarePending"):
            self.assertIn(marker, auth)
        for marker in ("input.isSaveEnabled = false", "setAutoFillTextListener(autoFillTextListener)",
                       "IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS", "IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS"):
            self.assertIn(marker, auth)
        common = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/SharedUnlockScreen.kt").read_text()
        self.assertIn("credentialInput: (@Composable () -> Unit)? = null", common)
        self.assertNotIn("password: String", common)
        host = (ROOT / "ui/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt").read_text().split("class AuthenticationComposeView(", 1)[1]
        self.assertIn("AndroidView(factory = { field })", host)
        self.assertIn("closed || !foreground || busy", host)
        # The Android screen is the shared one: it supplies the field and the words, and draws no
        # row, button or title of its own.
        body = host.split("@Composable override fun Content()", 1)[1].split("\n}/**", 1)[0]
        self.assertIn("SharedUnlockScreen(", body)
        self.assertIn("credentialInput = {", body)
        for own in ("Text(", "Button(", "Column(", "SharedAuthenticationScreen"):
            self.assertNotIn(own, body, own)
        # The unlock activity still owns one layout, because the password field it moves into the
        # shared screen is a native view; that layout is the activity's whole content now, with no
        # frame and no app bar above it.
        layout = ET.parse(ROOT / "app/src/main/res/layout/content_authenticate.xml").getroot()
        self.assertEqual("FrameLayout", layout.tag)
        self.assertEqual("gone", layout[0].get("{http://schemas.android.com/apk/res/android}visibility"))
        authenticate = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/AuthenticateActivity.kt").read_text()
        self.assertIn("setContentView(content)", authenticate)
        self.assertNotIn("activity_container", authenticate)

    def test_backup_password_source_requires_consent_and_atomic_legacy_removal(self):
        settings = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt").read_text()
        source = settings.split("private fun showSharedBackupPasswordSource", 1)[1].split("private fun showSharedPolicyChecklist", 1)[0]
        for marker in ("SingleChoiceSelectionComposeView(", "DeleteConfirmationComposeView(",
                       "settings!!.hasLegacyBackupPassword(this)", "LoginBackupPolicy.usesLoginPassword(this)",
                       "applyBackupPasswordSource(this, useLogin = true, removeLegacy = true)"):
            self.assertIn(marker, source)
        self.assertEqual(2, source.count("VaultSession.isCurrent(generation)"))
        self.assertEqual(2, source.count("val owned = isOwned()"))
        adapter = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/AndroidPreferencesPort.kt").read_text().split("fun Settings.applyBackupPasswordSource", 1)[1].split("fun Settings.applyVaultCopyBackupSource", 1)[0]
        self.assertIn("useLogin && hasLegacyBackupPassword(context) && !removeLegacy", adapter)
        self.assertIn("useLogin && removeLegacy", adapter)
        self.assertEqual(1, adapter.count(".commit()"))
        self.assertNotIn("settings_key_backup_password_enc", adapter)

    def test_separate_backup_password_uses_shared_shell_and_protected_input(self):
        settings = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt").read_text()
        # The shell, the protected field pair and their dismissal live in the one prompt both
        # preferences delegate to; the separate backup password adds its own write and feedback.
        form = settings.split("private fun showConfirmedSecretPrompt(", 1)[1].split("private fun showSharedBackupPasswordSource", 1)[0]
        for marker in ("ConfirmedSecretPreferenceComposeView(", "ConfirmedPasswordTransformationHelper.setup",
                       "password.isSaveEnabled = false", "IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS",
                       "IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS", "VaultSession.isCurrent(generation)",
                       "applySeparateBackupPassword(this, value)", "showTrackedSettingsPrompt(onDismiss = {", "releaseInput()"):
            self.assertIn(marker, form)
        self.assertNotIn("getBackupPasswordEnc()", form)
        adapter = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/AndroidPreferencesPort.kt").read_text().split("fun Settings.applySeparateBackupPassword", 1)[1]
        self.assertIn('if (value.isEmpty()) "" else', adapter)
        self.assertIn("EncryptionHelper.encrypt(pair.public, plain)", adapter)
        self.assertIn("finally { plain.fill(0) }", adapter)
        self.assertIn(".commit()", adapter)
        self.assertNotIn("settings_key_auto_backup_use_login", adapter)
        shared = (FOUNDATION / "ConfirmedSecretPreferenceDialog.kt").read_text()
        self.assertIn("credentialInput: @Composable () -> Unit", shared)
        self.assertNotIn("password: String", shared)

    def test_keystore_reset_has_one_guarded_shared_confirmation_for_both_routes(self):
        settings = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt").read_text()
        form = settings.split("private fun showSharedKeyStoreReset", 1)[1].split("private fun showSharedSeparateBackupPassword", 1)[0]
        for marker in ("DeleteConfirmationComposeView(", "settings!!.getSpecialFeatures() != true",
                       "isOwned()", "VaultSession.isCurrent(generation)",
                       "settings!!.getEncryption() == encryption", "R.string.settings_dialog_msg_clear_keystore_password",
                       "R.string.settings_dialog_msg_clear_keystore_keystore", "clearKeyStore()"):
            self.assertIn(marker, form)
        self.assertNotIn("findPreference", settings)
        self.assertIn('"resetKeyStore" -> showSharedKeyStoreReset()', settings)
        special = settings.split("private fun showSharedSpecialFeatures", 1)[1].split("private fun showSharedKeyStoreReset", 1)[0]
        self.assertIn("SingleChoiceSelectionComposeView(", special)
        self.assertIn("R.string.about_dialog_special_features", special)
        self.assertIn("applySpecialFeatures(this, index == 1)", special)

    def test_biometric_overview_enrollment_rechecks_ownership_at_persistence(self):
        settings = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt").read_text()
        self.assertIn('PortableToolItem("biometricUnlock"', settings)
        selection = settings.split("private fun showSharedBiometricSelection", 1)[1].split("private fun promptBiometricEnrollment", 1)[0]
        self.assertIn("SingleChoiceSelectionComposeView(", selection)
        self.assertIn("BiometricKeyStore.availability(this)", selection)
        enrollment = settings.split("private fun promptBiometricEnrollment", 1)[1].split("private fun verifyVaultPassword", 1)[0]
        for marker in ("host.biometricPrompt === view", "host.biometricEnrollmentRevision == revision",
                       "VaultSession.isCurrent(generation)", "permitted = { owned() }", "if (!owned()) return@save",
                       "vaultKey.fill(0)", "!owned() || pending"):
            self.assertIn(marker, enrollment)
        store = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/BiometricKeyStore.kt").read_text()
        guarded = store.split("vaultKey: ByteArray, permitted: () -> Boolean", 1)[1].split("fun load(", 1)[0]
        self.assertGreaterEqual(guarded.count("if (!permitted())"), 3)
        self.assertLess(guarded.rindex("if (!permitted())"), guarded.index(".putString(PREF_ENCRYPTED_KEY"))

    def test_visible_android_shell_and_remaining_routes_are_common(self):
        base = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities"
        main = (base / "MainActivity.kt").read_text()
        controller = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/View/AndroidVaultController.kt").read_text()
        self.assertIn("showControls = true", controller)
        # The native shell is deleted, not hidden: one frame, one Compose host, no second bar.
        # The frame is one FrameLayout built in the activity, carrying the id the vault mounts into.
        self.assertFalse((ROOT / "app/src/main/res/layout/activity_main.xml").exists())
        self.assertIn("content.id = R.id.cardList", main)
        for view in ("main_app_bar", "speedDialScroll", "speedDialOverlay", "speedDial", "fab_main_layout",
                     "entry_categories", "drawer_layout", "emptyListView"):
            self.assertNotIn(f"R.id.{view}", main, view)
        actions = main.split("view.render(published.state, VaultActions(", 1)[1].split("fun showEntryCategory", 1)[0]
        for callback in ("onOpenSettings", "onHardwareOath", "onLock", "onQueryChange", "onSelectCategory",
                         "onSelectSort", "onToggleTag", "onToggleUntagged", "onClearFilters"):
            self.assertIn(callback + " =", actions)
        self.assertIn(".guarded { VaultSession.isCurrent(generation)", actions)
        self.assertNotIn("AlertDialog.Builder", main)
        settings = (base / "SettingsActivity.kt").read_text()
        self.assertNotIn('PortableToolItem("advanced"', settings)
        for key in ("authentication", "encryption"):
            self.assertIn(f'PortableToolItem("{key}"', settings)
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
        bridge = (ROOT / "ui/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt").read_text()
        self.assertIn("revision == noticeRevision", bridge)
        self.assertIn("SharedFeedbackPage(notice", bridge)

    def test_settings_export_feedback_and_import_authority_are_host_guarded(self):
        settings = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt").read_text()
        export = settings.split("private fun startPreferencesExport(", 1)[1].split("private fun confirmPreferencesImport(", 1)[0]
        self.assertNotIn("Toast.makeText", export)
        self.assertIn("showSettingsFeedback", export)
        self.assertIn("VaultSession.isCurrent(generation)", export)
        self.assertIn("pending.zero()", export)
        confirm = settings.split("private fun confirmPreferencesImport(", 1)[1].split("private fun previewPreferencesImport(", 1)[0]
        self.assertLess(confirm.index("if (isOwned()"), confirm.index("bytes.copyOf()"))
        self.assertIn("VaultSession.isCurrent(generation)", confirm)
        for marker in ("override fun onVaultLocked() {", "override fun onDestroy() {"):
            self.assertIn("clearPreferencesExport()", settings.split(marker, 1)[1].split("\n    }", 1)[0])

    def test_biometric_enrollment_feedback_is_shared_and_pending_is_visible(self):
        settings = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt").read_text()
        enrollment = settings.split("private fun promptBiometricEnrollment(", 1)[1].split("private fun verifyVaultPassword(", 1)[0]
        self.assertNotIn("Toast.makeText", enrollment)
        self.assertIn("view.updateOperation(true)", enrollment)
        self.assertIn("view.updateOperation(false, msg)", enrollment)
        self.assertIn("host.showSettingsFeedback(R.string.settings_toast_biometric_turned_on)", enrollment)
        form = (FOUNDATION / "BiometricEnableDialog.kt").read_text()
        self.assertIn("enabled = !busy", form)
        self.assertIn("operationError ?: error", form)
        self.assertLess(form.index('password = ""', form.index("val submitted")), form.index("onConfirm(submitted)"))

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
        validation = active.split("private fun confirmPreferencesImport(", 1)[1].split("private fun applyPreferencesImport(", 1)[0]
        self.assertEqual(validation.count("val preview = previewPreferencesImport(bytes)"), 1)
        self.assertNotIn("isReadablePreferences", validation)
        self.assertIn("WrongPlatformException", validation)
        self.assertIn("R.string.preferences_import_wrong_platform else R.string.preferences_import_failed", validation)

    def test_settings_shared_callbacks_keep_feedback_and_live_guards_without_legacy_widgets(self):
        settings = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt").read_text()
        self.assertNotIn("Toast.makeText", settings)
        self.assertNotIn("Snackbar.make", settings)
        self.assertNotIn("setOnPreferenceChangeListener", settings)
        self.assertNotIn("findPreference", settings)
        login = settings.split("private fun showSharedBackupPasswordSource", 1)[1].split("private fun ", 1)[0]
        self.assertIn("confirmLegacyBackupPasswordRemoval()", login)
        self.assertIn("overviewSessionReady()", login)
        biometric = settings.split("private fun showSharedBiometric", 1)[1].split("private fun promptBiometricEnrollment", 1)[0]
        self.assertIn("overviewSessionReady()", biometric)
        self.assertIn("AuthMethod.PASSWORD", biometric)
        self.assertIn("promptBiometricEnrollment(this)", biometric)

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
        self.assertIn("showBackupFeedback(failureMessage)", backup)
        self.assertIn('completedBackupNotice = "export_success"', backup)
        self.assertNotIn("notifyBackupState(successMessage, result.payload)", backup)

    def test_vault_picker_feedback_uses_live_frame_and_shared_banner(self):
        main = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/MainActivity.kt").read_text()
        self.assertNotIn("Toast.makeText(this, R.string.backup_toast_file_selection_failed", main)
        helper = main.split("private fun showVaultFeedback(", 1)[1].split("override fun onVaultLocked", 1)[0]
        self.assertIn("adapter?.encryptionKey !== key", helper)
        self.assertIn("VaultSession.isCurrent(composeVaultGeneration)", helper)
        self.assertIn("feedbackTimer.show(page, message)", helper)
        bridge = (ROOT / "ui/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultComposeView.kt").read_text()
        self.assertIn("SharedFeedbackPage(notice", bridge)
        self.assertIn('notice = ""', bridge.split("fun clear()", 1)[1])

    def test_backup_success_result_handoff_is_allowlisted_and_session_bound(self):
        backup = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/BackupActivity.kt").read_text()
        finish = backup.split("fun finishWithResult()", 1)[1].split("override fun onSupportNavigateUp", 1)[0]
        self.assertIn('data.putExtra("backup_feedback_kind", it)', finish)
        self.assertIn("if (canOperate())", finish)
        self.assertNotIn("payload", finish)
        main = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/MainActivity.kt").read_text()
        handoff = main.split("private fun acceptBackupFeedback(", 1)[1].split("private val feedbackHandler", 1)[0]
        self.assertIn("VaultSession.isCurrent(generation)", handoff)
        self.assertIn('"export_success" -> R.string.backup_toast_export_success', handoff)
        self.assertIn("else -> return", handoff)
        self.assertIn("composeVaultGeneration != pending.first", handoff)
        self.assertLess(handoff.index("pendingBackupNotice = null\n        showVaultFeedback"), handoff.index("showVaultFeedback(pending.second)"))

    def test_vault_export_results_use_original_generation_and_shared_feedback(self):
        main = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/MainActivity.kt").read_text()
        self.assertIn("if (!VaultSession.isCurrent(expectedGeneration)) return", main)
        for prefix in ("email_export", "thunderbird_export", "linscp_export", "password_export_csv"):
            self.assertIn(f"completePendingExport(uri, bytes, generation, R.string.{prefix}_success, R.string.{prefix}_failed)", main)
            self.assertNotIn(f"Toast.makeText(this, if (saved) R.string.{prefix}_success", main)
        self.assertIn("showVaultFeedback(if (saved) successToast else failureToast, generation)", main)
        self.assertIn("showVaultFeedback(if (saved) R.string.password_export_success else R.string.password_export_failed, generation)", main)

    def test_import_completion_notices_and_email_retry_keep_original_session(self):
        main = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/MainActivity.kt").read_text()
        for kind in ("email", "password", "thunderbird", "linscp"):
            self.assertIn(f"showVaultFeedback(R.string.{kind}_import_success, generation)", main)
            self.assertNotIn(f"Toast.makeText(this, R.string.{kind}_import_success", main)
        email = main.split("private fun importEmailDocument(", 1)[1].split("private fun saveEmailExport(", 1)[0]
        self.assertIn("emailImportPrompt !== pending.host", email)
        self.assertIn("emailImportBytes !== bytes", email)
        self.assertIn("current.encryptionKey !== VaultSession.getKey()", email)
        self.assertIn("importEmailBytes(bytes, password, generation)", email)
        self.assertIn("thunderbirdImportPrompt !== pending.host || thunderbirdImportPreview !== incoming", main)

    def test_migration_completion_and_no_data_notices_use_shared_feedback(self):
        main = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/MainActivity.kt").read_text()
        confirmation = main.split("private fun showMigrationConfirmation(", 1)[1].split("\n    private fun ", 1)[0]
        self.assertNotIn("Toast.makeText", confirmation)
        self.assertIn("showVaultFeedback(R.string.google_import_save_failed, epoch)", confirmation)
        self.assertIn("outcome.added, outcome.skipped), epoch)", confirmation)
        for prefix in ("email", "thunderbird", "linscp"):
            self.assertIn(f"showVaultFeedback(R.string.{prefix}_export_empty)", main)
            self.assertNotIn(f"Toast.makeText(this, R.string.{prefix}_export_empty", main)

    def test_google_batch_progress_warnings_are_in_shared_modal_message(self):
        main = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/MainActivity.kt").read_text()
        batch = main.split("private fun addMigrationQRCode(", 1)[1].split("private fun migrationPreview(", 1)[0]
        self.assertNotIn("Toast.makeText", batch)
        for name in ("already_scanned", "wrong_batch", "scan_failed"):
            self.assertIn(f"showMigrationProgress(R.string.google_import_{name})", batch)
        self.assertIn('feedbackId?.let { "\\n\\n" + getString(it) }', batch)
        self.assertIn("reportFailure = false", batch)
        self.assertIn("showMigrationProgress(R.string.backup_toast_file_selection_failed)", batch)

    def test_standalone_qr_and_batch_wrong_format_feedback_use_visible_shared_surface(self):
        main = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/MainActivity.kt").read_text()
        qr = main.split("private fun addQRCode(", 1)[1].split("private fun openUriImportDialog(", 1)[0]
        self.assertNotIn("Toast.makeText", qr)
        self.assertIn("showMigrationProgress(R.string.google_import_expected_qr)", qr)
        self.assertIn("showVaultFeedback(R.string.toast_invalid_qr_code, epoch)", qr)
        uri = main.split("private fun openUriImportDialog(", 1)[1].split("\n    private fun ", 1)[0]
        self.assertNotIn("Toast.makeText", uri)
        self.assertIn("reportFailure = !collecting", uri)
        save = main.split("private fun saveImportedEntry(", 1)[1].split("private inner class", 1)[0]
        self.assertIn("showVaultFeedback(failureMessage, epoch)", save)

    def test_image_decoder_reports_failures_to_visible_shared_host(self):
        decoder = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/ScanQRCodeFromFile.kt").read_text()
        reporting = decoder.split("fun scanQRImageReporting(", 1)[1]
        self.assertNotIn("Toast.makeText", reporting)
        self.assertIn("onFailure(R.string.toast_file_load_error)", reporting)
        self.assertIn("onFailure(message)", reporting)
        main = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/MainActivity.kt").read_text()
        self.assertIn("scanQRImageReporting(this, intent.data) { scanFailure = it }", main)
        self.assertIn("showMigrationProgress(scanFailure)", main)
        self.assertIn("showVaultFeedback(it, scanGeneration)", main)

    def test_export_preparation_feedback_and_selector_ownership(self):
        main = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/MainActivity.kt").read_text()
        for method, owner in (("chooseEmailExport", "emailExportSelectionDialog"), ("chooseThunderbirdExport", "thunderbirdExportSelectionDialog")):
            section = main.split(f"private fun {method}(", 1)[1].split("\n    private ", 1)[0]
            self.assertIn("val owned = isOwned()", section)
            self.assertIn("if (!owned) return@MultiChoiceSelectionComposeView", section)
            self.assertNotIn("Toast.makeText", section)
            self.assertIn(", selectionGeneration)", section)
        linscp = main.split("private fun prepareLinScpExport(", 1)[1].split("private fun saveLinScpExport(", 1)[0]
        self.assertNotIn("Toast.makeText", linscp)

    def test_remaining_transfer_read_and_csv_preparation_notices_are_shared(self):
        main = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/MainActivity.kt").read_text()
        for marker in ("fun requestPasswordCsvExport(", "private fun importEmailDocument(", "private fun openPasswordImportDialog(", "private fun importThunderbirdDocument(", "private fun importLinScpDocument("):
            section = main.split(marker, 1)[1].split("\n    private fun ", 1)[0]
            self.assertNotIn("Toast.makeText", section)
        self.assertIn("showVaultFeedback(R.string.backup_timestamp_save_failed)", main)
        self.assertIn("showVaultFeedback(R.string.password_export_csv_failed, generation)", main)
        self.assertIn("Toast.makeText(getBaseContext(), R.string.toast_auth_failed_fatal", main)

    def test_android_hosts_share_one_timed_notice_helper(self):
        helper = (HOST / "TimedNotice.kt").read_text()
        self.assertIn("interface NoticePage {", helper)
        self.assertIn("fun showNotice(message: String): Long", helper)
        self.assertIn("fun dismissNotice(revision: Long)", helper)
        self.assertIn("class TimedNotice(private val handler: Handler = Handler(Looper.getMainLooper())) {", helper)
        self.assertIn("pending?.let(handler::removeCallbacks)", helper)
        self.assertIn("val revision = page.showNotice(message)", helper)
        self.assertIn("Runnable { page.dismissNotice(revision) }", helper)
        self.assertIn("handler.postDelayed(expiry, SharedFeedback.DURATION_MS)", helper)
        for page in ("ui/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultComposeView.kt",):
            self.assertIn("NoticePage", (ROOT / page).read_text())
        dialogs = (ROOT / "ui/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt").read_text()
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
        hardware = auth.split("hardware.setOnClickListener", 1)[1].split("biometricButton =", 1)[0]
        self.assertIn("sharedAuthentication?.clearFeedback()", hardware)

    def test_hardware_operation_feedback_uses_shared_status_with_live_session(self):
        hardware = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/HardwareKeyActivity.kt").read_text()
        self.assertNotIn("Toast.makeText", hardware)
        helper = hardware.split("private fun showHardwareStatus(", 1)[1].split("private fun showComposeDialog", 1)[0]
        self.assertIn("if (!sessionReady()) return", helper)
        self.assertIn("hardwareStatus = activity.getString(message)", helper)
        self.assertIn("publishHardwarePage()", helper)
        for name in ("copy_done", "enroll_done", "no_candidates", "enroll_password_only"):
            self.assertIn(f"showHardwareStatus(R.string.hardware_{name})", hardware)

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
        names = ("TagsDialog", "SharedPasswordImportDialog", "SharedPasswordEntryDialog", "SharedEntryPinDialog",
            "SharedManualEntryDialog", "SharedEmailSettingsDialog", "SharedEmailPasswordDialog", "SharedEmailEditDialog",
            "SharedEmailAccountDialog", "SharedCardLayoutDialog", "PreferencesImportDialog", "PreferencesExportDialog",
            "PasswordChangeDialog", "LinScpImportDialog", "LinScpExportDialog",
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
        main = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/MainActivity.kt").read_text()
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
        self.assertIn("CameraCaptureDialog(", host)
        self.assertIn("DesktopQrCamera.capture(device, permitted)", host)
        self.assertIn("uriImporter.pending === request", host)
        self.assertIn("cameraInput = cameraInput", host)
        camera = (ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/qr/DesktopQrCamera.kt").read_text()
        self.assertIn("TimeUnit.SECONDS.toNanos(10)", camera)
        self.assertIn("process.destroyForcibly()", camera)
        self.assertIn("bytes.fill(0)", camera)
        self.assertNotIn("Runtime.getRuntime().exec", camera)
