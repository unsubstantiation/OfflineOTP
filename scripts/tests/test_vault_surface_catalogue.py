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
        overview = settings.split("private fun publishSettingsOverview", 1)[1].split(
            "private fun dispatchSettingsOverviewAction", 1)[0]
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
        handled = set(re.findall(r'"(\w+)"\s*->', handler))
        self.assertEqual(set(self.keys_for("SETTINGS", "ANDROID")) - handled, set(),
                         "an Android settings row has no handler")

    def test_android_backups_page_rows_are_exactly_the_android_inventory(self):
        backup = BACKUP.read_text(encoding="utf-8")
        page = backup.split("private fun publishBackupOverview()", 1)[1].split(
            "private fun dispatchBackupOverviewAction", 1)[0]
        # Literal keys, plus the format row, whose key is built from the backup type.
        emitted = {key for key in re.findall(r'PortableToolItem\(key = "([^"]+)"', page) if not key.endswith(":")}
        if '"format:" + type.name' in page:
            emitted |= {key for key in self.keys_for("BACKUPS", "ANDROID") if key.startswith("format:")}
        self.assertEqual(set(self.keys_for("BACKUPS", "ANDROID")), emitted,
                         "the Android backups page and the inventory disagree")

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
        host_page = (ROOT / "ui/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultSecondaryScreen.kt").read_text()
        self.assertIn("page.body.rows()", host_page)

    def test_the_tools_vocabulary_is_inside_the_inventory(self):
        enum = TOOLS.read_text(encoding="utf-8").split("enum class VaultTool", 1)[1].split("enum class Group", 1)[0]
        names = set(re.findall(r"\b([A-Z][A-Z_]+)\(", enum))
        self.assertGreaterEqual(len(names), 25)
        declared = set(self.keys_for("TOOLS", "DESKTOP"))
        self.assertEqual(set(), names - declared, "a tool exists outside the inventory")
        # Android's tools bar draws the same enumeration; the three hardware rows have no Android
        # path yet, which the reachability guard pins as a known gap.
        android = set(self.keys_for("TOOLS", "ANDROID"))
        self.assertEqual(set(), names - android)


if __name__ == "__main__":
    unittest.main()
