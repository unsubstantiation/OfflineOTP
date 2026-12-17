"""About section must display the required copyright and links on both clients."""
import unittest
import json
import subprocess
import sys
from pathlib import Path
from host_sources import read_main_activity

ROOT = Path(__file__).resolve().parents[2]
VALUES = ROOT / "app/src/main/res/values"
LAYOUT = ROOT / "app/src/main/res/layout/fragment_about.xml"
FRAGMENT = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Fragments/BaseAboutFragment.kt"

REQUIRED_COPYRIGHT = "Copyright (c) 2026 unsubstantiation"
WEBSITE = "http://fairuniversal.com"
RELEASES = "https://github.com/unsubstantiation/OfflineOTP/releases"


class AboutSectionTest(unittest.TestCase):
    def test_android_strings_contain_required_copyright_and_links(self):
        strings = (VALUES / "strings_about.xml").read_text(encoding="utf-8")
        self.assertIn(REQUIRED_COPYRIGHT, strings,
                      "about_copyright must contain Copyright (c) 2026 unsubstantiation")
        self.assertIn(WEBSITE, strings, "About must reference http://fairuniversal.com")
        self.assertIn(RELEASES, strings, "About must reference releases URL")
        # Labels for the two link rows
        self.assertIn("about_label_website", strings)
        self.assertIn("about_label_releases", strings)
        # The copyright string itself must contain both URLs (user-visible requirement)
        # Find the about_copyright line
        self.assertIn(WEBSITE + " and " + RELEASES, strings.replace("\n", ""))

    def test_android_uses_shared_catalog_page_not_legacy_fragments(self):
        activity = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/AboutPageHost.kt").read_text()
        self.assertIn("AboutScreenComposeView(activity, version, libraries, AboutFlavorLinks.extras()", activity)
        self.assertNotIn("AboutFragment", activity)
        dialog = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/AboutDialog.kt").read_text()
        self.assertIn("AboutInfo.links", dialog)
        self.assertIn("onOpenLink(link.url)", dialog)
        self.assertFalse(LAYOUT.exists())
        self.assertFalse(FRAGMENT.exists())

    def test_flavor_metadata_preserves_donations_without_fragment_ui(self):
        fdroid = (ROOT / "app/src/fdroid/kotlin/com/fairuniversal/offlineotp/Utilities/AboutFlavorLinks.kt").read_text()
        play = (ROOT / "app/src/play/kotlin/com/fairuniversal/offlineotp/Utilities/AboutFlavorLinks.kt").read_text()
        self.assertIn("https://flocke.shadowice.org/donate.html", fdroid)
        self.assertIn("https://richyhbm.co.uk/donate", fdroid)
        self.assertIn("emptyList()", play)
        for metadata in (fdroid, play):
            self.assertNotIn("Fragment", metadata)
            self.assertNotIn("onCreateView", metadata)

    def test_generated_content_is_fresh_for_all_three_clients(self):
        result = subprocess.run([sys.executable, str(ROOT / "scripts/generate-about.py"), "--check"], capture_output=True, text=True)
        self.assertEqual(0, result.returncode, result.stdout + result.stderr)
        catalog = json.loads((ROOT / "shared/about/content.json").read_text())
        ids = [link["id"] for link in catalog["links"]]
        self.assertEqual(len(ids), len(set(ids)))
        self.assertEqual({"website", "releases", "changelog", "license", "source", "issues",
                          "author1", "author2", "originalAuthor", "originalApp", "contributors", "support"}, set(ids))
        for link in catalog["links"]:
            self.assertTrue(link["url"].startswith(("https://", "http://fairuniversal.com")))
        self.assertEqual(4, len([key for key in catalog["strings"] if key.startswith("about_thumbnails_disclaimer_no")]))

    def test_desktop_and_ios_render_catalog_without_help_submenu(self):
        host = (ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt").read_text()
        self.assertNotIn('Menu("Help")', host)
        # About is a page over the vault on the desktop too, opened from the bar and reached with
        # the same frame as every other secondary page; only catalog-declared links may leave.
        self.assertIn('pageNavigation.openAbout()', host)
        self.assertIn('about = { back -> SettingsSurface.AboutPage(', host)
        self.assertIn('AboutLinkTrust.isKnownLink(url)', host)
        self.assertIn('desktop.browse(java.net.URI(url))', host)
        dialog = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/AboutDialog.kt").read_text()
        self.assertIn('verticalScroll(rememberScrollState())', dialog)
        self.assertIn('onOpenLink(link.url)', dialog)
        for field in ("copyright", "attribution", "links"):
            self.assertIn("AboutInfo." + field, dialog)
        # `description` and the disclaimer paragraphs now come from `AboutStrings`, which defaults to the
        # generated `AboutInfo` values and lets the Android face resolve translated resources.
        wording = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/AboutStrings.kt").read_text()
        self.assertIn("val description: String = AboutInfo.description", wording)
        self.assertIn("val thumbnailDisclaimer: List<String> = AboutInfo.thumbnailDisclaimer", wording)
        self.assertIn("strings.thumbnailDisclaimer.forEach", dialog)
        swift = (ROOT / "ios/App/Sources/ComposeVaultHost.swift").read_text()
        self.assertIn('case "about":', swift)
        self.assertIn('PortableRow("aboutLink:website"', (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultPreferenceSurfaces.kt').read_text())
        self.assertNotIn('AboutInfo.description', swift)
        self.assertIn('UIApplication.shared.open(url', (ROOT / "ios/App/Sources/AppRootViewController.swift").read_text())

    def test_readme_and_docs_mention_about_copyright(self):
        readme = (ROOT / "README.md").read_text(encoding="utf-8")
        self.assertIn(REQUIRED_COPYRIGHT, readme)
        self.assertIn(WEBSITE, readme)
        self.assertIn(RELEASES, readme)
        self.assertIn("About", readme)


    def test_the_about_page_is_a_frame_overlay_not_a_window(self):
        """About was the second page to leave its own activity; the frame draws it now."""
        main = read_main_activity()
        host = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/AboutPageHost.kt").read_text()
        self.assertFalse(LAYOUT.parent.parent.joinpath("kotlin/com/fairuniversal/offlineotp/Activities/AboutActivity.kt").exists(),
                         "the About activity must not come back beside the page the frame draws")
        self.assertNotIn("AboutActivity", main)
        self.assertIn("private var aboutPageHost: AboutPageHost? = null", main)
        self.assertIn("onOpenAbout = { openAboutPage() }", main)
        self.assertIn("AboutPageHost(this, container)", main)
        # One page stack closes every overlay, About included, without naming it twice.
        self.assertIn("private fun openPages(): List<VaultPageHost> = listOfNotNull(aboutPageHost, hardwarePageHost)", main)
        self.assertNotIn("AboutActivity", (ROOT / "app/src/main/AndroidManifest.xml").read_text())
        # The host draws the page over the frame's content; it never opens a window of its own.
        self.assertIn("fun open()", host)
        self.assertIn("container.addView(view", host)
        self.assertIn("container.removeView(it)", host)
        self.assertNotIn("setContentView(", host)
        self.assertNotIn("class AboutPageHost", host.replace("class AboutPageHost(", ""))

if __name__ == "__main__":
    unittest.main()
