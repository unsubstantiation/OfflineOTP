"""Guards that keep one theme behind every UI element, on every host.

The colour catalogue is generated; the type scale and corner scale are written once in the shared
theme module. These checks fail when a component starts choosing its own colour, size or radius,
which is how the same app ends up with three dialog widths and two greens.
"""
import json
import re
import unittest
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
THEME = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/theme"
UI_ROOTS = ["ui-foundation/src/commonMain", "ui-foundation/src/iosMain",
            "desktop-compose/src/main", "app/src/main"]


def source(path):
    return (ROOT / path).read_text()


def kotlin_ui_files():
    for root in UI_ROOTS:
        yield from (ROOT / root).rglob("*.kt")


class SharedThemeConsistencyTest(unittest.TestCase):
    def test_colours_are_chosen_only_in_the_generated_palette(self):
        offenders = []
        generated = {"ForestPalette.kt", "ForestLightPalette.kt", "ForestBlackPalette.kt"}
        for path in kotlin_ui_files():
            if path.name in generated and path.parent == THEME:
                continue
            for number, line in enumerate(path.read_text().splitlines(), 1):
                if "Color(0x" in line:
                    offenders.append(f"{path.relative_to(ROOT)}:{number}")
        # A QR code is scanned, not styled: its white field and black modules are the payload's
        # contrast, and they are the only literals allowed outside the palette.
        qr = [entry for entry in offenders if "ui/vault/QrCodeDialog.kt" in entry]
        self.assertEqual(3, len(qr), offenders)
        self.assertEqual([], [entry for entry in offenders if entry not in qr])
        scan = source("ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/QrCodeDialog.kt")
        self.assertEqual({"Color(0xFFFFFFFF)", "Color(0xFF000000)"},
                         set(re.findall(r"Color\(0x[0-9A-F]+\)", scan)))

    def test_type_and_corner_sizes_are_chosen_only_in_the_theme(self):
        sizes = []
        for path in kotlin_ui_files():
            if path.parent == THEME:
                continue
            for number, line in enumerate(path.read_text().splitlines(), 1):
                if re.search(r"fontSize\s*=|RoundedCornerShape\(", line):
                    sizes.append(f"{path.relative_to(ROOT)}:{number}")
        # A card's label size is a user preference (Settings → label size), and one artwork carries
        # its own corner radius with the entry. Everything else is the theme's.
        allowed = ("ui/vault/SharedVaultComponents.kt", "ui/vault/SharedVectorArtwork.kt")
        self.assertEqual([], [entry for entry in sizes if not any(name in entry for name in allowed)], sizes)

    def test_material_roles_are_filled_so_no_baseline_colour_survives(self):
        theme = source("ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/theme/ForestTheme.kt")
        roles = re.findall(r"^\s{4}([A-Za-z]+) = ForestPalette\.", theme, re.M)
        required = {
            "primary", "onPrimary", "primaryContainer", "onPrimaryContainer", "inversePrimary",
            "secondary", "onSecondary", "secondaryContainer", "onSecondaryContainer",
            "tertiary", "onTertiary", "tertiaryContainer", "onTertiaryContainer",
            "background", "onBackground", "surface", "onSurface", "surfaceVariant",
            "onSurfaceVariant", "surfaceTint", "inverseSurface", "inverseOnSurface",
            "error", "onError", "outline", "outlineVariant", "scrim", "surfaceBright",
            "surfaceDim", "surfaceContainer", "surfaceContainerHigh", "surfaceContainerHighest",
            "surfaceContainerLow", "surfaceContainerLowest",
        }
        self.assertEqual(set(), required - set(roles), "a Material colour role keeps its baseline value")

    def test_theme_provides_the_text_defaults_material_and_bare_text_read(self):
        theme = source("ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/theme/ForestTheme.kt")
        for marker in ("MaterialTheme(colorScheme = scheme", "typography = forestTypography",
                       "shapes = forestShapes", "LocalTextStyle provides ForestType.body",
                       "LocalContentColor provides scheme.onBackground",
                       "LocalTextSelectionColors provides forestSelectionColorsFor("):
            self.assertIn(marker, theme)
        # Material's roles map onto the app's named styles rather than repeating their numbers.
        for role, style in (("bodyLarge", "ForestType.body"), ("headlineSmall", "ForestType.title"),
                            ("labelLarge", "ForestType.navAction"), ("labelMedium", "ForestType.label"),
                            ("bodySmall", "ForestType.subtitle")):
            self.assertIn(f"{role} = {style}", theme)
        # And no component re-derives a Material default behind the theme's back.
        for path in kotlin_ui_files():
            if path.parent == THEME:
                continue
            text = path.read_text()
            self.assertNotIn("MaterialTheme.typography", text, path)
            self.assertNotIn("MaterialTheme.shapes", text, path)

    def test_corner_scale_is_generated_once_for_compose_and_the_xml_themes(self):
        catalogue = json.loads(source("shared/theme/forest.json"))["radiiDp"]
        shape = source("ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/theme/ForestShape.kt")
        for name, value in catalogue.items():
            self.assertIn(f"const val {name}Dp = {value}", shape)
            self.assertIn(f"val {name} = RoundedCornerShape({name}Dp.dp)", shape)
        self.assertFalse((ROOT / "app/src/main/res/values/forest_dimens.xml").exists())
        self.assertNotIn("ShapeAppearance.OfflineOTP", source("app/src/main/res/values/styles.xml"))

    def test_letter_tile_palette_is_generated_only_for_common_compose(self):
        catalogue = json.loads(source("shared/theme/forest.json"))["letterTileColors"]
        self.assertFalse((ROOT / "app/src/main/res/values/forest_letter_tile_colors.xml").exists())
        self.assertFalse((ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/LetterBitmap.kt").exists())
        palette = source("ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/theme/ForestPalette.kt")
        for value in catalogue:
            self.assertIn(f"Color(0x{value})", palette)
        settings = source("app/src/main/res/values/settings.xml")
        self.assertNotIn('name="letter_tile_colors"', settings)

    def test_type_scale_is_generated_once_for_compose_and_the_xml_text_appearances(self):
        catalogue = json.loads(source("shared/theme/forest.json"))["typeSp"]
        scale = source("ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/theme/ForestTypeScale.kt")
        for name, value in catalogue.items():
            self.assertIn(f"const val {name} = {value}", scale)
        theme = source("ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/theme/ForestTheme.kt")
        for name in catalogue:
            self.assertIn(f"ForestTypeScale.{name}.sp", theme)
        self.assertFalse((ROOT / "app/src/main/res/values/forest_type.xml").exists())
        styles = source("app/src/main/res/values/styles.xml")
        self.assertNotIn("TextAppearance.OfflineOTP", styles)
        self.assertNotIn('name="android:textSize"', styles)
        generator = source("scripts/generate-theme.py")
        self.assertNotIn("forest_type.xml", generator)

    def test_every_compose_host_mounts_the_shared_theme(self):
        for path, marker in (
            ("ui-foundation/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultView.kt", "OfflineOtpWorkspace("),
            ("ui-foundation/src/iosMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PortableVaultViewController.kt", "OfflineOtpWorkspace("),
            ("ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultWorkspace.kt", "ForestTheme {"),
            ("ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt", "ForestTheme {"),
            ("desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt", "ForestTheme {"),
        ):
            self.assertIn(marker, source(path), path)
        # A dialog host that mounts Compose without the theme is how a stray white panel appears.
        android = source("ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt")
        self.assertGreater(android.count("ForestTheme {"), 40)


if __name__ == "__main__":
    unittest.main()
