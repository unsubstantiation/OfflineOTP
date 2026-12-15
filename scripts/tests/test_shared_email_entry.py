"""Email editor ownership checks; not Apple execution evidence."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
APP = ROOT / 'ios/App/Sources'


class SharedEmailEntryTest(unittest.TestCase):
    def test_live_full_and_password_editors_delegate_record_assembly(self):
        host = (APP / 'ComposeVaultHost.swift').read_text()
        full = host.split('private func submitEmailEdit()', 1)[1].split('private func submitEmailPasswords()', 1)[0]
        passwords = host.split('private func submitEmailPasswords()', 1)[1].split('private func ', 1)[0]
        self.assertIn('SharedEmailEntryAdapter.edit(entry, portable: input)', full)
        self.assertIn('SharedEmailEntryAdapter.passwords(entry,', passwords)
        for marker in ('controller.beginEmailEdit(', 'request.takeInput()', 'controller.completeEmailEdit(',
                       'store.update(at: Int(request.entryIndex), with: replacement)', 'guard completion.accepted',
                       'entry?.compact() == openedFields && openedGeneration == store.generation',
                       'entry.map { store.isRevealed($0) } ?? false'):
            self.assertIn(marker, full)
        for retired in ('draft[', 'input.build(existing:', 'surfaceError', 'Email entry updated.'):
            self.assertNotIn(retired, full)
        self.assertNotIn('private func saveEmailFullEditor()', host)
        self.assertNotIn('static func updated(', (APP / 'SharedEmailEntryAdapter.swift').read_text())
        self.assertIn('controller.emailEditSurface(initial: portable, catalog:', host)
        for marker in ('controller.beginEmailPasswords(', 'request.takeCredentials()',
                       'controller.completeEmailPasswords(', 'guard completion.accepted',
                       'entry?.compact() == openedFields && openedGeneration == store.generation',
                       'entry.map { store.isRevealed($0) } ?? false',
                       'store.update(at: Int(request.entryIndex), with: replacement)'):
            self.assertIn(marker, passwords)
        self.assertNotIn('draft[', passwords)
        self.assertNotIn('private func saveEmailPasswordEditor()', host)
        self.assertNotIn('private func emailPasswordEditSurface()', host)
        controller = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableVaultController.kt').read_text()
        self.assertIn('fun beginEmailPasswords(', controller)
        self.assertIn('!it.startsWith("outPass:")', controller)
        self.assertIn('identityCount !in 1..PortableInputBounds.MAX_EMAIL_PASSWORD_IDENTITIES', controller)
        dialog = (ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedEmailPasswordDialog.kt').read_text()
        self.assertIn('confirmEnabled = !busy', dialog)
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
        self.assertIn('outgoing.size in 1..128', codec)
        bounds = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableInputBounds.kt').read_text()
        self.assertIn('MAX_EMAIL_PASSWORD_IDENTITIES: Int = 128', bounds)
        self.assertNotIn('import java.', codec)
        self.assertNotIn('import platform.', codec)

    def test_settings_save_uses_shared_identity_and_connection_authority(self):
        host = (APP / 'ComposeVaultHost.swift').read_text()
        block = host.split('private func submitEmailSettings()', 1)[1].split('private func ', 1)[0]
        self.assertIn('SharedEmailEntryAdapter.settings(entry, portable: input)', block)
        self.assertNotIn('input.build(existing:', block)
        for marker in ('controller.beginEmailSettings(', 'request.takeInput()', 'controller.completeEmailSettings(',
                       'guard completion.accepted', 'store.update(at: Int(request.entryIndex), with: replacement)'):
            self.assertIn(marker, block)
        self.assertNotIn('draft[', block)
        self.assertNotIn('private func saveEmailSettingsEditor()', host)
        self.assertNotIn('private func emailSettingsEditSurface()', host)
        adapter = (APP / 'SharedEmailEntryAdapter.swift').read_text()
        self.assertIn('EmailEntryCodec().settings(', adapter)
        self.assertIn('protocolMode: portable.protocolMode', adapter)
        self.assertIn('encryption: value.encryption', adapter)
        codec = (ROOT / 'shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/EmailEntryCodec.kt').read_text()
        self.assertIn('maxId <= Long.MAX_VALUE - added.size', codec)
        self.assertIn('it > 0 && it in identities.indices', codec)

    def test_manual_account_defaults_and_primary_merge_use_shared_kotlin(self):
        host = (APP / 'ComposeVaultHost.swift').read_text()
        self.assertNotIn('EmailMaterial.create(', host)
        self.assertNotIn('var mergedAccount = existingAccount.account', host)
        self.assertIn('SharedEmailEntryAdapter.manualAccount(existing: entry, draft: fields)', host)
        self.assertIn('SharedEmailEntryAdapter.manualAccount(draft: fields)', host)
        adapter = (APP / 'SharedEmailEntryAdapter.swift').read_text()
        self.assertIn('EmailEntryCodec().manualAccount(', adapter)
        self.assertIn('CredentialPresentationCodec().emailMaterial(json: json)', adapter)
        self.assertNotIn('EmailMaterial.decode(', adapter)

    def test_manual_account_submission_is_common_and_native_handlers_are_retired(self):
        host = (APP / 'ComposeVaultHost.swift').read_text()
        block = host.split('private func submitEmailAccount()', 1)[1].split('private func submitEntry()', 1)[0]
        for marker in ('controller.beginEmailAccount(', 'request.takeFields()', 'controller.completeEmailAccount(',
                       'entry?.compact() == openedFields && openedGeneration == store.generation',
                       'entry.map { store.isRevealed($0) } ?? false', 'guard completion.accepted',
                       'SharedEntryDraftAdapter.preservingMetadata(of: entry, in: built)'):
            self.assertIn(marker, block)
        self.assertNotIn('draft[', block)
        for retired in ('private func saveEmailEditor()', 'private func emailEditorSurface()', 'private func emailEncryptionLabel('):
            self.assertNotIn(retired, host)
        self.assertIn('controller.emailAccountSurface(editing:', host)
        dialog = (ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedEmailAccountDialog.kt').read_text()
        self.assertIn('confirmEnabled = !busy && !pickingThumbnail', dialog)

    def test_plain_backup_interpretation_is_shared_for_preview_and_import(self):
        store = (APP / 'VaultStore.swift').read_text()
        self.assertNotIn('EmailMaterial.importBackup(', store)
        self.assertEqual(2, store.count('SharedEmailEntryAdapter.importBackup('))
        adapter = (APP / 'SharedEmailEntryAdapter.swift').read_text()
        self.assertNotIn('EmailMaterial.backupPlaintext(', adapter)
        self.assertIn('IosFairEmailImporter().importFile(', adapter)
        self.assertNotIn('EmailMaterial.importBackup(', adapter)
        self.assertIn('defer { for index in 0..<bytes.size { bytes.set(index: index, value: 0) } }', adapter)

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


class FairEmailTransportRetirementTest(unittest.TestCase):
    def test_native_crypto_inflation_and_backup_parser_are_retired(self):
        material = (ROOT / 'ios/Sources/OfflineOTPKit/EmailCredentials.swift').read_text()
        for retired in ('import CryptoKit', 'import CommonCrypto', 'import zlib', 'func backupPlaintext(', 'func importBackup(', 'func needsPassword(', 'func gunzip(', 'func decryptFairEmailBackup(', 'func aesCbcDecrypt('):
            self.assertNotIn(retired, material)
        adapter = (APP / 'SharedEmailEntryAdapter.swift').read_text()
        self.assertIn('IosFairEmailImporter().needsPassword(', adapter)
        self.assertIn('IosFairEmailImporter().importFile(', adapter)
        shared = (ROOT / 'shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/FairEmailImport.kt').read_text()
        for required in ('decrypted?.fill(0)', 'inflated?.fill(0)', 'encodedPassword?.fill(0)', 'key?.fill(0)', 'MAX_BYTES = 8 * 1024 * 1024'):
            self.assertIn(required, shared)
        apple = (ROOT / 'shared-domain/src/iosMain/kotlin/com/fairuniversal/offlineotp/domain/IosFairEmailImporter.kt').read_text()
        for required in ('CryptographyProvider.Openssl3', '65536 else 120000', 'inflateEnd(stream.ptr)', 'output.fill(0)', 'stream.avail_in != 0u'):
            self.assertIn(required, apple)
        self.assertNotIn('CCCryptorGCM', apple)


class CredentialReadRetirementTest(unittest.TestCase):
    def test_native_credential_engines_and_factories_are_deleted(self):
        material = (ROOT / 'ios/Sources/OfflineOTPKit/EmailCredentials.swift').read_text()
        for retired in ('func decode(', 'func encode(', 'func create(', 'func details(', 'func build(', 'func apply(', 'func putInto(', 'func fromEntry(', 'func updated(', 'func fields('):
            self.assertNotIn(retired, material)
        password = (ROOT / 'ios/Sources/OfflineOTPKit/PasswordCredentials.swift').read_text()
        for retired in ('func decode(', 'func encode', 'enum BrowserPasswordCsv', 'func entries(', 'trimmingCharacters', 'lowercased()'):
            self.assertNotIn(retired, password)
        entry = (ROOT / 'ios/Sources/OfflineOTPKit/Entry.swift').read_text()
        for retired in ('return try PasswordMaterial.decode', 'return try EmailMaterial.decode', 'public static func password(', 'public static func passwordArchive(', 'public static func email('):
            self.assertNotIn(retired, entry)
        adapter = (APP / 'SharedEntryDocumentAdapter.swift').read_text()
        self.assertIn('credentialProjection: projection', adapter)
        self.assertIn('CredentialPresentationCodec()', adapter)
        host = (APP / 'ComposeVaultHost.swift').read_text()
        for shared in ('portableEditInput(', 'passwordInput(', 'portableSettingsInput(', 'details(',
                       'manualAccount(', 'thunderbirdExportable('):
            self.assertIn('SharedEmailEntryAdapter.' + shared, host)
