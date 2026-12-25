"""The shared auto-lock timeout dialog takes its words from the host.

Two shapes mattered here.

* **The "Selected:" marker is a formatter.** The old row was `if (seconds == selected) "Selected: $label" else
  label`, which put the marker first with a colon after it in English. `selectedOption(label)` fills one `%1$s`
  placeholder instead, so a language can put the marker after the label or use a different word.
* **The background-relock label is an override, not a copy.** Android, the desktop window and the iOS app each
  do something different when backgrounded, so each passes its own phrase; the shared default lives in the value
  and the dialog falls back to it when a host passes none. The parameter is nullable for exactly that reason and
  is not a second way to hide the checkbox — that is `relockOnBackground`, a separate `Boolean?`.

* **The timeout rows are plurals.** The labels used to be built by `AutoLockOptions.label` in `:ui-contract` —
  "Disabled", "1 minute", "30 seconds", with a hand-written plural — so the rows a user scans before choosing a
  timeout stayed English in a translated dialog. They now come from `AutoLockStrings.durationLabel`, the shared
  default still answers English, and Android maps it to one string plus two `<plurals>` (minutes, seconds). The
  grouping (zero is disabled, whole minutes are said in minutes) is structural and stays shared; the unit word and
  its agreement belong to the language.

What this does not prove: no Android build, no device, no Xcode, no desktop window — and **no plural rules**. The
sandbox's `Resources` stand-in answers every `getQuantityString` with a placeholder, so these guards can show that
the right plural id was asked for with the right quantity, not that Android would pick the agreeing form. Russian,
Arabic or Welsh agreement remains unrendered.
"""
import re
import xml.etree.ElementTree as ET
import unittest
from pathlib import Path
from host_sources import read_main_activity

ROOT = Path(__file__).resolve().parents[2]
VAULT = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
STRINGS = VAULT / "AutoLockStrings.kt"
DIALOG = VAULT / "AutoLockDialog.kt"
MAPPER = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidAutoLockStrings.kt"
HOST_VIEWS = ROOT / "ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt"
ACTIVITY = read_main_activity()
DESKTOP = ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt"
IOS = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedPortableSurface.kt"
OPTIONS = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/AutoLockOptions.kt"
VALUES = ROOT / "app/src/main/res/values"

VISIBLE = re.compile(r'(?:Text|ForestTextAction)\(\s*(?:text\s*=\s*)?"', re.S)
PROSE = re.compile(r'"[A-Z][^"]{4,}"')


def field_names():
    return {line.strip()[4:line.strip().index(":")]
            for line in STRINGS.read_text(encoding="utf-8").splitlines()
            if line.strip().startswith("val ")}


def mapped():
    return dict(re.findall(r'(\w+) = (?:res\.getString|\{ [a-z]+ ->\s*res\.getString)\(R\.string\.(\w+)',
                           MAPPER.read_text(encoding="utf-8")))


class PortableRelockLabelTest(unittest.TestCase):
    def test_the_portable_default_is_the_phones_sentence(self):
        """Chunk C16: the iOS preference face said "Lock immediately when backgrounded" while
        the phone and the JVM dialog said "...when app is backgrounded or minimized". One
        sentence everywhere, resolved from the catalogue where a locale carries one."""
        compose = {node.get("name"): (node.text or "")
                   for node in ET.parse(VALUES / "strings_compose.xml").getroot()
                   if node.tag == "string"}
        phone = compose["compose_auto_lock_relock"]
        portable_dir = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable")
        self.assertIn('val relock: String = "%s"' % phone,
                      (portable_dir / "VaultPreferenceStrings.kt").read_text(encoding="utf-8"))
        self.assertIn('relock = t("compose_auto_lock_relock", pref.relock)',
                      (portable_dir / "VaultLocalizedWording.kt").read_text(encoding="utf-8"))
        self.assertIn('"compose_auto_lock_relock"',
                      (ROOT / "scripts/generate-shared-compose-locales.py").read_text(encoding="utf-8"))


