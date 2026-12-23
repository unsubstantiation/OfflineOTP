"""Thunderbird email credential import/export must exist on Android and desktop.
"""
import unittest
from pathlib import Path
from host_sources import read_main_activity

ROOT = Path(__file__).resolve().parents[2]
DESKTOP = ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop"
APP = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp"
CORE = ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp"


class ThunderbirdSupportTest(unittest.TestCase):
    def test_core_has_thunderbird_csv_and_import(self):
        for path in ("Utilities/ThunderbirdCsv.kt", "Utilities/ThunderbirdImport.kt"):
            self.assertTrue((CORE / path).exists(), f"missing {path}")
        csv = (CORE / "Utilities/ThunderbirdCsv.kt").read_text(encoding="utf-8")
        self.assertIn("object ThunderbirdCsv", csv)
        self.assertIn("MAX_FILE_BYTES", csv)
        self.assertIn("EXPORT_COLUMNS = ThunderbirdCsvCodec.EXPORT_COLUMNS", csv)
        # The native wrapper delegates the common tokenizer and header validation.
        self.assertIn("ThunderbirdCsvCodec.parse(bytes)", csv)
        csv = (ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/ThunderbirdCsvCodec.kt").read_text()
        self.assertIn('"hostname"', csv)
        self.assertIn('"url"', csv)
        self.assertIn('"username"', csv)
        imp = (CORE / "Utilities/ThunderbirdImport.kt").read_text(encoding="utf-8")
        self.assertIn("object ThunderbirdImport", imp)
        self.assertIn("fun prepare(", imp)
        self.assertIn("fun exportCsv(", imp)
        # Thunderbird and FairEmail share EMAIL vault storage (unified)
        self.assertTrue("Entry.email" in imp or "isEmail" in imp, "ThunderbirdImport must handle EMAIL entries")
        # Sandbox must compile the new core sources
        run_sh = (ROOT / "scripts/kotlin-sandbox/run.sh").read_text(encoding="utf-8")
        self.assertIn("ThunderbirdCsv.kt", run_sh)
        self.assertIn("ThunderbirdImport.kt", run_sh)

    def test_core_thunderbird_has_tests(self):
        test = (ROOT / "jvm-adapters/src/test/kotlin/com/fairuniversal/offlineotp/Utilities/ThunderbirdCsvTest.kt").read_text(encoding="utf-8")
        self.assertIn("ThunderbirdCsv", test)
        self.assertIn("ThunderbirdImport", test)
        self.assertIn("hostname", test.lower())

    def test_android_has_thunderbird_import_export(self):
        main = read_main_activity()
        for sym in ("INTENT_MAIN_THUNDERBIRD_IMPORT", "INTENT_MAIN_THUNDERBIRD_EXPORT",
                    "chooseThunderbirdImport", "chooseThunderbirdExport",
                    "ThunderbirdImport", "thunderbird_import", "thunderbird_export"):
            self.assertIn(sym, main)
        # The add menu is gone; both tools are rows of the shared catalogue the tools bar renders.
        tools = (ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/ui/vault/"
                 "VaultTools.kt").read_text(encoding="utf-8")
        # C4: dispatch-only vocabulary; the menu rows themselves come from the shared catalogue.
        self.assertIn("IMPORT_THUNDERBIRD -> actions.onImportThunderbird", tools)
        self.assertIn("EXPORT_THUNDERBIRD -> actions.onExportThunderbird", tools)
        self.assertIn("onImportThunderbird = { chooseThunderbirdImport() }", main)
        self.assertIn("onExportThunderbird = { chooseThunderbirdExport() }", main)
        strings = (ROOT / "app/src/main/res/values/strings_main.xml").read_text(encoding="utf-8")
        for key in ("thunderbird_import", "thunderbird_export", "thunderbird_import_success",
                    "thunderbird_export_success", "thunderbird_export_warning"):
            self.assertIn(key, strings)

    def test_desktop_has_thunderbird_import_export(self):
        for path in ("control/DesktopThunderbirdImport.kt", "control/DesktopThunderbirdExport.kt"):
            self.assertTrue((DESKTOP / path).exists(), f"missing {path}")
        imp = (DESKTOP / "control/DesktopThunderbirdImport.kt").read_text(encoding="utf-8")
        self.assertIn("ThunderbirdImport.prepare", imp)
        self.assertIn("ThunderbirdCsv.MAX_FILE_BYTES", imp)
        exp = (DESKTOP / "control/DesktopThunderbirdExport.kt").read_text(encoding="utf-8")
        self.assertIn("ThunderbirdImport.exportCsv", exp)
        self.assertIn("ThunderbirdImport.isExportable", exp)
        self.assertIn("ExclusiveExportFile::writeNew", exp)
        tools = (ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultTools.kt").read_text(encoding="utf-8")
        self.assertIn("IMPORT_THUNDERBIRD", tools)
        self.assertIn("EXPORT_THUNDERBIRD", tools)
        picker = (ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/DesktopSavePicker.kt").read_text(encoding="utf-8")
        self.assertIn("openThunderbirdCsv", picker)
        self.assertIn("thunderbirdExport", picker)
        compose_main = (ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt").read_text(encoding="utf-8")
        self.assertIn("DesktopThunderbirdImport(", compose_main)
        self.assertIn("DesktopThunderbirdExport(", compose_main)
        self.assertIn("importThunderbird =", compose_main)
        self.assertIn("exportThunderbird =", compose_main)
        # The desktop's Thunderbird confirmation is the shared import surface's leaf, which draws
        # through ConfirmationSurfaceContent (Message); the multi-choice leaf is still the one picker.
        self.assertIn("ImportSurfaceContent(ImportSurface.Thunderbird(", compose_main)
        common = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/ConfirmationSurface.kt").read_text()
        self.assertIn("MultiChoiceSelectionDialog(", common)
        surface = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/ImportSurface.kt").read_text()
        self.assertIn("is ImportSurface.Thunderbird -> ConfirmationSurfaceContent(ConfirmationSurface.Message(", surface)

        ios_host = (ROOT / "ios/App/Sources/ComposeVaultHost.swift").read_text(encoding="utf-8")
        self.assertIn("SharedEmailEntryAdapter.thunderbirdExportable(", ios_host)
        self.assertIn("previewThunderbirdBackupCount(", ios_host)
        self.assertIn('"thunderbirdConfirm"', ios_host)


    def test_documentation_mentions_thunderbird(self):
        readme = (ROOT / "README.md").read_text(encoding="utf-8")
        self.assertIn("Thunderbird", readme)
        self.assertIn("Import Thunderbird", readme)


if __name__ == "__main__":
    unittest.main()
