"""Password form ownership guards, not evidence of Apple compilation or execution."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
APP = ROOT / 'ios/App/Sources'


class SharedPasswordEntryTest(unittest.TestCase):
    def test_live_creation_and_all_password_editor_branches_use_kotlin(self):
        store = (APP / 'VaultStore.swift').read_text()
        self.assertIn('SharedPasswordEntryAdapter.create(', store)
        self.assertNotIn('PasswordCsvExport.create(', store)
        self.assertNotIn('PasswordCsvExport.exportCsv(', store)
        self.assertEqual(2, store.count('SharedPasswordEntryAdapter.exportCsv('))
        host = (APP / 'ComposeVaultHost.swift').read_text()
        editor = host.split('private func submitPasswordEntry()', 1)[1].split('private func submitEmailEdit()', 1)[0]
        self.assertIn('SharedPasswordEntryAdapter.edit(entry, draft: fields,', editor)
        self.assertNotIn('PasswordMaterial.encodeFields(', editor)
        self.assertNotIn('PasswordCsvExport.withEditedFields(', editor)
        self.assertNotIn('Entry.parse(', editor)
        self.assertIn('store.update(at: Int(request.entryIndex), with: replacement)', editor)
        self.assertIn('request.takeFields()', editor)
        controller = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableVaultController.kt').read_text()
        self.assertIn('!it.startsWith("pwColVal:")', controller)
        self.assertNotIn('private func savePasswordEdit()', host)
        self.assertNotIn('private func savePasswordCreate()', host)
        adapter = (APP / 'SharedPasswordEntryAdapter.swift').read_text()
        self.assertIn('PasswordEntryCodec().create(', adapter)
        self.assertIn('PasswordEntryCodec().edit(', adapter)
        self.assertNotIn('PasswordMaterial.', adapter)
        self.assertNotIn('Entry.password', adapter)

    def test_codec_retains_records_and_uses_shared_material_framing(self):
        codec = (ROOT / 'shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/PasswordEntryCodec.kt').read_text()
        self.assertIn('source.fields().toMutableMap()', codec)
        self.assertIn('finally { parsed.destroy() }', codec)
        self.assertIn('CredentialMaterialCodec().passwordEncode(names, values)', codec)
        self.assertIn('PasswordEntryResult(redacted)', codec)
        self.assertNotIn('import java.', codec)
        self.assertNotIn('import platform.', codec)

    def test_both_import_preview_and_install_use_shared_record_assembly(self):
        store = (APP / 'VaultStore.swift').read_text()
        self.assertNotIn('PasswordImport.entries(', store)
        self.assertEqual(2, store.count('SharedPasswordEntryAdapter.importFile('))
        adapter = (APP / 'SharedPasswordEntryAdapter.swift').read_text()
        self.assertIn('PasswordEntryCodec().importFile(', adapter)
        self.assertIn('defer { for index in 0..<bytes.size', adapter)
        self.assertNotIn('BrowserPasswordCsv.parse(', adapter)
        self.assertNotIn('Entry.passwordArchive(', adapter)

    def test_ios_uses_shared_browser_grouping_and_labels(self):
        store = (APP / 'VaultStore.swift').read_text()
        host = (APP / 'ComposeVaultHost.swift').read_text()
        self.assertIn('BrowserCsvPolicy().canonicalGroups(classifications: classifications)', store)
        self.assertNotIn('PasswordCsvExport.Dialect.allCases', store)
        self.assertIn('CredentialPresentationCodec().browserName(dialect: group.dialect.rawValue)', host)
        self.assertIn('summary.exportPasswordCsvDialect = CredentialPresentationCodec().browserName(dialect: dialect.rawValue)', host)
        self.assertNotIn('summary.exportPasswordCsvDialect = dialect.browserName', host)

    def test_replaced_swift_serializers_and_mutators_are_deleted(self):
        legacy = (ROOT / 'ios/Sources/OfflineOTPKit/PasswordCsvExport.swift').read_text()
        for retired in ('func create(', 'func withEditedFields(', 'func exportCsv(', 'func canonicalHeader('):
            self.assertNotIn(retired, legacy)
        material = (ROOT / 'ios/Sources/OfflineOTPKit/EmailCredentials.swift').read_text()
        self.assertNotIn('public enum ThunderbirdCsv', material)
