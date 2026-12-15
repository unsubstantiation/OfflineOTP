"""One inventory for the settings and backups rows, and every host checked against it.

`VaultSurfaceCatalogue` (ui-contract) lists each row once, with the builds that show it. The three
builds still keep their own list-building code — Android in two activities, iOS in
`VaultSettingsSurfaces`, Android/desktop in `VaultTool` — so this guard compares those lists to the
inventory. A row added to one build and forgotten on another, a key invented outside the inventory,
or a host quietly gaining a row it cannot answer all fail here.

These checks read text; they do not run Android, iOS or desktop.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
CATALOGUE = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultSurfaceCatalogue.kt"
SURFACES = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultSettingsSurfaces.kt"
APP = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp"
SETTINGS = APP / "Activities/SettingsActivity.kt"
BACKUP = APP / "Activities/BackupActivity.kt"
TOOLS = ROOT / "ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultTools.kt"

ROW = re.compile(r'row\("([^"]+)",\s*SurfacePage\.(\w+),\s*([A-Z_]+),\s*(.+?)\)\s*,?$', re.M)


def catalogue_rows():
    text = CATALOGUE.read_text(encoding="utf-8")
    return [(match.group(1), match.group(2), match.group(3), match.group(4))
            for match in ROW.finditer(text)]


def hosts_of(expr):
    names = set(re.findall(r"SurfaceHost\.(\w+)", expr))
    if "ALL" in expr:
        names |= {"ANDROID", "DESKTOP", "IOS"}
    if "MOBILE" in expr:
        names |= {"ANDROID", "IOS"}
    if "JVM" in expr:
        names |= {"ANDROID", "DESKTOP"}
    return names


class CatalogueShapeTest(unittest.TestCase):
    def test_every_row_is_declared_once_with_a_host(self):
        rows = catalogue_rows()
        self.assertGreaterEqual(len(rows), 60, "the inventory lost rows")
        keys = [(page, key) for key, page, _, _ in rows]
        duplicates = sorted({k for k in keys if keys.count(k) > 1})
        self.assertEqual([], duplicates, "a row is declared twice")
        for key, page, section, hosts in rows:
            self.assertTrue(key.strip(), "a row has no key")
            self.assertTrue(section, (key, "has no section"))
            self.assertTrue(hosts_of(hosts), (key, "has no host"))

    def test_sections_are_declared_constants(self):
        text = CATALOGUE.read_text(encoding="utf-8")
        constants = set(re.findall(r"const val ([A-Z_]+) =", text))
        for key, page, section, _ in catalogue_rows():
            self.assertIn(section, constants, f"{key} uses an undeclared section {section}")

    def test_the_inventory_has_no_host_alias_for_an_empty_set(self):
        for key, page, _, hosts in catalogue_rows():
            self.assertTrue(hosts_of(hosts), key)
            self.assertLessEqual(hosts_of(hosts), {"ANDROID", "DESKTOP", "IOS"}, key)


class HostsMatchTheInventoryTest(unittest.TestCase):
    def setUp(self):
        self.rows = catalogue_rows()

    def keys_for(self, page, host):
        return [key for key, row_page, _, hosts in self.rows
                if row_page == page and host in hosts_of(hosts)]

    def test_ios_page_rows_are_exactly_the_ios_inventory(self):
        surfaces = SURFACES.read_text(encoding="utf-8")
        settings = surfaces.split("fun settings(", 1)[1].split("fun backups(", 1)[0]
        backups = surfaces.split("fun backups(", 1)[1].split("fun toolGroups(", 1)[0]
        for page, body in (("SETTINGS", settings), ("BACKUPS", backups)):
            emitted = re.findall(r'PortableRow\("([^"]+)"', body)
            self.assertEqual(sorted(self.keys_for(page, "IOS")), sorted(emitted),
                             f"the iOS {page.lower()} page and the inventory disagree")

    def test_android_settings_page_rows_are_exactly_the_android_inventory(self):
        settings = SETTINGS.read_text(encoding="utf-8")
        self.assertIn("SettingsOverviewProjection.groups(state, locale)", settings)
        overview = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/SettingsOverviewProjection.kt").read_text()
        emitted = set(re.findall(r'PortableToolItem\("(\w+)"', overview)) | {"autoLock"}
        self.assertEqual(set(self.keys_for("SETTINGS", "ANDROID")), emitted,
                         "the Android settings page and the inventory disagree")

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
            self.assertEqual({"ANDROID", "IOS"}, hosts_of(next(
                hosts for k, _, _, hosts in self.rows if k == key)), key)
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
        self.assertIn("BooleanSettingsKind.fromRoute(key)", handler)
        self.assertIn("ChoiceSettingsKind.fromRoute(key)", handler)
        # Rows whose route resolves through the shared boolean/choice schemas are handled by
        # those shared forms; the `when` block below them names only the remaining routes.
        handled = set(re.findall(r'"(\w+)"\s*->', handler))
        contract = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable"
        boolean = (contract / "BooleanSettingsFlow.kt").read_text(encoding="utf-8")
        handled.update(re.findall(r'\w+\("(\w+)", BooleanSettingsText\.', boolean))
        choice = (contract / "ChoiceSettingsFlow.kt").read_text(encoding="utf-8")
        block = choice.split("fun fromRoute(route: String): ChoiceSettingsKind?", 1)[1]
        handled.update(re.findall(r'"(\w+)" ->', block))
        self.assertEqual(set(self.keys_for("SETTINGS", "ANDROID")) - handled, set(),
                         "an Android settings row has no handler")

    def test_android_backups_page_rows_are_exactly_the_android_inventory(self):
        backup = BACKUP.read_text(encoding="utf-8")
        self.assertIn("BackupOverviewProjection.groups(", backup)
        projection = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/BackupOverviewProjection.kt").read_text()
        self.assertIn("val body = VaultPageBody.BACKUPS_ANDROID", projection)
        self.assertIn("val items = body.rows().associate", projection)
        self.assertIn("sharedPageGroups(body, items)", projection)
        # BACKUPS_ANDROID reads TOOLS/ANDROID, not the iOS-only BACKUPS inventory.
        # Compare the real rows and pin each label's enum resolution, rather than comparing
        # two empty sets of Android BACKUPS literals in a host that emits none.
        body = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultPageBody.kt").read_text()
        self.assertIn("BACKUPS_ANDROID", body)
        tool_enum = TOOLS.read_text().split("enum class VaultTool", 1)[1].split("enum class Group", 1)[0]
        tool_keys = set(re.findall(r"\b([A-Z][A-Z_]+)\(", tool_enum))
        android_backups = {key for key, page, section, hosts in self.rows
                           if page == "TOOLS" and "ANDROID" in hosts_of(hosts)
                           and section in {"BACKUP", "TRANSFER", "EMAIL_CLIENTS", "LINKS"}}
        self.assertGreaterEqual(len(android_backups), 10)
        self.assertLessEqual(android_backups, tool_keys)
        self.assertIn("val tool = VaultTool.valueOf(key)", backup)

    def test_android_backups_dispatch_answers_every_inventory_row(self):
        backup = BACKUP.read_text(encoding="utf-8")
        handler = backup.split("private fun dispatchBackupOverviewAction", 1)[1].split(
            "private fun ", 1)[0]
        handled = set(re.findall(r'"([\w:]+)"\s*->', handler))
        self.assertEqual(set(self.keys_for("BACKUPS", "ANDROID")) - handled, set(),
                         "an Android backups row has no handler")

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
        host_page = (ROOT / "ui/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultSecondaryScreen.kt").read_text()
        self.assertIn("sharedPageGroups(", host_page)
        self.assertNotIn("it.key !in VaultSurfaceCatalogue.NAVIGATION", host_page)

    def test_the_tools_vocabulary_is_inside_the_inventory(self):
        enum = TOOLS.read_text(encoding="utf-8").split("enum class VaultTool", 1)[1].split("enum class Group", 1)[0]
        names = set(re.findall(r"\b([A-Z][A-Z_]+)\(", enum))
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



# The shared settings rows Android still does not draw, and the reason it does not. The desktop's
# settings page draws fifteen rows; the phone draws eleven of the same features under the same keys after
# adopting the vault and preferences sections. What is left is a row per reason, not a row per accident —
# a new one fails `test_the_phone_draws_every_shared_settings_row_or_states_the_gap` until it is either
# drawn or written down here.
# The tools-vocabulary rows declared for the desktop alone. The Android tools bar draws the same
# enumeration but never offers these rows: the phone draws both features from its settings page
# instead (`appearance` and `language`, under the same keys every other build uses, backed by the
# portable `ui_theme` pair and the shared `pref_lang` override), which is exactly why they are
# DESKTOP-only here rather than JVM rows.
DESKTOP_ONLY_TOOLS = {"APPEARANCE", "LANGUAGE"}


SETTINGS_GAPS = {
    "CHANGE_PASSWORD":
        "the phone changes the vault password from its Authentication dialog, which is one row "
        "(`authentication`) that also carries the biometric and encryption choices.",
    "APPEARANCE":
        "the phone keeps its own theme rows; the shared appearance switch writes the portable "
        "`ui_theme` pair, which cannot stand for `pref_theme_mode`/`pref_theme`/`pref_theme_black_auto` "
        "— the phone's storage stays its own by recorded decision (docs/settings-feature-parity-2026-11-20.md, `theme`).",
    "HIDE_ISSUER":
        "the phone has no hide-issuer dialog of its own: the switch is in the card-layout dialog it "
        "opens from the vault section, so a row for it would open the same window twice.",
    "ABOUT":
        "the phone draws About as a page over the vault, from the vault screen's top bar; "
        "SettingsActivity is a separate activity with no route into that frame.",
}


def features_to_shared():
    """`FEATURES`: the desktop's tool key to the key the shared pages use for the same feature."""
    return dict(re.findall(r'"([A-Z_]+)" to "(\w+)"', CATALOGUE.read_text(encoding="utf-8")))


