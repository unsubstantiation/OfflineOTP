"""Static guards for Android's Dark Forest surfaces and legible foreground colors.

The framework's AlertDialog does not use AppCompat's drawable tint manager, so a
colorBackgroundFloating override alone does not tint AppCompat's white dialog drawable. These
checks complement (but do not replace) the device rendering tests.
"""
import re
import unittest
import xml.etree.ElementTree as ET
from pathlib import Path
from host_sources import read_main_activity

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "app/src/main/res"
ANDROID = "{http://schemas.android.com/apk/res/android}"
APP = "{http://schemas.android.com/apk/res-auto}"


def styles(path):
    root = ET.parse(path).getroot()
    return {
        style.attrib["name"]: (
            style.get("parent"),
            {item.attrib["name"]: (item.text or "").strip() for item in style.findall("item")},
        )
        for style in root.findall("style")
    }


def inherited_item(all_styles, name, key):
    seen = set()
    while name in all_styles:
        if name in seen:
            raise AssertionError(f"cyclic style inheritance at {name}")
        seen.add(name)
        parent, items = all_styles[name]
        if key in items:
            return items[key]
        name = parent
    raise AssertionError(f"{key} is not defined by an app style in {seen}")


def palette():
    return {item.attrib["name"]: (item.text or "").strip()
            for item in ET.parse(RES / "values/colors.xml").getroot().findall("color")}


def color(name):
    if re.fullmatch(r"#[0-9a-fA-F]{6}", name):
        return tuple(int(name[index:index + 2], 16) / 255 for index in (1, 3, 5))
    colors = palette()
    seen = set()
    while name.startswith("@color/"):
        name = name.removeprefix("@color/")
    while True:
        if name in seen:
            raise AssertionError(f"cyclic color alias at {name}")
        seen.add(name)
        value = colors[name]
        if not value.startswith("@color/"):
            break
        name = value.removeprefix("@color/")
    assert re.fullmatch(r"#[0-9a-fA-F]{6}", value), (name, value)
    return tuple(int(value[index:index + 2], 16) / 255 for index in (1, 3, 5))


def contrast(foreground, background):
    def luminance(rgb):
        linear = [v / 12.92 if v <= 0.04045 else ((v + 0.055) / 1.055) ** 2.4 for v in rgb]
        return sum(value * weight for value, weight in zip(linear, (0.2126, 0.7152, 0.0722)))
    low, high = sorted((luminance(color(foreground)), luminance(color(background))))
    return (high + 0.05) / (low + 0.05)


class AndroidDarkForestThemeTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.default = styles(RES / "values/styles.xml")

    def test_framework_appcompat_and_legacy_hooks_are_window_only(self):
        self.assertEqual("Theme.AppCompat.NoActionBar", self.default["Theme.OfflineOTP.DarkForest"][0])
        for name in ("AppTheme.NoActionBar", "AppTheme.Dark.NoActionBar", "Theme.Intro.Solid"):
            self.assertEqual("@color/forest_background", inherited_item(self.default, name, "android:windowBackground"))
            self.assertEqual("false", inherited_item(self.default, name, "android:windowLightNavigationBar"))
        self.assertEqual("false", inherited_item(self.default, "Theme.Intro.Solid", "android:windowIsTranslucent"))
        for retired in ("DialogTheme", "CardViewStyle", "Theme.OfflineOTP.DarkForest.Dialog"):
            self.assertNotIn(retired, self.default)
        for retired in ("forest_dialog_background.xml", "forest_popup_background.xml"):
            self.assertFalse((RES / "drawable" / retired).exists())

    def test_the_light_and_black_windows_match_the_page_they_surround(self):
        """The window shows behind the system bars; a dark strip above a light page is two themes."""
        light = "AppTheme.Light.NoActionBar"
        self.assertEqual("@color/forest_light_background", inherited_item(self.default, light, "android:windowBackground"))
        for flag in ("android:windowLightStatusBar", "android:windowLightNavigationBar"):
            self.assertEqual("true", inherited_item(self.default, light, flag))
            self.assertEqual("false", inherited_item(self.default, "AppTheme.Black.NoActionBar", flag))
        self.assertEqual("@color/forest_black_background",
                         inherited_item(self.default, "AppTheme.Black.NoActionBar", "android:windowBackground"))
        for background in ("forest_light_background", "forest_light_surface_elevated", "forest_light_appbar"):
            for foreground in ("forest_light_text_primary", "forest_light_text_secondary", "forest_light_text_hint",
                               "forest_light_accent"):
                self.assertGreaterEqual(contrast(foreground, background), 4.5, (foreground, background))

    def test_dialog_popup_and_intro_controls_are_not_native_widget_styles(self):
        self.assertEqual(15, len(self.default))
        for name, (parent, items) in self.default.items():
            self.assertFalse(name.startswith(("Widget.", "TextAppearance.", "ShapeAppearance.", "ThemeOverlay.")), name)
            for key in items:
                self.assertNotIn("Style", key, (name, key))
                self.assertNotIn("textAppearance", key, (name, key))
                self.assertNotIn(key, ("alertDialogTheme", "android:alertDialogTheme", "dialogTheme", "android:dialogTheme", "android:textSize"))
        self.assertEqual("@font/inter_family", inherited_item(self.default, "AppTheme.NoActionBar", "android:fontFamily"))
        for name in ("forest_type.xml", "forest_dimens.xml"):
            self.assertFalse((RES / "values" / name).exists())

    def test_retired_native_widget_libraries_have_no_direct_dependency_or_application_consumer(self):
        build = (ROOT / "app/build.gradle").read_text()
        for dependency in ("androidx.cardview:cardview", "com.google.android.material:material"):
            self.assertNotIn(dependency, build)
        for root in (ROOT / "app/src/main", ROOT / "ui-foundation/src"):
            for path in root.rglob("*.kt"):
                source = path.read_text()
                self.assertNotIn("import com.google.android.material.", source, str(path))
                self.assertNotIn("import androidx.cardview.", source, str(path))

    def test_enabled_disabled_and_hint_text_contrast_on_forest_surfaces(self):
        for selector, enabled in (("forest_text_primary_selector", "forest_text_primary"),
                                  ("forest_text_secondary_selector", "forest_text_secondary")):
            items = ET.parse(RES / "color" / f"{selector}.xml").getroot().findall("item")
            self.assertEqual("false", items[0].get(ANDROID + "state_enabled"))
            self.assertEqual("@color/forest_text_hint", items[0].get(ANDROID + "color"))
            self.assertEqual("@color/" + enabled, items[1].get(ANDROID + "color"))
        # #263F30 is `surfaceVariant` itself; the forest_surface_variant Android alias restated it and is gone.
        for background in ("forest_background", "forest_surface_elevated", "#263F30"):
            for foreground in ("forest_text_primary", "forest_text_secondary", "forest_text_hint",
                               "colorAccent"):
                with self.subTest(foreground=foreground, background=background):
                    self.assertGreaterEqual(contrast(foreground, background), 4.5)
        self.assertEqual("@color/forest_text_primary_selector",
                         inherited_item(self.default, "Theme.OfflineOTP.DarkForest", "android:textColorPrimary"))
        # The app-bar overlay uses light text, so the wrapper and toolbar needed its dark surface.
        # No layout has an app bar any more: the shared top bar paints `ForestPalette.appBar`, and the
        # activity root that used to wrap every secondary page in a hidden `AppBarLayout` is gone.
        for layout in sorted((RES / "layout").glob("*.xml")):
            root = ET.parse(layout).getroot()
            self.assertIsNone(root.find(".//com.google.android.material.appbar.AppBarLayout"), layout.name)
            self.assertIsNone(root.find(".//androidx.appcompat.widget.Toolbar"), layout.name)
        palette = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/theme/"
                          "ForestColors.kt").read_text()
        dark = palette.split("val ForestDarkColors", 1)[1].split("val ForestLightColors", 1)[0]
        self.assertIn("appBar = Color(0xFF1B4D2E)", dark)

        def shared(role):
            return "#" + re.search(r"\b" + role + r" = Color\(0xFF([0-9A-F]{6})\)", dark).group(1)
        for foreground in ("textPrimary", "textSecondary", "textHint", "warning", "otpAmber"):
            for background in ("background", "surface", "surfaceElevated", "surfaceVariant"):
                with self.subTest(foreground=foreground, background=background):
                    self.assertGreaterEqual(contrast(shared(foreground), shared(background)), 4.5)
        for foreground, background in (("textPrimary", "appBar"), ("textSecondary", "appBar"),
                                       ("onPrimary", "primary"), ("onPrimary", "accent"),
                                       ("onPrimary", "warning")):
            with self.subTest(foreground=foreground, background=background):
                self.assertGreaterEqual(contrast(shared(foreground), shared(background)), 4.5)

    def test_the_setup_pages_are_legible_on_the_dark_background(self):
        """The wizard paints no surface, so it reads the theme's own colours and type scale.

        Material resolves `LocalContentColor` to black outside a `Surface`; the wizard draws straight
        on the window's dark green, so a bare `Text` was black on dark green. The theme provides the
        content colour, and the setup pages name a colour on every line.

        The pages used to carry their own oversized scale (28sp heading, 18sp prose). That read as a
        different app next to the unlock screen it follows, so they now use [ForestType.title] and
        [ForestType.body] like every other screen, prose in the secondary colour — while Back and
        Next, the only navigation a page has, use [ForestType.navAction] rather than a dialog row's
        12sp label.
        """
        theme = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/theme/"
                         "ForestTheme.kt").read_text()
        # Sizes are generated from the catalogue, so native and Compose text cannot drift apart.
        self.assertIn("val title by lazy { TextStyle(fontFamily = Inter, fontSize = ForestTypeScale.title.sp", theme)
        self.assertIn("val body by lazy { TextStyle(fontFamily = Inter, fontSize = ForestTypeScale.body.sp)", theme)
        self.assertIn("val navAction by lazy { TextStyle(fontFamily = Inter, fontSize = ForestTypeScale.navAction.sp", theme)
        self.assertNotIn("wizardTitle", theme)
        self.assertNotIn("wizardBody", theme)
        # The theme now provides three locals, so they are written one per line.
        self.assertIn("LocalContentColor provides colors.textPrimary,", theme)
        self.assertIn("LocalTextStyle provides ForestType.body,", theme)
        # LocalContentColor/LocalTextStyle are the app's own locals now, defined in this package
        # rather than imported from Material 3.
        self.assertNotIn("import androidx.compose.material3.LocalContentColor", theme)
        self.assertIn("val LocalContentColor = staticCompositionLocalOf", theme)
        unlock = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock")
        # Every wizard page names the colour on every line.
        for name, count in (("SharedSetupCompletionScreen.kt", 1), ("SharedSetupCredentialsScreen.kt", 1)):
            text = (unlock / name).read_text()
            self.assertNotIn("wizardTitle", text, name)
            self.assertNotIn("wizardBody", text, name)
            self.assertNotIn("ForestText(text = title, style = ForestType.title)", text, name)
            self.assertNotIn("ForestText(text = description)", text, name)
            self.assertIn("ForestText(text = title, style = ForestType.title, color = ForestPalette.textPrimary)",
                          text, name)
            self.assertGreaterEqual(text.count("ForestPalette.textPrimary"), count, name)
        completion = (unlock / "SharedSetupCompletionScreen.kt").read_text()
        self.assertEqual(1, completion.count("style = ForestType.body, color = ForestPalette.textSecondary"),
                         "the completion page's message")
        # The merged first page carries the welcome prose and the password section's own note; the
        # warning keeps its own colour.
        credentials = (unlock / "SharedSetupCredentialsScreen.kt").read_text()
        self.assertEqual(3, credentials.count("style = ForestType.body, color = ForestPalette.textSecondary"))
        self.assertIn("sectionTitle.isNotEmpty()", credentials)
        shell = (unlock / "SharedSetupShell.kt").read_text()
        self.assertEqual(2, shell.count("style = ForestType.navAction"), "Back and Next")
        self.assertIn("style = ForestType.label, color = ForestPalette.textSecondary", shell)
        # The action style is an argument, not a new component: a dialog row stays 12sp.
        components = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/"
                               "DialogComponents.kt").read_text()
        self.assertIn("style: TextStyle = ForestType.label", components)

    def test_setup_slides_and_add_menu_are_not_light_unreadable_surfaces(self):
        # The wizard is shared Compose now: no native slide paints its own background. Surface and
        # text colour come from ForestTheme, so a slide cannot end up a light unreadable panel.
        intro = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/IntroScreenActivity.kt").read_text()
        self.assertNotIn(".background(R.color", intro)
        hosts = (ROOT / "ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt").read_text()
        wizard = hosts.split("class SetupWizardComposeView(")[1].split("/** Android lifetime adapter")[0]
        # The flow is shared; Android mounts it and supplies a translation, never a second wizard.
        shared = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/SharedSetupWizard.kt").read_text()
        self.assertIn("ForestTheme {", shared)
        for screen in ("SharedSetupCredentialsScreen", "SharedSetupCompletionScreen"):
            self.assertIn(screen, shared)
        credentials = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/"
                              "SharedSetupCredentialsScreen.kt").read_text()
        self.assertIn("ForestPalette.warning", credentials)
        # The add menu and its overlay were native views; the shared bars paint themselves from
        # ForestPalette, so a light unreadable add surface cannot come back through XML.
        # The frame is built in code and there is no layout left to grow a SpeedDial back into.
        self.assertFalse((RES / "layout/activity_main.xml").exists())
        main = read_main_activity()
        self.assertNotIn("SpeedDial", main)
        bars = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/"
                        "SharedVaultComponents.kt").read_text()
        self.assertIn(".background(ForestPalette.appBar)", bars)


if __name__ == "__main__":
    unittest.main()
