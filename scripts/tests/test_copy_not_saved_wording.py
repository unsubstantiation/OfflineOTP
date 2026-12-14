"""The copy-not-saved and rekey quick-unlock follow-up sentences have exactly one home:
the shared catalogue (twelfth-pass audit, findings 1, 4 and 6).

Before this guard, "the vault could not be saved" for a copy existed in three wordings —
Android typed "Not copied: the vault could not be saved or the session changed." six times
in `AndroidVaultController.kt`, the iPhone typed two variants in `ComposeVaultHost.swift`
("Token not copied: …" and "Not copied: …" with no locale faces at all) and the desktop
said "Nothing was copied: the vault could not be saved." with no catalogue entry. The
catalogue now states both sentences once (`VaultControllerStrings.copyNotSaved` and
`rekeyFollowUpQuickUnlock`) and all three builds read it; Android keeps a translated face
(`toast_copy_not_saved`), iOS reads it through `VaultSentences.shared`, the desktop Compose
surface reads `VaultSentences.controller`. The guard checks, in one file, that:

* the catalogue states the two sentences, byte for byte (including the leading space on
  `rekeyFollowUpQuickUnlock`, which is appended straight after `vaultPasswordUpdated`);
* the Android resource says what the catalogue says;
* Android types the sentence nowhere (six typed literals and their call sites are gone);
* the iPhone hosts read the catalogue instead of spelling their own variants;
* the desktop Compose surface reads the catalogue, and reads the catalogue for the
  used-tokens notice's title and message instead of retyping them.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
CATALOGUE = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultControllerStrings.kt"
ANDROID_RES = ROOT / "app/src/main/res/values/strings_main.xml"
ANDROID_SRC = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/View/AndroidVaultController.kt"
IOS_HOST = ROOT / "ios/App/Sources/ComposeVaultHost.swift"
IOS_STORE = ROOT / "ios/App/Sources/VaultStore.swift"
COMPOSE = ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt"

COPY_NOT_SAVED = "Nothing was copied: the vault could not be saved."
REKEY_FOLLOW_UP = " Turn quick unlock back on if desired."


def normalise(text: str) -> str:
    return re.sub(r"\s+", " ", text).strip()


def catalogue(name, keep_inner=False):
    text = CATALOGUE.read_text(encoding="utf-8")
    match = re.search(r"val %s: String =(.*?)(?=\n    val |\n}\n)" % name, text, re.S)
    assert match, f"VaultControllerStrings does not state {name}"
    raw = match.group(1)
    if keep_inner:
        parts = re.findall(r'"((?:[^"\\]|\\.)*)"', raw)
        return "".join(parts)
    return normalise("".join(re.findall(r'"((?:[^"\\]|\\.)*)"', raw)))


class CopyNotSavedWordingTest(unittest.TestCase):
    def test_the_catalogue_states_the_sentence(self):
        self.assertEqual(COPY_NOT_SAVED, catalogue("copyNotSaved"))

    def test_the_rekey_follow_up_keeps_its_leading_space(self):
        # Appended after vaultPasswordUpdated; a missing space reads as ".Turn" on screen.
        self.assertEqual(REKEY_FOLLOW_UP, catalogue("rekeyFollowUpQuickUnlock", keep_inner=True))
        self.assertTrue(catalogue("rekeyFollowUp", keep_inner=True).startswith(" "),
                        "rekeyFollowUp lost its leading space")

    def test_the_android_face_says_what_the_catalogue_says(self):
        resource = ANDROID_RES.read_text(encoding="utf-8")
        match = re.search(r'<string name="toast_copy_not_saved">(.*?)</string>', resource, re.S)
        self.assertIsNotNone(match, "strings_main.xml has no toast_copy_not_saved")
        self.assertEqual(normalise(COPY_NOT_SAVED), normalise(match.group(1)))

    def test_android_types_the_sentence_nowhere(self):
        source = ANDROID_SRC.read_text(encoding="utf-8")
        self.assertNotIn("Not copied: the vault could not be saved", source)
        self.assertEqual(6, source.count("R.string.toast_copy_not_saved"))

    def test_the_apple_host_reads_the_catalogue(self):
        source = IOS_HOST.read_text(encoding="utf-8")
        self.assertEqual(2, source.count("VaultSentences.shared.controllerStrings().copyNotSaved"))
        for stale in ('"Token not copied: the vault could not be saved."',
                      '"Not copied: the vault could not be saved."'):
            self.assertNotIn(stale, source)

    def test_the_apple_store_reads_the_catalogue_follow_up(self):
        source = IOS_STORE.read_text(encoding="utf-8")
        self.assertIn("VaultSentences.shared.controllerStrings().rekeyFollowUpQuickUnlock", source)
        self.assertNotIn('"Vault password updated. Turn quick unlock back on if desired."', source)
        self.assertNotIn('"Turn quick unlock back on if desired."', source)

    def test_the_desktop_surface_reads_the_catalogue(self):
        source = COMPOSE.read_text(encoding="utf-8")
        self.assertIn("EntryCopyPresentation.complete(result,", source)
        shared = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/EntryCopyPresentation.kt").read_text()
        self.assertIn("EntryCopyOutcome.SAVE_FAILED -> controller.copyNotSaved", shared)
        self.assertIn("DesktopStrings.controller", source)
        self.assertNotIn('"Nothing was copied: the vault could not be saved."', source)
        # The used-tokens notice reads the catalogue for its title and message.
        self.assertIn("VaultSentences.preferences.tokenUsageTitle", source)
        self.assertIn("VaultSentences.preferences.tokenUsageMessage", source)
        self.assertNotIn('title = "Token usage"', source)
        self.assertNotIn('OfflineOTP records token usage (revealing or copying a token) so entries can be sorted by \\"Most used\\" or \\"Last used\\"."', source)


if __name__ == "__main__":
    unittest.main()
