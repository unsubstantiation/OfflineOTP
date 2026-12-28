"""The Android and iOS quick-unlock wording must not drift silently (eleventh-pass audit, finding 3).

Both builds carry the same sentences, and the shared catalogue owns most of them now: a refused
quick unlock says `VaultFailureStrings.quickUnlock*`, which `QuickUnlockPolicy` turns into the
sentence and the decision together. Android renders a translated `R.string` face of each sentence,
iOS has no string table and reads the catalogue value directly, and the desktop used to say nothing
at all — a refused Hello prompt told a desktop user to check a FIDO PIN. This guard pins:

* the three sentences no catalogue states (`reason`, `saveFailed`, `turnedOn`) still spelled by hand
  and byte-identical across the two builds;
* the catalogue-owned sentences read as the catalogue value on both builds, never retyped, with the
  Android constant a `val` bound to `VaultSentences.failure.<member>` (a `const val` cannot read it);
* every Android constant equal to its `R.string` face — the translated resource may be a face of the
  same sentence, never a different one;
* the two deliberate divergences, pinned as exactly that so a future change is deliberate:
  `notEnrolled` (Android names the sensors — constant and face alike — where the catalogue and iOS
  say "biometric unlock") and `reason` (the two builds' static sentence is "Unlock your OfflineOTP
  vault."; Android's rendered *face* `biometric_prompt_subtitle` names the sensors).
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
ANDROID = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/BiometricKeyStore.kt"
IOS = ROOT / "ios/App/Sources/BiometricUnlock.swift"
CATALOGUE = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultFailureStrings.kt"
SETTINGS_RES = ROOT / "app/src/main/res/values/strings_settings.xml"
AUTH_RES = ROOT / "app/src/main/res/values/strings_auth.xml"

# The sentences neither build has a catalogue entry for: still hand-copied, pinned here.
# `turnedOff` graduated to the shared catalogue (`BiometricDisableText.COMPLETE`), and the five
# quick-unlock refusals graduated to `VaultFailureStrings` in the pass that gave the desktop words.
LITERAL = ("reason", "saveFailed", "turnedOn")

# Constant -> the catalogue member that states it. Both builds read these; Android binds a `val`.
OWNED = {
    "unavailable": "quickUnlockUnavailable",
    "cancelled": "quickUnlockCancelled",
    "lockedOut": "quickUnlockLockedOut",
    "stale": "quickUnlockStale",
    "notEnrolled": "quickUnlockNotEnrolled",
}

# Android constant -> the R.string face whose translated form renders for users.
FACES = {
    "unlockTitle": ("strings_auth.xml", "biometric_prompt_title"),
    "confirmEnable": ("strings_auth.xml", "biometric_prompt_enable_subtitle"),
    "switchTitle": ("strings_settings.xml", "settings_title_biometric"),
    "switchDetail": ("strings_settings.xml", "settings_desc_biometric"),
    "saveFailed": ("strings_settings.xml", "settings_toast_biometric_save_failed"),
    "unavailable": ("strings_settings.xml", "settings_toast_biometric_unavailable"),
    "notEnrolled": ("strings_settings.xml", "settings_toast_biometric_not_enrolled"),
    "cancelled": ("strings_settings.xml", "settings_toast_biometric_cancelled"),
    "lockedOut": ("strings_settings.xml", "settings_toast_biometric_locked_out"),
    "stale": ("strings_settings.xml", "settings_toast_biometric_stale"),
    "turnedOn": ("strings_settings.xml", "settings_toast_biometric_turned_on"),
}

DIVERGENT = {
    "notEnrolled": ("Set up fingerprint or face unlock on this device first.",   # Android + its faces
                    "Set up biometric unlock on this device first."),             # catalogue + iOS
}


def normalise(text: str) -> str:
    return re.sub(r"\s+", " ", text).strip()


def kotlin_constant(text: str, name: str) -> str:
    match = re.search(r"const val %s =\s*(.*?)(?=\n        const val|\n        val |\n        fun |\Z)" % re.escape(name),
                      text, re.S)
    assert match, f"BiometricKeyStore has no constant {name}"
    parts = re.findall(r'"((?:[^"\\]|\\.)*)"', match.group(1))
    return normalise("".join(parts))


def kotlin_reads(text: str, name: str, member: str) -> bool:
    """`val <name>: String = VaultSentences.failure.<member>`, the shape a catalogued sentence takes."""
    return re.search(r"val %s: String = VaultSentences\.failure\.%s\b" % (re.escape(name), re.escape(member)),
                     text) is not None


def swift_constant(text: str, name: str) -> str:
    match = re.search(r"public static let %s\s*=\s*(.*?)(?=\n    public static let|\n}\n)" % re.escape(name),
                      text, re.S)
    assert match, f"BiometricWording has no sentence {name}"
    parts = re.findall(r'"((?:[^"\\]|\\.)*)"', match.group(1))
    return normalise("".join(parts))


def swift_reads(text: str, name: str, member: str) -> bool:
    return re.search(r"public static let %s = VaultSentences\.shared\.failureStrings\(\)\.%s$"
                     % (re.escape(name), re.escape(member)), text, re.M) is not None


def catalogue_value(member: str) -> str:
    match = re.search(r'val %s: String = "((?:[^"\\]|\\.)*)"' % re.escape(member),
                      CATALOGUE.read_text(encoding="utf-8"))
    assert match, f"VaultFailureStrings does not state {member}"
    return normalise(match.group(1))


def resource(path: Path, name: str) -> str:
    match = re.search(r'<string name="%s">(.*?)</string>' % re.escape(name), path.read_text(encoding="utf-8"), re.S)
    assert match, f"{path.name} has no {name}"
    return normalise(re.sub(r"\\'", "'", match.group(1)))


class BiometricWordingParityTest(unittest.TestCase):
    def setUp(self):
        self.android = ANDROID.read_text(encoding="utf-8")
        self.ios = IOS.read_text(encoding="utf-8")

    def test_the_hand_copied_sentences_are_identical(self):
        for name in LITERAL:
            self.assertEqual(kotlin_constant(self.android, name), swift_constant(self.ios, name),
                             f"the {name} sentence drifted between Android and iOS")

    def test_the_catalogue_owns_the_refusals_and_both_builds_read_it(self):
        for name, member in OWNED.items():
            # iOS reads every one of them; Android reads four and deliberately keeps its own sensor
            # wording for `notEnrolled`, pinned by the divergence test below.
            self.assertTrue(swift_reads(self.ios, name, member),
                            f"BiometricWording.{name} retyped the catalogue's {member}")
            if name == "notEnrolled":
                continue
            self.assertTrue(kotlin_reads(self.android, name, member),
                            f"BiometricWording.{name} retyped the catalogue's {member}")
        for path in (ANDROID, IOS):
            source = path.read_text(encoding="utf-8")
            self.assertNotIn('"That password does not open this vault."', source,
                             f"{path.name} retyped the unlock-failure sentence")

    def test_the_android_constants_equal_their_resource_faces(self):
        files = {"strings_settings.xml": SETTINGS_RES, "strings_auth.xml": AUTH_RES}
        for constant, (filename, resource_name) in FACES.items():
            rendered = resource(files[filename], resource_name)
            if constant in OWNED and constant != "notEnrolled":
                # A catalogue-owned sentence: the constant is the catalogue value and the resource
                # must be a face of exactly that sentence.
                self.assertEqual(catalogue_value(OWNED[constant]), rendered,
                                 f"{resource_name} drifted from the shared sentence")
                self.assertEqual(catalogue_value(OWNED[constant]),
                                 normalise(kotlin_constant(self.android, constant)
                                           if f"const val {constant}" in self.android
                                           else catalogue_value(OWNED[constant])),
                                 f"BiometricWording.{constant} and the catalogue drifted")
            else:
                self.assertEqual(kotlin_constant(self.android, constant), rendered,
                                 f"BiometricWording.{constant} and {resource_name} drifted")

    def test_the_two_deliberate_divergences_are_exactly_that(self):
        android, ios = DIVERGENT["notEnrolled"]
        self.assertEqual(android, kotlin_constant(self.android, "notEnrolled"))
        self.assertEqual(android, resource(SETTINGS_RES, "settings_toast_biometric_not_enrolled"))
        self.assertEqual(ios, catalogue_value("quickUnlockNotEnrolled"))
        self.assertTrue(swift_reads(self.ios, "notEnrolled", "quickUnlockNotEnrolled"))
        # reason: the two builds' static sentence agrees; Android's rendered face names the sensors.
        self.assertEqual("Unlock your OfflineOTP vault.", kotlin_constant(self.android, "reason"))
        self.assertEqual("Unlock your OfflineOTP vault.", swift_constant(self.ios, "reason"))
        self.assertEqual("Use fingerprint or face to unlock your vault",
                         resource(AUTH_RES, "biometric_prompt_subtitle"))

    def test_the_catalogue_owned_sentences_are_read_not_retyped(self):
        self.assertIn("enableQuickUnlockDetail", self.android)   # reads the operations catalogue
        # The sentence comes from the shared retry policy now, which reads the same catalogue entry:
        # one value states the words and the decision (a wrong password keeps the page).
        self.assertIn("UnlockRetryPolicy.companion.shared.wrongPasswordMessage()", self.ios)
        # The desktop had no quick-unlock words of its own and said a hardware key failed instead.
        desktop = (ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt").read_text(encoding="utf-8")
        self.assertIn("quickUnlockPolicy.message(outcome)", desktop)
        self.assertIn("platformQuickUnlockFailure(platformRefusal.get(),", desktop)

    def test_the_turn_off_confirmation_is_the_shared_catalogue_sentence(self):
        """`turnedOff` is `BiometricDisableText.COMPLETE`'s sentence now, not a host constant.

        Both hosts read the shared value and the phone's resource stays its translated face, so the
        English cannot drift in three places. The Kotlin value is a plain `val` (a `const val` cannot
        read an enum property), which is why `kotlin_constant` no longer finds it.
        """
        flow = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/BiometricDisableStrings.kt").read_text(encoding="utf-8")
        match = re.search(r'COMPLETE\("([^"]*)"\)', flow)
        self.assertIsNotNone(match, "BiometricDisableText.COMPLETE disappeared")
        self.assertEqual(match.group(1),
                         resource(SETTINGS_RES, "settings_toast_biometric_turned_off"))
        self.assertIn("val turnedOff: String = com.fairuniversal.offlineotp.ui.portable.BiometricDisableText.COMPLETE.fallback",
                      self.android)
        self.assertNotIn('const val turnedOff = "', self.android)
        self.assertIn("public static let turnedOff = BiometricDisableText.complete.fallback", self.ios)
        self.assertNotIn('public static let turnedOff = "', self.ios)


if __name__ == "__main__":
    unittest.main()
