"""The shared unlock screen takes its words from the value it already had.

`UnlockStrings` predates this migration: the screen has always received it for the app title, the password label,
"Unlock" and "Unlocking…". The rest of the chrome was hardcoded, so a host that translated the value got a
translated title above an English "Create vault" button. Chunk 10z added the remaining six messages to the same
value instead of starting a second one beside it — one screen, one value.

Two details this records:

* the first four members keep their order and defaults, because other hosts build the value positionally
  (`UnlockStrings("native title", …)` in the sandbox checks); appending keeps those calls meaning what they meant;
* chunk C15 deleted the screen's `quickUnlockLabel`/`onHardwareUnlock` pair: the slot meant the
  security-key dialog on the phone and desktop but the biometric prompt on the iPhone. Every host
  now uses `onBiometric` for the platform biometric and `onSecurityKeyUnlock` for the key dialog,
  whose label is the value's `securityKeyUnlockAction` (the phone's `hardware_unlock_button`).

Android renders this screen too, since the bare column it used to draw (`SharedAuthenticationScreen`) was
deleted. Its words still come from its own translated resources — `AuthenticationComposeView` supplies the
title, `unlockAction` and `unlocking` from the activity's strings — so this value gains no Android-only
member and the screen still holds no literal of its own.

The heading and the line under it were the last host-shaped words on this screen: the phone passed its
activity title (`auth_activity_title`, "Authenticate") and a message, the desktop passed the vault screen's
app title and no message, and the iPhone passed neither. The value's first member is now that heading — the
same words the phone has always used — and the message is a member rather than a host extra, so all three
hosts show the same lock screen.

What this does not prove: no desktop window, no iOS build, no device.
"""
import re
import unittest
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
UNLOCK = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock"
STRINGS = UNLOCK / "UnlockStrings.kt"
SCREEN = UNLOCK / "SharedUnlockScreen.kt"
ADAPTER = ROOT / "ui-foundation/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/UnlockScreen.kt"
IOS = ROOT / "ui-foundation/src/iosMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/UnlockViewController.kt"
DESKTOP = ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt"
AUTH_RESOURCES = ROOT / "app/src/main/res/values/strings_auth.xml"

VISIBLE = re.compile(r'Text\(\s*(?:text\s*=\s*)?(?:if \([^)]*\) [^"]*"[^"]*" )?"[^"]*"', re.S)
PROSE = re.compile(r'(?<![=:>] )"[A-Z][^"]{4,}"')


def field_names():
    return [line.strip()[4:line.strip().index(":")]
            for line in STRINGS.read_text(encoding="utf-8").splitlines()
            if line.strip().startswith("val ")]


