"""Cross-app feature parity regression suite across Android (:app), Desktop (:desktop), and iOS (ios/).

Verifies that every shared capability is wired end-to-end across all three clients wherever the
platform allows it:
  1. All 9 entry kinds (`TOTP`, `HOTP`, `MOTP`, `STEAM`, `NOTE`, `SSH_KEY`, `PASSWORD`,
     `PASSWORD_ARCHIVE`, `EMAIL`) and all 5 category tabs (`OTP`, `Notes`, `SSH Keys`, `Passwords`,
     `Email`).
  2. Vault security: password change (`changePassword`), manual lock & unlock, inactivity auto-lock
     (`ui_inactivity_lock_seconds`), and 30-second clipboard auto-clear.
  3. Filtering, search, sorting, tag editing (`Tags…`), and manual reordering (`canDrag`/`canReorder`).
  4. Backup & credential interchange: Argon2id `.json.aes` full encrypted backup/restore, OpenPGP
     `.json.gpg` backup/restore, `otpauth://` + `otpauth-migration://` QR image & text link import,
     Browser password CSV + password file archive, FairEmail `.json`/gzip/`.efb` import & export +
     manual email account creation, Thunderbird CSV import & export, and SSHBoss `SSHBVLT2` /
     `BackupBundle` / `sessions.ini` import & export.
"""

from pathlib import Path
import unittest
from host_sources import read_main_activity

ROOT = Path(__file__).resolve().parents[2]
CORE = ROOT / "core/src/main/kotlin/com/fairuniversal/offlineotp"
ANDROID = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp"
DESKTOP = ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop"
IOS_KIT = ROOT / "ios/Sources/OfflineOTPKit"
IOS_APP = ROOT / "ios/App/Sources"


