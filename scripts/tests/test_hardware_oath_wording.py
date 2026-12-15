"""The hardware failure/completion sentences have exactly one home: the shared catalogue
(eleventh-pass audit, finding 2; twelfth pass extends it to the copy-to-key, HOTP and generic
operation-failure wordings; thirteenth pass extends it to the FIDO enroll/unlock family).

Before this guard, one sentence existed byte-identically in three trees
(Android `strings_hardware.xml`, desktop `DesktopHardwareOath.kt`, iOS `HardwareOathReader.swift`),
the *done* pair had a desktop-only "on the key"/"from the key" outlier while Android and iOS said
"on key"/"from key", the empty-key sentence existed in three different wordings, and the
copy-to-key uncertain sentence existed in three (`hardware_copy_uncertain`, desktop
`INTERRUPTED` + the Compose `FAILED` line, and the iOS `HardwareOathWriter` literal). The HOTP
counter-uncertain and the generic operation-failure wordings likewise differed per build. The
sentences now live in `VaultHardwareStrings` (the catalogue `VaultSentences.hardware` hands out);
and this guard checks, in one file, that:

* the catalogue states the sentences, byte for byte;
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
WRITER = ROOT / "ios/App/Sources/HardwareOathWriter.swift"
HOST = ROOT / "ios/App/Sources/ComposeVaultHost.swift"
COPY = ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopHardwareCopy.kt"
COMPOSE = ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt"
FIDO = ROOT / "ios/App/Sources/HardwareFidoReader.swift"

EXPECTED = {
    "seedUncertain": "The copy did not report success. It may already have completed; check the key before retrying; no automatic retry was made. Vault unchanged.",
    "hotpUncertain": "The key counter may have advanced before the connection ended. Check the account before retrying.",
    "oathOperationFailed": "The key operation failed or timed out. Check the key protocol and PIN or OATH password, then try again.",
    "renameDone": "Account renamed on key. Vault unchanged. Read accounts again before another operation.",
    "deleteDone": "Account deleted from key. Vault unchanged. Read accounts again before another operation.",
    "renameUncertain": "Rename did not report success. It may already have completed or the key may not support renaming. Read the key before retrying; no automatic retry was made. Vault unchanged.",
    "deleteUncertain": "Deletion did not report success. It may already have completed; read the key before retrying. No automatic retry was made. Vault unchanged.",
    "oathEmpty": "No OATH accounts found on this key.",
    "oathReady": "Ready. Codes are cleared on expiry or close.",
    "seedDone": "Account copied to key. Check that the codes work before removing the app copy.",
    "seedNoCandidates": "No compatible TOTP or HOTP accounts are available to copy.",
    "seedUnsupported": "Unsupported OATH account parameters or name.",
    "enrollDone": "Key unlock was set up. Keep your app password and a verified backup.",
    "enrollUncertain": "Enrollment did not report success. Check PRF/UV support and PIN. No PIN retry was made. A credential may already have been created on the key; cancellation cannot undo that.",
    "enrollRecordUnsaved": "Key enrollment completed, but the local record could not be saved. Do not assume hardware unlock is enabled.",
    "enrollFailed": "Enrollment failed.",
    "removeDone": "Key unlock shortcut removed. Use the vault password next time; hardware unlock requires enrollment again.",
    "removeConfirm": "Remove the key unlock shortcut? The app password, the vault and the accounts on the hardware key are unchanged. This does not reset the key, change the vault password, or revoke copies of this record elsewhere.",
    "removeRecordFailed": "Could not remove the local record. Do not assume hardware unlock was disabled.",
    "unlockRecordInvalid": "The local hardware-unlock record is invalid. Use the vault password.",
    "unlockUncertain": "Hardware unlock failed, timed out or was cancelled. Check the enrolled PRF key, PIN and touch. No automatic retry was made. Password unlock remains available.",
    "noKeyFound": "No PC/SC security key found.",
    "oathConsentRequired": "Allow counter advancement before calculating HOTP.",
    "invalidPin": "Invalid PIN or vault key.",
    "oathPasswordTooLong": "OATH password is too long.",
    "deleteRequiresAccount": "Select an account before deletion.",
    "selectOneOperation": "Select one account and one operation.",
    "renameRefused": "Unsupported account name or noncanonical old hardware ID. Read the key again. No command was sent.",
    "codeCopied": "Code copied. Clipboard clears automatically.",
}

ANDROID_FACES = {
    "seedUncertain": "hardware_copy_uncertain",
    "hotpUncertain": "hardware_hotp_uncertain",
    "oathOperationFailed": "hardware_failed",
    "renameDone": "hardware_rename_done",
    "deleteDone": "hardware_delete_done",
    "renameUncertain": "hardware_rename_uncertain",
    "deleteUncertain": "hardware_delete_uncertain",
    "oathEmpty": "hardware_empty",
    "seedNoCandidates": "hardware_no_candidates",
    "seedDone": "hardware_copy_done",
    "enrollDone": "hardware_enroll_done",
    "enrollUncertain": "hardware_enroll_uncertain",
    "removeDone": "hardware_remove_done",
    "removeConfirm": "hardware_remove_confirm",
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
        policy = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/HardwareOperationPresentation.kt").read_text()
        self.assertIn("request.flow.complete(ticket, authority, outcome,", source)
        command = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/HardwareOathCommandFlow.kt").read_text()
        self.assertIn("HardwareOperationPresentation.completion(operation, outcome,", command)
        self.assertIn("VaultSentences.hardware", source)
        for member in ("renameDone", "deleteDone", "renameUncertain", "deleteUncertain", "oathEmpty", "oathOperationFailed"):
            self.assertIn(f"words.{member}", policy)
        for stale in ("Account renamed on the key.", "Account deleted from the key.",
                      '"No OATH accounts found."',
                      '"Rename did not report success.', '"Deletion did not report success.',
                      '"Could not access the key.',
                      '"Hardware operation canceled. The key may already have changed'):
            self.assertNotIn(stale, source, f"the desktop host went back to spelling its own copy: {stale}")

    def test_the_desktop_test_pins_the_catalogue_sentence(self):
        source = DESKTOP_TESTS.read_text(encoding="utf-8")
        self.assertIn('"No OATH accounts found on this key."', source)

    def test_the_apple_hosts_read_the_catalogue(self):
        for path, members in ((READER, ("renameUncertain", "deleteUncertain", "oathOperationFailed")),
                              (WRITER, ("seedUncertain", "seedUnsupported"))):
            source = path.read_text(encoding="utf-8")
            for member in members:
                self.assertIn(f"VaultSentences.shared.hardwareStrings().{member}", source,
                              f"{path.name} does not read VaultHardwareStrings.{member}")
        # The vault host reads its hardware words through the locale resolver (`wording.surface.hardware`),
        # which is the same VaultHardwareStrings catalogue; the copy-done sentence is read by the shared
        # flow from the catalogue words the host hands it.
        host_source = HOST.read_text(encoding="utf-8")
        self.assertIn("wording.surface.hardware", host_source)
        self.assertIn("flow.completionMessage(nativeError: error, words: self.wording.surface.hardware)", host_source)
        copy_flow = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/HardwareSeedCopyFlow.kt").read_text()
        self.assertIn("words.seedDone", copy_flow)
        common = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/HardwareOathCommandFlow.kt").read_text()
        self.assertIn('flow.complete(ticket: ticket, port: authority,', host_source)
        for member in ("renameDone", "deleteDone", "oathEmpty", "oathReady"):
            self.assertIn(f"words.{member}", common)
        for path in (READER, HOST, WRITER):
            source = path.read_text(encoding="utf-8")
            for stale in ('"Rename did not report success.', '"Deletion did not report success.',
                          '"Account renamed on key.', '"Account deleted from key.',
                          '"No OATH accounts on this key."',
                          '"OATH operation failed, timed out or was cancelled.',
                          '"Copy failed, timed out or was cancelled.',
                          '"Ready. Codes are cleared on expiry or close."',
                          '"Unsupported OATH account parameters or name."',
                          '"Account copied. The vault entry was not removed.'):
                self.assertNotIn(stale, source, f"{path.name} went back to spelling its own copy: {stale}")

    def test_the_desktop_copy_host_reads_the_catalogue(self):
        source = COPY.read_text(encoding="utf-8")
        self.assertIn("request.flow.close(VaultSentences.hardware)", source)
        owner = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/HardwareSeedCopyFlow.kt").read_text()
        self.assertIn("words.seedUncertain", owner)
        for stale in ('"The copy may have completed before the connection ended.',
                      '"Copy canceled. The account may already be written to the key',
                      'const val INTERRUPTED'):
            self.assertNotIn(stale, source, f"{COPY.name} went back to spelling its own copy: {stale}")

    def test_compose_main_uses_the_catalogue_for_the_copy_outcome(self):
        source = COMPOSE.read_text(encoding="utf-8")
        self.assertIn("phase = request.status", source)
        owner = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/HardwareSurface.kt").read_text()
        words = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/HardwareOperationStrings.kt").read_text()
        self.assertIn("HardwareSeedCopyPresentation.message(", owner)
        self.assertIn("phase, progress.copying, progress.copied, progress.copyUncertain, progress.noKey", owner)
        policy = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/HardwareSeedCopyFlow.kt").read_text()
        self.assertIn("HardwareSeedCopyStage.FAILED -> uncertain", policy)
        self.assertIn("copyUncertain: String = VaultSentences.hardware.seedUncertain", words)
        self.assertNotIn('"Copy did not report success.', source)
        # The empty-picker notice is the Android `hardware_no_candidates` sentence, so both builds show one wording.
        self.assertIn("copyNotice = VaultSentences.hardware.seedNoCandidates", source)
        self.assertNotIn('"No compatible TOTP or HOTP accounts are available to copy."', source)
        # The copy-completion notice is the Android `hardware_copy_done` sentence, likewise one wording.
        self.assertIn("HardwareSurface.CopyWorkflow(", source)
        self.assertIn("HardwareSeedCopyStage.COPIED -> copied", policy)
        self.assertIn("copied: String = VaultSentences.hardware.seedDone", words)
        self.assertNotIn('"Copied to key with touch required.', source)

    def test_the_fido_enrollment_unlock_family_lives_in_one_place(self):
        """The enroll/unlock family moved from three typed copies onto the catalogue."""
        expected_desktop = ("enrollDone", "enrollUncertain", "removeConfirm", "removeDone",
                            "removeRecordFailed", "noKeyFound")
        source = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/HardwareOperationStrings.kt").read_text()
        for member in expected_desktop:
            self.assertIn(f"VaultSentences.hardware.{member}", source,
                          f"ComposeMain.kt does not read VaultHardwareStrings.{member}")
        source = HOST.read_text(encoding="utf-8")
        self.assertIn("wording.surface.hardware.oathConsentRequired", source)
        self.assertIn("words: self.wording.surface.hardware)", source)
        enrollment = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/HardwareEnrollmentFlow.kt").read_text()
        for member in ("enrollDone", "enrollRecordUnsaved", "enrollFailed"):
            self.assertIn(f"words.{member}", enrollment, f"HardwareEnrollmentFlow does not read VaultHardwareStrings.{member}")
        self.assertIn("removal.message(words: wording.surface.hardware)", source)
        removal = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/HardwareRemovalFlow.kt").read_text()
        self.assertIn("message(words.removeDone, words.removeRecordFailed)", removal)
        source = FIDO.read_text(encoding="utf-8")
        for member in ("enrollUncertain", "unlockRecordInvalid", "unlockUncertain", "invalidPin"):
            self.assertIn(f"VaultSentences.shared.hardwareStrings().{member}", source,
                          f"HardwareFidoReader.swift does not read VaultHardwareStrings.{member}")
        source = READER.read_text(encoding="utf-8")
        for member in ("oathPasswordTooLong", "deleteRequiresAccount", "selectOneOperation",
                       "renameRefused", "oathConsentRequired"):
            self.assertIn(f"VaultSentences.shared.hardwareStrings().{member}", source,
                          f"HardwareOathReader.swift does not read VaultHardwareStrings.{member}")
        self.assertIn("wording.surface.hardware.codeCopied", HOST.read_text(encoding="utf-8"),
                      "ComposeVaultHost.swift does not read VaultHardwareStrings.codeCopied")

    def test_the_old_fido_wordings_are_gone_from_the_hosts(self):
        stale_by_file = {
            COMPOSE: ('"Enrollment saved. Try hardware unlock',
                      '"Enrollment did not report success.',
                      '"No PC/SC security key found."',
                      '"Local hardware-unlock record is absent.',
                      '"Could not remove the local record. Check storage permissions',
                      '"Remove the hardware-unlock record from this data directory?'),
            HOST: ('"Hardware unlock enrolled. Keep your vault password.',
                   '"Key enrollment completed, but the local record could not be saved.',
                   '"Local unlock record removed. Use the vault password."',
                   '"Allow counter advancement before calculating HOTP."',
                   '"Code copied. Clipboard clears automatically."'),
            FIDO: ('"Invalid PIN or vault key."',
                   '"Enrollment failed, timed out or was cancelled.',
                   '"Hardware unlock failed, timed out or was cancelled.',
                   '"The local hardware-unlock record is invalid.'),
            READER: ('"OATH password is too long."',
                     '"Select an account before deletion."',
                     '"Select one account and one operation."',
                     '"Unsupported account name or noncanonical old hardware ID.',
                     '"Calculating HOTP advances the key counter.'),
        }
        for path, stale_list in stale_by_file.items():
            source = path.read_text(encoding="utf-8")
            for stale in stale_list:
                self.assertNotIn(stale, source, f"{path.name} writes its own copy again: {stale}")


if __name__ == "__main__":
    unittest.main()