def page_body_sections(name):
    """The section constants one `VaultPageBody` entry draws, in order."""
    body = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/"
            "VaultPageBody.kt").read_text(encoding="utf-8")
    entry = body.split("    %s(" % name, 1)[1].split("\n    ),", 1)[0]
    return re.findall(r"VaultSurfaceCatalogue\.([A-Z_]+)", entry)


class ThePhoneDrawsTheSharedSettingsRowsTest(unittest.TestCase):
    """
    The same settings, in the same sections, under the same keys, on both builds.

    Android's settings page built its own rows for card layout, the search fields, the storage location
    and the two preferences transfers (as `display`, `search`, `storage`, `exportPreferences`,
    `importPreferences`) while every other build drew the shared ones — so one setting lived in the
    appearance section here, the vault section there, and the two pages could not be compared at all.
    They are the shared rows now. This guard keeps the mapping closed in both directions: every row the
    desktop's settings page draws is drawn by the phone too, or is a recorded gap.
    """

    def setUp(self):
        self.rows = catalogue_rows()
        self.features = features_to_shared()
        self.android = {key for key, page, _, hosts in self.rows
                        if page == "SETTINGS" and "ANDROID" in hosts_of(hosts)}

    def test_the_phone_draws_every_shared_settings_row_or_states_the_gap(self):
        desktop_sections = page_body_sections("SETTINGS_DESKTOP")
        self.assertGreaterEqual(len(desktop_sections), 4, "the desktop page states no sections")
        # The desktop's about section also holds the two navigation rows (`SETTINGS`, `BACKUPS`), which
        # open a page rather than draw a setting; a page never draws a way into itself.
        navigation = {"SETTINGS", "BACKUPS"}
        shared_rows = [key for key, page, section, hosts in self.rows
                       if page == "TOOLS" and section in desktop_sections
                       and "DESKTOP" in hosts_of(hosts) and key not in navigation]
        self.assertGreaterEqual(len(shared_rows), 12, "the desktop page census is blind")
        missing = set()
        for key in shared_rows:
            shared = self.features.get(key)
            if shared is None:
                missing.add(key)
            elif shared not in self.android:
                missing.add(key)
        self.assertEqual(set(SETTINGS_GAPS), missing,
                         "a shared settings row is neither drawn on the phone nor a recorded gap")

    def test_a_gap_records_which_row_it_is_and_why(self):
        for key, reason in SETTINGS_GAPS.items():
            self.assertGreater(len(reason.split()), 8, "%s: the reason records nothing" % key)
            self.assertNotIn(self.features.get(key), self.android,
                             "%s is recorded as a gap and drawn anyway" % key)

    def test_the_phone_and_the_desktop_share_the_vault_and_preferences_sections(self):
        shared = {"VAULT", "PREFERENCES"}
        for name in ("SETTINGS_ANDROID", "SETTINGS_DESKTOP"):
            drawn = set(page_body_sections(name))
            self.assertTrue(shared <= drawn, "%s does not draw the shared sections" % name)
        # And the phone's copies of those rows are the shared keys, not keys of its own. The phone's
        # own theme rows (`themeMode`/`blackAuto`/`theme`) stay beside them by recorded decision —
        # the shared appearance switch cannot write the phone's storage.
        vault = {key for key, page, section, hosts in self.rows
                 if page == "SETTINGS" and section == "VAULT" and "ANDROID" in hosts_of(hosts)}
        self.assertEqual({"cardLayout", "searchIncludes", "storageLocation"}, vault)
        preferences = {key for key, page, section, hosts in self.rows
                       if page == "SETTINGS" and section == "PREFERENCES" and "ANDROID" in hosts_of(hosts)}
        self.assertEqual({"prefsExport", "prefsImport", "language", "themeMode", "blackAuto", "theme"}, preferences)

    def test_no_row_is_one_feature_under_two_keys(self):
        # The five keys the phone used to draw beside the shared ones are gone from the inventory.
        retired = {"display", "search", "storage", "exportPreferences", "importPreferences"}
        keys = {key for key, _, _, _ in self.rows}
        self.assertEqual(set(), retired & keys, "a retired duplicate key is back in the inventory")
        self.assertEqual(set(), retired & self.android)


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
        bodies = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/"
                  "VaultPageBody.kt").read_text(encoding="utf-8")
        for name, page in (("SETTINGS_DESKTOP", "SETTINGS"), ("BACKUPS_DESKTOP", "BACKUPS")):
            block = bodies.split(name + "(", 1)[1].split("listOf(", 1)[1].split(")", 1)[0]
            drawn = re.findall(r"VaultSurfaceCatalogue\.([A-Z_]+)", block)
            shared = []
            for key in self.order(page, "IOS"):
                section = self.section_of(page, key)
                if section not in shared:
                    shared.append(section)
            # Every section the body draws is a shared section, in the shared order, and holds a row
            # this build can answer (a section drawn empty would be a heading with nothing under it).
            self.assertTrue(set(drawn) <= set(shared), (name, drawn, shared))
            self.assertEqual([section for section in shared if section in drawn], drawn, name)
            answerable = {self.section_of("TOOLS", key) for key in self.order("TOOLS", "DESKTOP")}
            self.assertEqual(set(), set(drawn) - answerable, name)


if __name__ == "__main__":
    unittest.main()
