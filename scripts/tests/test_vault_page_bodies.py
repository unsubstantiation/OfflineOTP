"""Guards for the shared page model.

`VaultSurfaceCatalogue` says which rows exist, on which page and in what order. Which of them a build's page
actually draws was stated nowhere: the desktop kept a list of section constants in `ui` and Android kept
another inline in `SettingsActivity` plus a `section == BACKUP` filter in `BackupActivity`. So a section
added to the inventory could be drawn by nobody and every guard would stay green — and the two lists already
disagreed, because the builds group the same rows differently.

`VaultPageBody` (ui-contract) is that statement now: one entry per build and page, naming the inventory page
the rows come from and the sections drawn, in order. This guard holds the hosts to it:

* the contract is the only place that lists more than one section;
* each Android page reads its sections from its body instead of a literal list;
* the shared desktop page reads the body's rows instead of the inventory's directly;
* the model still covers both builds and both pages, so a body cannot be quietly dropped.

Reading text; it does not compile Android or Compose.
"""

import re
import unittest
from pathlib import Path
from host_sources import read_main_activity

ROOT = Path(__file__).resolve().parents[2]
CONTRACT = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultPageBody.kt"
CATALOGUE = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultSurfaceCatalogue.kt"
SHARED_PAGE = ROOT / "ui/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultSecondaryScreen.kt"
SETTINGS_ACTIVITY = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt"
BACKUP_ACTIVITY = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/BackupActivity.kt"

HOST_ROOTS = (
    ROOT / "ui/src",
    ROOT / "app/src/main/kotlin",
    ROOT / "desktop-compose/src",
    ROOT / "desktop/src",
)

# A body declares host, page, the page its rows come from, its sections and (optionally) the rows it
# states it does not draw; the arguments are read positionally or by name, so re-ordering the source
# cannot silently empty this census.
BODY = re.compile(
    r"([A-Z_]+)\(\s*(?:host = )?SurfaceHost\.(\w+),\s*(?:page = )?SurfacePage\.(\w+),\s*"
    r"(?:rowsFrom = )?SurfacePage\.(\w+),\s*(?:sections = )?listOf\((.*?)\)\s*"
    r"(?:,\s*absent = listOf\((.*?)\)\s*)?\)",
    re.S,
)

# Why each stated absence is an absence. The contract holds the fact and this table holds the reason:
# ui-contract may not carry English prose (`test_contract_prose_literals.py`), and a reason is a note
# about a build rather than a word any host renders. A new absence fails until its reason is here.
ABSENCE_REASONS = {
    ("BACKUPS_ANDROID", "AUTOMATIC_BACKUP"):
        "Android schedules its automatic backups from its settings page (backup mode, folder, "
        "retention), so the desktop's automatic-backup dialog has no counterpart on the phone.",
}


SECTION_NAMES = {
    "QUICK_UNLOCK", "SECURITY", "APPEARANCE", "VAULT", "HARDWARE", "PREFERENCES",
    "BACKUP_POLICY", "SPECIAL", "ABOUT", "TYPE", "BACKUP", "IMPORT_EXPORT", "TRANSFER",
    "EMAIL_CLIENTS", "LINKS",
}


def collection_literals(text):
    """The body of every `listOf(...)` / `mapOf(...)` / `setOf(...)`, by paren depth."""
    literals = []
    for match in re.finditer(r"\b(?:listOf|mapOf|setOf|arrayListOf|mutableListOf)\(", text):
        depth = 0
        start = match.end()
        for index in range(start - 1, len(text)):
            if text[index] == "(":
                depth += 1
            elif text[index] == ")":
                depth -= 1
                if depth == 0:
                    literals.append(text[start:index])
                    break
    return literals


def bodies():
    """(name, host, page, rows-from, sections) for every body the contract declares."""
    text = CONTRACT.read_text(encoding="utf-8")
    return [
        (match.group(1), match.group(2), match.group(3), match.group(4),
         re.findall(r"VaultSurfaceCatalogue\.([A-Z_]+)", match.group(5)))
        for match in BODY.finditer(text)
    ]


def absences():
    """{name: [row key]} for every row a body states it does not draw."""
    text = CONTRACT.read_text(encoding="utf-8")
    return {
        match.group(1): re.findall(r'"(\w+)"', match.group(6) or "")
        for match in BODY.finditer(text)
    }