def duration_lookup():
    """The ids `durationLabel` reads, in order, and the quantities it passes them."""
    text = MAPPER.read_text(encoding="utf-8")
    block = text[text.index("durationLabel = {"):text.index("relockOnBackground = ")]
    return re.findall(r'R\.(string|plurals)\.(\w+)', block)


def plurals():
    found = {}
    for path in sorted(VALUES.glob("*.xml")):
        for match in re.finditer(r'<plurals name="([a-z0-9_]+)">(.*?)</plurals>',
                                 path.read_text(encoding="utf-8"), re.S):
            found[match.group(1)] = match.group(2)
    return found


def resources():
    found = {}
    for path in sorted(VALUES.glob("*.xml")):
        for match in re.finditer(r'<string name="([a-z0-9_]+)"[^>]*>(.*?)</string>',
                                 path.read_text(encoding="utf-8"), re.S):
            found[match.group(1)] = match.group(2)
    return found


class AutoLockStringsParityTest(unittest.TestCase):
    def test_every_field_is_mapped_on_android(self):
        self.assertEqual(sorted(field_names()), sorted(list(mapped()) + ["durationLabel"]))

    def test_every_mapped_resource_exists(self):
        res = resources()
        self.assertEqual([], sorted("R.string.%s" % n for n in mapped().values() if n not in res))
        self.assertEqual([], sorted("R.%s.%s" % (kind, name) for kind, name in duration_lookup()
                                    if name not in (res if kind == "string" else plurals())))

    def test_the_plain_english_agrees_with_the_default(self):
        res = resources()
        defaults = dict(re.findall(r'val (\w+): String = "([^"]*)"',
                                   STRINGS.read_text(encoding="utf-8")))
        self.assertEqual([], sorted(f for f, n in mapped().items()
                                    if f in defaults and defaults[f] != res[n]))

    def test_the_selected_marker_is_a_one_argument_formatter(self):
        res = resources()[mapped()["selectedOption"]]
        self.assertIn("%1$s", res)
        self.assertNotIn("%", res.replace("%1$s", ""))

    def test_the_cancel_button_uses_the_generic_resource(self):
        self.assertEqual("compose_cancel", mapped()["cancel"])


