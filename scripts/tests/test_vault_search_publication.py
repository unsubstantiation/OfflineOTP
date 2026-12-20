"""Guards for who owns vault search publication.

The open decision this pins: search *collection* and *publication* rules are shared, the
executor is not. `EntryListPresentation.search` borrows a projection off the presentation
monitor, `publishSearch` admits it on that monitor under four conditions and closes a
refused result, and both the shared frame (`VaultProjection.applyFilter`) and Android's
`android.widget.Filter` worker publish through that one method. Android adds only session
admission, because the vault generation and the key identity are its session model, and the
desktop/Apple hosts search synchronously on the caller's thread.

A guard failure here means somebody started a second search-publication implementation,
moved the executor into shared code, or dropped one of the admission conditions.
"""

import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
JVM_ADAPTERS_MAIN = ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp"
MODEL_MAIN = ROOT / "ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui"
ANDROID_MAIN = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp"
SHARED_DOMAIN = ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain"


def read(path: Path) -> str:
    return path.read_text()


class VaultSearchPublicationGuardTest(unittest.TestCase):
    def setUp(self):
        self.presentation = read(JVM_ADAPTERS_MAIN / "View/EntryListPresentation.kt")
        self.android = read(ANDROID_MAIN / "View/AndroidVaultController.kt")
        self.frame = read(MODEL_MAIN / "vault/VaultProjection.kt")
        self.entry_list = read(JVM_ADAPTERS_MAIN / "Database/EntryList.kt")

    def test_publish_keeps_all_four_admission_conditions_and_closes_a_refusal(self):
        publish = self.presentation.split("fun publishSearch(", 1)[1].split("class SearchResult", 1)[0]
        for condition in (
            "result.owner !== this",
            "result.revision != revision",
            "result.query != searchQuery",
            "result.includes != searchIncludes",
        ):
            self.assertIn(condition, publish)
        # A refused result is closed before the caller sees the false, never merely dropped.
        refusal = publish.split("else", 1)[0]
        self.assertIn("result.close()", publish)
        self.assertIn("return false", publish)
        self.assertLess(publish.index("result.close()"), publish.index("return false"))

    def test_collection_runs_off_the_presentation_monitor(self):
        search = self.presentation.split("fun search(", 1)[1].split("fun publishSearch(", 1)[0]
        self.assertIn("Do not hold the presentation monitor during collection work", search)
        snapshot = search.split("val matches", 1)[0]
        self.assertIn("synchronized(this)", snapshot)
        self.assertIn("version = revision", snapshot)
        # The collection itself happens after the monitor is released.
        self.assertGreater(search.index("val matches"), search.index("synchronized(this)"))
        self.assertNotIn("synchronized(this)", search.split("val matches", 1)[1])

    def test_the_synchronous_frame_searches_under_the_monitor_and_android_publishes_borrowed_results(self):
        # The frame has no asynchronous executor: it applies the filter synchronously through the
        # presentation's guarded setters. Android's worker borrows a SearchResult off-thread and
        # publishes it through the one admission method.
        self.assertIn("presentation.setSearch(filter.query, filter.searchIncludes)", self.frame)
        self.assertIn("presentation.refresh()", self.frame)
        self.assertNotIn("presentation.search(", self.frame)
        self.assertIn("presentation.search(constraint, filterValues)", self.android)
        self.assertIn("presentation.publishSearch(projection)", self.android)

    def test_no_other_production_code_collects_or_publishes_a_search(self):
        offenders = []
        # Every source set, not just the `*Main` ones: the hosts keep their code in `src/main`,
        # and a glob that missed it would have made this check vacuous.
        for path in list(ROOT.glob("*/src/*/kotlin/**/*.kt")):
            if "EntryListPresentation.kt" in path.name or "/test/" in path.as_posix() \
                    or "/androidTest/" in path.as_posix():
                continue
            text = read(path)
            if path.name == "Checks.kt":
                continue
            if re.search(r"EntryListPresentation\.SearchResult\(", text) or ".publishSearch(" in text:
                if path.name in {"VaultProjection.kt", "AndroidVaultController.kt"}:
                    continue
                offenders.append(str(path.relative_to(ROOT)))
        self.assertEqual([], offenders)

    def test_android_adds_only_session_admission_on_top(self):
        publisher = self.android.split("override fun publishResults(", 1)[1].split("interface Changes", 1)[0]
        self.assertIn("synchronized(VaultSession.MutationLock)", publisher)
        self.assertIn("filter !== this", publisher)
        self.assertIn("VaultSession.isCurrent(epoch)", publisher)
        self.assertIn("VaultSession.getKey() !== encryptionKey", publisher)
        self.assertIn("projection.close()", publisher)
        # The worker reads; it never mutates the presentation or the displayed order.
        worker = self.android.split("override fun performFiltering(", 1)[1].split("override fun publishResults(", 1)[0]
        self.assertIn("presentation.search(constraint, filterValues)", worker)
        for mutation in ("publishSearch(", "setSearch(", "refresh(", "invalidateSearch(", "clear()"):
            self.assertNotIn(mutation, worker)

    def test_the_executor_is_host_owned(self):
        # android.widget.Filter is the only executor: the shared modules must not grow one.
        self.assertIn(": Filter()", self.android)
        for shared in (JVM_ADAPTERS_MAIN, MODEL_MAIN.parent, SHARED_DOMAIN):
            for path in shared.rglob("*.kt"):
                text = read(path)
                self.assertNotIn("android.widget.Filter", text, str(path.relative_to(ROOT)))
                self.assertNotIn("performFiltering", text, str(path.relative_to(ROOT)))

    def test_a_background_collector_cannot_read_a_mutating_list(self):
        self.assertIn("@Synchronized fun getFilteredEntries(", self.entry_list)
        self.assertIn("@Synchronized fun getEntries(", self.entry_list)


if __name__ == "__main__":
    unittest.main()
