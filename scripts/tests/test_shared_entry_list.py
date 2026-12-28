"""Projection caller/source ratchets. Not native compilation or Apple comparison evidence."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
APP = ROOT / 'ios/App/Sources'


class SharedEntryListTest(unittest.TestCase):
    def test_live_ios_projection_and_counts_use_shared_kotlin(self):
        store = (APP / 'VaultStore.swift').read_text()
        for operation in ('visibleIndices', 'canMove', 'count', 'category', 'moveAnswer'):
            self.assertIn('SharedEntryListAdapter.' + operation + '(', store)
        for retired in ('EntryListProjection.visibleIndices(', 'EntryTagFilter.sortedNames(', 'EntryCategory.of(', 'listQuery.canReorder'):
            self.assertNotIn(retired, store)
        adapter = (APP / 'SharedEntryListAdapter.swift').read_text()
        # Foundation primitives only, and only the search one: the collation that used to sit beside
        # it (`locale: Locale.current`, PRIMARY strength) went with the sort menu that read it. What
        # must not come back is an order decided in Swift (`test_entry_collation.py`).
        self.assertIn('.range(of: needle', adapter)
        for retired in ('Locale.current', 'comparePrimary'):
            self.assertNotIn(retired, adapter)
        self.assertNotIn('precomposedStringWithCanonicalMapping', adapter)
        for forbidden in ('secretBytes', 'VaultDocument.', 'Base32.', 'entries.sorted', 'entries.filter'):
            self.assertNotIn(forbidden, adapter)

    def test_policy_is_platform_free_redacted_and_does_not_own_entries(self):
        policy = (ROOT / 'shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/EntryListPolicy.kt').read_text()
        for forbidden in ('import java.', 'import platform.', 'EntryDocumentCodec', 'copySecret', '.destroy('):
            self.assertNotIn(forbidden, policy)
        self.assertIn('EntryListRow(redacted)', policy)
        self.assertIn('EntryListSelection(redacted)', policy)
        # No comparator is left: usage counts and the alphabet cannot move a row, only a move can.
        for retired in ('compareTo(', 'comparePrimary', 'lastUsed >'):
            self.assertNotIn(retired, policy)
        self.assertIn('fun reorderedIndices(', policy)
        self.assertTrue((ROOT / 'ios/App/Tests/SharedEntryListAdapterTests.swift').exists())
        self.assertTrue((ROOT / 'shared-domain/src/commonTest/kotlin/com/fairuniversal/offlineotp/domain/EntryListPolicyTest.kt').exists())

    def test_live_move_only_applies_the_shared_answer_then_commits(self):
        """The store applies what `EntryMovePolicy` answers; it decides nothing about the move."""
        store = (APP / 'VaultStore.swift').read_text()
        block = store.split('public func moveDisplayed(', 1)[1].split('\n    }', 1)[0]
        self.assertIn('SharedEntryListAdapter.moveAnswer(', block)
        self.assertIn('proposed.swapAt(Int(answer.fromSource), Int(answer.toSource))', block)
        self.assertIn('return commit(proposed)', block)
        self.assertNotIn('permutation', block)
        self.assertNotIn('reorderedSlice', block)
        adapter = (APP / 'SharedEntryListAdapter.swift').read_text()
        self.assertIn('EntryMovePolicy.shared.answer(', adapter)
        self.assertIn('EntryMovePolicy.shared.canMove(', adapter)
        self.assertNotIn('reorderedIndices', adapter)
