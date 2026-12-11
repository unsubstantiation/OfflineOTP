"""Source guards supplement the host and device tests for the repaired UI paths."""
import unittest
from pathlib import Path
from host_sources import read_main_activity

ROOT = Path(__file__).resolve().parents[2]
APP = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp"


def body(text, signature):
    start = text.index(signature)
    # The host's members close at their own indent; functions moved to the split files close at
    # column 0. Match the declaration's own indentation so both are sliced correctly.
    line_start = text.rindex("\n", 0, start) + 1
    line_end = text.index("\n", start)
    declaration_indent = len(text[line_start:line_end]) - len(text[line_start:line_end].lstrip())
    closer = "\n" + " " * declaration_indent + "}\n"
    end = text.index(closer, start)
    return text[start:end]


class CompletedFeatureWiringTest(unittest.TestCase):
    def test_search_text_is_kept_in_the_adapter_during_list_refresh(self):
        main = read_main_activity()
        adapter = (APP / "View/AndroidVaultController.kt").read_text(encoding="utf-8")
        self.assertIn("currentAdapter.setSearchQuery(newText)", body(main, "fun setFilterString"))
        self.assertIn("presentation.setSearch(query, settings.getSearchValues())",
                      body(adapter, "fun setSearchQuery"))
        self.assertIn("presentation.refreshTags(", body(adapter, "private fun entriesChanged"))
        self.assertIn("presentation.filterByTags(", body(adapter, "fun filterByTags"))

    def test_import_confirmation_is_closed_on_lock_and_destruction(self):
        main = read_main_activity()
        self.assertIn("dismissPendingImport()", body(main, "override fun onVaultLocked"))
        self.assertIn("dismissPendingImport()", body(main, "override fun onDestroy"))
        confirmation = body(main, "fun MainActivity.showImportConfirmation")
        self.assertIn("synchronized(VaultSession.MutationLock)", confirmation)
        self.assertIn("pending.take(VaultSession.generation(), authorized)", confirmation)
        self.assertIn("dialog.setOnDismissListener", confirmation)
        self.assertIn("pending.close()", confirmation)
        cleanup = body(main, "fun MainActivity.dismissPendingImport")
        self.assertLess(cleanup.index("pendingImport?.close()"), cleanup.index("dialog?.dismiss()"))

    def test_the_import_preview_and_the_card_use_the_actual_token_step(self):
        # The renderer half of this guard went with `EntryViewHolder` in P6. Both remaining halves are
        # production behaviour: the controller's token refresh must notice a non-default step, and the
        # import preview must state the real step rather than the 30 s default.
        adapter = (APP / "View/AndroidVaultController.kt").read_text(encoding="utf-8")
        self.assertIn("e.hasNonDefaultTokenStep()", body(adapter, "fun updateTimeBasedTokens"))
        main = read_main_activity()
        preview = body(main, "fun MainActivity.importPreviewText")
        self.assertIn("entry.getTokenStepSeconds()", preview)
        self.assertIn("R.string.security_import_motp_details", preview)


if __name__ == "__main__":
    unittest.main()
