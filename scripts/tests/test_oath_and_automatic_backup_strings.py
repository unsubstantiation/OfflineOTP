"""The automatic-backup and OATH dialogs take their words from the host too.

Two more prompt surfaces were still hard-coding English in `:ui-foundation` while the app shipped
thirty-two translations: the automatic-backup configuration prompt (desktop only) and the OATH
security-key dialogs (the account list on the desktop, the delete and rename confirmations on
Android). `:ui-foundation` cannot import `:jvm-adapters`, so each surface declares its wording beside the
dialogs exactly as `BackupDialogStrings` and `EmailDialogStrings` do, with the English text as the
default and a host-resolved value where the host has translations.

These guards keep the mapping whole and the literals out:

* the three OATH composables contain no visible literal and reference every field, so a message cannot
  be added to the value and quietly stay English;
* `AndroidHardwareOathDialogStrings` maps every field, each mapped resource exists, reads the same in
  English as the default, and the two messages that name the account carry `%1$s` so a translation can
  move the label;
* both OATH host views forward a resolved value and `HardwareKeyActivity` resolves one at each call
  site; no Android source constructs the value by hand;
* the automatic-backup prompt contains no visible literal and references every field, and it stays
  desktop-only: Android has no Compose surface for it, so `AutomaticBackupDialogStrings` has no face
  and must not grow one that nothing resolves.

What this does not prove: no Android build, no device, no desktop window. The dialogs' wording is
checked as text and as resource names; the desktop renders the defaults because it has no resource
bundle, so on the desktop this buys translation-readiness, not a visible change.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
VAULT = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
AUTO_STRINGS = VAULT / "AutomaticBackupDialogStrings.kt"
AUTO_DIALOG = VAULT / "AutomaticBackupDialog.kt"
OATH_STRINGS = VAULT / "HardwareOathDialogStrings.kt"
OATH_DIALOG = VAULT / "HardwareOathDialog.kt"
OATH_MAPPER = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/ui"
               / "AndroidHardwareOathDialogStrings.kt")
ACTIVITY = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities"
            / "HardwareKeyActivity.kt")
HOST_VIEWS = (ROOT / "ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host"
              / "ComposeDialogViews.kt")
VALUES = ROOT / "app/src/main/res/values"

# The two messages that name the account: fixed text on the Kotlin side, resource, placeholder.
OATH_FORMATTERS = {
    "deleteNote": ("Permanently delete ", "compose_oath_delete_note", "%1$s"),
    "renameNote": ("Rename ", "compose_oath_rename_note", "%1$s"),
}


def fields(path):
    """The plain `val name: String = "..."` fields of a strings class."""
    return dict(re.findall(r'val (\w+): String = "([^"]*)"',
                           path.read_text(encoding="utf-8")))


def formatter_fields(path):
    return set(re.findall(r'val (\w+): \(', path.read_text(encoding="utf-8")))


def all_fields(path):
    return set(fields(path)) | formatter_fields(path)


def mapped():
    return dict(re.findall(r'(\w+) = res\.getString\(R\.string\.(\w+)\)',
                           OATH_MAPPER.read_text(encoding="utf-8")))


def formatter_mapped():
    return dict(re.findall(r'(\w+) = \{ label -> res\.getString\(R\.string\.(\w+), label\) \}',
                        OATH_MAPPER.read_text(encoding="utf-8")))


def resources():
    found = {}
    for path in sorted(VALUES.glob("*.xml")):
        for match in re.finditer(r'<string name="([a-z0-9_]+)"[^>]*>(.*?)</string>',
                                 path.read_text(encoding="utf-8"), re.S):
            found[match.group(1)] = match.group(2)
    return found


def assert_no_literal(test, text):
    test.assertNotIn('Text("', text)
    test.assertNotIn('ForestTextAction("', text)
    test.assertNotIn('Text(text = "', text)
    test.assertNotIn('text = "', text)


class OathStringsParityTest(unittest.TestCase):
    def test_every_field_is_mapped_on_android(self):
        both = set(mapped()) | set(formatter_mapped())
        self.assertEqual(sorted(all_fields(OATH_STRINGS)), sorted(both),
                         "a field was added to HardwareOathDialogStrings without a resource")

    def test_every_mapped_resource_exists(self):
        res = resources()
        for field, name in sorted(mapped().items()):
            self.assertIn(name, res, "%s maps to R.string.%s, which no values file defines"
                          % (field, name))

    def test_the_english_text_agrees_with_the_default(self):
        res = resources()
        defaults = fields(OATH_STRINGS)
        for field, name in mapped().items():
            if field in defaults:
                self.assertEqual(defaults[field], res[name], field)

    def test_the_two_variable_messages_carry_their_placeholder(self):
        res = resources()
        source = OATH_STRINGS.read_text(encoding="utf-8")
        for field, (fixed, name, placeholder) in OATH_FORMATTERS.items():
            self.assertIn(fixed, source, field)
            self.assertIn(placeholder, res[name], field)
            self.assertEqual(name, formatter_mapped().get(field), field)

    def test_the_value_still_defaults_to_the_english_text(self):
        source = OATH_STRINGS.read_text(encoding="utf-8")
        self.assertIn("val title: String = \"OATH security key\"", source)
        self.assertIn("data class HardwareOathDialogStrings(", source)

    def test_no_android_source_constructs_the_value_by_hand(self):
        for path in (ROOT / "app/src/main/kotlin").rglob("*.kt"):
            if path.name == "AndroidHardwareOathDialogStrings.kt":
                continue  # the face itself is the one place that may build the value
            text = path.read_text(encoding="utf-8")
            self.assertNotIn("HardwareOathDialogStrings(", text,
                             "%s builds the wording instead of resolving it" % path)


class OathDialogsHaveNoLiteralTest(unittest.TestCase):
    def test_the_three_oath_composables_have_no_visible_literal(self):
        text = OATH_DIALOG.read_text(encoding="utf-8")
        assert_no_literal(self, text)
        self.assertIn("title = strings.title,", text)
        self.assertIn("Text(strings.deleteNote(label))", text)
        self.assertIn("Text(strings.renameNote(label))", text)
        self.assertIn("confirmLabel = strings.deleteAction,", text)
        self.assertIn("confirmLabel = strings.renameAction,", text)

    def test_every_oath_field_is_referenced(self):
        text = OATH_DIALOG.read_text(encoding="utf-8")
        for field in sorted(all_fields(OATH_STRINGS)):
            self.assertIn("strings." + field, text,
                          "HardwareOathDialogStrings.%s is never used" % field)

    def test_the_three_dialogs_take_the_value_with_a_default(self):
        text = OATH_DIALOG.read_text(encoding="utf-8")
        self.assertEqual(3, text.count("strings: HardwareOathDialogStrings = HardwareOathDialogWording.of()"),
                         "the list, the delete and the rename dialogs must all take the wording")

    def test_the_host_views_and_the_activity_resolve_the_value(self):
        hosts = HOST_VIEWS.read_text(encoding="utf-8")
        self.assertEqual(2, hosts.count("private val strings: HardwareOathDialogStrings)"))
        self.assertEqual(2, hosts.count("onDismiss = onDismiss, strings = strings)"))
        text = ACTIVITY.read_text(encoding="utf-8")
        self.assertEqual(2, text.count("AndroidHardwareOathDialogStrings.of(activity)"),
                         "both the rename and the delete prompt must resolve the wording")


class AutomaticBackupStringsTest(unittest.TestCase):
    def test_the_prompt_has_no_visible_literal(self):
        text = AUTO_DIALOG.read_text(encoding="utf-8")
        assert_no_literal(self, text)
        self.assertIn("title = strings.title,", text)
        self.assertIn("strings.encryptionLine(", text)
        self.assertIn("strings.intervalLine(", text)

    def test_every_automatic_backup_field_is_referenced(self):
        text = AUTO_DIALOG.read_text(encoding="utf-8")
        for field in sorted(all_fields(AUTO_STRINGS)):
            self.assertIn("strings." + field, text,
                          "AutomaticBackupDialogStrings.%s is never used" % field)

    def test_the_prompt_takes_the_value_with_a_default(self):
        text = AUTO_DIALOG.read_text(encoding="utf-8")
        self.assertIn("strings: AutomaticBackupDialogStrings = AutomaticBackupDialogStrings()", text)

    def test_the_session_prompt_has_no_android_os_backup_adapter(self):
        # Android has no Compose surface for automatic backups, so a face would resolve nothing.
        self.assertFalse((ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/ui"
                          / "AndroidAutomaticBackupDialogStrings.kt").exists())
        hosts = HOST_VIEWS.read_text(encoding="utf-8")
        self.assertNotIn("AutomaticBackupDialog(", hosts)
        portable = (VAULT / "SharedPortableSurface.kt").read_text(encoding="utf-8")
        self.assertIn('"automaticBackup" ->', portable)
        self.assertIn("AutomaticBackupSurfaceContent(AutomaticBackupSurface(", portable)


if __name__ == "__main__":
    unittest.main()
