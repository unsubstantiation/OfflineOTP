"""Static guards for bidirectional SSHBoss SSH & session support across Android, desktop, and iOS."""
from pathlib import Path
import unittest
from host_sources import read_main_activity

ROOT = Path(__file__).resolve().parents[2]
CORE = ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp"
APP = ROOT / "app/src/main"
DESKTOP = ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop"
IOS = ROOT / "ios"


class SshBossSupportTest(unittest.TestCase):
    def test_shared_sshboss_links_do_not_use_jvm_only_map_defaults(self):
        # JVM compilation accepts java.util.Map defaults in commonMain; metadata compilation does not.
        # This guards the reported regression, not all possible platform API leaks.
        source = (ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/SshBossInterchangeCodec.kt").read_text()
        self.assertNotIn(".putIfAbsent(", source)
        self.assertEqual(2, source.count("if (label !in links) links[label] = Link("))

    def test_core_sshboss_codec_supports_sshbossvlt2_backup_bundle_and_sessions_ini(self):
        constants = (CORE / "Utilities/Constants.kt").read_text(encoding="utf-8")
        self.assertIn("INTENT_MAIN_SSHBOSS_IMPORT = 111", constants)
        self.assertIn("INTENT_MAIN_SSHBOSS_EXPORT = 112", constants)

        codec = (CORE / "Utilities/SshBossCredentials.kt").read_text(encoding="utf-8")
        for token in (
            'FILE_MAGIC_TEXT = "SSHBVLT2"',
            "ARGON2_MEMORY_KIB = 64 * 1024",
            "ARGON2_ITERATIONS = 3",
            "ARGON2_PARALLELISM = 1",
            'SESSION_JSON_COLUMN = "sshboss_session_json"',
            'SSH_KEY_LABEL_COLUMN = "sshboss_ssh_key_label"',
            'TUNNEL_KEY_LABEL_COLUMN = "sshboss_tunnel_key_label"',
            'SSHBOSS1_PREFIX = "sshboss1$"',
            "fun openVault(",
            "fun exportVault(",
            "fun decryptSshBoss1Password(",
            "fun formatPasswordDetails(",
        ):
            self.assertIn(token, codec)
        # The crypto container moved into SshBossVault.kt; the public names stay on the object.
        vault = (CORE / "Utilities/SshBossVault.kt").read_text(encoding="utf-8")
        for token in (
            "encryptWithAad",
            "decryptWithAad",
        ):
            self.assertIn(token, vault)

        backup_codec = (CORE / "Utilities/EncryptedBackupCodec.kt").read_text(encoding="utf-8")
        # A SSHBVLT2 vault is not a portable backup: its reader stays in the JVM codec, is reached
        # before the shared opener, and is refused inside it.
        self.assertIn("VaultProtocol().isSshBoss(data)", backup_codec)
        self.assertIn("SshBossCredentials.openVaultToJson(data, password)", backup_codec)
        shared_open = (ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/BackupDocumentOpen.kt").read_text(encoding="utf-8")
        self.assertNotIn("SshBossCredentials", shared_open)

    def test_expanded_metadata_uses_shared_field_limit_not_browser_csv_limit(self):
        material = (ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/CredentialMaterialCodec.kt").read_text()
        self.assertIn("MAX_PASSWORD_FIELD_BYTES = 512 * 1024", material)
        self.assertIn("reader.text(MAX_PASSWORD_FIELD_BYTES, MAX_PASSWORD_FIELD_BYTES)", material)
        self.assertFalse((CORE / "Utilities/SshBossRows.kt").exists())
        vault = (CORE / "Utilities/SshBossVault.kt").read_text()
        self.assertIn("SshBossInterchangeCodec().importDocument(text)", vault)
        self.assertIn(".exportPlain(VaultJson.entriesToString(credentials))", vault)
        self.assertFalse((IOS / "Sources/OfflineOTPKit/SshBossVault.swift").exists())
        shared = (ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/SshBossInterchangeCodec.kt").read_text()
        self.assertIn("CredentialMaterialCodec().passwordDecode(bytes)", shared)
        self.assertIn("CredentialMaterialCodec().passwordEncode(", shared)
        adapter = (IOS / "App/Sources/SharedSshBoss.swift").read_text()
        self.assertIn("IosSshBossEngine().importFile", adapter)
        # Large certificates are credential metadata, not an expanded CSV import allowance.
        csv = (ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/BrowserCsvCodec.kt").read_text()
        self.assertIn("MAX_FIELD_CHARS = 64 * 1024", csv)

    def test_ios_sshboss_implementation_is_deleted_and_all_live_paths_use_kotlin(self):
        self.assertFalse((IOS / "Sources/OfflineOTPKit/SshBossVault.swift").exists())
        self.assertFalse((IOS / "Tests/OfflineOTPKitTests/SshBossVaultTests.swift").exists())
        service = (IOS / "App/Sources/SharedSshBoss.swift").read_text()
        for required in ("IosSshBossEngine().importFile", "IosSshBossEngine().exportFile", "result.destroy()", "SshBossInterchangeCodec().filename"):
            self.assertIn(required, service)
        for forbidden in ("CryptoKit", "VaultCrypto.argon2id", "JSONSerialization", "FileManager", "parseSessionsIni"):
            self.assertNotIn(forbidden, service)
        store = (IOS / "App/Sources/VaultStore.swift").read_text()
        self.assertIn("SharedSshBoss.export(chosen, password: plainText ? nil : password)", store)
        # The unreferenced SSHBoss file-import entry is gone; the live flows are the Compose-host selection import/export and the store's `sshBossOpen:` hook.
        host = (IOS / "App/Sources/ComposeVaultHost.swift").read_text()
        self.assertIn("SharedSshBoss.importData(", host)
        self.assertEqual(4, store.count("sshBossOpen: SharedSshBoss.openDocument"))
        boundary = (IOS / "Sources/OfflineOTPKit/InterchangeAdapter.swift").read_text()
        self.assertNotIn("func sshBoss(", boundary)
        self.assertNotIn("func sshBossIni(", boundary)
        backup = (IOS / "App/Sources/SharedBackupDocumentOpen.swift").read_text()
        self.assertEqual(1, backup.count("guard let sshBossOpen else"))
        transport = (ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/SshBossTransport.kt").read_text()
        for required in ("key?.fill(0)", "plain?.fill(0)", "if (different != 0)", "expected?.fill(0)"):
            self.assertIn(required, transport)

    def test_android_sshboss_import_and_export_are_session_guarded_and_wipe_secrets(self):
        main = read_main_activity()
        for token in (
            "chooseSshBossImport()",
            "chooseSshBossExport()",
            "Constants.INTENT_MAIN_SSHBOSS_IMPORT",
            "Constants.INTENT_MAIN_SSHBOSS_EXPORT",
            "SshBossCredentials.importBytes(",
            "SshBossCredentials.exportVault(",
            "dispose = { bytes.fill(0) }",
            "sshBossExport.stage(bytes, generation)",
            "sshBossExport.clear()",
            "isSaveEnabled = false",
        ):
            self.assertIn(token, main)

    def test_desktop_and_ios_expose_bidirectional_sshboss_interchange(self):


        shared = (ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/SshBossInterchangeCodec.kt").read_text()
        apple = (ROOT / "shared-domain/src/iosMain/kotlin/com/fairuniversal/offlineotp/domain/IosSshBossEngine.kt").read_text()
        self.assertIn('MAGIC = "SSHBVLT2"', shared)
        self.assertIn('65536, 3, 1, 32', apple)
        self.assertIn('decryptToken', (ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/SshBossTransport.kt").read_text())

        ios_backup_view = (IOS / "App/Sources/ComposeVaultHost.swift").read_text(encoding="utf-8")
        screens = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultSshBossSurfaces.kt').read_text()
        # The titles come from the value now, so the surface names its ids and the value holds the words.
        self.assertIn('PortableSurfaceState("sshBossImport", text.importTitle', screens)
        self.assertIn('PortableSurfaceState("sshBossExport", text.exportTitle', screens)
        wording = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultSshBossStrings.kt').read_text()
        self.assertIn('val importTitle: String = "Import SSHBoss Key/Sessions"', wording)
        self.assertIn('val exportTitle: String = "Export SSHBoss Key/Sessions"', wording)
        self.assertIn('controller.sshBossImportSurface(', ios_backup_view)
        self.assertIn('controller.sshBossExportSurface()', ios_backup_view)
        self.assertNotIn('func sshBossImportSurface()', ios_backup_view)
        self.assertNotIn('func sshBossExportSurface()', ios_backup_view)

    def test_ios_sshboss_import_is_common_admitted_and_native_buffers_are_cleared(self):
        ios = (IOS / "App/Sources/ComposeVaultHost.swift").read_text()
        common = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableVaultController.kt").read_text()
        for retired in ("sshBossEpoch", "sshBossSelected", "sshBossSurfaces.importScreen"):
            self.assertNotIn(retired, ios)
        read = ios.split("    private func readSshBossImport()", 1)[1].split("    private func submitSshBossImport()", 1)[0]
        for token in ("controller.beginSshBossRead(", "request.takePassword()", "controller.completeSshBossRead(", "guard completion.accepted"):
            self.assertIn(token, read)
        submit = ios.split("    private func submitSshBossImport()", 1)[1].split("    private func exportSshBossSelection()", 1)[0]
        self.assertIn("controller.beginSshBossImport(", submit)
        self.assertIn("controller.completeSshBossImport(", submit)
        self.assertLess(submit.index("guard completion.accepted"), submit.index("message(completion.message)"))
        for token in ("sshBossCandidates = []", "sshBossPendingData = Data()", "sshBossMasterKeyData = Data()"):
            self.assertIn(token, submit)
        self.assertNotIn('draft[', submit)
        self.assertIn("class PortableSshBossReadRequest", common)
        self.assertIn("sshBossImportCandidates = null", common)

    def test_plain_export_is_explicit_and_both_imports_show_a_selection(self):
        form = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SshBossExportDialog.kt").read_text()
        self.assertIn("mutableStateOf(false)", form)
        # The warning is a value's default now, so it is pinned where it lives and the form only renders it.
        self.assertIn("Text(strings.plainWarning)", form)
        self.assertIn("Exported secrets will be accessible by software on your device",
                      (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/"
                       "SshBossExportStrings.kt").read_text())
        self.assertIn("SshBossExportInput.validationError(selected.toList(), choices.indices.toSet(),", form)
        self.assertNotIn("rememberSaveable", form)
        ios = (IOS / "App/Sources/ComposeVaultHost.swift").read_text()
        self.assertIn('draft["sshBossPlain"] == "true"', ios)
        self.assertIn("request.authority == Int64(store.generation)", ios)
        self.assertIn("request.revision == Int64(store.persistedRevision)", ios)
        self.assertIn("controller.beginSshBossExport(", ios)
        self.assertIn("controller.completeSshBossExport(", ios)
        submission = ios.split("    private func exportSshBossSelection()", 1)[1].split("    private func submitPasswordEntry()", 1)[0]
        self.assertLess(submission.index("guard completion.accepted"), submission.index("onExport("))
        self.assertNotIn('draft[', submission)
        self.assertIn("store.importSshBossSelection(indices.map { sshBossCandidates[$0] })", ios)
        # The current import is password-only; the retired master-key file input is gone from the host.
        self.assertIn("SharedSshBoss.importData(sshBossPendingData, password: typedPassword)", ios)
        self.assertNotIn("masterKeyData:", ios)
        self.assertIn('case "sshBossKey":', ios)
        self.assertIn("Warning: Exported secrets will be accessible by software on your device.",
                      (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultSshBossStrings.kt').read_text())
        main = read_main_activity()
        self.assertIn("composeVaultView?.clearSshBossImport()", main)
        self.assertIn("view.showSshBossImport(request, labels, dispose)", main)
        self.assertIn("view.ownsSshBossImport(request)", main)
        self.assertIn("incoming.forEach { it.destroy() }; incoming.clear()", main)
        self.assertIn("view.showSshBossExport(request, labels)", main)
        self.assertIn("view.ownsSshBossExport(request)", main)
        self.assertNotIn("promptSshBossExportPassword", main)
        self.assertIn("SshBossCredentials.exportPlain(chosen)", main)
        codec = (CORE / "Utilities/SshBossCredentials.kt").read_text()
        self.assertIn("fun exportPlain", codec)
        # The session name is the shared rule's, not a second copy in `:jvm-adapters`.
        self.assertIn("SshBossInterchangeCodec.sessionFilename(epochMillis, plainText)", codec)
        vault = (CORE / "Utilities/SshBossVault.kt").read_text()
        # The current backup is opened by the domain reader (8456584); plain documents still go
        # through the shared interchange codec's record interpretation, not native row rebuilds.
        self.assertIn("backupReader.open(bytes, password)", vault)
        self.assertIn("SshBossInterchangeCodec().importDocument(text)", vault)
        self.assertIn('if (plainText) "" else ".aes"',
                      (ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/SshBossInterchangeCodec.kt").read_text())

    def test_current_wire_identifiers_and_variable_length_token_labels(self):
        shared = (ROOT / 'shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/SshBossTransport.kt').read_text()
        self.assertIn('encoded.drop(SshBossInterchangeCodec.PREFIX.length)', shared)
        self.assertIn('ByteArray(tagLabel.size + cipherEnd)', shared)
        self.assertIn('blob.copyInto(message, tagLabel.size, 0, cipherEnd)', shared)
        self.assertNotIn('encoded.drop(6)', shared)
        # The SSHBVLT2 interchange magic lives with the interchange codec; the protocol's
        # SSHBoss prefix is the older `sshboss-` container marker, still read before the shared opener.
        codec = (ROOT / 'shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/SshBossInterchangeCodec.kt').read_text()
        self.assertIn('MAGIC = "SSHBVLT2".encodeToByteArray()', codec)
        policy = (ROOT / 'shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/VaultProtocol.kt').read_text()
        self.assertIn('SSHBOSS_MAGIC = "sshboss-".encodeToByteArray()', policy)
        self.assertIn('SshBossInterchangeCodec().importDocument(text)', (CORE / 'Utilities/SshBossVault.kt').read_text())
        self.assertFalse((CORE / 'Utilities/LinScpCredentials.kt').exists())
        self.assertFalse((ROOT / 'shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/LinScpTransport.kt').exists())


if __name__ == "__main__":
    unittest.main()
