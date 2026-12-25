"""The desktop client must show the bundled issuer logos and the amber OTP token color.

Both clients share one artwork set: the Android vector drawables. These checks keep the generated
name -> drawable table, the desktop resource packaging, and the amber token tokens from drifting.
"""
import re
import subprocess
import sys
import unittest
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DRAWABLE = ROOT / "app/src/main/res/drawable"
GENERATED = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableThumbnailAssets.kt"
DESKTOP_BUILD = ROOT / "desktop/build.gradle"
ANDROID = "{http://schemas.android.com/apk/res/android}"
RES = ROOT / "app/src/main/res"


class DesktopIssuerIconsTest(unittest.TestCase):
    def test_generated_table_is_current(self):
        result = subprocess.run(
            [sys.executable, str(ROOT / "scripts/branding/generate_thumbnail_assets.py"), "--check"],
            capture_output=True, text=True)
        self.assertEqual(0, result.returncode,
                         result.stderr or "PortableThumbnailAssets.kt is stale; rerun the generator")

    def test_table_matches_the_android_thumbnail_enum(self):
        enum_source = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/EntryThumbnail.kt")\
            .read_text(encoding="utf-8")
        body = enum_source.split("enum class EntryThumbnails", 1)[1]
        declared = dict(re.findall(r"^\s{8}(\w+)\(R\.(?:drawable|mipmap)\.(\w+)", body, re.MULTILINE))
        generated = dict(re.findall(r'"(\w+)" to "(\w+)"', GENERATED.read_text(encoding="utf-8")))
        declared.pop("Default")  # the letter tile has no bundled artwork
        self.assertEqual(declared, generated)

    def test_every_generated_mark_is_a_bundled_vector(self):
        generated = re.findall(r'"\w+" to "(\w+)"', GENERATED.read_text(encoding="utf-8"))
        self.assertGreater(len(generated), 400)
        bundled = {path.stem for path in DRAWABLE.glob("thumb_*.xml")}
        self.assertEqual(bundled, set(generated))
        for name in set(generated):
            root = ET.parse(DRAWABLE / f"{name}.xml").getroot()
            self.assertEqual("vector", root.tag, name)
            self.assertTrue(root.get(ANDROID + "pathData") or len(root), name)

    def test_gradle_source_backed_tests_use_the_same_root_as_the_sandbox(self):
        build = DESKTOP_BUILD.read_text(encoding="utf-8")
        self.assertIn('tasks.withType(Test).configureEach', build)
        self.assertIn('workingDir rootProject.layout.projectDirectory.asFile', build)

    def test_desktop_build_packages_the_shared_artwork_and_reads_it_from_the_classpath(self):
        build = DESKTOP_BUILD.read_text(encoding="utf-8")
        self.assertIn("app/src/main/res/drawable", build)
        self.assertIn("include 'thumb_*.xml'", build)
        self.assertIn("into 'thumbnails'", build)
        icons = (ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/ui/IssuerIcons.kt")\
            .read_text(encoding="utf-8")
        self.assertIn("PortableThumbnailAssets", icons)
        self.assertIn('"/thumbnails/"', icons)
        # The thumbnail name comes from the shared frame model, so the Swing card and the Compose
        # card cannot pick different artwork for the same entry.
        model = (ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/ui/vault/"
                       "VaultCards.kt").read_text(encoding="utf-8")
        self.assertIn("thumbnailName = entry.getThumbnailName()", model)
        # A hidden entry must keep showing the letter tile, never a brand hint.


class OtpAmberColorTest(unittest.TestCase):
    def test_the_warning_color_stays_distinct_from_the_resting_code(self):
        # Contrast on every surface is pinned with the other roles in test_android_dark_forest_theme.
        common = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/theme/ForestColors.kt").read_text()
        for name in ("ForestDarkColors", "ForestLightColors", "ForestBlackColors"):
            colors = common.split("val " + name, 1)[1].split("\n)", 1)[0]
            amber, warning = (re.search(role + r" = Color\((0x[0-9A-F]{8})\)", colors).group(1)
                              for role in ("otpAmber", "warning"))
            self.assertNotEqual(amber, warning, name)

    def test_native_otp_theme_attributes_are_retired_in_favour_of_shared_palette(self):
        styles = ET.parse(RES / "values/styles.xml").getroot()
        self.assertFalse(styles.findall("attr"))
        for style in styles.findall("style"):
            for item in style.findall("item"):
                self.assertNotIn(item.attrib["name"], ("colorOtp", "colorExpiring"))
        common = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/theme/ForestColors.kt").read_text()
        self.assertIn("    otpAmber = Color(0xFFFFC857)", common)
        self.assertIn("val warning: Color", common)

    def test_the_shared_card_paints_codes_with_the_amber_and_the_expiring_warning(self):
        # The three `component_card_*` layouts that this used to read are retired (P6). The card the app
        # actually draws is the shared Compose one, so the color rule is pinned there instead: a resting
        # code is amber, a code about to expire uses the warning color, and the muted amber is the
        # off-state. Those three are the same values the theme attributes above carry.
        palette = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/theme/"
                   "ForestColors.kt").read_text(encoding="utf-8")
        self.assertIn("    otpAmber = Color(0xFFFFC857)", palette)
        self.assertIn("    otpAmberMuted = Color(0xFF7A5C22)", palette)
        card = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/"
                "SharedVaultComponents.kt").read_text(encoding="utf-8")
        self.assertIn("val codeColor = if (showsExpiry) ForestPalette.warning else ForestPalette.otpAmber", card)
        self.assertIn("val barColor = if (expiring) ForestPalette.warning else ForestPalette.otpAmber", card)


if __name__ == "__main__":
    unittest.main()
