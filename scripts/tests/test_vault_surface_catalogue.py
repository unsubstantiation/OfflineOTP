"""One inventory for the settings and backups rows, and every host checked against it.

`VaultSurfaceCatalogue` (ui-contract) lists each row of each page once, for every build: one row
set, drawn the same way everywhere; a host that cannot answer a row says so through its snapshot
or its dispatch, never with a different page. The builds still keep their own list-building code —
Android and desktop draw the shared Compose page (their rows come from the shared projections),
iOS draws its SwiftUI overlays (`VaultSettingsSurfaces`) and the JVM tools bar in Android/desktop
(`VaultTool`) — so this guard compares those lists to the inventory. A key invented outside the
inventory, a page drawn with a row the inventory lacks, or a row the phone draws that the shared
page cannot state all fail here.

These checks read text; they do not run Android, iOS or desktop.
"""
import re
import unittest
from pathlib import Path

from host_sources import ios_settings_rows, ios_unavailable_settings_rows

ROOT = Path(__file__).resolve().parents[2]
CATALOGUE = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultSurfaceCatalogue.kt"
SURFACES = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultSettingsSurfaces.kt"
APP = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp"
SETTINGS = APP / "Activities/SettingsActivity.kt"
BACKUP = APP / "Activities/BackupActivity.kt"
TOOLS = ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultTools.kt"

ROW = re.compile(r'row\("([^"]+)",\s*SurfacePage\.(\w+),\s*([A-Z_]+)(?:,\s*(.+?))?\)\s*,?$', re.M)


def catalogue_rows():
    text = CATALOGUE.read_text(encoding="utf-8")
    return [(match.group(1), match.group(2), match.group(3), match.group(4))
            for match in ROW.finditer(text)]


def hosts_of(expr):
    """A row with no host argument is drawn by every build; the collapse keeps no host gates."""
    names = set(re.findall(r"SurfaceHost\.(\w+)", expr or ""))
    if "ALL" in (expr or ""):
        names |= {"ANDROID", "DESKTOP", "IOS"}
    if "MOBILE" in (expr or ""):
        names |= {"ANDROID", "IOS"}
    if "JVM" in (expr or ""):
        names |= {"ANDROID", "DESKTOP"}
    return names if names else {"ANDROID", "DESKTOP", "IOS"}


class CatalogueShapeTest(unittest.TestCase):
    def test_every_row_is_declared_once(self):
        rows = catalogue_rows()
        self.assertGreaterEqual(len(rows), 60, "the inventory lost rows")
        keys = [(page, key) for key, page, _, _ in rows]
        duplicates = sorted({k for k in keys if keys.count(k) > 1})
        self.assertEqual([], duplicates, "a row is declared twice")
        for key, page, section, hosts in rows:
            self.assertTrue(key.strip(), "a row has no key")
            self.assertTrue(section, (key, "has no section"))
            self.assertIsNone(hosts, f"{key} gained a host gate; one row set every build draws is the model")

    def test_sections_are_declared_constants(self):
        text = CATALOGUE.read_text(encoding="utf-8")
        constants = set(re.findall(r"const val ([A-Z_]+) =", text))
        for key, page, section, _ in catalogue_rows():
            self.assertIn(section, constants, f"{key} uses an undeclared section {section}")

    def test_the_tools_vocabulary_is_upper_snake_and_the_pages_lower_camel(self):
        for key, page, _, _ in catalogue_rows():
            if page == "TOOLS":
                self.assertRegex(key, r"^[A-Z][A-Z_]*$", key)
            else:
                self.assertRegex(key, r"^[a-z][A-Za-z0-9]*$", key)


