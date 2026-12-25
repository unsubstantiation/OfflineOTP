from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]

RULE = ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/NewEntries.kt"
MERGE = ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/VaultRestoreMerge.kt"
FIRST_RUN = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Tasks/FinishIntroTask.kt"
ANDROID_IMPORT = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/View/AndroidVaultController.kt"
SESSION_IMPORT = ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultSessionState.kt"
DESKTOP_NEW = ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopEntryTransaction.kt"
DOMAIN = ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain"
APPLE_STORE = ROOT / "ios/App/Sources/VaultStore.swift"


def text(path):
    return path.read_text(encoding="utf-8")


class NewEntriesAreShownTest(unittest.TestCase):
    def test_the_rule_lives_in_one_shared_place(self):
        rule = text(RULE)
        self.assertIn("object NewEntries {", rule)
        self.assertIn("fun show(entries: Collection<Entry>)", rule)
        self.assertIn("for (entry in entries) entry.setDetailsVisible(true)", rule)
        # It shows, never conceals: the flag only ever moves to true.
        self.assertNotIn("setDetailsVisible(false)", rule)
        # Compiled by the sandbox, so the check that fails when an entry stays concealed runs.
        self.assertIn("Utilities/NewEntries.kt", text(ROOT / "scripts/kotlin-sandbox/run.sh"))

    def test_every_shared_path_that_installs_imported_entries_adopts_it(self):
        merge = text(MERGE)
        body = merge.split("fun plan(", 1)[1]
        self.assertIn("NewEntries.show(imported)", body)
        # Adopted before the merge, so the entries the vault already holds are untouched.
        self.assertLess(body.index("NewEntries.show(imported)"), body.index("val merged = ArrayList<Entry>(imported)"))
        self.assertIn("NewEntries.show(entries)", text(FIRST_RUN))
        controller = text(ANDROID_IMPORT)
        import_body = controller.split("internal fun importEntries(", 1)[1].split("internal fun ", 1)[0]
        self.assertIn("NewEntries.show(incoming)", import_body)
        add_body = controller.split("override fun addEntry(e: Entry) {", 1)[1].split("\n    }\n", 1)[0]
        self.assertLess(add_body.index("NewEntries.show(listOf(e))"), add_body.index("entries.addEntry(e)"))
        self.assertIn("NewEntries.show(listOf(owned))", text(DESKTOP_NEW).split("fun submitNew(", 1)[1])
        session = text(SESSION_IMPORT)
        session_body = session.split("fun importEntries(", 1)[1]
        self.assertIn("NewEntries.show(incoming)", session_body)

    def test_the_apple_store_applies_the_same_rule_to_its_own_paths(self):
        store = text(APPLE_STORE)
        self.assertIn("private func shown(_ incoming: [Entry]) -> [Entry]", store)
        # A new entry, a restore, a first-run restore and the migration import all pass through it.
        self.assertIn("commit(entries + shown([entry]))", store)
        self.assertIn("restored = self.shown(try self.entryDocuments.decode(document))", store)
        self.assertIn("SharedRestoreMergeAdapter.plan(imported: shown(pending.entries)", store)
        self.assertIn("let imported = shown(try entryDocuments.decode(document))", store)
        self.assertIn("entryDocuments.encode(shown($0))", store)

    def test_the_document_format_still_means_concealed_when_the_field_is_absent(self):
        # The restore rule changes what an import installs, not what a document means: every reader,
        # including the Apple kit's Swift tests, keeps reading a missing field as concealed.
        self.assertIn('(fields["details_visible"] as? EntryBoolean)?.value == true', text(DOMAIN / "EntryRecord.kt"))
        self.assertIn('if (metadata.detailsVisible) fields["details_visible"] = EntryBoolean(true)', text(DOMAIN / "EntryRecordWriter.kt"))
        self.assertIn("Concealed is the default a document without `details_visible` means",
                      text(ROOT / "ios/App/Tests/VaultStoreTests.swift"))


if __name__ == "__main__":
    unittest.main()
