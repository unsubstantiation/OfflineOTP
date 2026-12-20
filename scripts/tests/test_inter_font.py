"""Inter is the app's only typeface, in every build, from one master.

The master is `assets/fonts/inter/InterVariable.ttf` (Inter 4.1, SIL OFL 1.1, no Reserved Font
Name declared). Every shipped font file is an instance instantiated from that master by
`scripts/branding/instantiate-inter.py` — nothing here is hand-drawn, re-exported or fetched at
build time.
"""
import hashlib
import re
import unittest
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
MASTER = ROOT / "assets/fonts/inter/InterVariable.ttf"
# Pin of the official Inter v4.1 master (rsms/inter tag v4.1, docs/font-files/InterVariable.ttf).
MASTER_SHA256 = "4989b125924991b90d05b2d16e0e388c48f7d5bb8b30539bbf9c755278d0ccaf"
WEIGHTS = ("regular", "medium", "semibold", "bold")
TARGETS = (
    ROOT / "ui-foundation/src/commonMain/composeResources/font",
    ROOT / "app/src/main/res/font",
)


class InterFontTest(unittest.TestCase):
    def test_master_is_inter_41_and_license_is_ofl(self):
        self.assertTrue(MASTER.is_file())
        digest = hashlib.sha256(MASTER.read_bytes()).hexdigest()
        self.assertEqual(MASTER_SHA256, digest)
        license_text = (ROOT / "assets/fonts/inter/OFL.txt").read_text(encoding="utf-8")
        self.assertIn("SIL Open Font License", license_text)
        self.assertIn("The Inter Project Authors", license_text)
        self.assertNotIn("with Reserved Font Name", license_text)

    def test_every_build_target_ships_the_same_static_instances(self):
        per_weight = []
        for weight in WEIGHTS:
            payloads = []
            for target in TARGETS:
                path = target / f"inter_{weight}.ttf"
                self.assertTrue(path.is_file(), f"missing {path}")
                data = path.read_bytes()
                self.assertEqual(b"\x00\x01\x00\x00", data[:4], f"{path} is not a TTF")
                self.assertGreater(len(data), 100_000)
                payloads.append(data)
            self.assertEqual(payloads[0], payloads[1], f"inter_{weight}.ttf differs across targets")
            per_weight.append(weight)

    def test_ofl_license_text_ships_with_every_distribution(self):
        canonical = (ROOT / "assets/fonts/inter/OFL.txt").read_bytes()
        for target in (ROOT / "ui-foundation/src/commonMain/composeResources/files/ofl_inter.txt",
                       ROOT / "app/src/main/res/raw/ofl_inter.txt"):
            self.assertTrue(target.is_file(), f"missing {target}")
            self.assertEqual(canonical, target.read_bytes(),
                             f"{target} drifted from the canonical OFL.txt")

    def test_android_about_page_lists_the_bundled_typeface(self):
        source = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/AboutPageHost.kt").read_text(encoding="utf-8")
        # The shared catalog states the notice once; the host reads it on both paths.
        self.assertIn("import com.fairuniversal.offlineotp.ui.vault.AboutLibraries", source)
        self.assertIn("parseLibraryNotices(it.readText().ifBlank { \"{}\" }) + AboutLibraries.interFont", source)
        self.assertIn('"Please consult the source distribution for this build."), AboutLibraries.interFont)', source)
        generated = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/AboutLibraries.kt").read_text(encoding="utf-8")
        self.assertIn("val interFont", generated)
        self.assertIn("SIL Open Font License 1.1", generated)

    def test_ios_bundle_ships_the_compose_resources_tree(self):
        # The static-XCFramework app gets no resource sync from the compose plugin, so the bundle
        # carries a folder reference (`type: folder` in ios/project.yml) at exactly the path the
        # iOS reader resolves: compose-resources/composeResources/<packageOfResClass>/.
        tree = (ROOT / "ios/App/ComposeResources/compose-resources/composeResources"
                "/com.fairuniversal.offlineotp.ui.theme.generated")
        for weight in WEIGHTS:
            copied = tree / "font" / f"inter_{weight}.ttf"
            source = TARGETS[0] / f"inter_{weight}.ttf"
            self.assertTrue(copied.is_file(), f"missing {copied}")
            self.assertEqual(source.read_bytes(), copied.read_bytes())
        self.assertEqual((ROOT / "ui-foundation/src/commonMain/composeResources/files/ofl_inter.txt").read_bytes(),
                         (tree / "files/ofl_inter.txt").read_bytes())
        project_yml = (ROOT / "ios/project.yml").read_text(encoding="utf-8")
        self.assertIn("path: App/ComposeResources/compose-resources", project_yml)
        self.assertIn("type: folder", project_yml)

    def test_android_font_family_binds_the_four_weights(self):
        root = ET.parse(ROOT / "app/src/main/res/font/inter_family.xml").getroot()
        entries = root.findall("font")
        self.assertEqual([400, 500, 600, 700],
                         [int(e.attrib["{http://schemas.android.com/apk/res/android}fontWeight"]) for e in entries])
        for entry in entries:
            self.assertEqual("normal", entry.attrib["{http://schemas.android.com/apk/res/android}fontStyle"])

    def test_android_system_prompt_font_remains_but_application_type_styles_are_removed(self):
        styles = (ROOT / "app/src/main/res/values/styles.xml").read_text(encoding="utf-8")
        blocks = dict(re.findall(r'<style name="([^\"]+)"[^>]*>(.*?)</style>', styles, re.S))
        self.assertIn('@font/inter_family', blocks["Theme.OfflineOTP.DarkForest"])
        for retired in ("TextAppearance.OfflineOTP", "Widget.OfflineOTP", "ShapeAppearance.OfflineOTP"):
            self.assertNotIn(retired, styles)
        self.assertEqual(1, styles.count('@font/inter_family'))
        self.assertNotIn('android:textSize', styles)

    def test_compose_theme_imports_generated_font_accessors(self):
        # The generated font accessors are extension properties on `Res.font` in the generated
        # package; importing `Res` alone does not bring them into scope. CI fails with
        # "Unresolved reference 'inter_regular'" (and friends) when these imports are missing.
        theme = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/theme/ForestTheme.kt").read_text(encoding="utf-8")
        for face in ("inter_regular", "inter_medium", "inter_semibold", "inter_bold"):
            with self.subTest(face=face):
                self.assertIn(f"import com.fairuniversal.offlineotp.ui.theme.generated.{face}", theme)

    def test_theme_never_constructs_an_empty_font_family(self):
        # Real Compose rejects FontFamily() during file-class initialization, before the
        # composable can load Inter. The old sandbox stub incorrectly accepted it.
        theme = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/theme/ForestTheme.kt").read_text(encoding="utf-8")
        self.assertNotRegex(theme, r"FontFamily\(\s*\)")
        self.assertIn("checkNotNull(interFamily)", theme)
        self.assertIn("FontFamily(regular, medium, semibold, bold)", theme)
        root = theme.split("fun ForestTheme(", 1)[1]
        self.assertLess(root.index("rememberInterTypeface()"), root.index("typography = forestTypography"))

    def test_compose_theme_sets_inter_on_every_type_style(self):
        theme = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/theme/ForestTheme.kt").read_text(encoding="utf-8")
        self.assertIn("Font(Res.font.inter_regular, weight = FontWeight.Normal)", theme)
        self.assertIn("Font(Res.font.inter_medium, weight = FontWeight.Medium)", theme)
        self.assertIn("Font(Res.font.inter_semibold, weight = FontWeight.SemiBold)", theme)
        self.assertIn("Font(Res.font.inter_bold, weight = FontWeight.Bold)", theme)
        self.assertEqual(10, theme.count("fontFamily = Inter"))
        self.assertNotIn("FontFamily.Monospace", theme)
        self.assertEqual(3, theme.count('fontFeatureSettings = "tnum"'))

    def test_no_production_code_names_another_font_family(self):
        roots = ("app/src/main", "ui-foundation/src", "ui/src", "jvm-adapters/src",
                 "ui-contract/src", "desktop-compose/src", "desktop/src")
        offenders = []
        for name in roots:
            for path in (ROOT / name).rglob("*.kt"):
                text = path.read_text(encoding="utf-8")
                for banned in ("FontFamily.Monospace", "FontFamily.Serif", "FontFamily.SansSerif",
                               "FontFamily.Default", "Typeface.DEFAULT", "createFromAsset"):
                    if banned in text:
                        offenders.append(f"{path.relative_to(ROOT)}: {banned}")
        self.assertEqual([], offenders)


if __name__ == "__main__":
    unittest.main()