class HostsMatchTheInventoryTest(unittest.TestCase):
    def setUp(self):
        self.rows = catalogue_rows()

    def keys_for(self, page, host):
        return [key for key, row_page, _, hosts in self.rows
                if row_page == page and host in hosts_of(hosts)]

    def test_the_ios_surfaces_emit_only_inventory_rows(self):
        # The phone draws its SwiftUI overlays from these rows; the rows are the inventory's.
        surfaces = SURFACES.read_text(encoding="utf-8")
        settings = surfaces.split("fun settings(", 1)[1].split("fun backups(", 1)[0]
        backups = surfaces.split("fun backups(", 1)[1].split("fun toolGroups(", 1)[0]
        # The settings page is the shared projection, the one Android and the desktop draw, so it
        # spells no row of its own. The host only names the rows it cannot act on yet.
        self.assertIn("SettingsOverviewProjection.groups(", settings)
        self.assertNotIn('PortableRow("', settings)
        page_keys = set(self.keys_for("SETTINGS", "IOS"))
        self.assertLessEqual(ios_unavailable_settings_rows(), page_keys, "the host names a row that does not exist")
        offered = ios_settings_rows()
        self.assertLessEqual(offered, page_keys, "the iOS settings surface invents a row")
        # The rows the phone has always drawn stay live.
        for key in ("biometricUnlock", "autoLock", "passwordChange", "cardLayout", "hideIssuer",
                    "storageLocation", "hardwareOath", "hardwareSeedCopy", "hardwareEnroll",
                    "hardwareRemove", "prefsExport", "prefsImport", "appearance", "about"):
            self.assertIn(key, offered)
        # The backups overlay is the shared projection too: it states the whole inventory page.
        self.assertIn("BackupOverviewProjection.groups(", backups)
        projection = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/BackupOverviewProjection.kt").read_text()
        emitted_backups = re.findall(r'item\("(\w+)"', projection)
        # The backups overlay draws the whole inventory page.
        self.assertEqual(sorted(self.keys_for("BACKUPS", "IOS")), sorted(emitted_backups),
                         "the iOS backups overlay and the inventory disagree")

    def test_android_settings_page_rows_are_exactly_the_android_inventory(self):
        settings = SETTINGS.read_text(encoding="utf-8")
        self.assertIn("SettingsOverviewProjection.groups(snapshot, locale, words)", settings)
        overview = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/SettingsOverviewProjection.kt").read_text()
        # The projection states the whole shared page; a host's capability snapshot removes rows at
        # render time. So the inventory is a subset of what the projection can emit, and a row the
        # phone offers that the projection cannot draw is the failure.
        emitted = set(re.findall(r'item\("(\w+)"', overview))
        self.assertEqual(set(self.keys_for("SETTINGS", "ANDROID")), emitted,
                         "the shared settings projection and the inventory disagree")

    def test_the_hardware_rows_are_one_vocabulary_on_phone_and_tablet(self):
        """
        The phone reached the hardware page only from its tools bar, so its settings page had no
        hardware rows at all while the tablet's had four. The rows are shared keys now, and both
        builds answer them with the hardware page's own commands rather than with an invented one.
        """
        hardware = [key for key, page, _, hosts in self.rows
                    if key.startswith("hardware") and page == "SETTINGS"]
        self.assertEqual(["hardwareOath", "hardwareSeedCopy", "hardwareEnroll", "hardwareRemove"],
                         hardware)
        for key in hardware:
            section = next(section for k, page, section, _ in self.rows
                           if k == key and page == "SETTINGS")
            self.assertEqual("HARDWARE", section, key)
            hosts = next(hosts for k, page, _, hosts in self.rows
                         if k == key and page == "SETTINGS")
            self.assertIsNone(hosts, "%s gained a host gate" % key)
        settings = SETTINGS.read_text(encoding="utf-8")
        handler = settings.split("private fun dispatchSettingsOverviewAction", 1)[1].split(
            "private fun showSharedCardDisplay", 1)[0]
        for key, action in (("hardwareOath", "LIST"), ("hardwareSeedCopy", "COPY"),
                            ("hardwareEnroll", "ENROLL"), ("hardwareRemove", "REMOVE")):
            self.assertIn(f'"{key}" -> openHardwarePage(HardwarePageAction.{action})', handler, key)
        page = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/"
                "HardwareKeyActivity.kt").read_text(encoding="utf-8")
        # The commands exist on the page the activity draws; the settings page does not invent one.
        for action in ("LIST", "COPY", "ENROLL", "REMOVE"):
            self.assertIn(f"HardwarePageAction.{action}", page, action)
        # A row that opens another screen carries no state, so it needs no session snapshot here.
        launcher = settings.split("private fun openHardwarePage(", 1)[1].split("}", 1)[0]
        self.assertIn("Constants.EXTRA_HARDWARE_PAGE_ACTION", launcher)
        self.assertNotIn("VaultSession.getKey()", launcher)

    def test_android_settings_dispatch_answers_every_inventory_row(self):
        settings = SETTINGS.read_text(encoding="utf-8")
        handler = settings.split("private fun dispatchSettingsOverviewAction", 1)[1].split(
            "private fun showSharedCardDisplay", 1)[0]
        # Rows the shared dialogs own are answered by `showSettingsFlow`, which builds the
        # dialog through the one route table (`dialogFor`) rather than naming kinds here.
        self.assertIn("if (showSettingsFlow(key)) return", handler)
        surface = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SettingsFlowSurface.kt").read_text(encoding="utf-8")
        self.assertIn("BooleanSettingsKind.fromRoute(key)", surface)
        self.assertIn("ChoiceSettingsKind.fromRoute(key)", surface)
        # Rows whose route resolves through the shared boolean/choice schemas are handled by
        # those shared forms; the `when` block below them names only the remaining routes.
        handled = {key for keys in re.findall(r'((?:"\w+",?\s*)+)->', handler) for key in re.findall(r'\w+', keys)}
        contract = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable"
        boolean = (contract / "BooleanSettingsFlow.kt").read_text(encoding="utf-8")
        handled.update(re.findall(r'\w+\("(\w+)", BooleanSettingsText\.', boolean))
        choice = (contract / "ChoiceSettingsFlow.kt").read_text(encoding="utf-8")
        block = choice.split("fun fromRoute(route: String): ChoiceSettingsKind?", 1)[1]
        handled.update(re.findall(r'"(\w+)" ->', block))
        handled.update(re.findall(r'"(\w+)" -> SettingsFlowDialog', surface))
        # The informational rows are not actions: the projection draws them non-interactive.
        unhandled = set(self.keys_for("SETTINGS", "ANDROID")) - {"info", "info2"} - handled
        self.assertEqual(set(), unhandled, "an Android settings row has no handler")

    def test_android_backups_page_rows_are_exactly_the_android_inventory(self):
        backup = BACKUP.read_text(encoding="utf-8")
        self.assertIn("BackupOverviewProjection.groups(", backup)
        projection = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/BackupOverviewProjection.kt").read_text()
        self.assertIn("sharedPageGroups(VaultPageBody.BACKUPS, items)", projection)
        # The one shared body reads the BACKUPS inventory, on every build.
        page_body = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultPageBody.kt").read_text()
        self.assertIn("BACKUPS(\n        SurfacePage.BACKUPS,", page_body,
                      "the shared backups body is missing")
        self.assertNotIn("BACKUPS_ANDROID", page_body)
        # The tools bar and the enum keep the same upper-case vocabulary, and the bar is drawn by
        # both JVM hosts from the shared enumeration.
        tool_enum = TOOLS.read_text().split("enum class VaultTool", 1)[1].split(";", 1)[0]
        tool_keys = set(re.findall(r"\b([A-Z][A-Z_]{2,})\b", tool_enum))
        declared = {key for key, page, _, _ in self.rows if page == "TOOLS"}
        self.assertEqual(declared, tool_keys)
        # The phone hands the page's rows back to the vault screen by page key; the words resolve
        # through the shared catalogue's row labels, never through a second list (DV-08/C4).
        self.assertIn("appendDateTime = (settings ?: Settings(this)).getIsAppendingDateTimeToBackups()", backup)
        self.assertNotIn("VaultTool.label", backup)

    def test_android_backups_dispatch_answers_every_inventory_row(self):
        backup = BACKUP.read_text(encoding="utf-8")
        handler = backup.split("private fun dispatchBackupOverviewAction", 1)[1].split(
            "private fun ", 1)[0]
        # The two rows the page runs itself are answered locally; every other row is handed back
        # to the vault screen, which is where their flows live — one dispatch shape, no row dropped.
        handled = set(re.findall(r'"([\w:]+)"\s*->', handler))
        self.assertIn("backupExport", handled)
        self.assertIn("backupImport", handled)
        self.assertIn("else -> handOffToVaultScreen(key)", handler)

    def test_navigation_rows_are_in_the_inventory_and_no_page_draws_them(self):
        text = CATALOGUE.read_text(encoding="utf-8")
        declared = set(re.findall(r'val NAVIGATION: Set<String> = setOf\(([^)]*)\)', text)[0].split(","))
        declared = {name.strip().strip('"') for name in declared if name.strip()}
        keys = {key for key, _, _, _ in self.rows}
        self.assertEqual(set(), declared - keys, "a navigation row is not in the inventory")
        # A page that drew them would offer a way into itself. The exclusion lives in the page model
        # both pages read, so no host can draw a way into itself by writing its own filter.
        page = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultPageBody.kt").read_text()
        self.assertIn("it.key !in VaultSurfaceCatalogue.NAVIGATION", page)
        # Both Compose pages group through the shared rule, which iterates body.rows() — the filter
        # with the exclusion — rather than writing their own.
        grouping = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultPageGrouping.kt").read_text()
        self.assertIn("body.rows()", grouping)
        portable = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable"
        for name in ("SettingsOverviewProjection.kt", "BackupOverviewProjection.kt"):
            projection = (portable / name).read_text()
            self.assertIn("sharedPageGroups(", projection)
            self.assertNotIn("it.key !in VaultSurfaceCatalogue.NAVIGATION", projection)

    def test_the_tools_vocabulary_is_inside_the_inventory(self):
        enum = TOOLS.read_text(encoding="utf-8").split("enum class VaultTool", 1)[1].split(";", 1)[0]
        names = set(re.findall(r"\b([A-Z][A-Z_]{2,})\b", enum))
        self.assertGreaterEqual(len(names), 25)
        declared = set(self.keys_for("TOOLS", "DESKTOP"))
        self.assertEqual(set(), names - declared, "a tool exists outside the inventory")
        # Android's tools bar draws the same enumeration, filtered by the callbacks it supplies, so
        # every tool must be in the Android inventory too — except the rows recorded DESKTOP-only.
        android = set(self.keys_for("TOOLS", "ANDROID"))
        self.assertEqual(set(), names - android - DESKTOP_ONLY_TOOLS,
                         "a tool exists outside the Android inventory and is not a recorded desktop-only row")
        # A desktop-only row that exists in the enum is still declared for the host that draws it.
        self.assertLessEqual(DESKTOP_ONLY_TOOLS, declared)
        for key in DESKTOP_ONLY_TOOLS:
            self.assertNotIn(key, android,
                             "%s is recorded desktop-only but the Android inventory declares it" % key)



