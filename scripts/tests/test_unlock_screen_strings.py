"""The shared unlock screen takes its words from the value it already had.

`UnlockStrings` predates this migration: the screen has always received it for the app title, the password label,
"Unlock" and "Unlocking…". The rest of the chrome was hardcoded, so a host that translated the value got a
translated title above an English "Create vault" button. Chunk 10z added the remaining six messages to the same
value instead of starting a second one beside it — one screen, one value.

Two details this records:

* the first four members keep their order and defaults, because the `:ui` adapter builds the value positionally
  (`UnlockStrings(strings.appTitle, …)`); appending keeps that call valid;
* `quickUnlockLabel` was `String = "Unlock with security key"` — an English default in a parameter list, which
  neither census table can see. It is now `String? = null` and the screen falls back to `strings.quickUnlock`.

Android renders this screen too, since the bare column it used to draw (`SharedAuthenticationScreen`) was
deleted. Its words still come from its own translated resources — `AuthenticationComposeView` supplies
`appTitle`, `unlockAction` and `unlocking` from the activity's strings — so this value gains no Android-only
member and the screen still holds no literal of its own.

What this does not prove: no desktop window, no iOS build, no device. The iOS host passes `quickUnlockLabel
?: ""`, i.e. a host that supplies no label still gets an empty button caption rather than this value's default;
that behaviour is unchanged here and left for the iOS host to decide.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
UNLOCK = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock"
STRINGS = UNLOCK / "UnlockStrings.kt"
SCREEN = UNLOCK / "SharedUnlockScreen.kt"
ADAPTER = ROOT / "ui/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/UnlockScreen.kt"
IOS = ROOT / "ui-foundation/src/iosMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/UnlockViewController.kt"
DESKTOP = ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt"

VISIBLE = re.compile(r'Text\(\s*(?:text\s*=\s*)?(?:if \([^)]*\) [^"]*"[^"]*" )?"[^"]*"', re.S)
PROSE = re.compile(r'(?<![=:>] )"[A-Z][^"]{4,}"')


def field_names():
    return [line.strip()[4:line.strip().index(":")]
            for line in STRINGS.read_text(encoding="utf-8").splitlines()
            if line.strip().startswith("val ")]


class UnlockStringsTest(unittest.TestCase):
    def test_the_value_keeps_the_original_four_members_first(self):
        self.assertEqual(["appTitle", "passwordLabel", "unlockAction", "unlocking"],
                         field_names()[:4])

    def test_the_screen_has_no_string_literal_text(self):
        text = SCREEN.read_text(encoding="utf-8")
        self.assertEqual([], VISIBLE.findall(text))
        self.assertEqual([], PROSE.findall(text))

    def test_every_field_is_referenced(self):
        text = SCREEN.read_text(encoding="utf-8")
        self.assertEqual([], [f for f in field_names() if "strings." + f not in text])

    def test_the_unlock_button_has_no_second_meaning(self):
        text = SCREEN.read_text(encoding="utf-8")
        self.assertIn("Text(text = if (busy) strings.unlocking else strings.unlockAction)", text)

    def test_the_quick_unlock_label_is_an_override_with_the_value_behind_it(self):
        text = SCREEN.read_text(encoding="utf-8")
        self.assertIn("quickUnlockLabel: String? = null", text)
        self.assertIn("quickUnlockLabel ?: strings.quickUnlock", text)

    def test_the_adapter_still_builds_the_value_positionally(self):
        """Appending members must not renumber the first four; this is the call that would notice."""
        adapter = ADAPTER.read_text(encoding="utf-8")
        self.assertIn("UnlockStrings(strings.appTitle, strings.passwordLabel, strings.unlockAction, "
                      "strings.unlocking)", adapter)
        # The desktop no longer passes `VaultStrings.English` literally: the unlock frame gets
        # `DesktopStrings.vault`, which is `VaultStrings.English.copy(...)` — same field order,
        # one field reworded from the OS-language catalogue. The adapter's positional
        # construction above is what catches a renumber, and it is unchanged.
        self.assertIn("strings = DesktopStrings.vault", DESKTOP.read_text(encoding="utf-8"))

    def test_the_ios_host_still_supplies_its_own_label(self):
        self.assertIn('quickUnlockLabel = quickUnlockLabel ?: ""', IOS.read_text(encoding="utf-8"))

    def test_android_supplies_translated_words_and_keeps_its_own_field(self):
        """The phone renders this screen and supplies its strings; the value gains no Android member."""
        android = (ROOT / "ui/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/"
                   "ComposeDialogViews.kt").read_text(encoding="utf-8")
        seam = android.split("class AuthenticationComposeView(", 1)[1].split("\n}", 1)[0]
        self.assertIn("UnlockStrings(\n                    appTitle = title, unlockAction = unlockLabel, "
                      "unlocking = busyLabel)", seam)
        self.assertIn("credentialInput = {", seam)
        # No literal caption, and no password parameter: the field stays the host's.
        self.assertNotRegex(seam, r'UnlockStrings\([^)]*"')
        self.assertIn("SharedCredentialInput(credential,", seam)
        self.assertIn("passwordLabel, showLabel, hideLabel", seam)
        self.assertNotIn("TextInputEditText", seam)

    def test_the_value_stays_free_of_host_dependencies(self):
        """The KDoc says so; check the declaration, not the prose that promises it."""
        body = STRINGS.read_text(encoding="utf-8").split("*/")[-1]
        for banned in ("import", "Entry", "Android", "java."):
            self.assertNotIn(banned, body)


if __name__ == "__main__":
    unittest.main()