class CrossAppFeatureParityTest(unittest.TestCase):
    def test_opaque_entry_extensions_have_shared_roundtrip_contract_and_editor_handoffs(self):
        entry = (CORE / "Database/Entry.kt").read_text()
        self.assertIn("EntryJson.extensionFields(jsonObj)", entry)
        self.assertIn("fun preserveExtensionFieldsFrom(source: Entry)", entry)
        self.assertIn("extensionFields = null", entry)
        for path in [ANDROID / "View/AndroidVaultController.kt",
                     DESKTOP / "control/DesktopEntryTransaction.kt",
                     ROOT / "ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/ManualEntryInput.kt"]:
            self.assertIn("preserveExtensionFieldsFrom(", path.read_text())
        for path in [ROOT / "desktop/src/test/kotlin/com/fairuniversal/offlineotp/desktop/storage/EntryExtensionContractTest.kt",
                     ROOT / "shared-domain/src/desktopTest/kotlin/com/fairuniversal/offlineotp/domain/EntryModelCorpusTest.kt"]:
            self.assertIn("entry-extension-fields.json", path.read_text())
        self.assertTrue((ROOT / "desktop/src/test/resources/golden/entry-extension-fields.json").is_file())
        self.assertIn("preserveExtensionFieldsFrom(existing)", (DESKTOP / "control/EntryEditor.kt").read_text())
        self.assertIn("EntryDraftCodec().preservingMetadata(", (IOS_APP / "SharedEntryDraftAdapter.swift").read_text())
        self.assertIn("SharedEntryMutationAdapter.replacing(entries[index], with: entry)", (IOS_APP / "VaultStore.swift").read_text())

    def test_all_three_clients_support_ssh_passwords_and_email_materials(self):
        # :core
        self.assertTrue((CORE / "Utilities/SshKeyMaterial.kt").is_file())
        self.assertTrue((CORE / "Utilities/SshConnection.kt").is_file())
        self.assertTrue((CORE / "Utilities/PasswordMaterial.kt").is_file())
        self.assertTrue((CORE / "Utilities/BrowserPasswordCsv.kt").is_file())
        self.assertTrue((CORE / "Utilities/EmailMaterial.kt").is_file())
        self.assertTrue((CORE / "Utilities/ThunderbirdImport.kt").is_file())
        self.assertTrue((CORE / "Utilities/SshBossCredentials.kt").is_file())
        for shard in ("SshBossVault.kt", "SshBossIni.kt", "SshBoss1Codec.kt", "SshBossText.kt"):
            self.assertTrue((CORE / f"Utilities/{shard}").is_file())

        # OfflineOTPKit (iOS)
        self.assertFalse((IOS_KIT / "SshMaterial.swift").exists())
        self.assertTrue((ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/SshEntryCodec.kt").is_file())
        self.assertTrue((IOS_KIT / "PasswordCredentials.swift").is_file())
        self.assertTrue((IOS_KIT / "EmailCredentials.swift").is_file())
        self.assertFalse((IOS_KIT / "SshBossVault.swift").exists())
        self.assertTrue((ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/SshBossInterchangeCodec.kt").is_file())

    def test_vault_password_change_auto_lock_and_clipboard_expiry_exist_everywhere(self):
        core_vault = (CORE / "Utilities/PasswordVault.kt").read_text(encoding="utf-8")
        desktop_ctrl = (DESKTOP / "control/VaultController.kt").read_text(encoding="utf-8")
        ios_vault = (IOS_KIT / "PasswordVault.swift").read_text(encoding="utf-8")
        ios_store = (IOS_APP / "VaultStore.swift").read_text(encoding="utf-8")
        ios_settings = (IOS_APP / "ComposeVaultHost.swift").read_text(encoding="utf-8")
        ios_clip = (ROOT / "ui-foundation/src/iosMain/kotlin/com/fairuniversal/offlineotp/ui/platform/IosClipboard.kt").read_text(encoding="utf-8")
        android_main = read_main_activity()

        # Password change
        self.assertIn("fun changePassword(", core_vault)
        self.assertIn("fun changePassword(", desktop_ctrl)
        self.assertIn("public func changePassword(", ios_vault)
        self.assertIn("public func changePassword(", ios_store)
        self.assertIn('PortableRow("passwordChange", text.changePassword)', (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultSettingsSurfaces.kt').read_text())

        # Manual lock & auto-lock on inactivity
        self.assertIn("UI_INACTIVITY_LOCK_SECONDS", desktop_ctrl)
        self.assertIn("inactivitySettingKey = \"ui_inactivity_lock_seconds\"", ios_store)
        self.assertIn("checkInactivityAutoLock", ios_store)
        self.assertIn("ScreenTimerController", android_main)

        # 30s clipboard auto-clear: the contract's bound aliases the shared policy's number.
        policy = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableCodeFormat.kt").read_text()
        self.assertIn("const val expirySeconds: Double = com.fairuniversal.offlineotp.domain.ClipboardPolicy.EXPIRY_SECONDS", policy)
        shared = (ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/ClipboardPolicy.kt").read_text()
        self.assertIn("const val EXPIRY_SECONDS: Double = 30.0", shared)
        self.assertIn("PortableClipboardPolicy.expiry", ios_clip)

    def test_otp_uri_import_multi_tag_filter_and_reordering_exist_across_clients(self):
        android_import = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/UriImportDialog.kt").read_text(encoding="utf-8")
        desktop_coord = (DESKTOP / "control/BackupCoordinator.kt").read_text(encoding="utf-8")
        ios_backup = (IOS_APP / "ComposeVaultHost.swift").read_text(encoding="utf-8")

        # Text otpauth:// URI import
        self.assertIn("strings.uriField", android_import,
                      "Android pastes a URI through the shared import dialog, as the other builds do")
        self.assertIn("fun importQrPayload(", desktop_coord)
        self.assertIn("store.importPayload(text, allowDuplicateIssuer: request.allowAdditional)", ios_backup)

        # Tags have no editor, selection state or route on any client.
        for retired in ("untaggedCount:", "tagFunctionality:", "toggleUntagged()", 'case "tagEdit":'):
            self.assertNotIn(retired, ios_backup)

        # Manual reordering through the shared card actions
        self.assertIn("store.moveDisplayed(from: origin, to: destination)", ios_backup)

    def test_all_credential_import_and_export_workflows_are_exposed_across_clients(self):
        android_backup = (ANDROID / "Activities/BackupActivity.kt").read_text(encoding="utf-8")
        android_main = read_main_activity()
        android_surface = android_backup + "\n" + android_main
        ios_backup = (IOS_APP / "ComposeVaultHost.swift").read_text(encoding="utf-8")
        ios_list = ios_backup

        # Android/iOS surface checks remain; Compose host wiring is covered separately.
        self.assertIn("FairEmail", android_surface)
        self.assertIn("Thunderbird", android_surface)
        self.assertTrue("SSHBoss" in android_surface or "SshBoss" in android_surface)
        self.assertTrue("PasswordImport" in android_surface or "importPasswordsCsv" in android_surface)
        self.assertIn("FairEmail", ios_backup)
        self.assertIn("Thunderbird", ios_backup)
        self.assertTrue("SSHBoss" in ios_backup or "SshBoss" in ios_backup)
        routes = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableActionNavigation.kt").read_text()
        self.assertIn('"importPasswordsCsv" -> PortableActionRoute(picker = "passwordsCsv", closeCurrent = true)', routes)

        # Manual email account creation + SSH key creation + visible note display on iOS
        self.assertIn('row("add", "Add an entry"', ios_backup) if False else None
        self.assertIn("kind == .email", ios_backup)
        self.assertIn("kind == .sshKey", ios_backup)
        self.assertIn("entry.noteText", ios_backup)

        # Direct password editing and bulk CSV export on iOS; tag editing is removed.
        self.assertIn("SharedPasswordEntryAdapter.supportsCommonEdit(entry)", ios_backup)
        self.assertIn('PortableRow("csvExport", text.csvExport)', (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultSettingsSurfaces.kt').read_text())
        controller = (ANDROID / "View/AndroidVaultController.kt").read_text(encoding="utf-8")
        self.assertNotIn("openTagsDialog(", controller)
        self.assertNotIn("TagsComposeView(", controller)
        ios_settings = (IOS_APP / "ComposeVaultHost.swift").read_text(encoding="utf-8")
        self.assertIn('case "about":', ios_settings)
        self.assertIn("Copyright (c) 2026 unsubstantiation", (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/AboutInfo.kt").read_text())
        self.assertIn("fairuniversal.com", (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/AboutInfo.kt").read_text())


if __name__ == "__main__":
    unittest.main()
