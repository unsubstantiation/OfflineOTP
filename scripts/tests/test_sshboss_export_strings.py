"""The SSHBoss export prompt takes its words from the host.

`SshBossExportDialog` is reached from the SSH entry editor on Android (the shared vault view host), so every
message on it — the plaintext opt-in, the write-format notes, the "Writing…" caveat — was English
while the app shipped thirty-two translations. `:ui-foundation` cannot import `:jvm-adapters`, so the
messages are declared beside the dialog as `SshBossExportStrings` and resolved by the host; Android
resolves them from `compose_sshboss_*`.

These guards keep the mapping whole and the literals out:

* every field of `SshBossExportStrings` is mapped on Android, every mapped resource exists, and each
  reads the same in English as the default;
* `plainWarning` keeps the `SSHBOSS_PLAIN_WARNING` constant as its default instead of restating the
  sentence, so there is still one copy of the warning in the module;
* the dialog and `SshBossChoices` contain no visible literal and reference every field;
* the shared vault view host forwards a value and the Activity resolves one, and no other Android source
  constructs the value by hand.

What this does not prove: no Android build, no device. The wording is checked as text and as resource
names; the desktop and the Kotlin/Native host, which have no resource bundle, render the defaults.
"""
import re
import unittest
from pathlib import Path
from host_sources import read_main_activity

ROOT = Path(__file__).resolve().parents[2]
VAULT = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
STRINGS = VAULT / "SshBossExportStrings.kt"
DIALOG = VAULT / "SshBossExportDialog.kt"
MAPPER = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidSshBossExportStrings.kt"
ACTIVITY = read_main_activity()
HOST_VIEW = (ROOT / "ui-foundation/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
             / "VaultView.kt")
VALUES = ROOT / "app/src/main/res/values"


def defaults():
    found = dict(re.findall(r'val (\w+): String = "([^"]*)"',
                            STRINGS.read_text(encoding="utf-8")))
    # `plainWarning` defaults to the module constant rather than a literal; read it from the value file,
    # which is where it lives (moving it out of the dialog is what let the prose census reach zero here).
    constant = re.search(r'const val SSHBOSS_PLAIN_WARNING = "([^"]*)"',
                         STRINGS.read_text(encoding="utf-8"))
    if constant is not None:
        found["plainWarning"] = constant.group(1)
    return found


def mapped():
    return dict(re.findall(r'(\w+) = res\.getString\(R\.string\.(\w+)\)',
                           MAPPER.read_text(encoding="utf-8")))


def resources():
    found = {}
    for path in sorted(VALUES.glob("*.xml")):
        for match in re.finditer(r'<string name="([a-z0-9_]+)"[^>]*>(.*?)</string>',
                                 path.read_text(encoding="utf-8"), re.S):
            found[match.group(1)] = match.group(2).replace("\\'", "'")
    return found


class SshBossStringsParityTest(unittest.TestCase):
    def test_every_field_is_mapped_on_android(self):
        self.assertEqual(sorted(defaults()), sorted(mapped()),
                         "a field was added to SshBossExportStrings without a resource")

    def test_every_mapped_resource_exists(self):
        res = resources()
        for field, name in sorted(mapped().items()):
            self.assertIn(name, res, "%s maps to R.string.%s, which no values file defines"
                          % (field, name))

    def test_the_english_text_agrees_with_the_default(self):
        res = resources()
        for field, name in mapped().items():
            self.assertEqual(defaults()[field], res[name], field)

    def test_the_warning_keeps_its_single_constant(self):
        source = STRINGS.read_text(encoding="utf-8")
        self.assertIn("val plainWarning: String = SSHBOSS_PLAIN_WARNING", source)
        self.assertEqual(1, source.count('const val SSHBOSS_PLAIN_WARNING ='))
        dialog = DIALOG.read_text(encoding="utf-8")
        self.assertNotIn("SSHBOSS_PLAIN_WARNING", dialog,
                         "the English belongs to the value; the dialog only renders it")
        self.assertIn("Text(strings.plainWarning)", dialog)


class SshBossDialogsHaveNoLiteralTest(unittest.TestCase):
    def test_the_dialog_and_the_choice_list_have_no_visible_literal(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertNotIn('Text("', text)
        self.assertNotIn('ForestTextAction("', text)
        self.assertIn("Text(strings.choicesNote)", text)
        self.assertIn("title = strings.title,", text)
        self.assertIn("Text(if (plainText) strings.plainWriteNote else strings.encryptedWriteNote)", text)
        self.assertIn("confirmLabel = strings.exportAction,", text)
        self.assertIn("dismissLabel = strings.cancel,", text)

    def test_every_field_is_referenced(self):
        text = DIALOG.read_text(encoding="utf-8")
        for field in sorted(defaults()):
            self.assertIn("strings." + field, text,
                          "SshBossExportStrings.%s is never used" % field)

    def test_both_composables_take_the_value_with_a_default(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertEqual(2, text.count("strings: SshBossExportStrings = SshBossExportWording.of()"),
                         "the dialog and the choice list must both take the wording")

    def test_the_host_view_and_the_activity_resolve_a_value(self):
        view = HOST_VIEW.read_text(encoding="utf-8")
        self.assertIn("private val sshBossStrings: SshBossExportStrings = SshBossExportWording.of()", view)
        self.assertIn("error = editError, strings = sshBossStrings,", view)
        self.assertIn("sshBossStrings = AndroidSshBossExportStrings.of(this)",
                      ACTIVITY)

    def test_no_android_source_constructs_the_value_by_hand(self):
        for path in (ROOT / "app/src/main/kotlin").rglob("*.kt"):
            if path.name == "AndroidSshBossExportStrings.kt":
                continue  # the face itself is the one place that may build the value
            self.assertNotIn("SshBossExportStrings(", path.read_text(encoding="utf-8"),
                             "%s builds the wording instead of resolving it" % path)


if __name__ == "__main__":
    unittest.main()
