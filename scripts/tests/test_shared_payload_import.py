"""Source routing guards; JVM tests exercise actual payload presentation decisions."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]


class SharedPayloadImportTest(unittest.TestCase):
    def test_all_native_input_sources_use_one_shared_outcome_owner(self):
        host = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        self.assertIn('payloadImport.submit(port: self, text: raw', host)
        self.assertIn('payloadImport.submit(port: self, text: text', host)
        self.assertIn('payloadImport.submitImage(port: self', host)
        for retired in ('private func applyImportedPayload', 'pendingQrImagePayload', 'qrImageFailed', 'switch store.importUri('):
            self.assertNotIn(retired, host)
        self.assertEqual(1, host.count('switch store.importPayload('))
        self.assertIn('store.confirmPendingMigrationImport()', host)
        self.assertIn('payloadImport.cancel()', host)
        self.assertIn('permitted: active && foreground && store.isUnlocked', host)
        capability = host.split('    func executePayload(', 1)[1].split('    func cancelPayloadMigration()', 1)[0]
        self.assertIn('request.generation == Int64(store.generation)', capability)
        self.assertIn('generation == Int64(store.generation)', capability)
        publication = host.split('    private func publishPayloadCompletion(', 1)[1].split('    /// Receives decoded image', 1)[0]
        self.assertLess(publication.index('guard result.accepted'), publication.index('closeSurface()'))
        self.assertLess(publication.index('guard result.accepted'), publication.index('message(result.message)'))
        self.assertIn('if store.pendingMigrationPreview != nil {\n                openSurface("migrationReview")', publication)

    def test_ios_migration_ready_opens_review_and_only_review_confirm_commits(self):
        host = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        port = host.split('    func confirmPayloadMigration(', 1)[1].split('    func cancelPayloadMigration()', 1)[0]
        self.assertIn('store.pendingMigrationPreview != nil', port)
        self.assertIn('status: "migration-confirmation"', port)
        self.assertNotIn('confirmPendingMigrationImport()', port)
        review = host.split('    private func confirmPendingMigrationReview()', 1)[1].split('    /// Receives decoded image', 1)[0]
        self.assertIn('surfaceKey == "migrationReview"', review)
        self.assertIn('store.confirmPendingMigrationImport()', review)
        self.assertIn('case "migrationReview":\n            return operationSurfaces.migrationReview(preview: store.pendingMigrationPreview)', host)
        self.assertIn('case "migrationReview":\n            return confirmPendingMigrationReview()', host)
        store = (ROOT / 'ios/App/Sources/VaultStore.swift').read_text()
        self.assertIn('if migrationImport == nil { migrationAllowAdditionalIssuers = allowAdditionalIssuers }', store)
        self.assertIn('now: EntryUsage.nowMillis(Date()), allowAdditional: allowAdditional)', store)
        self.assertIn('public var pendingMigrationPreview: String?', store)