# The tools-vocabulary rows declared for the desktop alone. Empty since the GUI unification:
# `appearance` and `language` are JVM rows now — the phone draws both from its tools bar (the shared
# appearance switch over its own theme storage, and the shared language choice), so every tool in
# the enumeration is declared for the Android inventory too. The set stays as the recorded place a
# future desktop-only row would be named, so it cannot join quietly.
DESKTOP_ONLY_TOOLS = set()


def features_to_shared():
    """`FEATURES`: the desktop's tool key to the key the shared pages use for the same feature."""
    return dict(re.findall(r'"([A-Z_]+)" to "(\w+)"', CATALOGUE.read_text(encoding="utf-8")))


BODY_ENTRY = re.compile(
    r"([A-Z_]+)\(\s*SurfacePage\.(\w+),\s*listOf\(([^()]*)\),\s*listOf\((.*?)\)\s*\)",
    re.S,
)


def page_body_sections(name):
    """The section constants one `VaultPageBody` entry draws, in order."""
    body = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/"
            "VaultPageBody.kt").read_text(encoding="utf-8")
    for match in BODY_ENTRY.finditer(body):
        if match.group(2) == name:
            return re.findall(r"VaultSurfaceCatalogue\.([A-Z_]+)", match.group(4))
    raise AssertionError("no page body for %s" % name)


