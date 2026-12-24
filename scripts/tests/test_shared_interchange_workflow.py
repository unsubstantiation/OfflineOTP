"""Chunk-7 delegation and secret-ownership ratchet; source checks are not native build evidence."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
DOMAIN = 'shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/'
CORE = 'jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/'
IOS = 'ios/App/Sources/'
KIT = 'ios/Sources/OfflineOTPKit/'

def read(path):
    return (ROOT / path).read_text()

class SharedInterchangeWorkflowTest(unittest.TestCase):
    def test_common_codecs_have_no_native_parser_crypto_or_document_access(self):
        for name in ['InterchangeCodec', 'InterchangeEncoding', 'CsvSyntax', 'CsvPrelude', 'BrowserCsvCodec', 'ThunderbirdCsvCodec',
                     'BrowserCsvPolicy', 'ProvisioningCodec', 'PortableOtp', 'MigrationInterchangeCodec',
                     'CredentialMaterialCodec', 'SshBossInterchangeCodec', 'SshBossBackupReader', 'SshBossExport',
                     'PreferencesInterchangeCodec', 'InterchangeWorkflow']:
            source = read(DOMAIN + name + '.kt')
            for forbidden in ['import java.', 'import javax.', 'import android.', 'import platform.', 'org.json.',
                              ' File(', 'Context', 'SecretKey', '@Synchronized', 'JSONObject']:
                self.assertNotIn(forbidden, source, name)
        policy = read(DOMAIN + 'InterchangeWorkflow.kt')
        self.assertNotIn('ByteArray', policy)
        self.assertIn('currentGeneration == generation', policy)
        self.assertIn('PortableBatchStatus.DIFFERENT_EXPORT', policy)

    def test_jvm_codecs_delegate_instead_of_retaining_parallel_tokenizers(self):
        for retired in ['BrowserPasswordCsv', 'ThunderbirdCsv', 'ImportBatch']:
            self.assertFalse((ROOT / (CORE + retired + '.kt')).exists(), retired)
        for native, shared in [('PasswordImport', 'PasswordEntryCodec'), ('PasswordCsvExport', 'PasswordEntryCodec'),
                               ('ThunderbirdImport', 'ThunderbirdEntryCodec'), ('FairEmailBackup', 'FairEmailBackupCodec'),
                               ('EmailMaterial', 'EmailEntryCodec'), ('EmailEditInput', 'EmailEntryCodec'),
                               ('EmailSettingsInput', 'EmailEntryCodec'), ('OtpUriParser', 'ProvisioningCodec'), ('GoogleAuthenticatorMigration', 'MigrationInterchangeCodec'),
                               ('PasswordMaterial', 'CredentialMaterialCodec'), ('SshKeyMaterial', 'CredentialMaterialCodec')]:
            source = read(CORE + native + '.kt')
            self.assertIn(shared, source)
            self.assertNotIn('private fun readRecords', source)
            self.assertNotIn('private class ProtoReader', source)
            self.assertNotIn('import java.net.URI', source)
            self.assertNotIn('ByteBuffer.allocate', source)
        self.assertIn('ProvisioningCodec.encode(', read('jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/Database/Entry.kt'))
        self.assertIn('BrowserCsvPolicy()', read(CORE + 'PasswordCsvExport.kt'))
        # The codecs share one strict prelude; the bytes are never read by a private tokenizer.
        self.assertIn('CsvPrelude.prepare(', read(DOMAIN + 'BrowserCsvCodec.kt'))
        self.assertIn('CsvPrelude.prepare(', read(DOMAIN + 'ThunderbirdCsvCodec.kt'))
        self.assertIn('CsvSyntax.readRecords', read(DOMAIN + 'CsvPrelude.kt'))

    def test_preferences_validate_all_known_types_before_native_mutation(self):
        native = read(CORE + 'PreferencesExport.kt')
        block = native.split('fun import(bytes:', 1)[1].split('private fun write(', 1)[0]
        self.assertIn('PreferencesInterchangeCodec().decode(', block)
        self.assertIn('plan.error == "PLATFORM"', block)
        self.assertLess(block.index('val accepted = plan.accepted.map'), block.index('port.write('))
        shared = read(DOMAIN + 'PreferencesInterchangeCodec.kt')
        self.assertIn('value.decimal.toIntOrNull()', shared)
        self.assertIn('if (kind == "SECRET") secrets = true', shared)
        self.assertIn('key in deviceBound', shared)
        self.assertIn('value.values.all', shared)
        host = read(IOS + 'ComposeVaultHost.swift') + read(IOS + 'SharedPreferencesTransferPort.swift')
        for method in ['inspect(pendingImport', 'apply(input, into: store.preferencesPort', 'export(store.preferencesPort']:
            line = next(line for line in host.splitlines() if 'SharedPreferences.' + method in line)
            self.assertNotIn('interchange:', line)

    def test_apple_production_uses_shared_adapters_without_failure_fallback(self):
        store = read(IOS + 'VaultStore.swift')
        self.assertIn('InterchangeAdapter = SharedInterchangeAdapter()', store)
        for marker in ['SharedInterchangeAdapter.classify(text)', 'interchange.otpUri(entries[index])',
                       'MigrationImportWorkflow(generation: Int64(generation))', 'workflow.previewDocument()',
                       'SharedPasswordEntryAdapter.importFile(filename: filename, data: data,',
                       'SharedEmailEntryAdapter.importThunderbird(data)']:
            self.assertIn(marker, store)
        adapter = read(IOS + 'SharedInterchangeAdapter.swift')
        for marker in ['codec.otp(', 'codec.csv(', 'codec.exportCsv(',
                       'defer { clear(input) }']:
            self.assertIn(marker, adapter)
        self.assertNotIn('NativeInterchange', adapter)
        self.assertNotIn('OtpUri.parse(', adapter)
        self.assertIn('EntryModelCodec().decode(text: text)', read(IOS + 'SharedEntryDocumentAdapter.swift'))
        self.assertIn('CredentialMaterialCodec().validateEncoded', read(DOMAIN + 'EntryModelCodec.kt'))
        backup = read(IOS + 'SharedBackupDocumentOpen.swift')
        self.assertIn('return try sshBossOpen(password, data)', backup)
        self.assertIn('sshBossOpen: SharedSshBoss.openDocument', store)
        self.assertIn('@Volatile private var publishedGeneration', read(
            'jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultSessionState.kt'))

    def test_sshboss_and_email_share_shape_and_material_validation_above_native_crypto(self):
        jvm = read(CORE + 'SshBossCredentials.kt')
        self.assertIn('SshBossBackupReader(Crypto).open(bytes, password)', jvm)
        self.assertIn('SshBossExport(Crypto).exportFile(', jvm)
        self.assertIn('VaultJson.stringToEntries(openVaultToJson(bytes, password))', jvm)
        self.assertIn('CredentialMaterialCodec().emailValid(bytes)', read(CORE + 'EmailMaterial.kt'))
        self.assertFalse((ROOT / KIT / 'SshBossVault.swift').exists())
        shared = read(DOMAIN + 'SshBossInterchangeCodec.kt')
        self.assertIn('CredentialMaterialCodec().passwordDecode(bytes)', shared)
        self.assertIn('EntryDocumentCodec().decode(', shared)
        self.assertIn('SshBossInterchangeCodec().exportPlain(document)', read(DOMAIN + 'SshBossExport.kt'))
        apple = read('shared-domain/src/iosMain/kotlin/com/fairuniversal/offlineotp/domain/IosSshBossEngine.kt')
        self.assertIn('PortableArgon2id().deriveFromPassword(password, salt, 65536, 3, 1, 32)', apple)
        self.assertIn('.decryptWithIvBlocking(nonce, ciphertext, aad)', apple)

    def test_pending_import_and_export_workers_consume_generation_bound_delivery_once(self):
        for name in ['PendingEntryImport', 'PendingMigrationImport']:
            source = read(CORE + name + '.kt')
            self.assertIn('InterchangeWorkflow(generation)', source)
            self.assertIn('workflow.consume(currentGeneration, sessionReady)', source)
            self.assertIn('workflow.cancel()', source)
        self.assertIn('MigrationBatchPolicy(generation)', read(CORE + 'GoogleAuthenticatorMigration.kt'))
        store = read(IOS + 'VaultStore.swift')
        self.assertIn('workflow.consume(currentGeneration: Int64(generation), sessionReady: isUnlocked)', store)
        workflow = read(DOMAIN + 'MigrationImportWorkflow.kt')
        self.assertIn('confirmation?.consume(currentGeneration, sessionReady)', workflow)
        self.assertIn('finally { clearPreview() }', workflow)
        # The five byte/preferences exporters share one write spine, so the generation-bound rules
        # are pinned there; all five reach it through the shared control base in PlaintextExport.kt
        # — the four selection exporters via Single/MultiSelectExportControl, the preferences export
        # straight onto PlaintextExportControl. The encrypted exporter keeps its own because its
        # worker also seals.
        base = read('desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/PlaintextExport.kt')
        self.assertIn('ExportWriteSession', base)
        for name in ['Password', 'Archive', 'Email', 'Thunderbird']:
            source = read('desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/Desktop' + name + 'Export.kt')
            self.assertIn('PlaintextExport', source, name)
        preferences = read('desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopPreferencesExport.kt')
        self.assertIn('PlaintextExportControl', preferences)
        session = read('desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/ExportWriteSession.kt')
        self.assertIn('InterchangeWorkflow(generation)', session)
        self.assertIn('delivery.consume(generation, ready)', session)
        self.assertIn('task.take(state.generation, !state.isLocked)', session)
        encrypted = read('desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopEncryptedExport.kt')
        self.assertIn('InterchangeWorkflow(generation)', encrypted)
        self.assertIn('delivery.consume(generation, ready)', encrypted)
        self.assertIn('task.take(state.generation, !state.isLocked)', encrypted)

    def test_native_regressions_are_retained_until_framework_and_device_validation(self):
        self.assertIn('testSharedProvisioningRoundTripsTheNativeEntryWithoutLosingCounter', read('ios/App/Tests/SharedInterchangeAdapterTests.swift'))
        self.assertIn('testMigrationConfirmationCannotReplayAfterLockOrSuccessfulConsumption', read('ios/App/Tests/VaultStoreTests.swift'))
        self.assertFalse((ROOT / KIT / 'OtpUri.swift').exists())
        self.assertTrue((ROOT / KIT / 'PasswordCredentials.swift').exists())
        self.assertFalse((ROOT / KIT / 'MigrationImport.swift').exists())


class SharedProvisioningRecordOwnershipTest(unittest.TestCase):
    def test_uri_and_migration_records_are_assembled_in_kotlin(self):
        for name in ('InterchangeAdapter.swift',):
            self.assertNotIn('public func entry(', (ROOT / KIT / name).read_text())
        adapter = (ROOT / 'ios/App/Sources/SharedInterchangeAdapter.swift').read_text()
        self.assertIn('ProvisioningEntryCodec().assemble(', adapter)
        self.assertIn('defer { for index in 0..<bytes.size', adapter)
        store = (ROOT / 'ios/App/Sources/VaultStore.swift').read_text()
        self.assertEqual(1, store.count('SharedInterchangeAdapter.entry('))

    def test_migration_parser_and_native_batch_fallback_are_retired(self):
        self.assertFalse((ROOT / KIT / 'MigrationImport.swift').exists())
        adapter = read(IOS + 'SharedInterchangeAdapter.swift')
        for retired in ('MigrationAccount', 'MigrationPayload', 'MigrationBatchAuthority', 'SharedMigrationBatchAuthority'):
            self.assertNotIn(retired, adapter)
        store = read(IOS + 'VaultStore.swift')
        for required in ('MigrationImportWorkflow?', 'workflow.add(input: text', 'workflow.previewDocument()', 'migrationImport?.cancel()'):
            self.assertIn(required, store)
        self.assertNotIn('takeAccounts(', store)
        collector = read(DOMAIN + 'MigrationAccountCollector.kt')
        for required in ('parts.keys.sorted()', 'seed.fill(0)', 'finally { cancel() }', 'accounts.forEach { it.destroy() }'):
            self.assertIn(required, collector)

    def test_migration_workflow_replaces_native_collection_and_preview_ownership(self):
        store = read(IOS + 'VaultStore.swift')
        for retired in ('private var migration: MigrationAccountCollector?', 'migrationConfirmation', 'pendingMigrationEntries', 'switch status {'):
            self.assertNotIn(retired, store)
        workflow = read(DOMAIN + 'MigrationImportWorkflow.kt')
        for required in ('MigrationAccountCollector(generation)', 'current.takeDocument(', 'private var pending: EntryDocument?',
                         'setThumbnail(', 'prepared?.destroy()', 'pending?.destroy()', 'currentGeneration != generation'):
            self.assertIn(required, workflow)
        self.assertTrue((ROOT / 'shared-domain/src/commonTest/kotlin/com/fairuniversal/offlineotp/domain/MigrationImportWorkflowTest.kt').exists())


class SharedSshRetirementTest(unittest.TestCase):
    def test_ssh_has_no_native_framing_target_policy_or_builder_fallback(self):
        self.assertFalse((ROOT / KIT / 'SshMaterial.swift').exists())
        model = read(KIT + 'Entry.swift')
        self.assertNotIn('public static func sshKey(', model)
        self.assertNotIn('SshConnection.of(', model)
        self.assertNotIn('public static func parse(', model)
        projection = read(IOS + 'SharedEntryDocumentAdapter.swift')
        self.assertIn('var sshHost: String? { snapshot.sshConnection?.host }', projection)
        self.assertIn('SshEntryCodec().connection(', read(DOMAIN + 'EntryModelCodec.kt'))
        display = read(IOS + 'SharedSshEntry.swift')
        self.assertIn('SshEntryCodec().connection(document:', display)
        self.assertIn('SshEntryCodec().keys(document:', display)
        self.assertFalse((ROOT / KIT / 'SshBossVault.swift').exists())
        host = read(IOS + 'ComposeVaultHost.swift')
        self.assertIn('SharedSshBoss.importData(', host)
        # The master-key file input was retired with the unreleased format: the current import takes
        # the password only, and the engine still keeps its own optional master-key parameter.
        self.assertNotIn('masterKeyData:', host)
