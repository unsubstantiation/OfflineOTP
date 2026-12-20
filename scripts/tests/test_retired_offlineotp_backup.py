"""The older OfflineOTP backup is gone, and the paths that must keep working still exist.

The restore picker used to offer three sources. The middle one, "Previous OfflineOTP portable backup",
read the last two shapes older OfflineOTP versions wrote: the `OOTP` Argon2id export and the legacy
PBKDF2-HMAC-SHA1 export. Only the PBKDF2 one is retired — and it is the one that is genuinely old, since
this app's writer has emitted Argon2id for a long time.

What the change has to keep true:

* a **vault copy** still restores, and the automatic export is still reachable, so the picker offers two
  sources: "OfflineOTP backup (current)" — vault container *or* this app's own `OOTP` export — and andOTP;
* **andOTP restore keeps its one supported shape**: the 0.6.3+ encrypted backup routes exactly as before,
  and the unencrypted and pre-0.6.3 files have no route at all — the picker never offered them and no
  reader was ever kept for them here;
* the legacy PBKDF2 `OOTP` file still restores, through the andOTP password-encrypted encoding it is
  byte-identical to, and through the unselected reader;
* no `offlineotp` selection exists any more, so a stale caller cannot ask for the retired source.

This reads source and the shared protocol corpus. What it does not prove: that a device restores any of
these — that is the instrumentation and Swift suites' job.
"""
import json
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
PROTOCOL = ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/VaultProtocol.kt"
PICKER = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/EncryptedRestoreDialog.kt"
RESTORE = PICKER
NEW_VAULT = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/NewVaultRestoreDialog.kt"
STRINGS = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/BackupDialogStrings.kt"
ANDROID_STRINGS = ROOT / "app/src/main/res/values/strings_compose.xml"
CORPUS = ROOT / "desktop/src/test/resources/golden/portable-vault-protocol.json"
SWIFT_ROUTES = ROOT / "ios/App/Sources/SharedVaultProtocolAdapter.swift"
SWIFT_CODEC = ROOT / "ios/Sources/OfflineOTPKit/EncryptedBackup.swift"
CONTRACT = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable"


def routes():
    return {row["name"]: row for row in json.loads(CORPUS.read_text())["routes"]}


class RetiredOfflineOtpBackupTest(unittest.TestCase):
    def test_the_route_enum_has_no_offline_otp_member(self):
        source = PROTOCOL.read_text()
        enum = re.search(r"enum class BackupRoute \{([^}]*)\}", source).group(1)
        members = {name.strip() for name in enum.split(",")}
        self.assertIn("PORTABLE", members)
        self.assertNotIn("OFFLINEOTP", members, "the OfflineOTP route was replaced by the current-backup one")

    def test_no_selection_can_ask_for_the_retired_format(self):
        source = PROTOCOL.read_text()
        self.assertNotIn('format == "offlineotp"', source,
                         "an offlineotp selection exists again; the older OfflineOTP backup is retired")

    def test_the_current_source_opens_both_shapes_this_app_writes(self):
        # vault container and this app's own Argon2id export, decided by magic bytes, one selection.
        source = PROTOCOL.read_text()
        block = source[source.index('if (format == "vault-copy")'):source.index('if (vault || sshboss)', source.index('if (format == "vault-copy")'))]
        self.assertIn("BackupRoute.VAULT_COPY", block)
        self.assertIn("BackupRoute.PORTABLE", block)
        self.assertIn("ProtocolKdf.ARGON2ID", block)
        rows = routes()
        self.assertEqual("VAULT_COPY", rows["vault-vault-copy"]["route"])
        self.assertEqual("PORTABLE", rows["argon-vault-copy"]["route"],
                         "this app's own export must stay restorable through the current source")

    def test_the_legacy_pbkdf2_export_is_not_an_offline_otp_source(self):
        rows = routes()
        self.assertIsNone(rows["pbkdf2-offlineotp"]["route"])
        self.assertIsNone(rows["pbkdf2-vault-copy"]["route"])
        # It still restores as the andOTP 0.6.3+ backup it is identical to, explicitly and unselected.
        self.assertEqual("ANDOTP_PBKDF2", rows["pbkdf2-andotp"]["route"])
        self.assertEqual("ANDOTP_PBKDF2", rows["pbkdf2-auto"]["route"])

    def test_andotp_restore_keeps_only_its_encrypted_shape(self):
        rows = routes()
        self.assertEqual("ANDOTP_PBKDF2", rows["pbkdf2-andotp"]["route"])
        # The unencrypted document and the pre-0.6.3 framing have no route: they are not formats this
        # app reads, so nothing selects them, and headerless bytes are refused even unselected.
        for name in ("plain-andotp", "plain-auto", "headerless-andotp", "headerless-auto"):
            self.assertIsNone(rows[name]["route"], name)
        for family in ("vault", "sshboss"):
            self.assertIsNone(rows[f"{family}-andotp"]["route"])

    def test_the_picker_offers_detection_and_the_two_remaining_sources(self):
        picker = PICKER.read_text()
        listed = re.search(r"fun FullBackupFormatSelection.*?listOf\((.*?)\)\.forEach", picker, re.S).group(1)
        # Detection is first and is what both dialogs open on: a first-run user holds a file, and
        # naming the wrong family refuses a good backup with a password error before any password
        # is used. The two rows stay as overrides.
        self.assertTrue(listed.lstrip().startswith('"auto" to strings.formatAuto'), listed)
        self.assertIn('"vault-copy" to strings.formatCurrent', listed)
        self.assertIn('"andotp" to strings.formatAndOtp', listed)
        self.assertNotIn("offlineotp", listed)
        self.assertEqual(3, listed.count(" to strings."), "the picker grew or lost a source")
        for path in (RESTORE, NEW_VAULT):
            text = path.read_text()
            self.assertIn('mutableStateOf("auto")', text, path.name)

    def test_no_user_facing_label_mentions_the_previous_backup_or_a_number(self):
        for path in (STRINGS, ANDROID_STRINGS):
            text = path.read_text(encoding="utf-8")
            self.assertNotIn("Previous OfflineOTP", text, path.name)
            self.assertNotIn("format_previous_portable", text, path.name)
        strings = STRINGS.read_text()
        for label in re.findall(r'val format[A-Za-z]+: String = "([^"]+)"', strings):
            self.assertNotRegex(label, r"^\d+\.", f"{label} is still numbered")
        self.assertIn('"OfflineOTP backup (current)"', strings)
        self.assertIn('"andOTP portable backup"', strings)

    def test_the_apple_host_speaks_the_renamed_route(self):
        self.assertIn('case .portable: return "portable"', SWIFT_ROUTES.read_text())
        shared = (ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/BackupDocumentOpen.kt").read_text()
        self.assertIn('BackupRoute.PORTABLE, BackupRoute.ANDOTP_PBKDF2 ->', shared)
        for path in (SWIFT_ROUTES, SWIFT_CODEC):
            self.assertNotIn('"offlineotp"', path.read_text().replace('selecting `offlineotp`', ""), path.name)

    def test_the_contract_only_accepts_the_two_sources_and_auto(self):
        for name in ("PortableVaultController.kt", "PortableNewVaultRestoreController.kt"):
            source = (CONTRACT / name).read_text()
            self.assertIn('setOf("auto", "vault-copy", "andotp")', source, name)
            self.assertNotIn('"offlineotp"', source, name)


if __name__ == "__main__":
    unittest.main()
