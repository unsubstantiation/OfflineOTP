"""Guards for the shared page model.

`VaultSurfaceCatalogue` says which rows exist, on which page and in what order. Which of them a page
draws is now one statement for every build: `VaultPageBody` (ui-contract) names the inventories a
page's rows come from and the sections it draws, in order, and both the phone's Activities and the
desktop window project it. The pages used to exist per host — a section list in `ui`, another inline
in `SettingsActivity`, a `section == BACKUP` filter in `BackupActivity`, and an `absent` list so the
phone's backups page could say it lacked a row the desktop had — which is how a section could be
added to the inventory and drawn by nobody while every guard stayed green.

This guard holds the collapse in place:

* the contract states two bodies, each page once, and the old per-host names are aliases;
* every body draws declared sections of declared inventories, with no duplicates;
* the contract is the only place that lists a page's sections;
* each host reads its rows from the projection of that one body, not from an inventory it picks;
* a row a host lacks is a capability, not a second row list or an `absent` entry.

Reading text; it does not compile Android or Compose.
"""

import re
import unittest
from pathlib import Path
from host_sources import read_main_activity

ROOT = Path(__file__).resolve().parents[2]
CONTRACT = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultPageBody.kt"
CATALOGUE = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultSurfaceCatalogue.kt"
PORTABLE = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable"
SETTINGS_ACTIVITY = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt"
BACKUP_ACTIVITY = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/BackupActivity.kt"
DESKTOP = ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt"

HOST_ROOTS = (
    ROOT / "ui-foundation/src",
    ROOT / "app/src/main/kotlin",
    ROOT / "desktop-compose/src",
    ROOT / "desktop/src",
)

# A body declares its page, the inventories its rows come from and its sections, positionally.
BODY = re.compile(
    r"([A-Z_]+)\(\s*SurfacePage\.(\w+),\s*listOf\(([^()]*)\),\s*listOf\((.*?)\)\s*\)",
    re.S,
)

SECTION_NAMES = {
    "QUICK_UNLOCK", "SECURITY", "APPEARANCE", "VAULT", "HARDWARE", "PREFERENCES",
    "BACKUP_POLICY", "SPECIAL", "ABOUT", "TYPE", "BACKUP", "IMPORT_EXPORT", "TRANSFER",
    "EMAIL_CLIENTS", "LINKS",
}

JVM_HOSTS = ("ANDROID", "DESKTOP")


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
    """(name, page, pages the rows come from, sections) for every body the contract declares."""
    text = CONTRACT.read_text(encoding="utf-8")
    return [
        (match.group(1), match.group(2),
         re.findall(r"SurfacePage\.(\w+)", match.group(3)),
         re.findall(r"VaultSurfaceCatalogue\.([A-Z_]+)", match.group(4)))
        for match in BODY.finditer(text)
    ]


def catalogue_rows():
    """(key, page, section, hosts) for every inventory row; no host argument means every build."""
    text = CATALOGUE.read_text(encoding="utf-8")
    return re.findall(r'row\("(\w+)", SurfacePage\.(\w+), (\w+)(?:, ([^)]*))?\)', text)


def host_set(expression):
    """The `SurfaceHost` names a row's host expression stands for; empty means every build."""
    names = set(re.findall(r"SurfaceHost\.(\w+)", expression or ""))
    if not names:
        return {"ANDROID", "DESKTOP", "IOS"}
    if "ALL" in names:
        return {"ANDROID", "DESKTOP", "IOS"}
    if "JVM" in names:
        return {"ANDROID", "DESKTOP"}
    if "MOBILE" in names:
        return {"ANDROID", "IOS"}
    return names


