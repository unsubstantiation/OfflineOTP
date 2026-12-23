"""The shared About screen takes its words from the host — including translations that already exist.

`AboutContent` is drawn on the desktop, on the Kotlin/Native host and (through `AboutScreenComposeView`)
on Android. Its content is generated — `shared/about/content.json` becomes `AboutInfo` and
`strings_about.xml` — and Android has shipped that content translated for years, but the shared Compose
screen read `AboutInfo`'s English constants directly, so a translated About was only reachable from the
native screen.

`AboutStrings` keeps the same shape as the other wording values but its Android face is the interesting
part: five fields map to names that are **already translated** (`about_tab_about`, `about_tab_libraries`,
`about_description`, `about_title_authors`, `about_title_thumbnail_disclaimer`) and the four disclaimer
paragraphs map to `about_thumbnails_disclaimer_no1..4`. The guards below check that this stays true, so a
later edit cannot quietly replace a translated name with a fresh English one.

What this does not prove: no Android build, no device, no desktop window. Nothing here shows the layout
survives the longer translations, and nothing checks that every locale actually defines the five reused
names — the fallback to the base `values/` file is Android's, not this repository's.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
VAULT = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
STRINGS = VAULT / "AboutStrings.kt"
DIALOG = VAULT / "AboutDialog.kt"
MAPPER = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidAboutStrings.kt"
ACTIVITY = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/AboutPageHost.kt"
HOST_VIEWS = ROOT / "ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt"
VALUES = ROOT / "app/src/main/res/values"

LITERAL = re.compile(r'(?:Text|ForestTextAction)\(\s*(?:text\s*=\s*)?"', re.S)

# The five names that carried translations before this value existed.
REUSED = {
    "aboutTab": "about_tab_about",
    "librariesTab": "about_tab_libraries",
    "description": "about_description",
    "credits": "about_title_authors",
    "thumbnailDisclaimerHeading": "about_title_thumbnail_disclaimer",
}


def resources():
    found = {}
    for path in sorted(VALUES.glob("*.xml")):
        for match in re.finditer(r'<string name="([a-z0-9_]+)"[^>]*>(.*?)</string>',
                                 path.read_text(encoding="utf-8"), re.S):
            found[match.group(1)] = match.group(2).replace("\\'", "'")
    return found


def defaults():
    return dict(re.findall(r'val (\w+): (?:String|List<String>) = "?([^"\n]*)',
                           STRINGS.read_text(encoding="utf-8")))


class AboutStringsTest(unittest.TestCase):
    def test_the_value_covers_the_screen(self):
        source = STRINGS.read_text(encoding="utf-8")
        for field in ("title", "aboutTab", "librariesTab", "cryptographyLine", "networkLine",
                      "versionLine", "buildTimeLine", "credits", "linkFailed",
                      "thumbnailDisclaimerHeading", "thumbnailDisclaimer", "thirdPartyNote",
                      "librariesIntro", "close"):
            self.assertIn("val %s:" % field, source)

    def test_the_translated_names_are_reused_not_replaced(self):
        mapper = MAPPER.read_text(encoding="utf-8")
        for field, name in REUSED.items():
            self.assertIn("%s = res.getString(R.string.%s)" % (field, name), mapper, field)
        self.assertEqual(4, mapper.count("R.string.about_thumbnails_disclaimer_no"),
                         "the four disclaimer paragraphs must all come from resources")

    def test_the_reused_names_exist(self):
        res = resources()
        for name in list(REUSED.values()) + ["about_thumbnails_disclaimer_no%d" % n for n in range(1, 5)]:
            self.assertIn(name, res, "R.string.%s is not defined" % name)

    def test_the_reused_names_are_translated_somewhere(self):
        # A name that is only defined in the base catalogue is not a revival, it is a fresh English key.
        locales = [path for path in (ROOT / "app/src/main/res").glob("values-*")
                   if (path / "strings_about.xml").exists()]
        self.assertGreater(len(locales), 20)
        translated = (locales[0] / "strings_about.xml").read_text(encoding="utf-8")
        self.assertIn('name="about_tab_about"', translated)

    def test_the_screen_has_no_visible_literal(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertEqual([], LITERAL.findall(text))
        self.assertEqual([], re.findall(r'"[A-Z][^"]{4,}"', text))
        self.assertIn("strings.cryptographyLine(strings.cryptographyValue)", text)
        self.assertIn("strings.versionLine(version)", text)
        self.assertIn("strings.linkFailed(it)", text)
        self.assertIn("strings.thumbnailDisclaimer.forEach", text)

    def test_the_four_entries_take_the_value(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertEqual(4, text.count("strings: AboutStrings = AboutWording.of()"),
                         "AboutContent, AboutDialog, SharedAboutScreen and AboutNavigation must all take "
                         "the wording")

    def test_the_page_takes_its_navigation_word_from_the_host(self):
        """
        The About page drew its own English "Back" until the frame moved into `SharedAboutScreen`; the
        page now takes the same `SharedNavigationStrings` the settings and backups pages take.
        """
        text = DIALOG.read_text(encoding="utf-8")
        # The page is a page: it goes through the frame the settings, backups and hardware pages draw,
        # which is where the Back row and its word come from.
        self.assertIn("SharedSurfacePage(", text)
        self.assertNotIn("SharedPageNavigation(", text)
        self.assertIn("navigation: SharedNavigationStrings = SharedNavigationStrings()", text)
        self.assertIn("navigation = navigation,", text)
        self.assertNotIn('text = "Back"', text)
        host = HOST_VIEWS.read_text(encoding="utf-8")
        self.assertIn("private val navigation: SharedNavigationStrings", host)
        activity = ACTIVITY.read_text(encoding="utf-8")
        self.assertIn("SharedNavigationStrings(", activity)
        self.assertIn("PortablePageChrome.navigationBack(", activity)

    def test_the_android_host_view_forwards_it(self):
        hosts = HOST_VIEWS.read_text(encoding="utf-8")
        self.assertIn("private val strings: AboutStrings", hosts)
        self.assertIn("onVersionTap = onVersionTap, onBack = onClose,", hosts)
        self.assertIn("strings = strings, navigation = navigation)", hosts)
        self.assertIn("strings = AndroidAboutStrings.of(activity)",
                      ACTIVITY.read_text(encoding="utf-8"))


if __name__ == "__main__":
    unittest.main()