def page_body_row_pages(name):
    """The inventory pages one `VaultPageBody` entry reads its rows from, in order."""
    body = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/"
            "VaultPageBody.kt").read_text(encoding="utf-8")
    for match in BODY_ENTRY.finditer(body):
        if match.group(2) == name:
            return re.findall(r"SurfacePage\.(\w+)", match.group(3))
    raise AssertionError("no page body for %s" % name)


class OneRowSetTest(unittest.TestCase):
    """
    One settings page and one backups page, for every build.

    The pages used to be stated per host, so a row could exist on one build only, the two orders
    could disagree, and a row the phone could not draw was listed as absent. The row set is one
    statement now (`VaultPageBody`), and what a host does not answer is a *capability* its snapshot
    omits — which removes the row at render time without touching the page.
    """

    def setUp(self):
        self.rows = catalogue_rows()
        self.features = features_to_shared()

    def test_every_jvm_row_of_a_page_is_in_that_page_body(self):
        for page in ("SETTINGS", "BACKUPS"):
            stated = {key for key, row_page, _, _ in self.rows
                      if row_page == page and key not in {"SETTINGS", "BACKUPS"}}
            self.assertTrue(stated, page)
            sections = set(page_body_sections(page))
            for key, row_page, section, hosts in self.rows:
                if row_page != page or key in {"SETTINGS", "BACKUPS"}:
                    continue
                if hosts_of(hosts) & {"ANDROID", "DESKTOP"}:
                    self.assertIn(section, sections,
                                  "%s offers %s in a section the page body does not draw" % (page, key))

    def test_the_page_is_one_vocabulary(self):
        # The settings page keys a feature once (`cardLayout`); the tools bar's `CARD_LAYOUT` stays on
        # the bar. Stating both would draw one setting twice, which is the bug this collapse fixed.
        page_body = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/"
                     "VaultPageBody.kt").read_text(encoding="utf-8")
        self.assertIn("listOf(SurfacePage.SETTINGS)", page_body,
                      "the settings page reads more than one inventory and can draw a feature twice")
        self.assertIn("listOf(SurfacePage.BACKUPS)", page_body,
                      "the backups page reads the shared backups inventory")
        for tool, shared in self.features.items():
            if tool in {"EXPORT_ENCRYPTED", "RESTORE_ENCRYPTED", "AUTOMATIC_BACKUP", "BACKUP_TIMESTAMP"}:
                continue
            self.assertNotEqual(tool, shared)
        # And no host invents a subtraction of its own: the rows are stated once, in the projection.
        settings = SETTINGS.read_text(encoding="utf-8")
        self.assertNotIn("SettingsCapability.settingsPage()", settings,
                         "the phone states a capability gap as a row list again")
        projection = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/"
                    "offlineotp/ui/portable/SettingsOverviewProjection.kt").read_text(encoding="utf-8")
        self.assertIn("sharedPageGroups(VaultPageBody.SETTINGS, items)", projection)

    def test_no_row_is_one_feature_under_two_keys(self):
        # The five keys the phone used to draw beside the shared ones are gone from the inventory.
        retired = {"display", "search", "storage", "exportPreferences", "importPreferences"}
        keys = {key for key, _, _, _ in self.rows}
        self.assertEqual(set(), retired & keys, "a retired duplicate key is back in the inventory")
        android = {key for key, page, _, hosts in self.rows
                   if page == "SETTINGS" and "ANDROID" in hosts_of(hosts)}
        self.assertEqual(set(), retired & android)


