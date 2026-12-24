"""Live file-import/migration routing guards; behavior is exercised in Kotlin tests."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]


class SharedFileArrivalTest(unittest.TestCase):
    def test_native_file_arrival_routes_only_from_common_completion(self):
        host = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        arrival = host.split('    func imported(data: Data, kind: String)', 1)[1].split('    func fileArrivalContext()', 1)[0]
        self.assertIn('fileArrival.submit(port: self, kind: kind)', arrival)
        self.assertIn('guard nativeRequestID == source', arrival)
        self.assertIn('guard result.accepted', arrival)
        self.assertIn('if result.clearSource', arrival)
        self.assertIn('controller.bindFileImportSource(source: nativeRequestID.uuidString, previewCount: result.previewCount)', arrival)
        for retired in ('kind == "fairEmail"', 'kind == "thunderbird"', 'kind == "passwordsCsv"', 'lastImported'):
            self.assertNotIn(retired, arrival)
        self.assertIn('fileArrival.cancel()', host)
        for helper in ('previewFileImport', 'submitFileImport'):
            body = host.split(f'    private func {helper}()', 1)[1].split('\n    private func ', 1)[0]
            self.assertIn('admitsFileRequest(source: request.source, authority: request.authority)', body)
            self.assertIn('guard completion.accepted', body)
            self.assertNotIn('draft[', body)

    def test_migration_candidate_policy_is_deleted_from_swift(self):
        store = (ROOT / 'ios/App/Sources/VaultStore.swift').read_text()
        commit = store.split('    public func confirmPendingMigrationImport(', 1)[1].split('    private func insert(', 1)[0]
        self.assertIn('MigrationInstallPlanner().plan(', commit)
        self.assertIn('generation == authority, persistedRevision == revision, commit(proposed)', commit)
        for retired in ('var distinct', 'for entry in entries', 'var skipped', 'markImported(entry'):
            self.assertNotIn(retired, commit)
