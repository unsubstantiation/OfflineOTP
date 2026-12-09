"""The Android and iOS quick-unlock wording must not drift silently (eleventh-pass audit, finding 3).

The two builds carry the same sentences by hand: Android in `BiometricKeyStore.BiometricWording`
(plus `strings_settings.xml` / `strings_auth.xml` faces), iOS in `BiometricUnlock.swift`'s
`BiometricWording` — there is no desktop counterpart, and the shared catalogue owns only two
(`authenticationFailed`, `enableQuickUnlockDetail`, pinned by `test_vault_sentences.py`). The
sentences are byte-identical today; nothing kept them that way until now. This guard pins:

* the eight hand-copied sentences equal across the two builds (`stale` joins across a Swift line
  break the same way the Kotlin constant wraps);
* every Android constant equal to its `R.string` face — the translated resource may be a face of the
  same sentence, never a different one;
* two deliberate divergences, pinned as exactly that so a future change is deliberate:
  `notEnrolled` (Android names the sensors — constant and face alike — iOS says "biometric
  unlock") and `reason` (the two builds' static sentence is "Unlock your OfflineOTP vault.";
  Android's rendered *face* `biometric_prompt_subtitle` names the sensors, which is what users
  actually see);
* the two catalogue-owned sentences read from the catalogue on both sides, never retyped.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
ANDROID = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/BiometricKeyStore.kt"
IOS = ROOT / "ios/App/Sources/BiometricUnlock.swift"
SETTINGS_RES = ROOT / "app/src/main/res/values/strings_settings.xml"
AUTH_RES = ROOT / "app/src/main/res/values/strings_auth.xml"

# The same sentence, hand-copied, in both builds. Desktop-compose has no surface for these.
SHARED = ("reason", "saveFailed", "unavailable", "cancelled", "lockedOut",
          "stale", "turnedOn", "turnedOff")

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
    "turnedOff": ("strings_settings.xml", "settings_toast_biometric_turned_off"),
}

DIVERGENT = {
    "notEnrolled": ("Set up fingerprint or face unlock on this device first.",   # Android + its faces
                    "Set up biometric unlock on this device first."),             # iOS
}


def normalise(text: str) -> str:
    return re.sub(r"\s+", " ", text).strip()


def kotlin_constant(text: str, name: str) -> str:
    match = re.search(r"const val %s =\s*(.*?)(?=\n        const val|\n        val |\n        fun |\Z)" % re.escape(name),
                      text, re.S)
    assert match, f"BiometricKeyStore has no constant {name}"
    parts = re.findall(r'"((?:[^"\\]|\\.)*)"', match.group(1))
    return normalise("".join(parts))


def swift_constant(text: str, name: str) -> str:
    match = re.search(r"public static let %s\s*=\s*(.*?)(?=\n    public static let|\n}\n)" % re.escape(name),
                      text, re.S)
    assert match, f"BiometricWording has no sentence {name}"
    parts = re.findall(r'"((?:[^"\\]|\\.)*)"', match.group(1))
    return normalise("".join(parts))


def resource(path: Path, name: str) -> str:
    match = re.search(r'<string name="%s">(.*?)</string>' % re.escape(name), path.read_text(encoding="utf-8"), re.S)
    assert match, f"{path.name} has no {name}"
    return normalise(re.sub(r"\\'", "'", match.group(1)))


class BiometricWordingParityTest(unittest.TestCase):
    def setUp(self):
        self.android = ANDROID.read_text(encoding="utf-8")
        self.ios = IOS.read_text(encoding="utf-8")

    def test_the_shared_sentences_are_identical(self):
        for name in SHARED:
            self.assertEqual(kotlin_constant(self.android, name), swift_constant(self.ios, name),
                             f"the {name} sentence drifted between Android and iOS")

    def test_the_android_constants_equal_their_resource_faces(self):
        files = {"strings_settings.xml": SETTINGS_RES, "strings_auth.xml": AUTH_RES}
        for constant, (filename, resource_name) in FACES.items():
            self.assertEqual(kotlin_constant(self.android, constant),
                             resource(files[filename], resource_name),
                             f"BiometricWording.{constant} and {resource_name} drifted")

    def test_the_two_deliberate_divergences_are_exactly_that(self):
        android, ios = DIVERGENT["notEnrolled"]
        self.assertEqual(android, kotlin_constant(self.android, "notEnrolled"))
        self.assertEqual(android, resource(SETTINGS_RES, "settings_toast_biometric_not_enrolled"))
        self.assertEqual(ios, swift_constant(self.ios, "notEnrolled"))
        # reason: the two builds' static sentence agrees; Android's rendered face names the sensors.
        self.assertEqual("Unlock your OfflineOTP vault.", kotlin_constant(self.android, "reason"))
        self.assertEqual("Unlock your OfflineOTP vault.", swift_constant(self.ios, "reason"))
        self.assertEqual("Use fingerprint or face to unlock your vault",
                         resource(AUTH_RES, "biometric_prompt_subtitle"))

    def test_the_catalogue_owned_sentences_are_read_not_retyped(self):
        for path in (ANDROID, IOS):
            source = path.read_text(encoding="utf-8")
            self.assertNotIn('"That password does not open this vault."', source,
                             f"{path.name} retyped the unlock-failure sentence")
        self.assertIn("enableQuickUnlockDetail", self.android)   # reads the operations catalogue
        self.assertIn("VaultSentences.shared.controllerStrings().authenticationFailed", self.ios)


if __name__ == "__main__":
    unittest.main()