class SameOrderOnEveryBuildTest(unittest.TestCase):
    """
    The same page, in the same order and under the same headings, whichever build draws it.

    The desktop reaches the settings and backups operations through its own vocabulary
    (`VaultTool`'s upper-case keys) while every other build uses the lower-case keys of the shared
    pages. Keeping both keys is deliberate; keeping them apart was not. Three things had drifted:

    * the desktop's settings page read `CHANGE_PASSWORD, AUTO_LOCK`, `STORAGE_LOCATION, CARD_LAYOUT,
      SEARCH_FIELDS` and `ENROLL, REMOVE, COPY, OATH`, where every other build read
      `autoLock, passwordChange`, `cardLayout, searchIncludes, …, storageLocation` and
      `oath, copy, enroll, remove` — the same rows, three different orders in one page;
    * the desktop's backups page put the email exports and the SSHBoss import under one "import and
      export" heading, a section no other build has, and drew three sections where every other build
      draws four;
    * the inventory itself filed the iPhone's email-client and SSHBoss rows under that same heading,
      so the inventory and the page it describes disagreed about the page's own sections.

    `VaultSurfaceCatalogue.FEATURES` names each pair and the rows are now ordered together, so this
    guard can state the rule instead of a list: within a page, the desktop's rows in their own
    vocabulary appear in the same order — and under the same heading — as the shared page's rows for
    the same features. A row moved on one build only fails here.
    """

    def setUp(self):
        self.text = CATALOGUE.read_text(encoding="utf-8")
        self.rows = catalogue_rows()
        self.features = dict(re.findall(r'"([A-Z_]+)" to "([\w:]+)"', self.text))

    def order(self, page, host):
        return [key for key, row_page, _, hosts in self.rows
                if row_page == page and host in hosts_of(hosts)]

    def section_of(self, page, key):
        return next(section for k, row_page, section, _ in self.rows
                    if k == key and row_page == page)

    def page_of(self, key):
        for page in ("SETTINGS", "BACKUPS"):
            if key in self.order(page, "IOS") or key in self.order(page, "ANDROID"):
                return page
        raise AssertionError("%s is not drawn by any page" % key)

    def test_every_pair_names_two_rows(self):
        self.assertGreaterEqual(len(self.features), 20, "the feature map lost entries")
        drawn_by_any_page = (self.order("SETTINGS", "IOS") + self.order("BACKUPS", "IOS")
                             + self.order("SETTINGS", "ANDROID") + self.order("BACKUPS", "ANDROID"))
        for tool, shared in self.features.items():
            self.assertIn(tool, self.order("TOOLS", "DESKTOP"), tool)
            self.assertIn(shared, drawn_by_any_page, shared)

    def test_the_desktop_rows_keep_the_shared_heading(self):
        for tool, shared in self.features.items():
            self.assertEqual(self.section_of(self.page_of(shared), shared),
                             self.section_of("TOOLS", tool),
                             f"{tool} sits under a different heading than {shared}")

    def test_the_desktop_rows_keep_the_shared_order(self):
        for page in ("SETTINGS", "BACKUPS"):
            shared = self.order(page, "IOS")
            desktop = [self.features[key] for key in self.order("TOOLS", "DESKTOP")
                       if key in self.features and self.features[key] in shared]
            self.assertGreaterEqual(len(desktop), 4, page)
            # A subsequence: the shared page has rows the desktop cannot answer, and those are
            # dropped rather than drawn disabled.
            position = 0
            for key in desktop:
                self.assertIn(key, shared[position:], f"{key} moved on the desktop's {page.lower()} page")
                position = shared.index(key, position) + 1

    def test_the_page_bodies_draw_the_shared_sections_in_order(self):
        # A body's section list is the page's own decision (security first, about last), but every
        # section it names holds a row this build can answer, it names each one once, and the rows
        # inside it keep catalogue order — the Kotlin guard compares that part against `rows()`.
        for page in ("SETTINGS", "BACKUPS"):
            drawn = page_body_sections(page)
            self.assertEqual(len(drawn), len(set(drawn)), page)
            answerable = {section for key, row_page, section, hosts in self.rows
                          if row_page == page and hosts_of(hosts) & {"ANDROID", "DESKTOP"}
                          and key not in {"SETTINGS", "BACKUPS"}}
            self.assertEqual(set(), answerable - set(drawn),
                             "%s names no section for a row a JVM build answers: %s"
                             % (page, sorted(answerable - set(drawn))))
            named = {section for key, row_page, section, _ in self.rows
                     if row_page == page and key not in {"SETTINGS", "BACKUPS"}}
            self.assertEqual(set(), set(drawn) - named, "%s names a section with no row" % page)
        self.assertEqual(["BACKUP", "TRANSFER", "EMAIL_CLIENTS", "LINKS"], page_body_sections("BACKUPS"))

if __name__ == "__main__":
    unittest.main()
