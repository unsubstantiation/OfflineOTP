"""Source guards for reported Swift compiler regressions, not Xcode build evidence."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
SOURCES = ROOT / 'ios/App/Sources'


class SwiftBridgeCompileContractsTest(unittest.TestCase):
    def test_oath_copy_unwraps_optional_kinds_without_force_unwrap(self):
        host = (SOURCES / 'ComposeVaultHost.swift').read_text()
        writer = (SOURCES / 'HardwareOathWriter.swift').read_text()
        self.assertIn('guard let kind = entry.kind,', host)
        self.assertIn('let kind = store.entries[index].kind,', host)
        self.assertIn('let kind = entry.kind,', writer)
        for source in [host, writer]:
            self.assertNotIn('entry.kind.rawValue', source)
            self.assertNotIn('store.entries[index].kind.rawValue', source)
            self.assertNotIn('.kind!.rawValue', source)
        self.assertEqual(2, host.count('OathCopyPolicy().names(kind: kind.rawValue,'))
        self.assertIn('OathCopyPolicy().names(kind: kind.rawValue,', writer)

    def test_csv_export_propagates_document_encoding_errors(self):
        source = (SOURCES / 'SharedPasswordEntryAdapter.swift').read_text()
        self.assertIn('exportCsv(document: try SharedEntryDocumentAdapter().encode(entries),', source)

    def test_throwing_storage_queries_use_objc_representable_object_results(self):
        source = (SOURCES / 'SharedPersistenceAdapter.swift').read_text()
        for name in ['exists', 'hasPending']:
            self.assertIn(f'func {name}() throws -> PersistenceFlag {{ PersistenceFlag(value: store.{name}()) }}', source)
            self.assertNotIn(f'func {name}() throws -> Bool', source)
            self.assertIn(f'(try? engine.{name}().value) ?? true', source)
        self.assertIn('func read() throws -> KotlinByteArray', source)
        self.assertIn('func writeAtomic(bytes: KotlinByteArray) throws', source)
        port = (ROOT / 'shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/VaultPersistenceExecutor.kt').read_text()
        self.assertIn('@Throws(Exception::class) fun exists(): PersistenceFlag', port)
        self.assertIn('@Throws(Exception::class) fun hasPending(): PersistenceFlag', port)
