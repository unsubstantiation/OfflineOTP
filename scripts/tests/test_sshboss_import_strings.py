"""The shared SSHBoss import prompt takes its words from the host.

the shared vault view host opens `SshBossImportDialog` twice — once to read a file, once to pick entries — so every
message it decides for itself is translated: `compose_sshboss_import_*`, plus `compose_cancel` for the
button, which is the first generic `Cancel` in the shared roster.

Two things this guard treats as decisions rather than details:

* the field label is **not** in the value. The host knows whether it is asking for a vault password, a
  backup password or a base64 key, and passes its own label, already translated by `MainActivity`;
* the count line is a formatter, and the read and save failures stay two messages with two remedies.

What this does not prove: no Android build, no device. Nothing renders the dialog in a locale, so a
translated count line with a plural form of another shape (`%1$d` inside a sentence with three clauses) is
a translation risk this file cannot measure.
"""
import re
import unittest
from pathlib import Path
from host_sources import read_main_activity

ROOT = Path(__file__).resolve().parents[2]
VAULT = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
STRINGS = VAULT / "SshBossImportStrings.kt"
DIALOG = VAULT / "SshBossImportDialog.kt"
MAPPER = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidSshBossImportStrings.kt"
HOST_VIEW = ROOT / "ui-foundation/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultView.kt"
ACTIVITY = read_main_activity()
VALUES = ROOT / "app/src/main/res/values"

LITERAL = re.compile(r'(?:Text|ForestTextAction)\(\s*(?:text\s*=\s*)?"', re.S)


def field_names():
    names = set()
    for line in STRINGS.read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if line.startswith("val ") and (": String" in line or ": (Int) -> String" in line):
            names.add(line[4:line.index(":")])
    return names


def mapped():
    # `readyLine` is a formatter (`{ count -> res.getString(...) }`); everything else is a plain lookup.
    return dict(re.findall(r'(\w+) = (?:res\.getString|\{ count -> res\.getString)\(R\.string\.(\w+)',
                           MAPPER.read_text(encoding="utf-8")))


def resources():
    found = {}
    for path in sorted(VALUES.glob("*.xml")):
        for match in re.finditer(r'<string name="([a-z0-9_]+)"[^>]*>(.*?)</string>',
                                 path.read_text(encoding="utf-8"), re.S):
            found[match.group(1)] = match.group(2)
    return found


class SshBossImportStringsParityTest(unittest.TestCase):
    def test_every_field_is_mapped_on_android(self):
        self.assertEqual(sorted(field_names()), sorted(mapped()))

    def test_every_mapped_resource_exists(self):
        res = resources()
        self.assertEqual([], sorted("R.string.%s" % name for name in mapped().values()
                                    if name not in res))

    def test_the_plain_english_agrees_with_the_default(self):
        res = resources()
        defaults = dict(re.findall(r'val (\w+): String = "([^"]*)"',
                                   STRINGS.read_text(encoding="utf-8")))
        self.assertEqual([], sorted(field for field, name in mapped().items()
                                    if field in defaults and defaults[field] != res[name]))

    def test_the_count_line_is_a_formatter_with_a_placeholder(self):
        res = resources()
        self.assertIn("readyLine = { count -> res.getString(R.string.%s, count)"
                      % mapped()["readyLine"], MAPPER.read_text(encoding="utf-8"))
        self.assertIn("%1$d", res[mapped()["readyLine"]])

    def test_the_two_failures_stay_two_messages(self):
        source = STRINGS.read_text(encoding="utf-8")
        for field in ("readFailed", "saveFailed"):
            self.assertIn("val %s: String" % field, source)
        self.assertIn("strings.readFailed else strings.saveFailed", DIALOG.read_text(encoding="utf-8"))

    def test_the_cancel_button_uses_the_generic_resource(self):
        self.assertEqual("compose_cancel", mapped()["cancel"])


class SshBossImportDialogTest(unittest.TestCase):
    def test_the_prompt_has_no_visible_literal(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertEqual([], LITERAL.findall(text))
        self.assertIn("strings.readyLine(count)", text)

    def test_the_field_label_is_the_values_with_a_host_override(self):
        """The vault-password wording is the common case, so it is a member; a host may still pass its own."""
        text = DIALOG.read_text(encoding="utf-8")
        self.assertIn("secretLabel: String? = null", text)
        self.assertIn("Text(text = secretLabel ?: strings.secretLabel)", text)
        # Current SSHBoss backups are password-protected, so the common label is the backup
        # password its Android face (compose_sshboss_import_secret_label) also states.
        self.assertIn('val secretLabel: String = "Backup password"',
                      STRINGS.read_text(encoding="utf-8"))
        self.assertNotIn('secretLabel: String = "', text)

    def test_every_field_is_referenced(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertEqual([], sorted(f for f in field_names() if "strings." + f not in text))

    def test_the_prompt_takes_the_value_with_a_default(self):
        self.assertIn("strings: SshBossImportStrings = SshBossImportWording.of()",
                      DIALOG.read_text(encoding="utf-8"))

    def test_the_host_view_opens_both_steps_with_one_value(self):
        host = HOST_VIEW.read_text(encoding="utf-8")
        self.assertIn("private val sshBossImportStrings: SshBossImportStrings", host)
        self.assertEqual(2, host.count("strings = sshBossImportStrings"))
        self.assertIn("sshBossImportStrings = AndroidSshBossImportStrings.of(this)",
                      ACTIVITY)

    def test_no_android_source_constructs_the_value_by_hand(self):
        for path in (ROOT / "app/src/main/kotlin").rglob("*.kt"):
            if path.name == "AndroidSshBossImportStrings.kt":
                continue
            self.assertNotIn("SshBossImportStrings(", path.read_text(encoding="utf-8"),
                             "%s builds the wording instead of resolving it" % path)


if __name__ == "__main__":
    unittest.main()
