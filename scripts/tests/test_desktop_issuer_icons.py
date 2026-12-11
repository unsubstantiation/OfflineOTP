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


def palette():
    root = ET.parse(RES / "values/colors.xml").getroot()
    return {node.attrib["name"]: (node.text or "").strip() for node in root.findall("color")}


def color(value):
    if re.fullmatch(r"#[0-9a-fA-F]{6}", value):
        return value
    name = value.removeprefix("@color/")
    assert name in palette(), name
    return palette()[name]


def contrast(foreground, background):
    def luminance(hex_value):
        channels = [int(hex_value[index:index + 2], 16) / 255 for index in (1, 3, 5)]
        linear = [v / 12.92 if v <= 0.04045 else ((v + 0.055) / 1.055) ** 2.4 for v in channels]
        return sum(value * weight for value, weight in zip(linear, (0.2126, 0.7152, 0.0722)))

    low, high = sorted((luminance(color(foreground)), luminance(color(background))))
    return (high + 0.05) / (low + 0.05)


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
        model = (ROOT / "ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/"
                       "VaultCards.kt").read_text(encoding="utf-8")
        self.assertIn("thumbnailName = entry.getThumbnailName()", model)
        # A hidden entry must keep showing the letter tile, never a brand hint.


class OtpAmberColorTest(unittest.TestCase):
    def test_amber_token_exists_and_is_readable_on_every_forest_surface(self):
        self.assertEqual("#FFC857", color("forest_otp_amber"))
        # #263F30 is `surfaceVariant` itself; the forest_surface_variant Android alias restated it and is gone.
        for surface in ("forest_background", "forest_background_deep", "forest_surface",
                        "forest_surface_elevated", "#263F30", "forest_appbar"):
            with self.subTest(surface=surface):
                self.assertGreaterEqual(contrast("forest_otp_amber", surface), 4.5)
        # The warning color stays distinct from the resting token color.
        self.assertNotEqual(color("forest_otp_amber"), color("expiring_red_dark"))

    def test_theme_attribute_is_defined_wherever_the_expiring_color_is(self):
        styles = ET.parse(RES / "values/styles.xml").getroot()
        definitions = {}
        for style in styles.findall("style"):
            items = {(item.attrib["name"]): (item.text or "").strip() for item in style.findall("item")}
            definitions[style.attrib["name"]] = items
        carriers = [name for name, items in definitions.items() if "colorExpiring" in items]
        self.assertTrue(carriers)
        for name in carriers:
            self.assertEqual("@color/forest_otp_amber", definitions[name].get("colorOtp"), name)
        attr_names = {attr.attrib["name"] for attr in styles.findall("attr")}
        self.assertIn("colorOtp", attr_names)

    def test_the_shared_card_paints_codes_with_the_amber_and_the_expiring_warning(self):
        # The three `component_card_*` layouts that this used to read are retired (P6). The card the app
        # actually draws is the shared Compose one, so the color rule is pinned there instead: a resting
        # code is amber, a code about to expire uses the warning color, and the muted amber is the
        # off-state. Those three are the same values the theme attributes above carry.
        palette = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/theme/"
                   "ForestPalette.kt").read_text(encoding="utf-8")
        self.assertIn("val otpAmber = Color(0xFFFFC857)", palette)
        self.assertIn("val otpAmberMuted = Color(0xFF7A5C22)", palette)
        card = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/"
                "SharedVaultComponents.kt").read_text(encoding="utf-8")
        self.assertIn("val codeColor = if (showsExpiry) ForestPalette.warning else ForestPalette.otpAmber", card)
        self.assertIn("val barColor = if (expiring) ForestPalette.warning else ForestPalette.otpAmber", card)


if __name__ == "__main__":
    unittest.main()
