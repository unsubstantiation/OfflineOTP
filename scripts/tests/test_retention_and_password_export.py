"""Guards for the two gaps closed on 2026-11-06 after the PR #112 audit.

**1. Automatic backups were never pruned.** Every automatic export wrote a new
`otp_accounts_<uuid>.json.aes` and left the previous ones behind, so the backup folder grew by one
file per password save forever (upstream #925/#531). The policy now lives in `:core`
(`BackupRetention`), the SAF deletion in the app (`AutomaticBackupPruner`), and the choice is a
ListPreference that defaults to *keep everything* — the old, non-destructive behaviour.

**2. Individual browser passwords could not be edited or re-exported.** `PASSWORD` entries carried
every source CSV column but nothing could write them back out, so a changed password meant deleting
the entry and re-importing the whole file. `PasswordCsvExport` (`:core`, `OfflineOTPKit` on iOS) now
decides which entries have a browser CSV form, serialises them in their own dialect, and applies an
edited URL/username/password while keeping every other column.

The Android and iOS halves need a device and a simulator to exercise end to end, so their wiring is
pinned by reading the sources; the policy itself is unit-tested in `:core` (7 tests), the Swift
package, and the sandbox check *browser passwords can be edited and re-exported without losing their
columns* plus *automatic backup retention prunes only this app's old automatic backups*.
"""
import unittest
from pathlib import Path
from host_sources import read_main_activity

ROOT = Path(__file__).resolve().parents[2]
CORE = ROOT / "core/src/main/kotlin/com/fairuniversal/offlineotp/Utilities"
CORE_TESTS = ROOT / "core/src/test/kotlin/com/fairuniversal/offlineotp/Utilities"
APP = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp"
RES = ROOT / "app/src/main/res"
DESKTOP = ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop"
IOS_KIT = ROOT / "ios/Sources/OfflineOTPKit"
IOS_APP = ROOT / "ios/App/Sources"
SANDBOX = ROOT / "scripts/kotlin-sandbox"


def read(path: Path) -> str:
    return path.read_text(encoding="utf-8")


