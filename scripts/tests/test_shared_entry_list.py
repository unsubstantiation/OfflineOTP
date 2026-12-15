"""Projection caller/source ratchets. Not native compilation or Apple comparison evidence."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
APP = ROOT / 'ios/App/Sources'


class SharedEntryListTest(unittest.TestCase):
    def test_live_ios_projection_and_counts_use_shared_kotlin(self):
        store = (APP / 'VaultStore.swift').read_text()
        for operation in ('visibleIndices', 'canReorder', 'count', 'category', 'reorderedIndices'):
            self.assertIn('SharedEntryListAdapter.' + operation + '(', store)
        for retired in ('EntryListProjection.visibleIndices(', 'EntryTagFilter.sortedNames(', 'EntryCategory.of(', 'listQuery.canReorder'):
            self.assertNotIn(retired, store)
        adapter = (APP / 'SharedEntryListAdapter.swift').read_text()
        # Foundation primitives only: search and the device-locale collation. `folding(options:)` was
        # the third of those until the collation intent was written down — it folded accents away and
        # compared bytes with `locale: nil` (`test_entry_collation.py`); `precomposedStringWithCanonicalMapping`
        # lived in the retired tag-identity key.
        for primitive in ('.range(of: needle', 'locale: Locale.current'):
            self.assertIn(primitive, adapter)
        self.assertNotIn('precomposedStringWithCanonicalMapping', adapter)
        for forbidden in ('secretBytes', 'VaultDocument.', 'Base32.', 'entries.sorted', 'entries.filter'):
            self.assertNotIn(forbidden, adapter)

    def test_policy_is_platform_free_redacted_and_does_not_own_entries(self):
        policy = (ROOT / 'shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/EntryListPolicy.kt').read_text()
        for forbidden in ('import java.', 'import platform.', 'EntryDocumentCodec', 'copySecret', '.destroy('):
            self.assertNotIn(forbidden, policy)
        self.assertIn('EntryListRow(redacted)', policy)
        self.assertIn('EntryListSelection(redacted)', policy)
        self.assertIn('b.lastUsed.compareTo(a.lastUsed)', policy)
        self.assertIn('if (compared != 0) compared else first.compareTo(second)', policy)
        self.assertTrue((ROOT / 'ios/App/Tests/SharedEntryListAdapterTests.swift').exists())
        self.assertTrue((ROOT / 'shared-domain/src/commonTest/kotlin/com/fairuniversal/offlineotp/domain/EntryListPolicyTest.kt').exists())

    def test_live_reorder_only_applies_shared_permutation_then_commits(self):
        store = (APP / 'VaultStore.swift').read_text()
        block = store.split('public func moveDisplayed(', 1)[1].split('\n    }', 1)[0]
        self.assertIn('SharedEntryListAdapter.reorderedIndices(entries, query: listQuery,', block)
        self.assertIn('commit(permutation.map { entries[$0] })', block)
        self.assertNotIn('reorderedSlice', block)
        adapter = (APP / 'SharedEntryListAdapter.swift').read_text()
        self.assertIn('Int32(exactly: origin)', adapter)
        self.assertIn('Int32(exactly: destination)', adapter)