class UnlockStringsTest(unittest.TestCase):
    def test_the_value_keeps_the_original_four_members_first(self):
        # The first member was `appTitle`, but it always held the screen's heading — the phone passed
        # `auth_activity_title` ("Authenticate") through it — so it is named for what it is.
        self.assertEqual(["title", "passwordLabel", "unlockAction", "unlocking"],
                         field_names()[:4])
        self.assertEqual("message", field_names()[-2], "the heading's line stays after the first four")
        self.assertEqual("biometricEnrollLabel", field_names()[-1],
                         "the enrolment label is appended last so positional constructions keep meaning")

    def test_the_heading_and_its_line_are_the_phones_shipped_english(self):
        # The desktop and the iPhone do not translate these two, so the default has to be the phone's own
        # words: `auth_activity_title` and `auth_msg_authenticate` from its English resources.
        resources = {node.get("name"): (node.text or "")
                     for node in ET.parse(AUTH_RESOURCES).getroot()}
        source = STRINGS.read_text(encoding="utf-8")
        self.assertIn('title: String = "%s"' % resources["auth_activity_title"], source)
        self.assertIn('message: String = "%s"' % resources["auth_msg_authenticate"], source)

    def test_the_screen_has_no_string_literal_text(self):
        text = SCREEN.read_text(encoding="utf-8")
        self.assertEqual([], VISIBLE.findall(text))
        self.assertEqual([], PROSE.findall(text))

    def test_every_field_is_referenced(self):
        text = SCREEN.read_text(encoding="utf-8")
        # The enrolment label is read by the iOS host that draws the checkbox slot, not by the
        # screen itself; every other field is the screen's own words.
        ios = IOS.read_text(encoding="utf-8")
        self.assertEqual([], [f for f in field_names()
                              if "strings." + f not in text and "strings." + f not in ios])

    def test_the_unlock_button_has_no_second_meaning(self):
        text = SCREEN.read_text(encoding="utf-8")
        self.assertIn("Text(text = if (busy) strings.unlocking else strings.unlockAction)", text)

    def test_the_security_key_button_has_no_second_slot(self):
        # Chunk C15: one meaning per slot on every host. The deleted pair survives nowhere —
        # not as parameters, not as a fallback sentence in the screen.
        text = SCREEN.read_text(encoding="utf-8")
        self.assertNotIn("quickUnlockLabel", text)
        self.assertNotIn("onHardwareUnlock", text)
        self.assertNotIn("strings.quickUnlock", text)
        self.assertIn("Text(text = strings.securityKeyUnlockAction)", text)
        self.assertEqual("Unlock with security key",
                         re.search(r'securityKeyUnlockAction: String = "([^"]+)"', STRINGS.read_text()).group(1))

    def test_the_adapter_leaves_the_heading_and_its_line_to_the_value(self):
        """The one JVM projection passes the three words it owns; the heading and message are shared."""
        adapter = ADAPTER.read_text(encoding="utf-8")
        # The projection starts from the locale's resolved face (chunk C8), so the heading and
        # message are localized too; it still overrides only the three words it owns.
        self.assertIn("UnlockWordingResolver.of(locale).copy(", adapter)
        self.assertIn("passwordLabel = strings.passwordLabel", adapter)
        self.assertIn("unlockAction = strings.unlockAction", adapter)
        self.assertIn("unlocking = strings.unlocking)", adapter)
        # The app title is not the unlock heading, so it must not be passed as one.
        self.assertNotIn("strings.appTitle", adapter)
        # The desktop no longer passes `VaultStrings.English` literally: the unlock frame gets
        # `DesktopStrings.vault`, which is `VaultStrings.English.copy(...)` — same field order,
        # one field reworded from the OS-language catalogue. The adapter's positional
        # construction above is what catches a renumber, and it is unchanged.
        self.assertIn("strings = DesktopStrings.vault", DESKTOP.read_text(encoding="utf-8"))
        self.assertIn("locale = DesktopStrings.locale", DESKTOP.read_text(encoding="utf-8"))

    def test_the_ios_host_uses_the_biometric_slot_for_its_template_label(self):
        ios = IOS.read_text(encoding="utf-8")
        self.assertIn("biometricLabel = quickUnlockLabel", ios)
        self.assertNotIn('quickUnlockLabel ?: ""', ios)
        # And the lock screen's enrolment checkbox reached the iOS host with the phone's slot.
        self.assertIn("credentialOptions = if (!enrollAvailable) null else", ios)
        self.assertIn("strings.biometricEnrollLabel", ios)

    def test_android_supplies_translated_words_and_keeps_its_own_field(self):
        """The phone renders this screen and supplies its strings; the value gains no Android member."""
        android = (ROOT / "ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/"
                   "ComposeDialogViews.kt").read_text(encoding="utf-8")
        seam = android.split("class AuthenticationComposeView(", 1)[1].split("\n}", 1)[0]
        # The phone's heading and its line travel with the words, so a host override of its own is
        # unnecessary; `message` used to be a separate surface argument that the desktop never passed.
        self.assertIn("UnlockStrings(\n                    title = title, message = message, "
                      "unlockAction = unlockLabel, unlocking = busyLabel,\n"
                      "                    securityKeyUnlockAction = hardwareLabel)", seam)
        self.assertIn("credentialInput = {", seam)
        # No literal caption, and no password parameter: the field stays the host's.
        self.assertNotRegex(seam, r'UnlockStrings\([^)]*"')
        self.assertIn("SharedCredentialInput(credential,", seam)
        self.assertIn("passwordLabel, showLabel, hideLabel", seam)
        self.assertNotIn("TextInputEditText", seam)

    def test_the_password_label_is_the_phones_word_on_every_host(self):
        """Chunk C15: the shared field said the English-only "Vault password"
        (`compose_password_label`, in no locale) while the phone's auth field said the
        translated `auth_hint_password`. One label, translated everywhere it can be."""
        self.assertIn('passwordLabel: String = "Password"', STRINGS.read_text(encoding="utf-8"))
        resolver = (UNLOCK / "UnlockWordingResolver.kt").read_text(encoding="utf-8")
        self.assertIn('passwordLabel = t("auth_hint_password", defaults.passwordLabel)', resolver)
        jvm_face = (ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/ui/vault"
                    "/SharedVaultStrings.kt").read_text(encoding="utf-8")
        self.assertIn('t(locale, "auth_hint_password") ?: "Password"', jvm_face)
        self.assertNotIn("compose_password_label", resolver + jvm_face)
        self.assertNotIn("compose_password_label",
                         (ROOT / "app/src/main/res/values/strings_compose.xml").read_text(encoding="utf-8"))
        generator = (ROOT / "scripts/generate-shared-compose-locales.py").read_text(encoding="utf-8")
        self.assertIn('"auth_hint_password"', generator)
        self.assertNotIn('"compose_password_label"', generator)

    def test_the_value_stays_free_of_host_dependencies(self):
        """The KDoc says so; check the declaration, not the prose that promises it."""
        body = STRINGS.read_text(encoding="utf-8").split("*/")[-1]
        for banned in ("import", "Entry", "Android", "java."):
            self.assertNotIn(banned, body)


if __name__ == "__main__":
    unittest.main()