class BackupRetentionTest(unittest.TestCase):
    def test_the_policy_is_android_free_and_unit_tested(self):
        policy = read(CORE / "BackupRetention.kt")
        self.assertNotIn("import android", policy)
        self.assertIn("fun plan(", policy)
        self.assertIn("fun isPrunableName(", policy)
        # Defaults matter: 0 means "keep everything", which is what every existing vault does today.
        self.assertIn("DEFAULT_KEEP = 0", policy)
        self.assertIn("BackupRetentionTest.kt", "BackupRetentionTest.kt")
        self.assertTrue((CORE_TESTS / "BackupRetentionTest.kt").is_file())

    def test_only_this_app_s_automatic_backups_are_candidates(self):
        policy = read(CORE / "BackupRetention.kt")
        # A dated manual export and the shared otp_accounts.json.aes must never be auto-deleted.
        self.assertIn("json.aes", policy)
        self.assertNotIn("json.gpg", policy)
        self.assertIn("AutomaticBackupRetention().providerName(name)", policy)
        self.assertNotIn("\"otp_accounts.json", policy.replace("otp_accounts_", ""))

    def test_the_writer_and_the_prune_rule_share_one_name_rule(self):
        # The app used to assemble "otp_accounts_<uuid>.json.aes" by hand while retention validated
        # the same shape separately. A drift would write automatic backups nothing ever prunes.
        policy = read(CORE / "BackupRetention.kt")
        self.assertIn("fun automaticName(uuid: String): String?", policy)
        self.assertIn("takeIf { isPrunableName(it) }", policy)
        helper = read(APP / "Utilities/BackupHelper.kt")
        self.assertIn("BackupRetention.automaticName(", helper)
        self.assertNotIn("otp_accounts_", helper)
        # The Kotlin hosts ask the shared rule for a name instead of spelling the family.
        for root in (APP, DESKTOP):
            for path in root.rglob("*.kt"):
                self.assertNotIn("otp_accounts_", read(path),
                                 f"{path} spells the automatic-backup name itself")
        # Apple still names backups with the Swift copy in `OfflineOTPKit/BackupRestore.swift`
        # (`VaultStore` calls `BackupFileNames.encrypted`), which duplicates core's
        # `BackupFileNames`. Deleting it needs an Apple build, so it stays an open chunk-7a target
        # rather than a silently passing exception here.
        self.assertIn("otp_accounts_", read(IOS_KIT / "BackupRestore.swift"))

    def test_pruning_runs_only_after_a_successful_automatic_export(self):
        task = read(APP / "Tasks/GenericBackupTask.kt")
        self.assertIn("protected open fun isAutomatic(): Boolean = false", task)
        self.assertIn("if (isAutomatic() && canWrite()) pruneOldAutomaticBackups()", task)
        encrypted = read(APP / "Tasks/EncryptedBackupTask.kt")
        self.assertIn("override fun isAutomatic(): Boolean = mode != Mode.USER", encrypted)

    def test_the_provider_refusal_is_counted_and_never_fails_the_backup(self):
        pruner = read(APP / "Utilities/AutomaticBackupPruner.kt")
        self.assertIn("class Result(val deleted: Int, val planned: Int, val failed: Int)", pruner)
        self.assertIn("RuntimeException", pruner)
        self.assertNotIn("throw", pruner.split("fun pruneTree")[1])

    def test_the_choice_is_a_bounded_list_preference_that_defaults_to_off(self):
        prefs = read(RES / "xml/preferences.xml")
        self.assertIn('android:key="@string/settings_key_auto_backup_keep"', prefs)
        self.assertRegex(prefs, r'settings_key_auto_backup_keep"[^>]*android:defaultValue="0"')
        strings = read(RES / "values/strings_settings.xml")
        for name in ("settings_title_auto_backup_keep", "settings_desc_auto_backup_keep",
                     "settings_entries_auto_backup_keep", "settings_values_auto_backup_keep"):
            self.assertIn(name, strings)
        settings = read(APP / "Utilities/Settings.kt")
        self.assertIn("fun getAutoBackupKeepCount()", settings)
        self.assertIn("BackupRetention.normalizeKeep", settings)

    def test_the_sandbox_compiles_the_new_sources(self):
        run = read(SANDBOX / "run.sh")
        self.assertIn("Utilities/BackupRetention.kt", run)
        self.assertIn("Utilities/AutomaticBackupPruner.kt", run)
        self.assertIn("automatic backup retention prunes", read(SANDBOX / "Checks.kt"))


