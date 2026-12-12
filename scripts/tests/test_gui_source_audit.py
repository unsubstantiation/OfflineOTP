"""Census reproducibility/coverage guards; not a liveness or GUI certification test."""
import importlib.util
import json
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
spec = importlib.util.spec_from_file_location("gui_audit", ROOT / "scripts/audit_gui_sources.py")
audit = importlib.util.module_from_spec(spec)
spec.loader.exec_module(audit)


class GuiSourceAuditTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.inventory = audit.collect()
        cls.sources = {r["path"]: r for r in cls.inventory["sources"]}

    def test_inventory_is_current_and_deterministic(self):
        saved = (ROOT / "docs/gui-source-inventory.json").read_text(encoding="utf-8")
        self.assertEqual(saved, json.dumps(self.inventory, ensure_ascii=False, indent=2) + "\n")
        self.assertEqual(self.inventory, audit.collect())

    def test_all_scoped_production_sources_included_without_tests(self):
        expected = set()
        for directory in ROOT.glob("*/src/*"):
            if directory.name in {"main", "fdroid", "play"} or directory.name.endswith("Main"):
                expected.update(p.relative_to(ROOT).as_posix() for p in directory.rglob("*")
                                if p.is_file() and p.suffix in {".kt", ".java", ".swift"})
        for directory in (ROOT / "ios/App/Sources", ROOT / "ios/Sources"):
            expected.update(p.relative_to(ROOT).as_posix() for p in directory.rglob("*")
                            if p.is_file() and p.suffix in {".kt", ".java", ".swift"})
        self.assertEqual(expected, set(self.sources))
        self.assertGreater(len(expected), 600)
        self.assertFalse(any("/src/androidTest/" in p or "/src/commonTest/" in p for p in expected))

    def test_native_toast_rendering_cannot_return(self):
        signals = [(path, signal) for path, entry in self.sources.items() for signal in entry["signals"]
                   if signal["name"] == "Toast.makeText"]
        # Entire production source coverage is asserted separately; zero is now the ratchet.
        self.assertEqual([], signals, "app-owned feedback must not regress to native Toast rendering")

    def test_platform_composables_are_visible_and_retired_grid_is_removed(self):
        for suffix in ("SharedPortableSurface.kt", "VaultScreen.kt",
                       "ComposeMain.kt", "ComposeDialogViews.kt"):
            entries = [v for k, v in self.sources.items() if k.endswith('/' + suffix)]
            self.assertTrue(entries, suffix)
            self.assertTrue(any(e["composables"] for e in entries), suffix)
        scanner = next(v for k, v in self.sources.items() if k.endswith('/ScannerControlsViewController.kt'))
        # Inline ComposeUIViewController content need not declare an @Composable function.
        self.assertTrue(any(s['name'] == 'SharedScannerControls' for s in scanner['signals']))
        self.assertFalse(any(s['name'] == 'Row' for s in scanner['signals']))
        self.assertFalse(any(p.endswith('/ThumbnailSelectionAdapter.kt') for p in self.sources))

    def test_manifest_resources_and_font_staging_are_in_scope(self):
        self.assertEqual(9, len(self.inventory["android_activities"]))
        self.assertEqual([], self.inventory["android_layout_files"])
        self.assertEqual(12, len(self.inventory["android_styles"]))
        self.assertEqual(4, len(self.inventory["fonts"]))
        for font in self.inventory["fonts"]:
            self.assertEqual(2, len(font["copies"]))
            self.assertTrue(all(c["identical"] for c in font["copies"]))
        inputs = {r["path"] for r in self.inventory["resource_and_build_inputs"]}
        for path in ("ios/project.yml", "app/src/main/AndroidManifest.xml", "app/src/main/res/xml/preferences.xml",
                     "assets/fonts/inter/InterVariable.ttf", "desktop-compose/build.gradle"):
            self.assertIn(path, inputs)

    def test_lexical_removal_preserves_line_numbers_and_ignores_literals(self):
        text = '// Toast.makeText()\nval x = "Text()"\n/* Row() */\nToast.makeText(ctx)'
        stripped = audit.strip_noncode(text)
        self.assertEqual(len(text), len(stripped))
        self.assertEqual(text.count('\n'), stripped.count('\n'))
        self.assertEqual(['Toast.makeText'], [m[1] for m in audit.CALL.finditer(stripped)])

    def test_report_records_boundaries_and_all_findings(self):
        report = (ROOT / "docs/gui-audit.md").read_text()
        for finding in range(1, 9):
            self.assertIn(f'### G{finding} —', report)
        self.assertIn('not implementation of all findings', report)
        self.assertIn('filtered visible cards', report)
        self.assertIn('third-party camera UI', report)
        self.assertIn('source-level counterexample', report)


if __name__ == '__main__':
    unittest.main()
