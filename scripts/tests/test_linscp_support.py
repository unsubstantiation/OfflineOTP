"""Static guards for bidirectional LinSCP SSH & session support across Android, desktop, and iOS."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
CORE = ROOT / "core/src/main/kotlin/com/fairuniversal/offlineotp"
APP = ROOT / "app/src/main"
DESKTOP = ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop"
IOS = ROOT / "ios"


class LinScpSupportTest(unittest.TestCase):
    def test_shared_linscp_links_do_not_use_jvm_only_map_defaults(self):
        # JVM compilation accepts java.util.Map defaults in commonMain; metadata compilation does not.
        # This guards the reported regression, not all possible platform API leaks.
        source = (ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/LinScpInterchangeCodec.kt").read_text()
        self.assertNotIn(".putIfAbsent(", source)
        self.assertEqual(2, source.count("if (label !in links) links[label] = Link("))

    def test_core_linscp_codec_supports_lscpvlt2_backup_bundle_and_sessions_ini(self):
        constants = (CORE / "Utilities/Constants.kt").read_text(encoding="utf-8")
        self.assertIn("INTENT_MAIN_LINSCP_IMPORT = 111", constants)
        self.assertIn("INTENT_MAIN_LINSCP_EXPORT = 112", constants)

        codec = (CORE / "Utilities/LinScpCredentials.kt").read_text(encoding="utf-8")
        for token in (
            'FILE_MAGIC_TEXT = "LSCPVLT2"',
            "ARGON2_MEMORY_KIB = 64 * 1024",
            "ARGON2_ITERATIONS = 3",
            "ARGON2_PARALLELISM = 1",
            'SESSION_JSON_COLUMN = "linscp_session_json"',
            'SSH_KEY_LABEL_COLUMN = "linscp_ssh_key_label"',
            'TUNNEL_KEY_LABEL_COLUMN = "linscp_tunnel_key_label"',
            'LSCP1_PREFIX = "lscp1$"',
            "fun openVault(",
            "fun exportVault(",
            "fun decryptLscp1Password(",
            "fun formatPasswordDetails(",
        ):
            self.assertIn(token, codec)
        # The crypto container moved into LinScpVault.kt; the public names stay on the object.
        vault = (CORE / "Utilities/LinScpVault.kt").read_text(encoding="utf-8")
        for token in (
            "encryptWithAad",
            "decryptWithAad",
        ):
            self.assertIn(token, vault)

        backup_codec = (CORE / "Utilities/EncryptedBackupCodec.kt").read_text(encoding="utf-8")
        # A LSCPVLT2 vault is not a portable backup: its reader stays in the JVM codec, is reached
        # before the shared opener, and is refused inside it.
        self.assertIn("VaultProtocol().isLinScp(data)", backup_codec)
        self.assertIn("LinScpCredentials.openVaultToJson(data, password)", backup_codec)
        shared_open = (ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/BackupDocumentOpen.kt").read_text(encoding="utf-8")
        self.assertNotIn("LinScpCredentials", shared_open)

    def test_expanded_metadata_uses_shared_field_limit_not_browser_csv_limit(self):
        material = (ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/CredentialMaterialCodec.kt").read_text()
        self.assertIn("MAX_PASSWORD_FIELD_BYTES = 512 * 1024", material)
        self.assertIn("reader.text(MAX_PASSWORD_FIELD_BYTES, MAX_PASSWORD_FIELD_BYTES)", material)
        rows = (CORE / "Utilities/LinScpRows.kt").read_text()
        self.assertIn("CredentialMaterialCodec.MAX_PASSWORD_FIELD_BYTES", rows)
        self.assertFalse((IOS / "Sources/OfflineOTPKit/LinScpVault.swift").exists())
        shared = (ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/LinScpInterchangeCodec.kt").read_text()
        self.assertIn("CredentialMaterialCodec().passwordDecode(bytes)", shared)
        self.assertIn("CredentialMaterialCodec().passwordEncode(", shared)
        adapter = (IOS / "App/Sources/SharedLinScp.swift").read_text()
        self.assertIn("IosLinScpEngine().importFile", adapter)
        # Large certificates are credential metadata, not an expanded CSV import allowance.
        csv = (ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/BrowserCsvCodec.kt").read_text()
        self.assertIn("MAX_FIELD_CHARS = 64 * 1024", csv)

    def test_ios_linscp_implementation_is_deleted_and_all_live_paths_use_kotlin(self):
        self.assertFalse((IOS / "Sources/OfflineOTPKit/LinScpVault.swift").exists())
        self.assertFalse((IOS / "Tests/OfflineOTPKitTests/LinScpVaultTests.swift").exists())
        service = (IOS / "App/Sources/SharedLinScp.swift").read_text()
        for required in ("IosLinScpEngine().importFile", "IosLinScpEngine().exportFile", "result.destroy()", "LinScpInterchangeCodec().filename"):
            self.assertIn(required, service)
        for forbidden in ("CryptoKit", "VaultCrypto.argon2id", "JSONSerialization", "FileManager", "parseSessionsIni"):
            self.assertNotIn(forbidden, service)
        store = (IOS / "App/Sources/VaultStore.swift").read_text()
        self.assertIn("SharedLinScp.export(chosen, password: plainText ? nil : password)", store)
        # The unreferenced LinSCP file-import entry is gone; the live flows are the Compose-host selection import/export and the store's `linScpOpen:` hook.
        host = (IOS / "App/Sources/ComposeVaultHost.swift").read_text()
        self.assertIn("SharedLinScp.importData(", host)
        self.assertEqual(4, store.count("linScpOpen: SharedLinScp.openDocument"))
        boundary = (IOS / "Sources/OfflineOTPKit/InterchangeAdapter.swift").read_text()
        self.assertNotIn("func linScp(", boundary)
        self.assertNotIn("func linScpIni(", boundary)
        backup = (IOS / "Sources/OfflineOTPKit/EncryptedBackup.swift").read_text()
        self.assertEqual(2, backup.count("guard let linScpOpen else"))
        transport = (ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/LinScpTransport.kt").read_text()
        for required in ("key?.fill(0)", "plain?.fill(0)", "if (different != 0)", "expected?.fill(0)"):
            self.assertIn(required, transport)

    def test_android_linscp_import_and_export_are_session_guarded_and_wipe_secrets(self):
        main = (APP / "kotlin/com/fairuniversal/offlineotp/Activities/MainActivity.kt").read_text(encoding="utf-8")
        for token in (
            "chooseLinScpImport()",
            "chooseLinScpExport()",
            "Constants.INTENT_MAIN_LINSCP_IMPORT",
            "Constants.INTENT_MAIN_LINSCP_EXPORT",
            "LinScpCredentials.importBytes(",
            "LinScpCredentials.exportVault(",
            "dispose = { bytes.fill(0) }",
            "linScpExportPending?.fill(0)",
            "isSaveEnabled = false",
        ):
            self.assertIn(token, main)

    def test_desktop_and_ios_expose_bidirectional_linscp_interchange(self):


        shared = (ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/LinScpInterchangeCodec.kt").read_text()
        apple = (ROOT / "shared-domain/src/iosMain/kotlin/com/fairuniversal/offlineotp/domain/IosLinScpEngine.kt").read_text()
        self.assertIn('MAGIC = "LSCPVLT2"', shared)
        self.assertIn('65536, 3, 1, 32', apple)
        self.assertIn('decryptToken', (ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/LinScpTransport.kt").read_text())

        ios_backup_view = (IOS / "App/Sources/ComposeVaultHost.swift").read_text(encoding="utf-8")
        screens = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultLinScpSurfaces.kt').read_text()
        # The titles come from the value now, so the surface names its ids and the value holds the words.
        self.assertIn('PortableSurfaceState("linScpImport", text.importTitle', screens)
        self.assertIn('PortableSurfaceState("linScpExport", text.exportTitle', screens)
        wording = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultLinScpStrings.kt').read_text()
        self.assertIn('val importTitle: String = "Import LinSCP Key/Sessions"', wording)
        self.assertIn('val exportTitle: String = "Export LinSCP Key/Sessions"', wording)
        self.assertIn('controller.linScpImportSurface(', ios_backup_view)
        self.assertIn('controller.linScpExportSurface()', ios_backup_view)
        self.assertNotIn('func linScpImportSurface()', ios_backup_view)
        self.assertNotIn('func linScpExportSurface()', ios_backup_view)

    def test_ios_linscp_import_is_common_admitted_and_native_buffers_are_cleared(self):
        ios = (IOS / "App/Sources/ComposeVaultHost.swift").read_text()
        common = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableVaultController.kt").read_text()
        for retired in ("linScpEpoch", "linScpSelected", "linScpSurfaces.importScreen"):
            self.assertNotIn(retired, ios)
        read = ios.split("    private func readLinScpImport()", 1)[1].split("    private func submitLinScpImport()", 1)[0]
        for token in ("controller.beginLinScpRead(", "request.takePassword()", "controller.completeLinScpRead(", "guard completion.accepted"):
            self.assertIn(token, read)
        submit = ios.split("    private func submitLinScpImport()", 1)[1].split("    private func exportLinScpSelection()", 1)[0]
        self.assertIn("controller.beginLinScpImport(", submit)
        self.assertIn("controller.completeLinScpImport(", submit)
        self.assertLess(submit.index("guard completion.accepted"), submit.index("message(completion.message)"))
        for token in ("linScpCandidates = []", "linScpPendingData = Data()", "linScpMasterKeyData = Data()"):
            self.assertIn(token, submit)
        self.assertNotIn('draft[', submit)
        self.assertIn("class PortableLinScpReadRequest", common)
        self.assertIn("linScpImportCandidates = null", common)

    def test_plain_export_is_explicit_and_both_imports_show_a_selection(self):
        form = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/LinScpExportDialog.kt").read_text()
        self.assertIn("mutableStateOf(false)", form)
        # The warning is a value's default now, so it is pinned where it lives and the form only renders it.
        self.assertIn("Text(strings.plainWarning)", form)
        self.assertIn("Exported secrets will be accessible by software on your device",
                      (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/"
                       "LinScpExportStrings.kt").read_text())
        self.assertIn("selected.isNotEmpty()", form)
        self.assertNotIn("rememberSaveable", form)
        ios = (IOS / "App/Sources/ComposeVaultHost.swift").read_text()
        self.assertIn('draft["linScpPlain"] == "true"', ios)
        self.assertIn("request.authority == Int64(store.generation)", ios)
        self.assertIn("request.revision == Int64(store.persistedRevision)", ios)
        self.assertIn("controller.beginLinScpExport(", ios)
        self.assertIn("controller.completeLinScpExport(", ios)
        submission = ios.split("    private func exportLinScpSelection()", 1)[1].split("    private func submitPasswordEntry()", 1)[0]
        self.assertLess(submission.index("guard completion.accepted"), submission.index("onExport("))
        self.assertNotIn('draft[', submission)
        self.assertIn("store.importLinScpSelection(indices.map { linScpCandidates[$0] })", ios)
        self.assertIn("masterKeyData: masterKey", ios)
        self.assertIn('case "linScpKey":', ios)
        self.assertIn("Warning: Exported secrets will be accessible by software on your device.",
                      (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultLinScpStrings.kt').read_text())
        main = (APP / "kotlin/com/fairuniversal/offlineotp/Activities/MainActivity.kt").read_text()
        self.assertIn("composeVaultView?.clearLinScpImport()", main)
        self.assertIn("view.showLinScpImport(request, labels, dispose)", main)
        self.assertIn("view.ownsLinScpImport(request)", main)
        self.assertIn("incoming.forEach { it.destroy() }; incoming.clear()", main)
        self.assertIn("view.showLinScpExport(request, labels)", main)
        self.assertIn("view.ownsLinScpExport(request)", main)
        self.assertNotIn("promptLinScpExportPassword", main)
        self.assertIn("LinScpCredentials.exportPlain(chosen)", main)
        codec = (CORE / "Utilities/LinScpCredentials.kt").read_text()
        self.assertIn("fun exportPlain", codec)
        # The session name is the shared rule's, not a second copy in `:core`.
        self.assertIn("LinScpInterchangeCodec.sessionFilename(epochMillis, plainText)", codec)
        vault = (CORE / "Utilities/LinScpVault.kt").read_text()
        self.assertIn("importPlainDocument(trimmed)", vault)
        self.assertIn('if (plainText) "" else ".aes"',
                      (ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/LinScpInterchangeCodec.kt").read_text())


if __name__ == "__main__":
    unittest.main()
