"""Static guards for Android's Dark Forest surfaces and legible foreground colors.

The framework's AlertDialog does not use AppCompat's drawable tint manager, so a
colorBackgroundFloating override alone does not tint AppCompat's white dialog drawable. These
checks complement (but do not replace) the device rendering tests.
"""
import re
import unittest
import xml.etree.ElementTree as ET
from pathlib import Path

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
        cls.api27 = {**cls.default, **styles(RES / "values-v27/styles.xml")}

    def test_framework_appcompat_and_legacy_hooks_use_real_dark_dialog_background(self):
        for theme_styles in (self.default, self.api27):
            for name in ("AppTheme.NoActionBar", "AppTheme.Dark.NoActionBar", "AppTheme.Black.NoActionBar"):
                for attr in ("android:alertDialogTheme", "alertDialogTheme", "android:dialogTheme", "dialogTheme"):
                    with self.subTest(theme=name, attr=attr, api27=theme_styles is self.api27):
                        self.assertEqual("@style/DialogTheme", inherited_item(theme_styles, name, attr))
                self.assertEqual("@style/ThemeOverlay.OfflineOTP.DarkForest.MaterialAlertDialog",
                                 inherited_item(theme_styles, name, "materialAlertDialogTheme"))
        self.assertEqual("Theme.MaterialComponents.Bridge", self.default["Theme.OfflineOTP.DarkForest"][0])
        self.assertEqual("Theme.MaterialComponents.Dialog.MinWidth.Bridge",
                         self.default["Theme.OfflineOTP.DarkForest.Dialog"][0])
        for attr in ("android:alertDialogTheme", "alertDialogTheme", "android:dialogTheme", "dialogTheme"):
            self.assertEqual("@style/DialogTheme", inherited_item(self.default, "Theme.Intro.Solid", attr))
        self.assertEqual("@style/ThemeOverlay.OfflineOTP.DarkForest.MaterialAlertDialog",
                         inherited_item(self.default, "Theme.Intro.Solid", "materialAlertDialogTheme"))
        for name in ("DialogTheme", "DialogTheme.Dark"):
            self.assertEqual("@drawable/forest_dialog_background",
                             inherited_item(self.default, name, "android:windowBackground"))
            self.assertEqual("@color/forest_surface_elevated",
                             inherited_item(self.default, name, "android:colorBackground"))

        drawable = ET.parse(RES / "drawable/forest_dialog_background.xml").getroot()
        self.assertEqual("inset", drawable.tag)
        for side in ("Left", "Right", "Top", "Bottom"):
            self.assertEqual("16dp", drawable.get(ANDROID + "inset" + side))
        self.assertEqual("@color/forest_surface_elevated", drawable.find("shape/solid").get(ANDROID + "color"))
        self.assertEqual("@dimen/forest_dialog_corner_radius",
                         drawable.find("shape/corners").get(ANDROID + "radius"))

    def test_dialog_popup_and_intro_controls_use_the_dark_palette(self):
        for name in ("Theme.OfflineOTP.DarkForest", "Theme.OfflineOTP.DarkForest.Dialog", "Theme.Intro.Solid"):
            for attr, widget in (
                ("android:spinnerStyle", "Spinner"), ("spinnerStyle", "Spinner"),
                ("android:popupMenuStyle", "PopupMenu"), ("popupMenuStyle", "PopupMenu"),
                ("android:listPopupWindowStyle", "ListPopupWindow"), ("listPopupWindowStyle", "ListPopupWindow"),
            ):
                with self.subTest(theme=name, attr=attr):
                    self.assertEqual(f"@style/Widget.OfflineOTP.DarkForest.{widget}",
                                     inherited_item(self.default, name, attr))
            self.assertEqual("@color/forest_text_hint", inherited_item(self.default, name, "android:textColorHint"))
            self.assertEqual("@color/forest_text_primary_selector",
                             inherited_item(self.default, name, "android:textColorPrimary"))
            self.assertEqual("@color/forest_text_primary_selector",
                             inherited_item(self.default, name, "android:textColorPrimaryDisableOnly"))
            self.assertEqual("@color/forest_text_secondary_selector",
                             inherited_item(self.default, name, "android:textColorSecondary"))
        for widget in ("Spinner", "PopupMenu", "PopupMenu.Overflow", "ListPopupWindow"):
            name = f"Widget.OfflineOTP.DarkForest.{widget}"
            self.assertEqual("@drawable/forest_popup_background", inherited_item(self.default, name, "android:popupBackground"))
        popup = ET.parse(RES / "drawable/forest_popup_background.xml").getroot()
        self.assertEqual("@color/forest_surface_elevated", popup.find("solid").get(ANDROID + "color"))
        overlay = "Theme.OfflineOTP.DarkForest.PopupOverlay"
        self.assertEqual("@style/Widget.OfflineOTP.DarkForest.PopupMenu.Overflow",
                         inherited_item(self.default, overlay, "actionOverflowMenuStyle"))
        for theme in (overlay, "ThemeOverlay.OfflineOTP.DarkForest.MaterialAlertDialog"):
            self.assertEqual("@color/forest_text_primary_selector",
                             inherited_item(self.default, theme, "android:textColorPrimaryDisableOnly"))
        for attr in ("android:textColorAlertDialogListItem", "textColorAlertDialogListItem"):
            for theme in ("Theme.OfflineOTP.DarkForest", "Theme.OfflineOTP.DarkForest.Dialog",
                          "ThemeOverlay.OfflineOTP.DarkForest.MaterialAlertDialog"):
                self.assertEqual("@color/forest_text_primary_selector", inherited_item(self.default, theme, attr))

    def test_enabled_disabled_and_hint_text_contrast_on_forest_surfaces(self):
        for selector, enabled in (("forest_text_primary_selector", "forest_text_primary"),
                                  ("forest_text_secondary_selector", "forest_text_secondary")):
            items = ET.parse(RES / "color" / f"{selector}.xml").getroot().findall("item")
            self.assertEqual("false", items[0].get(ANDROID + "state_enabled"))
            self.assertEqual("@color/forest_text_hint", items[0].get(ANDROID + "color"))
            self.assertEqual("@color/" + enabled, items[1].get(ANDROID + "color"))
        # #263F30 is `surfaceVariant` itself; the forest_surface_variant Android alias restated it and is gone.
        for background in ("forest_background", "forest_surface", "forest_surface_elevated", "#263F30"):
            for foreground in ("forest_text_primary", "forest_text_secondary", "forest_text_hint",
                               "colorAccent", "warning_red", "expiring_red_dark"):
                with self.subTest(foreground=foreground, background=background):
                    self.assertGreaterEqual(contrast(foreground, background), 4.5)
        for foreground in ("forest_text_primary", "forest_text_secondary", "colorAccent"):
            self.assertGreaterEqual(contrast(foreground, "forest_appbar"), 4.5)
        for foreground, background in (("forest_on_primary", "colorPrimary"),
                                       ("forest_on_primary", "warning_red"),
                                       ("forest_on_secondary", "colorAccent"),
                                       ("forest_on_secondary", "colorPrimary")):
            self.assertGreaterEqual(contrast(foreground, background), 4.5, (foreground, background))
        self.assertEqual("@color/forest_text_primary",
                         inherited_item(self.default, "Theme.OfflineOTP.DarkForest.AppBarOverlay", "android:textColorPrimary"))
        # The app-bar overlay uses light text, so the wrapper and toolbar needed its dark surface.
        # No layout has an app bar any more: the shared top bar paints `ForestPalette.appBar`, and the
        # activity root that used to wrap every secondary page in a hidden `AppBarLayout` is gone.
        for layout in sorted((RES / "layout").glob("*.xml")):
            root = ET.parse(layout).getroot()
            self.assertIsNone(root.find(".//com.google.android.material.appbar.AppBarLayout"), layout.name)
            self.assertIsNone(root.find(".//androidx.appcompat.widget.Toolbar"), layout.name)
        palette = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/theme/"
                          "ForestPalette.kt").read_text()
        self.assertIn("val appBar = Color(0xFF1B4D2E)", palette)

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
        self.assertIn("val title = TextStyle(fontSize = ForestTypeScale.title.sp", theme)
        self.assertIn("val body = TextStyle(fontSize = ForestTypeScale.body.sp)", theme)
        self.assertIn("val navAction = TextStyle(fontSize = ForestTypeScale.navAction.sp", theme)
        self.assertNotIn("wizardTitle", theme)
        self.assertNotIn("wizardBody", theme)
        # The theme now provides three locals, so they are written one per line.
        self.assertIn("LocalContentColor provides scheme.onBackground,", theme)
        self.assertIn("LocalTextStyle provides ForestType.body,", theme)
        self.assertIn("import androidx.compose.material3.LocalContentColor", theme)
        unlock = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock")
        # Every wizard page names the colour on every line.
        for name, count in (("SharedSetupCompletionScreen.kt", 1), ("SharedSetupCredentialsScreen.kt", 1)):
            text = (unlock / name).read_text()
            self.assertNotIn("wizardTitle", text, name)
            self.assertNotIn("wizardBody", text, name)
            self.assertNotIn("Text(text = title, style = ForestType.title)", text, name)
            self.assertNotIn("Text(text = description)", text, name)
            self.assertIn("Text(text = title, style = ForestType.title, color = ForestPalette.textPrimary)",
                          text, name)
            self.assertGreaterEqual(text.count("ForestPalette.textPrimary"), count, name)
        completion = (unlock / "SharedSetupCompletionScreen.kt").read_text()
        self.assertEqual(1, completion.count("style = ForestType.body, color = ForestPalette.textSecondary"),
                         "the completion page's message")
        # The merged first page carries the welcome prose and the password section's own note; the
        # warning keeps its own colour.
        credentials = (unlock / "SharedSetupCredentialsScreen.kt").read_text()
        self.assertEqual(2, credentials.count("style = ForestType.body, color = ForestPalette.textSecondary"))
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
        hosts = (ROOT / "ui/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt").read_text()
        wizard = hosts.split("class SetupWizardComposeView(")[1].split("/** Android lifetime adapter")[0]
        # The flow is shared; Android mounts it and supplies a translation, never a second wizard.
        self.assertIn("SharedSetupWizardScreen(state, strings, chrome,", wizard)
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
        main = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/MainActivity.kt").read_text()
        self.assertNotIn("SpeedDial", main)
        bars = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/"
                        "SharedVaultComponents.kt").read_text()
        self.assertIn(".background(ForestPalette.appBar)", bars)
        night = {item.attrib["name"]: (item.text or "").strip()
                 for item in ET.parse(RES / "values-night/colors.xml").getroot().findall("color")}
        self.assertEqual(palette()["sd_label_text_color"], night["sd_label_text_color"])
        self.assertEqual(palette()["sd_label_background_color"], night["sd_label_background_color"])
        self.assertGreaterEqual(contrast("sd_label_text_color", "sd_label_background_color"), 4.5)


if __name__ == "__main__":
    unittest.main()
