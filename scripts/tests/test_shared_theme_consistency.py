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
UI_ROOTS = ["ui-foundation/src/commonMain", "ui-foundation/src/iosMain", "ui/src",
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
        dimens = {node.attrib["name"]: (node.text or "").strip()
                  for node in ET.parse(ROOT / "app/src/main/res/values/forest_dimens.xml").getroot()}
        self.assertEqual({f"{catalogue['card']}dp", f"{catalogue['dialog']}dp"},
                         {dimens["forest_card_corner_radius"], dimens["forest_dialog_corner_radius"]})
        hand_written = source("app/src/main/res/values/dimens.xml")
        self.assertNotIn('name="forest_card_corner_radius"', hand_written)
        self.assertNotIn('name="forest_dialog_corner_radius"', hand_written)

    def test_letter_tile_palette_is_generated_once_for_compose_and_the_legacy_bitmap(self):
        catalogue = json.loads(source("shared/theme/forest.json"))["letterTileColors"]
        array = ET.parse(ROOT / "app/src/main/res/values/forest_letter_tile_colors.xml").getroot().find("array")
        self.assertEqual({"#" + value[2:] for value in catalogue},
                         {(node.text or "").strip() for node in array})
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
        # Android textAppearance styles consume only these five; the other five `typeSp` names have no Android `@dimen/` consumer.
        android_names = {"title", "navAction", "body", "subtitle", "label"}
        dimens = {node.attrib["name"]: (node.text or "").strip()
                  for node in ET.parse(ROOT / "app/src/main/res/values/forest_type.xml").getroot()}
        expected = {f"forest_text_{re.sub(r'(?<!^)(?=[A-Z])', '_', name).lower()}" for name in android_names}
        self.assertEqual(expected, set(dimens))
        for name, value in catalogue.items():
            snake = re.sub(r"(?<!^)(?=[A-Z])", "_", name).lower()
            key = f"forest_text_{snake}"
            if name in android_names:
                self.assertEqual(f"{value}sp", dimens[key])
            else:
                self.assertNotIn(key, dimens)
        # A native text appearance names the scale rather than repeating a number.
        styles = source("app/src/main/res/values/styles.xml")
        appearances = re.findall(
            r'<style name="TextAppearance\.OfflineOTP\.DarkForest\.[A-Za-z0-9]+"[^>]*>(.*?)</style>', styles, re.S)
        self.assertGreaterEqual(len(appearances), 8)
        for body in appearances:
            sizes = re.findall(r'<item name="android:textSize">(.*?)</item>', body)
            self.assertEqual(1, len(sizes), body)
            self.assertTrue(sizes[0].startswith("@dimen/forest_text_"), sizes)
        self.assertEqual([], re.findall(r'<item name="android:textSize">[0-9.]+sp</item>', styles))

    def test_every_compose_host_mounts_the_shared_theme(self):
        for path, marker in (
            ("ui/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultComposeView.kt", "ForestTheme {"),
            ("ui/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt", "ForestTheme {"),
            ("desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt", "ForestTheme {"),
        ):
            self.assertIn(marker, source(path), path)
        # A dialog host that mounts Compose without the theme is how a stray white panel appears.
        android = source("ui/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt")
        self.assertGreater(android.count("ForestTheme {"), 40)


if __name__ == "__main__":
    unittest.main()
