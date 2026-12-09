"""The shared About dialog's outbound links: one catalog, one gate, every host.

Fifth-pass finding 2: the same twelve links left the app three different ways — Android fired an
unchecked `ACTION_VIEW`, the desktop browsed with only a platform check, and the iPhone enforced an
id allowlist typed three times plus a no-op `aboutLink` case. The fix is one catalog-derived gate:
`AboutLinkTrust.isKnownLink`, generated from `shared/about/content.json` by `scripts/generate-about.py`
and called by every host at its launcher. These checks fail if a host opens a link ungated, if the
generated predicates drift from the catalog, or if a build reintroduces its own typed list.
"""
import json
import re
import subprocess
import sys
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
CONTENT = ROOT / "shared/about/content.json"


def catalog_urls():
    return [link["url"] for link in json.loads(CONTENT.read_text(encoding="utf-8"))["links"]]


class AboutLinkTrustTest(unittest.TestCase):
    def test_the_catalog_stays_web_only_and_names_the_one_http_exception(self):
        urls = catalog_urls()
        self.assertTrue(urls, "the catalog has no links")
        self.assertEqual(len(urls), len(set(urls)), "a URL appears twice in the catalog")
        schemes = {url.split(":", 1)[0] for url in urls}
        self.assertLessEqual(schemes, {"http", "https"}, "a non-web scheme entered the catalog")
        # http://fairuniversal.com is the recorded exception; anything else http is not allowed.
        self.assertEqual(["http://fairuniversal.com"], [url for url in urls if url.startswith("http:")])

    def test_the_generator_is_not_stale(self):
        result = subprocess.run([sys.executable, str(ROOT / "scripts/generate-about.py"), "--check"],
                                capture_output=True, text=True)
        self.assertEqual(0, result.returncode, result.stderr or result.stdout)

    def test_both_generated_predicates_carry_exactly_the_catalog(self):
        urls = catalog_urls()
        for path in (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/AboutLinkTrust.kt",
                     ROOT / "ios/Sources/OfflineOTPKit/AboutLinkTrust.swift"):
            text = path.read_text(encoding="utf-8")
            found = re.findall(r'"(https?://[^"]+)"', text)
            self.assertEqual(sorted(urls), sorted(found), f"{path.name} is not the catalog")
            self.assertIn("isKnownLink", text)

    def test_android_gates_the_intent(self):
        text = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/AboutPageHost.kt").read_text(encoding="utf-8")
        self.assertIn("AboutLinkTrust.isKnownLink(url)", text)
        gate = text.index("AboutLinkTrust.isKnownLink(url)")
        intent = text.index("Intent(Intent.ACTION_VIEW)")
        self.assertLess(gate, intent, "the intent is fired before the gate")

    def test_android_admits_the_flavor_its_own_extras_are_measured_against(self):
        # The F-Droid flavor exists in part to offer donations, which the Play build must not.
        # The gate therefore admits exactly the flavor's declared extras, never a second list.
        text = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/AboutPageHost.kt").read_text(encoding="utf-8")
        self.assertIn("AboutFlavorLinks.extras().any { it.url == url }", text)
        self.assertNotIn('"flocke.shadowice.org', text)
        self.assertNotIn('"richyhbm.co.uk', text)

    def test_desktop_gates_browse(self):
        text = (ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt").read_text(encoding="utf-8")
        self.assertIn("AboutLinkTrust.isKnownLink(url) && runCatching {", text)

    def test_iphone_gates_every_launcher_and_typed_no_list(self):
        unlock = (ROOT / "ios/App/Sources/ComposeUnlockHost.swift").read_text(encoding="utf-8")
        vault = (ROOT / "ios/App/Sources/ComposeVaultHost.swift").read_text(encoding="utf-8")
        self.assertIn("AboutLinkTrust.isKnownLink(url)", unlock)
        self.assertGreaterEqual(vault.count("AboutLinkTrust.isKnownLink("), 2,
                                "both the link and the aboutLink command gate on the catalog")
        # No host may type the id list again; the catalog is the only list.
        for text in (unlock, vault):
            self.assertNotIn("allowedIds", text)
            self.assertNotIn('"originalAuthor", "originalApp", "contributors", "support"', text)

    def test_the_kt_predicate_refuses_non_web_schemes(self):
        text = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/AboutLinkTrust.kt").read_text(encoding="utf-8")
        self.assertIn('url.startsWith("https://") || url.startsWith("http://")', text)
        self.assertNotIn("ftp", text)


if __name__ == "__main__":
    unittest.main()