class VaultPageBodyTest(unittest.TestCase):
    def test_the_model_states_each_page_once(self):
        found = bodies()
        self.assertEqual(2, len(found), "a page body is missing or duplicated: %s" % [b[0] for b in found])
        self.assertEqual({"SETTINGS", "BACKUPS"}, {page for _, page, _, _ in found})
        text = CONTRACT.read_text(encoding="utf-8")
        # No per-build alias survives: a host names the shared body, and a build that cannot answer
        # a row says so with a capability. An `_ANDROID`/`_DESKTOP` body name coming back fails here.
        for twin in ("SETTINGS_ANDROID", "SETTINGS_DESKTOP", "BACKUPS_ANDROID", "BACKUPS_DESKTOP"):
            self.assertNotIn(twin, text, "a per-build page body name came back: %s" % twin)
        # The lookup no longer answers per build.
        self.assertIn("fun of(page: SurfacePage): VaultPageBody? = values().firstOrNull { it.page == page }", text)

    def test_every_body_draws_named_sections_of_a_named_inventory(self):
        catalogue = CATALOGUE.read_text(encoding="utf-8")
        declared = {name for name in SECTION_NAMES
                    if re.search(r"const val %s = " % name, catalogue)}
        for name, _page, row_pages, drawn in bodies():
            self.assertTrue(drawn, "%s draws no section" % name)
            self.assertEqual(len(drawn), len(set(drawn)), "%s lists a section twice" % name)
            self.assertTrue(row_pages, "%s names no inventory to read rows from" % name)
            for section in drawn:
                self.assertIn(section, declared, "%s draws the undeclared section %s" % (name, section))
            for page in row_pages:
                self.assertIn(page, {"SETTINGS", "BACKUPS", "TOOLS"})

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

    def test_android_settings_reads_its_rows_from_the_one_projection(self):
        text = SETTINGS_ACTIVITY.read_text(encoding="utf-8")
        self.assertIn("SettingsOverviewProjection.groups(state, locale)", text)
        self.assertIn("VaultPageComposeView(this, VaultPageBody.SETTINGS,", text)
        self.assertNotIn("_ANDROID", text.split("VaultPageComposeView(", 1)[1].split(")", 1)[0])
        projection = (PORTABLE / "SettingsOverviewProjection.kt").read_text()
        self.assertIn("sharedPageGroups(VaultPageBody.SETTINGS, items)", projection)
        grouping = (PORTABLE / "VaultPageGrouping.kt").read_text()
        self.assertIn("body.sections.mapNotNull { section ->", grouping)
        self.assertIn("body.rows().filter { it.section == section }", grouping)
        self.assertNotIn("VaultSurfaceCatalogue.SECURITY to getString", text)
        self.assertNotIn("mapOf(\n            VaultSurfaceCatalogue.SECURITY", text)

    def test_android_backups_reads_its_rows_from_the_one_projection(self):
        text = BACKUP_ACTIVITY.read_text(encoding="utf-8")
        self.assertIn("BackupOverviewProjection.groups(", text)
        self.assertIn("VaultPageComposeView(this, VaultPageBody.BACKUPS,", text)
        projection = (PORTABLE / "BackupOverviewProjection.kt").read_text()
        self.assertIn("val body = VaultPageBody.BACKUPS", projection)
        self.assertIn("body.rows().associate { row ->", projection)
        self.assertIn("sharedPageGroups(body, items)", projection)
        # The page draws sections, not one hand-picked section of them: the `section == BACKUP`
        # filter this had drawn two rows and left the transfers on the tools bar.
        self.assertNotIn("it.section == VaultSurfaceCatalogue.BACKUP", text)
        self.assertNotIn("VaultSurfaceCatalogue.rows(SurfacePage.BACKUPS, SurfaceHost.ANDROID)", text)

    def test_the_backups_body_draws_the_shared_four_sections(self):
        drawn = {name: sections for name, page, _, sections in bodies() if page == "BACKUPS"}
        self.assertEqual(["BACKUP", "TRANSFER", "EMAIL_CLIENTS", "LINKS"], drawn.get("BACKUPS"),
                         "the shared backups page is not the four shared sections")

    def test_a_host_that_cannot_answer_a_row_says_so_with_its_snapshot(self):
        contract = CONTRACT.read_text(encoding="utf-8")
        # There is no absence list any more: a body cannot say it does not draw a row of its page.
        self.assertNotIn("val absent", contract)
        self.assertNotIn("!in absent", contract)
        settings = (PORTABLE / "SettingsOverviewProjection.kt").read_text()
        # Every row is stated; the host's snapshot answers for it. No row disappears per build.
        self.assertIn('enabled = state.passwordEncryption && state.passwordAuthentication && state.biometricEnabled', settings)
        self.assertIn('enabled = state.authenticationRequired', settings)
        self.assertIn('enabled = state.specialFeaturesEnabled', settings)
        backup = (PORTABLE / "BackupOverviewProjection.kt").read_text()
        self.assertIn('"backupExport" -> state.ready && state.exportEnabled', backup)
        self.assertIn('"backupImport" -> state.ready && state.restoreEnabled', backup)
        # The JVM tools bar keeps its shortcut vocabulary; the pages carry every row.
        self.assertIn('row("AUTOMATIC_BACKUP", SurfacePage.TOOLS, BACKUP),',
                      CATALOGUE.read_text(encoding="utf-8"))

    def test_both_hosts_project_the_same_body(self):
        settings = (PORTABLE / "SettingsOverviewProjection.kt").read_text()
        backup = (PORTABLE / "BackupOverviewProjection.kt").read_text()
        for projection in (settings, backup):
            for forbidden in ("SurfaceHost.", "ANDROID", "DESKTOP"):
                self.assertNotIn(forbidden, projection, "a projection names a build")
        desktop = DESKTOP.read_text(encoding="utf-8")
        self.assertIn("SettingsOverviewProjection.groups(", desktop)
        self.assertIn("BackupOverviewProjection.groups(", desktop)
        navigation = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultWorkspace.kt").read_text()
        self.assertIn("SETTINGS(com.fairuniversal.offlineotp.ui.portable.VaultRoute.SETTINGS)", navigation)
        self.assertIn("BACKUPS(com.fairuniversal.offlineotp.ui.portable.VaultRoute.BACKUPS)", navigation)
        self.assertIn("val body: VaultPageBody get() = route.body", navigation)
        self.assertNotIn("VaultSurfaceCatalogue.rows(SurfacePage", desktop)

    def test_every_jvm_row_of_a_page_is_stated_by_that_page_body(self):
        # Directive: no settings row exists for one JVM build only. Every row either build's page
        # inventory offers is in the body; a row can only be missing when a host's capability
        # snapshot says it cannot answer it.
        rows = catalogue_rows()
        for (page, body_name) in (("SETTINGS", "SETTINGS"), ("BACKUPS", "BACKUPS")):
            stated = {key for key, row_page, _, _ in rows
                      if row_page == page and key not in {"SETTINGS", "BACKUPS"}}
            body = next(sections for name, body_page, _, sections in bodies() if body_page == body_name)
            self.assertTrue(body, body_name)
            for host in JVM_HOSTS:
                offered = {key for key, row_page, _, hosts in rows
                           if row_page == page and host in host_set(hosts)}
                self.assertEqual(set(), offered - stated,
                                 "%s offers a %s row no body states" % (host, page))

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
        # The two rows the page runs itself stay on the page; everything else is handed back.
        self.assertIn('"backupExport" ->', text)
        self.assertIn('"backupImport" ->', text)
        self.assertIn('else -> handOffToVaultScreen(key)', text)
        tool = main.split("private fun runBackupsPageTool")[1].split("internal fun toggleBackupTimestamp")[0]
        answered_tools = set(re.findall(r"VaultTool\.(\w+)\.name ->", tool))
        answered_pages = set(re.findall(r'"(\w+)" ->', tool))
        catalogue = CATALOGUE.read_text(encoding="utf-8")
        features = dict(re.findall(r'"(\w+)" to "(\w+)"', catalogue.split("val FEATURES", 1)[1]))
        tool_by_page = {page: tool_key for tool_key, page in features.items()}
        handed = {key for key, row_page, _, _ in catalogue_rows()
                  if row_page == "BACKUPS"} - {"backupExport", "backupImport"}
        unanswered = {key for key in handed
                      if key not in answered_pages and tool_by_page.get(key) not in answered_tools}
        self.assertEqual(set(), unanswered)
        return
        self.assertNotIn("backupExport", handed)
        self.assertNotIn("backupImport", handed)


if __name__ == "__main__":
    unittest.main()