class VaultPageBodyTest(unittest.TestCase):
    def test_the_model_covers_both_builds_and_both_pages(self):
        found = bodies()
        self.assertEqual(4, len(found), "a page body is missing")
        self.assertEqual(
            {("ANDROID", "SETTINGS"), ("ANDROID", "BACKUPS"), ("DESKTOP", "SETTINGS"), ("DESKTOP", "BACKUPS")},
            {(host, page) for _, host, page, _, _ in found},
            "the model lost a build's page",
        )

    def test_every_body_draws_named_sections_of_a_named_page(self):
        declared = set()
        catalogue = CATALOGUE.read_text(encoding="utf-8")
        for name in SECTION_NAMES:
            if re.search(r"const val %s = " % name, catalogue):
                declared.add(name)
        for name, _host, _page, rows_from, drawn in bodies():
            self.assertTrue(drawn, "%s draws no section" % name)
            self.assertEqual(len(drawn), len(set(drawn)), "%s lists a section twice" % name)
            for section in drawn:
                self.assertIn(section, declared, "%s draws the undeclared section %s" % (name, section))
            self.assertIn(rows_from, {"SETTINGS", "BACKUPS", "TOOLS"})

    def test_the_contract_is_the_only_place_that_lists_sections(self):
        # A host may still name a section one at a time — a `when` that gives it words, or a single
        # filter — but a *list* of them is a second page model, and that is what this refuses.
        for root in HOST_ROOTS:
            for path in root.rglob("*.kt"):
                text = path.read_text(encoding="utf-8", errors="replace")
                for literal in collection_literals(text):
                    listed = len(re.findall(r"VaultSurfaceCatalogue\.(%s)\b" % "|".join(SECTION_NAMES), literal))
                    self.assertLess(
                        listed, 2,
                        "%s builds a list of sections; the page body states them" % path.name,
                    )

    def test_android_settings_reads_its_sections_from_the_body(self):
        text = SETTINGS_ACTIVITY.read_text(encoding="utf-8")
        self.assertIn("SettingsOverviewProjection.groups(state, locale)", text)
        projection = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/SettingsOverviewProjection.kt").read_text()
        self.assertIn("sharedPageGroups(VaultPageBody.SETTINGS_ANDROID, items)", projection)
        grouping = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultPageGrouping.kt").read_text()
        self.assertIn("body.sections.mapNotNull { section ->", grouping)
        self.assertIn("body.rows().filter { it.section == section }", grouping)
        self.assertNotIn("VaultSurfaceCatalogue.SECURITY to getString", text)
        self.assertNotIn("mapOf(\n            VaultSurfaceCatalogue.SECURITY", text)

    def test_android_backups_reads_its_rows_from_the_body(self):
        text = BACKUP_ACTIVITY.read_text(encoding="utf-8")
        self.assertIn("BackupOverviewProjection.groups(", text)
        projection = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/BackupOverviewProjection.kt").read_text()
        self.assertIn("val body = VaultPageBody.BACKUPS_ANDROID", projection)
        self.assertIn("val items = body.rows().associate", projection)
        self.assertIn("sharedPageGroups(body, items)", projection)
        grouping = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultPageGrouping.kt").read_text()
        self.assertIn("body.rows().filter { it.section == section }", grouping)
        self.assertIn("body.sections.mapNotNull { section ->", grouping)
        # The page draws sections, not one hand-picked section of them: the `section == BACKUP`
        # filter this had drawn two rows and left the transfers on the tools bar.
        self.assertNotIn("it.section == VaultSurfaceCatalogue.BACKUP", text)
        self.assertNotIn("VaultSurfaceCatalogue.rows(SurfacePage.BACKUPS, SurfaceHost.ANDROID)", text)

    def test_the_two_builds_draw_the_same_four_sections_of_the_backups_page(self):
        drawn = {name: drawn for name, _host, page, _rows_from, drawn in bodies() if page == "BACKUPS"}
        self.assertEqual(
            ["BACKUP", "TRANSFER", "EMAIL_CLIENTS", "LINKS"], drawn.get("BACKUPS_ANDROID"),
            "the phone's backups page is not the shared page's four sections",
        )
        self.assertEqual(drawn.get("BACKUPS_DESKTOP"), drawn.get("BACKUPS_ANDROID"))

    def test_a_body_states_the_rows_it_does_not_draw_and_why(self):
        catalogue = CATALOGUE.read_text(encoding="utf-8")
        section_of = dict(re.findall(r'row\("(\w+)", SurfacePage\.\w+, (\w+),', catalogue))
        declared = {(name, key) for name, keys in absences().items() for key in keys}
        for name, _host, _page, _rows_from, drawn in bodies():
            for key in absences().get(name, []):
                self.assertIn(key, section_of, "%s states it lacks an undeclared row %s" % (name, key))
                self.assertIn(
                    section_of[key], drawn,
                    "%s drops %s, a row of a section it does not draw anyway" % (name, key),
                )
        self.assertEqual(declared, set(ABSENCE_REASONS),
                         "an absence is stated without a recorded reason, or a reason outlived it")
        for reason in ABSENCE_REASONS.values():
            self.assertGreater(len(reason.split()), 8, "a reason that short records nothing")
        contract = CONTRACT.read_text(encoding="utf-8")
        self.assertIn("it.key !in absent", contract, "rows() ignores the absences the body states")

    def test_the_backups_page_hands_the_vault_screens_rows_back_instead_of_copying_them(self):
        text = BACKUP_ACTIVITY.read_text(encoding="utf-8")
        self.assertIn("Constants.EXTRA_BACKUP_PAGE_TOOL", text)
        self.assertIn("Constants.EXTRA_VAULT_TOOL_GENERATION", text)
        main = read_main_activity()
        self.assertIn("intent.getStringExtra(Constants.EXTRA_BACKUP_PAGE_TOOL)", main)
        self.assertIn("private fun runBackupsPageTool(", main)
        self.assertIn("if (generation != null && !VaultSession.isCurrent(generation)) return", main)
        # Every row the page hands back is answered by the vault screen, and the two the page runs
        # itself are not handed back at all.
        handed = set(re.findall(r"VaultTool\.(\w+)\.name", text.split("private val HANDED_OFF_TOOLS")[1]))
        answered = set(re.findall(r"VaultTool\.(\w+)\.name ->", main.split("private fun runBackupsPageTool")[1].split("internal fun toggleBackupTimestamp")[0]))
        self.assertTrue(handed, "the page hands back nothing and the scan is blind")
        self.assertLessEqual(
            handed, answered,
            "the page hands back a row the vault screen does not answer",
        )
        # The two encrypted-backup rows are the page's own: it runs them, it does not hand them back
        # (the vault screen answers them too, because its tools bar offers them).
        self.assertNotIn("EXPORT_ENCRYPTED", handed)
        self.assertNotIn("RESTORE_ENCRYPTED", handed)

    def test_the_shared_page_delegates_to_the_body(self):
        text = SHARED_PAGE.read_text(encoding="utf-8")
        navigation = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultWorkspace.kt").read_text()
        self.assertIn("SETTINGS(VaultPageBody.SETTINGS_DESKTOP)", navigation)
        self.assertIn("BACKUPS(VaultPageBody.BACKUPS_DESKTOP)", navigation)
        grouping = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultPageGrouping.kt").read_text(encoding="utf-8")
        self.assertIn("body.rows().filter { it.section == section }", grouping)
        self.assertIn("val sections: List<String> get() = body.sections", navigation)
        self.assertIn("sharedPageGroups(body, items)", text)
        self.assertNotIn("VaultSurfaceCatalogue.rows(SurfacePage", text)

    def test_the_body_documents_that_the_phone_is_not_part_of_it(self):
        text = CONTRACT.read_text(encoding="utf-8")
        self.assertIn("SurfaceHost.IOS", (ROOT / "ui-contract/src/commonTest/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultPageBodyTest.kt").read_text())
        self.assertIn("enum class VaultPageBody(", text)
        self.assertIn("fun rows(): List<VaultSurfaceRow>", text)
        self.assertIn("it.key !in VaultSurfaceCatalogue.NAVIGATION", text)


if __name__ == "__main__":
    unittest.main()
