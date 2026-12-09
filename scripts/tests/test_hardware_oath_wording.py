"""The hardware OATH rename/delete and empty-key sentences have exactly one home: the shared
catalogue (eleventh-pass audit, finding 2).

Before this guard, one sentence existed byte-identically in three trees
(Android `strings_hardware.xml`, desktop `DesktopHardwareOath.kt`, iOS `HardwareOathReader.swift`),
the *done* pair had a desktop-only "on the key"/"from the key" outlier while Android and iOS said
"on key"/"from key", and the empty-key sentence existed in three different wordings. The five
sentences now live in `VaultHardwareStrings` (the catalogue `VaultSentences.hardware` hands out);
and this guard checks, in one file, that:

* the catalogue states the five sentences, byte for byte;
* the Android `hardware_*` resources say exactly the same (they are the translated faces of the
  same sentences);
* the Apple and desktop hosts read the catalogue instead of retyping it;
* the old outlier wordings are gone everywhere.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
CATALOGUE = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultHardwareStrings.kt"
ANDROID_RES = ROOT / "app/src/main/res/values/strings_hardware.xml"
DESKTOP = ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopHardwareOath.kt"
DESKTOP_TESTS = ROOT / "desktop/src/test/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopHardwareOathTest.kt"
READER = ROOT / "ios/App/Sources/HardwareOathReader.swift"
HOST = ROOT / "ios/App/Sources/ComposeVaultHost.swift"

EXPECTED = {
    "renameDone": "Account renamed on key. Vault unchanged. Read accounts again before another operation.",
    "deleteDone": "Account deleted from key. Vault unchanged. Read accounts again before another operation.",
    "renameUncertain": "Rename did not report success. It may already have completed or the key may not support renaming. Read the key before retrying; no automatic retry was made. Vault unchanged.",
    "deleteUncertain": "Deletion did not report success. It may already have completed; read the key before retrying. No automatic retry was made. Vault unchanged.",
    "oathEmpty": "No OATH accounts found on this key.",
}

ANDROID_FACES = {
    "renameDone": "hardware_rename_done",
    "deleteDone": "hardware_delete_done",
    "renameUncertain": "hardware_rename_uncertain",
    "deleteUncertain": "hardware_delete_uncertain",
    "oathEmpty": "hardware_empty",
}


def normalise(text: str) -> str:
    return re.sub(r"\s+", " ", text).strip()


def catalogue_sentences():
    """Member name -> the sentence it states, concatenating adjacent string literals."""
    text = CATALOGUE.read_text(encoding="utf-8")
    sentences = {}
    for name in EXPECTED:
        match = re.search(r"val %s: String =\s*(.*?)(?=\n    val |\n}\n)" % name, text, re.S)
        assert match, f"VaultHardwareStrings does not state {name}"
        parts = re.findall(r'"((?:[^"\\]|\\.)*)"', match.group(1))
        sentences[name] = normalise("".join(parts))
    return sentences


class HardwareOathWordingTest(unittest.TestCase):
    def test_the_catalogue_states_the_five_sentences(self):
        sentences = catalogue_sentences()
        for name, expected in EXPECTED.items():
            self.assertEqual(expected, sentences[name], f"VaultHardwareStrings.{name}")

    def test_the_android_faces_say_what_the_catalogue_says(self):
        resource = ANDROID_RES.read_text(encoding="utf-8")
        for member, name in ANDROID_FACES.items():
            match = re.search(r'<string name="%s">(.*?)</string>' % name, resource, re.S)
            self.assertIsNotNone(match, f"strings_hardware.xml has no {name}")
            self.assertEqual(normalise(EXPECTED[member]), normalise(match.group(1)),
                             f"{name} and VaultHardwareStrings.{member} drifted")

    def test_the_desktop_host_reads_the_catalogue(self):
        source = DESKTOP.read_text(encoding="utf-8")
        for member in ("renameDone", "deleteDone", "renameUncertain", "deleteUncertain", "oathEmpty"):
            self.assertIn(f"VaultSentences.hardware.{member}", source)
        for stale in ("Account renamed on the key.", "Account deleted from the key.",
                      '"No OATH accounts found."',
                      '"Rename did not report success.', '"Deletion did not report success.'):
            self.assertNotIn(stale, source, f"the desktop host went back to spelling its own copy: {stale}")

    def test_the_desktop_test_pins_the_catalogue_sentence(self):
        source = DESKTOP_TESTS.read_text(encoding="utf-8")
        self.assertIn('"No OATH accounts found on this key."', source)

    def test_the_apple_hosts_read_the_catalogue(self):
        for path, members in ((READER, ("renameUncertain", "deleteUncertain")),
                              (HOST, ("renameDone", "deleteDone", "oathEmpty"))):
            source = path.read_text(encoding="utf-8")
            for member in members:
                self.assertIn(f"VaultSentences.shared.hardwareStrings().{member}", source,
                              f"{path.name} does not read VaultHardwareStrings.{member}")
        for path in (READER, HOST):
            source = path.read_text(encoding="utf-8")
            for stale in ('"Rename did not report success.', '"Deletion did not report success.',
                          '"Account renamed on key.', '"Account deleted from key.',
                          '"No OATH accounts on this key."'):
                self.assertNotIn(stale, source, f"{path.name} went back to spelling its own copy: {stale}")


if __name__ == "__main__":
    unittest.main()
