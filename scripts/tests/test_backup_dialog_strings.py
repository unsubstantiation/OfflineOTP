"""The shared restore dialogs take their words from the host, long warnings included.

The restore flow carries the copy a user is most likely to misread — the legacy-format warning, the
plaintext warning, the replace-everything warning — and it hard-coded all of it in English while the
app shipped thirty-two translations. `:ui-foundation` cannot import `:jvm-adapters`, so the messages are
declared beside the dialogs as `BackupDialogStrings` (the same shape as `UnlockStrings` and
`EmailDialogStrings`) and resolved by the host; Android resolves them from the resources.

These guards keep the mapping whole, the literals out, and the two variable messages parameterised:

* every field of `BackupDialogStrings` must be mapped on Android, and every mapped resource must exist
  and still read the same in English as the default;
* `Backup contains %1$d entries.` and `%1$s — selected` must carry their placeholder on the resource
  side and the same fixed text on the Kotlin side, so a translation can move the count or the marker;
* the restore editor, the source-format picker and the merge/replace selection must contain no visible
  literal; the two app call sites must pass a resolved value;
* no Android source may construct `BackupDialogStrings` by hand.

What this does not prove: no Android build, no device. The dialog's wording is checked as text and as
resource names, and the iPhone and the desktop (which have no resource bundle) still render the
defaults — the desktop deliberately, the iPhone until the iOS cutover gives it a face.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
VAULT = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
STRINGS = VAULT / "BackupDialogStrings.kt"
RESTORE = VAULT / "EncryptedRestoreDialog.kt"
MODE = VAULT / "RestoreModeSelection.kt"
MAPPER = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidBackupDialogStrings.kt"
ACTIVITIES = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities"
HOST_VIEWS = ROOT / "ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt"
VALUES = ROOT / "app/src/main/res/values"

# field -> (fixed text on the Kotlin side, resource name, placeholder the resource must carry)
FORMATTERS = {
    "entryCount": ("Backup contains ", "compose_backup_entry_count", "%1$d"),
    "selected": ("— selected", "compose_backup_selected", "%1$s"),
}


def defaults():
    return dict(re.findall(r'val (\w+): String = "([^"]*)"',
                           STRINGS.read_text(encoding="utf-8")))


def mapped():
    return dict(re.findall(r'(\w+) = res\.getString\(R\.string\.(\w+)\)',
                           MAPPER.read_text(encoding="utf-8")))


def resources():
    found = {}
    for path in sorted(VALUES.glob("*.xml")):
        for match in re.finditer(r'<string name="([a-z0-9_]+)"[^>]*>(.*?)</string>',
                                 path.read_text(encoding="utf-8"), re.S):
            # Android resources escape the apostrophe; compare the reader's text, not the writer's.
            found[match.group(1)] = match.group(2).replace("\\'", "'")
    return found


class RestoreStringsParityTest(unittest.TestCase):
    def test_the_value_covers_the_restore_flow(self):
        self.assertGreater(len(defaults()), 25)

    def test_every_field_is_mapped_on_android(self):
        self.assertEqual(sorted(defaults()), sorted(mapped()),
                         "a field was added to BackupDialogStrings without a resource")

    def test_every_mapped_resource_exists(self):
        res = resources()
        for field, name in sorted(mapped().items()):
            self.assertIn(name, res, "%s maps to R.string.%s, which no values file defines" % (field, name))

    def test_the_english_text_agrees_with_the_default(self):
        res = resources()
        for field, name in mapped().items():
            self.assertEqual(defaults()[field], res[name], field)

    def test_the_two_variable_messages_carry_their_placeholder(self):
        res = resources()
        source = STRINGS.read_text(encoding="utf-8")
        for field, (fixed, name, placeholder) in FORMATTERS.items():
            self.assertIn(fixed, source, field)
            self.assertIn(placeholder, res[name], field)
            self.assertEqual(name, mapped().get(field, name), field)


class NoLiteralSurvivesTest(unittest.TestCase):
    def test_the_restore_editor_has_no_visible_literal(self):
        text = RESTORE.read_text(encoding="utf-8")
        self.assertNotIn('Text("', text)
        self.assertNotIn('ForestTextAction("', text)
        self.assertNotIn('Text(text = "', text)
        self.assertIn("title = strings.restoreTitle,", text)
        self.assertIn("strings.entryCount(count)", text)
        self.assertIn("strings.selected(title)", text)

    def test_the_export_editor_has_no_visible_literal(self):
        text = (VAULT / "EncryptedExportDialog.kt").read_text(encoding="utf-8")
        self.assertNotIn('Text("', text)
        self.assertNotIn('ForestTextAction("', text)
        self.assertNotIn('Text(text = "', text)
        self.assertIn("title ?: strings.exportTitle", text)
        self.assertIn("Text(strings.fullVaultCopyNote)", text)
        self.assertIn("Text(strings.migrateNote)", text)
        self.assertIn("strings.exportAction", text)

    def test_the_export_host_and_activity_pass_a_value(self):
        activity = (ACTIVITIES / "BackupActivity.kt").read_text(encoding="utf-8")
        # Three now: the restore confirmation's title resolves the value too, instead of typing the
        # same sentence the restore editor shows.
        self.assertEqual(3, activity.count("AndroidBackupDialogStrings.of(this)"),
                         "the restore, the restore confirmation and the export prompt must resolve the wording")
        self.assertIn("strings = AndroidBackupDialogStrings.of(this),", activity)

    def test_the_first_run_restore_has_no_visible_literal(self):
        text = (VAULT / ".." / "unlock" / "NewVaultRestoreDialog.kt").resolve().read_text(encoding="utf-8")
        self.assertNotIn('Text("', text)
        self.assertNotIn('TextButton(onClick = onChooseBackup, enabled = !busy) {\n                    Text("', text)
        for field in ("newVaultTitle", "newVaultNote", "chooseFullBackup", "noBackupSelected",
                      "newVaultPasswordField", "confirmNewVaultPasswordField", "newVaultRestore",
                      "restoring"):
            self.assertIn("strings." + field, text,
                          "BackupDialogStrings.%s is never used by the first-run restore" % field)
        self.assertIn("Text(strings.backupPasswordField)", text)
        self.assertIn("dismissLabel = if (busy) strings.restoring else strings.cancel,", text)

    def test_the_first_run_restore_takes_the_shared_value(self):
        text = (VAULT / ".." / "unlock" / "NewVaultRestoreDialog.kt").resolve().read_text(encoding="utf-8")
        self.assertIn("strings: com.fairuniversal.offlineotp.ui.vault.BackupDialogStrings", text)
        self.assertIn("strings)", text)

    def test_the_mode_selection_and_dialog_have_no_visible_literal(self):
        text = MODE.read_text(encoding="utf-8")
        self.assertNotIn('Text("', text)
        self.assertNotIn('ForestTextAction("', text)
        self.assertNotIn('Text(text = "', text)
        self.assertIn("Text(text = strings.mergeDisclosure)", text)
        # The selection names the state it is in and offers the other one; the standalone
        # dialog that asked the same question before the picker existed is gone.
        self.assertIn("strings.replaceAllCurrent", text)
        self.assertNotIn("RestoreModeDialog(", text)

    def test_the_dialogs_still_default_to_the_english_text(self):
        for path in (RESTORE, MODE):
            self.assertIn("BackupDialogStrings = BackupDialogWording.of()",
                          path.read_text(encoding="utf-8"), path)

    def test_the_source_format_picker_defaults_and_is_forwarded(self):
        picker = RESTORE.read_text(encoding="utf-8")
        self.assertIn("strings: BackupDialogStrings = BackupDialogWording.of(),", picker)
        first_run = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/"
                            "unlock/NewVaultRestoreDialog.kt").read_text(encoding="utf-8")
        # One picker over the source format only: with the two unsupported andOTP encodings gone,
        # there is no encoding left to name, so the call carries no variant.
        self.assertIn("FullBackupFormatSelection(format, busy, strings)", first_run)
        self.assertNotIn("variant", first_run)


class TheHostsResolveTheStringsTest(unittest.TestCase):
    def test_every_host_view_forwards_a_value(self):
        # Two views share this surface: the restore prompt and the export prompt. A third added without
        # a value fails here. (`RestoreModeComposeView` was the third until the R7 slice deleted it: it
        # was a host view with no construction site, kept alive only by this count.)
        hosts = HOST_VIEWS.read_text(encoding="utf-8")
        self.assertEqual(2, hosts.count("private val strings: BackupDialogStrings = BackupDialogWording.of()"))
        self.assertIn("decodeDescription = decodeDescription,\n                strings = strings", hosts)
        self.assertIn("onDismiss = onDismiss, strings = strings", hosts)
        self.assertIn("onSnapshot = onSnapshot, onMigrateAndSnapshot = onMigrateAndSnapshot,", hosts)
        self.assertIn("strings = strings\n            )", hosts)

    def test_the_app_builds_them_from_resources(self):
        for name in ("BackupActivity.kt", "IntroScreenActivity.kt"):
            text = (ACTIVITIES / name).read_text(encoding="utf-8")
            self.assertIn("strings = AndroidBackupDialogStrings.of(this)", text, name)

    def test_the_first_run_hint_is_a_resource_not_a_literal(self):
        text = (ACTIVITIES / "IntroScreenActivity.kt").read_text(encoding="utf-8")
        self.assertIn("decodeDescription = getString(R.string.compose_backup_intro_password_hint)", text)
        self.assertNotIn("Enter the password used to encrypt this backup", text)

    def test_no_android_source_constructs_the_value_by_hand(self):
        # Word-boundary match: `AutomaticBackupDialogStrings(` contains this value's name as a
        # substring and is a different value, constructed by the automatic-backup adapter.
        hand = re.compile(r"(?<![A-Za-z0-9_])BackupDialogStrings\(")
        for path in sorted((ROOT / "app/src/main/kotlin").rglob("*.kt")):
            if path == MAPPER:
                continue
            self.assertIsNone(hand.search(path.read_text(encoding="utf-8")), path)


if __name__ == "__main__":
    unittest.main()
