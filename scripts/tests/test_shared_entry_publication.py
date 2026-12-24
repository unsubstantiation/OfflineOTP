"""Production wiring guards; Kotlin behavior tests do not establish Apple execution."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]


class SharedEntryPublicationTest(unittest.TestCase):
    def test_apple_prepares_shared_plan_before_save_and_applies_only_after_success(self):
        source = (ROOT / 'ios/App/Sources/VaultStore.swift').read_text()
        commit = source.split('private func commit(_ proposed: [Entry], contentChanged: Bool = true) -> Bool {', 1)[1].split('/// Adds an entry', 1)[0]
        self.assertIn('EntryPublicationPolicy().previousIndices(', commit)
        self.assertLess(commit.index('previousIndices('), commit.index('persistForPublication(proposed, admission: admission)'))
        self.assertLess(commit.index('persistForPublication(proposed, admission: admission)'), commit.index('entryIDs = previousIndices.map'))
        self.assertLess(commit.index('entryIDs = previousIndices.map'), commit.index('entries = proposed'))
        self.assertNotIn('entries.contains(entry)', commit)
        self.assertNotIn('proposed.contains(entries[index])', commit)
        # Two rows can match one old entry; only the first keeps its id.
        self.assertIn('index >= 0 && kept.insert(entryIDs[index]).inserted ? entryIDs[index] : newEntryID()', commit)
        self.assertNotIn('try vault.save(', commit)

    def test_apple_save_and_commit_use_common_one_shot_generation_revision_admission(self):
        source = (ROOT / 'ios/App/Sources/VaultStore.swift').read_text()
        for start, end in [('public func save() -> Bool {', '/// Writes `proposed`'),
                           ('private func commit(_ proposed: [Entry], contentChanged: Bool = true) -> Bool {', '/// Adds an entry')]:
            block = source.split(start, 1)[1].split(end, 1)[0]
            self.assertIn('EntryCommitAdmission.companion.begin(', block)
            self.assertIn('defer { admission.cancel() }', block)
            self.assertIn('persistForPublication(', block)
            self.assertLess(block.index('persistForPublication('), block.index('persistedRevision += 1'))
        helper = source.split('private func persistForPublication(', 1)[1].split('/// Writes `proposed`', 1)[0]
        self.assertIn('EntryCommitExecutor().execute(admission: admission, port: port)', helper)
        self.assertIn('catch PersistenceWriteFailure.recoveryRequired { return .recoveryRequired }', helper)
        self.assertIn('EntryCommitState(generation: Int64(self.generation)', helper)
        self.assertIn('revision: Int64(self.persistedRevision)', helper)
        self.assertIn('permitted: self.isUnlocked && !self.key.isEmpty', helper)
