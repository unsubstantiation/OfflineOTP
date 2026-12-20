"""The settings-export disclosure takes its words from a value.

The dialog carried five English defaults in its signature — `title`, `message`, `backupPasswordLabel`,
`confirmLabel`, `dismissLabel`. Default arguments are exactly what the prose census cannot see, and one of them was
still reaching users: the Android host passed a translated title and checkbox label while leaving the long
`message` paragraph at its English default, so the platform with translations was the one showing English.

`PreferencesExportStrings` holds all five. Android maps four `compose_preferences_export_*` names plus the generic
`compose_cancel`; the desktop window and the iOS host still render the English defaults, which is what they did
before.

What this does not prove: no Android build, no device, no desktop window. The paragraph is checked as text and as a
resource name; how it wraps beside the two-line question the activity supplies above it is unmeasured.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
VAULT = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
STRINGS = VAULT / "PreferencesExportStrings.kt"
DIALOG = VAULT / "PreferencesExportDialog.kt"
MAPPER = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidPreferencesExportStrings.kt"
HOST_VIEWS = ROOT / "ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt"
ACTIVITY = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt"
DESKTOP = ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt"
IOS = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedPortableSurface.kt"
VALUES = ROOT / "app/src/main/res/values"

VISIBLE = re.compile(r'(?:Text|ForestTextAction)\(\s*(?:text\s*=\s*)?"', re.S)
PLAIN = re.compile(r'val (\w+): String = "([^"]*)"')


def field_names():
    return {line.strip()[4:line.strip().index(":")]
            for line in STRINGS.read_text(encoding="utf-8").splitlines()
            if line.strip().startswith("val ")}


def defaults():
    """English per field, joining the concatenated literals `message` is written with."""
    text = STRINGS.read_text(encoding="utf-8")
    found = {}
    for match in re.finditer(r'val (\w+): String =((?:\s*"(?:[^"\\]|\\.)*"\s*\+?)+)', text):
        found[match.group(1)] = "".join(re.findall(r'"((?:[^"\\]|\\.)*)"', match.group(2)))
    return found


def mapped():
    return dict(re.findall(r'(\w+) = res\.getString\(R\.string\.(\w+)',
                           MAPPER.read_text(encoding="utf-8")))


def resources():
    found = {}
    for path in sorted(VALUES.glob("*.xml")):
        for match in re.finditer(r'<string name="([a-z0-9_]+)"[^>]*>(.*?)</string>',
                                 path.read_text(encoding="utf-8"), re.S):
            found[match.group(1)] = match.group(2)
    return found


class ParityTest(unittest.TestCase):
    def test_every_field_is_mapped_on_android(self):
        self.assertEqual(sorted(field_names()), sorted(mapped()))

    def test_every_mapped_resource_exists(self):
        res = resources()
        self.assertEqual([], sorted("R.string.%s" % n for n in mapped().values() if n not in res))

    def test_the_english_agrees_with_the_default(self):
        res = resources()
        self.assertEqual([], sorted(f for f, n in mapped().items() if defaults()[f] != res[n]))

    def test_the_dismiss_button_reuses_the_generic_cancel(self):
        self.assertEqual("compose_cancel", mapped()["dismissLabel"])

    def test_the_checkbox_label_reuses_an_already_translated_name(self):
        """`preferences_export_with_secrets` is translated in every locale; a new name would not be."""
        self.assertEqual("preferences_export_with_secrets", mapped()["backupPasswordLabel"])


class TheDialogTest(unittest.TestCase):
    def test_no_wording_is_left_in_the_signature(self):
        text = DIALOG.read_text(encoding="utf-8")
        for name in ("title: String", "message: String", "backupPasswordLabel: String",
                     "confirmLabel: String", "dismissLabel: String"):
            self.assertNotIn(name, text, name)
        self.assertIn("strings: PreferencesExportStrings = PreferencesExportStrings()", text)

    def test_no_visible_literal_survives(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertEqual([], VISIBLE.findall(text))
        self.assertIn("Text(text = strings.message)", text)
        # The label is the toggle row's, and the row is the shared one every page's toggle draws.
        self.assertIn("label = strings.backupPasswordLabel", text)
        self.assertIn("SharedToggleRow(", text)
        self.assertIn("strings.confirmLabel", text)
        self.assertIn("strings.dismissLabel", text)

    def test_the_checkbox_is_still_decided_by_the_boolean(self):
        """The label travels with the decision; it does not make it."""
        text = DIALOG.read_text(encoding="utf-8")
        self.assertIn("allowBackupPassword: Boolean = false", text)
        self.assertIn("if (allowBackupPassword) {", text)


class TheHostsTest(unittest.TestCase):
    def test_android_passes_a_resolved_value_and_the_supplied_detail(self):
        activity = ACTIVITY.read_text(encoding="utf-8")
        self.assertIn("exportStrings = AndroidPreferencesExportStrings.of(this)", activity)
        adapter = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidPreferencesExportDisclosure.kt").read_text()
        self.assertIn("context.getString(R.string.preferences_export_question)", adapter)
        hosts = HOST_VIEWS.read_text(encoding="utf-8")
        self.assertIn("private val disclosure: com.fairuniversal.offlineotp.ui.portable.PreferencesExportDisclosure,", hosts)
        self.assertIn("private val exportStrings: PreferencesExportStrings,", hosts)
        # The shared disclosure content takes both catalogues; the view names each so the
        # translated export words and the shared progress verb cannot be swapped.
        self.assertIn("disclosure, onConfirm, onDismiss, strings = exportStrings,", hosts)
        self.assertIn("progress = strings)", hosts)
        self.assertNotIn("private val backupPasswordLabel: String,", hosts)

    def test_the_hosts_without_resources_resolve_the_shared_catalogue(self):
        """The desktop names no value of its own: it resolves the same catalogue through its locale."""
        desktop = DESKTOP.read_text(encoding="utf-8")
        self.assertIn("PreferencesExportDisclosureContent(", desktop)
        self.assertIn("PreferencesExportWording.of(DesktopStrings.locale)", desktop)
        self.assertNotIn("PreferencesExportStrings()", desktop)
        text = IOS.read_text(encoding="utf-8")
        self.assertIn("TransferSurface.Preferences(", text)
        owner = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/TransferSurface.kt").read_text()
        self.assertIn("strings: PreferencesExportStrings = PreferencesExportStrings()", owner)
        self.assertIn("PreferencesExportDialog(", owner)
        self.assertNotIn("PreferencesExportStrings", text)


if __name__ == "__main__":
    unittest.main()