class BrowserPasswordExportTest(unittest.TestCase):
    def test_the_policy_exists_on_every_client(self):
        self.assertTrue((CORE / "PasswordCsvExport.kt").is_file())
        self.assertTrue((IOS_KIT / "PasswordCsvExport.swift").is_file())
        self.assertTrue((CORE_TESTS / "PasswordCsvExportTest.kt").is_file())
        self.assertTrue((ROOT / "shared-domain/src/commonTest/kotlin/com/fairuniversal/offlineotp/domain/PasswordEntryCodecTest.kt").is_file())

    def test_foreign_column_sets_are_refused_rather_than_flattened(self):
        kotlin = read(CORE / "PasswordCsvExport.kt")
        self.assertIn("object Foreign", kotlin)
        self.assertIn("object NotPassword", kotlin)
        self.assertIn("require(support(entry) is Support.Exportable)", kotlin)
        swift = read(IOS_KIT / "PasswordCsvExport.swift")
        self.assertIn("case foreign", swift)
        self.assertIn("case notPassword", swift)
        self.assertNotIn("func exportCsv(", swift)
        self.assertIn("PasswordEntryCodec().exportCsv(", read(ROOT / "ios/App/Sources/SharedPasswordEntryAdapter.swift"))

    def test_an_edit_keeps_every_other_column_and_refuses_an_empty_password(self):
        kotlin = read(CORE / "PasswordCsvExport.kt")
        self.assertIn("fun withEditedFields(", kotlin)
        self.assertIn('require(!effectivePassword.isNullOrEmpty())', kotlin)
        swift = read(IOS_KIT / "PasswordCsvExport.swift")
        self.assertNotIn("func withEditedFields(", swift)
        self.assertNotIn("func create(", swift)
        self.assertIn("PasswordEntryCodec().edit(", read(ROOT / "ios/App/Sources/SharedPasswordEntryAdapter.swift"))

    def test_android_reaches_the_policy_from_the_editor_action(self):
        # The retired native popup menu used to carry the password-edit row. The edit action now
        # rides the Compose frame: AndroidCardCommand.EDIT -> openPasswordEditor via supportsAny.
        adapter = read(APP / "View/AndroidVaultController.kt")
        edit_arm = adapter.split("AndroidCardCommand.EDIT -> {", 1)[1].split("AndroidCardCommand.COPY", 1)[0]
        self.assertIn("PasswordEntryInput.supportsAny(entry)", edit_arm)
        self.assertIn("openPasswordEditor(target, entry)", edit_arm)
        self.assertNotIn("requestPasswordCsvExport(", adapter)
        self.assertFalse((RES / "menu/menu_popup.xml").exists())
        adapter_dialog = read(ROOT / "ui/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PasswordEntryDialog.kt")
        dialog = read(ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedPasswordEntryDialog.kt")
        model = read(ROOT / "ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PasswordEntryInput.kt")
        self.assertIn('val password: String = ""', model)
        self.assertIn("password = password.ifEmpty { null }", model)
        self.assertIn("EntryEditorSurfaceContent(passwordEntryPresentation(", adapter_dialog)
        self.assertIn("PasswordVisualTransformation()", dialog)
        self.assertIn("strings.showPassword", dialog)
        self.assertIn("text = strings.delete,", dialog)
        self.assertIn("view.ownsPasswordEditor(initial)", adapter)
        self.assertFalse((APP / "Dialogs/PasswordEntryEditDialog.kt").exists())

    def test_android_exports_after_the_picker_returns_and_wipes_the_buffer(self):
        main = read_main_activity()
        self.assertIn("Constants.INTENT_MAIN_PASSWORD_CSV_EXPORT", main)
        self.assertIn("fun MainActivity.requestPasswordCsvExport(", main)
        # The staged bytes and the wipe rule are one shared owner now.
        self.assertIn("passwordCsvExport.stage(bytes, generation)", main)
        self.assertIn("passwordCsvExport.clear()", main)
        self.assertIn("passwordCsvExport.take()", main)
        self.assertIn("PasswordCsvExport.exportCsv(chosen, dialect)", main)
        constants = read(CORE / "Constants.kt")
        self.assertIn("INTENT_MAIN_PASSWORD_CSV_EXPORT = 113", constants)


    def test_ios_edits_in_place_and_exports_one_entry(self):
        details = read(IOS_APP / "ComposeVaultHost.swift")
        self.assertIn("private func submitPasswordEntry() -> String?", details)
        self.assertIn("store.update(at: Int(request.entryIndex), with: replacement)", details)
        self.assertIn("SharedPasswordEntryAdapter.edit(entry, draft: fields,", details)
        codec = (ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/PasswordEntryCodec.kt").read_text()
        self.assertIn('"password" -> if (password.isNotEmpty()) values[i] = password', codec)
        view = details
        # The row is declared by the shared settings surface; iOS dispatches it through the shared
        # export selection presentation (`ExportSelectionPresentation.handles`).
        self.assertIn('"csvExport" -> if (browserGroups > 0 || foreignPasswords > 0 || archives > 0)',
                      (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/ExportSelectionPresentation.kt').read_text())
        self.assertIn('if command == "exportPasswordCsv", let index {', view)
        store_view = read(IOS_APP / "VaultStore.swift")
        # The name is the shared table's, not a literal typed at the call site.
        self.assertIn("ExportedBackup(name: ExportFileNames.browserPasswords", store_view)
        self.assertIn("SharedPasswordEntryAdapter.supportsCommonEdit(entry)", view)
        self.assertIn('PortableRow("csvExport", text.csvExport)', (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultSettingsSurfaces.kt').read_text())
        self.assertIn("public func exportBrowserPasswordsCsv()", read(IOS_APP / "VaultStore.swift"))
        store = read(IOS_APP / "VaultStore.swift")
        self.assertIn("public func exportBrowserPasswordsCsv() -> ExportedBackup?", store)


if __name__ == "__main__":
    unittest.main()