class AutoLockDialogTest(unittest.TestCase):
    def test_the_prompt_has_no_visible_literal(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertEqual([], VISIBLE.findall(text))
        self.assertEqual([], PROSE.findall(text))

    def test_every_field_is_referenced(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertEqual([], sorted(f for f in field_names() if "strings." + f not in text))

    def test_the_selected_row_is_a_formatter_not_a_prefix(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertIn("strings.selectedOption(label)", text)
        self.assertNotIn('"Selected: ', text)

    def test_the_host_label_is_an_override_with_the_value_behind_it(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertIn("relockOnBackgroundLabel: String? = null", text)
        self.assertIn("relockOnBackgroundLabel ?: strings.relockOnBackground", text)
        # The checkbox's own presence is still gated by the Boolean, so null cannot mean two things.
        self.assertIn("if (relockOnBackground != null) {", text)

    def test_every_host_carries_a_value(self):
        self.assertIn("private val strings: AutoLockStrings", HOST_VIEWS.read_text(encoding="utf-8"))
        self.assertIn("strings = AndroidAutoLockStrings.of(this)", ACTIVITY)
        self.assertIn("strings = autoLockStrings", DESKTOP.read_text(encoding="utf-8"))
        self.assertIn("strings = autoLockStrings", IOS.read_text(encoding="utf-8"))

    def test_the_two_host_overrides_are_still_distinct(self):
        """Each platform names its own background affordance; the shared default is not a fifth copy."""
        desktop = DESKTOP.read_text(encoding="utf-8")
        ios = IOS.read_text(encoding="utf-8")
        self.assertIn('relockOnBackgroundLabel = "Lock immediately when window is minimized"', desktop)
        self.assertIn("relockOnBackgroundLabel = strings.relockOnBackground", ios)
        wording = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PortableSurfaceRendererStrings.kt").read_text()
        self.assertIn('relockOnBackground = "Lock immediately when app enters background"', wording)

    def test_the_dialog_and_the_settings_row_go_through_the_value(self):
        """`AutoLockOptions.label` is the English default, not a path a user-visible surface takes."""
        for path in (DIALOG, ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt"):
            self.assertNotIn("AutoLockOptions.label", path.read_text(encoding="utf-8"), path.name)

    def test_every_shared_surface_asks_the_value(self):
        """No file under the shared UI module builds English durations on its own."""
        offenders = sorted(path.name for path in VAULT.glob("*.kt")
                           if not path.name.endswith("Strings.kt")
                           and "AutoLockOptions.label" in path.read_text(encoding="utf-8"))
        self.assertEqual([], offenders)

    def test_the_english_wording_exists_once(self):
        """The default delegates to the contract instead of repeating its five branches."""
        self.assertIn("val durationLabel: (Int) -> String = AutoLockOptions::label",
                      STRINGS.read_text(encoding="utf-8"))
        self.assertNotIn('"Disabled"', STRINGS.read_text(encoding="utf-8"))


class AutoLockDurationTest(unittest.TestCase):
    def test_the_shared_default_keeps_the_english_grouping(self):
        text = OPTIONS.read_text(encoding="utf-8")
        for line in ('seconds <= 0 -> "Disabled"', 'seconds == 60 -> "1 minute"',
                     'seconds % 60 == 0 -> "${seconds / 60} minutes"', 'seconds == 1 -> "1 second"'):
            self.assertIn(line, text)

    def test_the_dialog_rows_ask_the_value(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertIn("strings.durationLabel(seconds)", text)
        self.assertNotIn("AutoLockOptions.label", text)

    def test_android_uses_plurals_for_both_units(self):
        self.assertEqual([("string", "compose_auto_lock_disabled"),
                          ("plurals", "compose_auto_lock_minutes"),
                          ("plurals", "compose_auto_lock_seconds")], duration_lookup())
        catalogue = plurals()
        for name, unit in (("compose_auto_lock_minutes", "minute"), ("compose_auto_lock_seconds", "second")):
            self.assertIn('quantity="one"', catalogue[name])
            self.assertIn('quantity="other"', catalogue[name])
            self.assertIn("%1$d " + unit, catalogue[name])
        self.assertEqual("Disabled", resources()["compose_auto_lock_disabled"])

    def test_the_quantity_is_the_unit_count_not_the_seconds(self):
        """600 seconds is "10 minutes": the plural has to agree with the number the row shows."""
        text = MAPPER.read_text(encoding="utf-8")
        self.assertIn("R.plurals.compose_auto_lock_minutes, seconds / 60, seconds / 60", text)
        self.assertIn("R.plurals.compose_auto_lock_seconds, seconds, seconds", text)

    def test_the_settings_row_reads_the_same_value(self):
        # The snapshot carries the seconds; the page's words turn them into the localized label
        # the dialog shows, so the row and the dialog cannot disagree.
        settings = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt").read_text()
        snapshot = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidVaultSettingsSnapshot.kt").read_text()
        self.assertIn("inactivitySeconds = settings.currentAutoLockSeconds().toLong()", snapshot)
        self.assertIn("AndroidAutoLockStrings.of(this)", settings)
        self.assertIn("timeout = { seconds -> autoLockWords.durationLabel(seconds.toInt()) }", settings)
        self.assertIn("SettingsOverviewProjection.groups(snapshot, locale, words)", settings)
        self.assertNotIn("AutoLockOptions.label", settings)

    def test_the_sandbox_can_compile_the_plural_lookup(self):
        stub = (ROOT / "scripts/kotlin-sandbox/stubs/android/android_content_res.kt").read_text()
        self.assertIn("open fun getQuantityString(id: Int, quantity: Int): String", stub)
        self.assertIn("open fun getQuantityString(id: Int, quantity: Int, vararg formatArgs: Any?)", stub)


if __name__ == "__main__":
    unittest.main()
