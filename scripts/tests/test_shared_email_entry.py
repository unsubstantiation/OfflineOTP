"""Email editor ownership checks; not Apple execution evidence."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
APP = ROOT / 'ios/App/Sources'


class SharedEmailEntryTest(unittest.TestCase):
    def test_live_full_and_password_editors_delegate_record_assembly(self):
        host = (APP / 'ComposeVaultHost.swift').read_text()
        full = host.split('private func saveEmailFullEditor()', 1)[1].split('private func saveEmailPasswordEditor()', 1)[0]
        passwords = host.split('private func saveEmailPasswordEditor()', 1)[1].split('private func ', 1)[0]
        self.assertIn('SharedEmailEntryAdapter.edit(store.entries[index], input: input)', full)
        self.assertIn('SharedEmailEntryAdapter.passwords(store.entries[index], input: input)', passwords)
        for block in (full, passwords):
            self.assertNotIn('input.build(existing:', block)
            self.assertIn('store.update(at: index, with: replacement)', block)
            self.assertIn('store.isRevealed(store.entries[index])', block)
        self.assertIn('clearSecrets()', passwords)
        adapter = (APP / 'SharedEmailEntryAdapter.swift').read_text()
        self.assertIn('EmailEntryCodec().editFields(', adapter)
        self.assertNotIn('EmailFieldInput.json(', adapter)
        self.assertIn('EmailEntryCodec().passwords(', adapter)
        self.assertNotIn('EmailMaterial.encode(', adapter)
        self.assertNotIn('Base32.', adapter)

    def test_complete_records_and_temporary_material_have_explicit_ownership(self):
        codec = (ROOT / 'shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/EmailEntryCodec.kt').read_text()
        self.assertIn('record.fields().toMutableMap()', codec)
        self.assertIn('finally { parsed.destroy() }', codec)
        self.assertIn('finally { bytes.fill(0) }', codec)
        self.assertIn('outgoing.size == identities.size', codec)
        self.assertNotIn('import java.', codec)
        self.assertNotIn('import platform.', codec)

    def test_settings_save_uses_shared_identity_and_connection_authority(self):
        host = (APP / 'ComposeVaultHost.swift').read_text()
        block = host.split('private func saveEmailSettingsEditor()', 1)[1].split('private func ', 1)[0]
        self.assertIn('SharedEmailEntryAdapter.settings(store.entries[index], input: input)', block)
        self.assertNotIn('input.build(existing:', block)
        self.assertIn('clearAddedPasswords()', block)
        adapter = (APP / 'SharedEmailEntryAdapter.swift').read_text()
        self.assertIn('EmailEntryCodec().settings(', adapter)
        self.assertIn('Int32(exactly: input.protocolMode)', adapter)
        self.assertIn('Int32(exactly: $0.encryption)', adapter)
        codec = (ROOT / 'shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/EmailEntryCodec.kt').read_text()
        self.assertIn('maxId <= Long.MAX_VALUE - added.size', codec)
        self.assertIn('it > 0 && it in identities.indices', codec)

    def test_manual_account_defaults_and_primary_merge_use_shared_kotlin(self):
        host = (APP / 'ComposeVaultHost.swift').read_text()
        self.assertNotIn('EmailMaterial.create(', host)
        self.assertNotIn('var mergedAccount = existingAccount.account', host)
        self.assertIn('SharedEmailEntryAdapter.manualAccount(existing: store.entries[index], draft: draft)', host)
        self.assertIn('SharedEmailEntryAdapter.manualAccount(draft: draft)', host)
        adapter = (APP / 'SharedEmailEntryAdapter.swift').read_text()
        self.assertIn('EmailEntryCodec().manualAccount(', adapter)
        self.assertIn('defer { for index in bytes.indices { bytes[index] = 0 } }', adapter)

    def test_plain_backup_interpretation_is_shared_for_preview_and_import(self):
        store = (APP / 'VaultStore.swift').read_text()
        self.assertNotIn('EmailMaterial.importBackup(', store)
        self.assertEqual(2, store.count('SharedEmailEntryAdapter.importBackup('))
        adapter = (APP / 'SharedEmailEntryAdapter.swift').read_text()
        self.assertIn('EmailMaterial.backupPlaintext(', adapter)
        self.assertIn('FairEmailBackupCodec().importPlain(', adapter)
        self.assertNotIn('EmailMaterial.importBackup(', adapter)
        self.assertIn('defer { for index in plain.indices { plain[index] = 0 } }', adapter)

    def test_fairemail_export_has_no_swift_serializer(self):
        store = (APP / 'VaultStore.swift').read_text()
        self.assertIn('FairEmailBackupCodec().exportPlain(', store)
        self.assertNotIn('EmailMaterial.exportBackup(', store)
        material = (ROOT / 'ios/Sources/OfflineOTPKit/EmailCredentials.swift').read_text()
        self.assertNotIn('public static func exportBackup(', material)

    def test_thunderbird_account_pipeline_is_kotlin_owned(self):
        material = (ROOT / 'ios/Sources/OfflineOTPKit/EmailCredentials.swift').read_text()
        for retired in ('public enum ThunderbirdImport', 'func importThunderbirdCsv(', 'func exportThunderbirdCsv(', 'func parseThunderbirdHostname('):
            self.assertNotIn(retired, material)
        adapter = (APP / 'SharedEmailEntryAdapter.swift').read_text()
        for call in ('ThunderbirdEntryCodec().importFile(', 'ThunderbirdEntryCodec().exportFile(', 'ThunderbirdEntryCodec().isExportable('):
            self.assertIn(call, adapter)
        store = (APP / 'VaultStore.swift').read_text()
        self.assertEqual(2, store.count('SharedEmailEntryAdapter.importThunderbird('))
        self.assertIn('SharedEmailEntryAdapter.exportThunderbird(', store)
