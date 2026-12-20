"""The desktop and the iPhone each carry an About Libraries catalog that describes them.

Fifth-pass finding 1: both hosts served `PortableLibraryCatalog.bundled`, six hand-written entries
for the whole app — the desktop claimed two SwiftPM packages it does not link and omitted the JVM
YubiKit it does, and the iPhone claimed a Java library it does not link. Android reads the
AboutLibraries plugin's per-variant output and carries no list here. The rule now: each host passes
its own list, generated from `shared/about/libraries.json` and checked against the build files, and
no placeholder catalog exists anywhere.
"""
import json
import subprocess
import sys
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
LIBRARIES = ROOT / "shared/about/libraries.json"


def catalog():
    return json.loads(LIBRARIES.read_text(encoding="utf-8"))


class AboutLibrariesTest(unittest.TestCase):
    def test_the_generator_is_not_stale(self):
        result = subprocess.run([sys.executable, str(ROOT / "scripts/generate-about.py"), "--check"],
                                capture_output=True, text=True)
        self.assertEqual(0, result.returncode, result.stderr or result.stdout)

    def test_each_build_lists_what_it_links_with_licenses(self):
        data = catalog()
        for section in ("desktop", "ios"):
            entries = data[section]
            self.assertGreaterEqual(len(entries), 3, section)
            for entry in entries:
                self.assertTrue(entry["name"].strip())
                self.assertTrue(entry["license"].strip())
                self.assertTrue(entry["scope"].strip())

    def test_the_shared_typeface_notice_serves_both_builds(self):
        # Inter (SIL OFL 1.1) is bundled in every build; the catalog states it once under `common`,
        # the generator appends it to both lists and exposes it as `AboutLibraries.interFont` for the
        # Android host (whose AboutLibraries metadata cannot see a font).
        data = catalog()
        self.assertEqual(1, len(data["common"]))
        self.assertIn("Inter 4.1", data["common"][0]["name"])
        self.assertIn("SIL Open Font License 1.1", data["common"][0]["license"])
        generated = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/AboutLibraries.kt").read_text(encoding="utf-8")
        self.assertIn("val interFont", generated)
        for section in ("desktop", "ios"):
            with self.subTest(section=section):
                body = generated.split(f"val {section}: List<PortableLibraryNotice>", 1)[1]
                self.assertIn("Inter 4.1", body)
                self.assertIn("SIL Open Font License 1.1", body)
        self.assertTrue((ROOT / "assets/fonts/inter/InterVariable.ttf").is_file())

    def test_the_desktop_list_matches_its_build_files(self):
        desktop = " ".join(entry["name"] + " " + entry["scope"] for entry in catalog()["desktop"])
        build_gradle = (ROOT / "desktop/build.gradle").read_text(encoding="utf-8")
        root_gradle = (ROOT / "build.gradle").read_text(encoding="utf-8")
        compose_gradle = (ROOT / "desktop-compose/build.gradle").read_text(encoding="utf-8")
        core_gradle = (ROOT / "jvm-adapters/build.gradle").read_text(encoding="utf-8")
        ui_gradle = (ROOT / "ui-foundation/build.gradle").read_text(encoding="utf-8")
        self.assertIn("strictly '2.4.21'", build_gradle)   # kotlin-stdlib
        self.assertIn("Kotlin Standard Library 2.4.21", desktop)
        self.assertIn("kotlinx-coroutines-core:1.11.0", ui_gradle)
        self.assertIn("kotlinx-coroutines 1.11.0", desktop)
        self.assertIn("strictly '1.12.2'", compose_gradle)
        self.assertIn("1.12.2", desktop)
        self.assertIn("kotlin-gradle-plugin:2.4.21", root_gradle)
        self.assertIn("com.yubico.yubikit:desktop:3.3.0", build_gradle)
        self.assertIn("3.3.0", desktop)
        self.assertIn("com.yubico.yubikit:core:3.3.0", core_gradle)
        self.assertIn("com.google.zxing:core:3.5.4", build_gradle)
        self.assertIn("3.5.4", desktop)
        self.assertIn("org.json:json:20260814", core_gradle)
        self.assertIn("20260814", desktop)
        # The desktop does not link the SwiftPM packages.
        for absent in ("SwiftLog", "YubiKit Swift", "XCFramework"):
            self.assertNotIn(absent, desktop)

    def test_the_ios_list_matches_its_build_files(self):
        ios = " ".join(entry["name"] + " " + entry["scope"] for entry in catalog()["ios"])
        project = (ROOT / "ios/project.yml").read_text(encoding="utf-8")
        self.assertIn("03fe66d15b6e863e87a44c7a263b7bffedda9d79", project)
        self.assertIn("03fe66d1", ios)
        self.assertIn("c7413d967b97aae67c46452bf7645bdb7b200e8e", project)
        self.assertIn("c7413d96", ios)
        self.assertIn("SwiftLog 1.17.2", ios)
        self.assertIn("1.12.2", ios)
        self.assertIn("2.4.21", ios)
        # The iPhone does not link the JVM artifacts.
        for absent in ("ZXing", "javax.smartcardio", "desktop PC/SC", "org.json", "YubiKit 3.3.0"):
            self.assertNotIn(absent, ios)

    def test_neither_list_claims_the_other_platforms_scope(self):
        for section in ("desktop", "ios"):
            for entry in catalog()[section]:
                self.assertNotIn("Android", entry["scope"])

    def test_the_generated_kotlin_matches_the_json(self):
        text = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/AboutLibraries.kt").read_text(encoding="utf-8")
        for section in ("desktop", "ios"):
            self.assertIn(f"val {section}: List<PortableLibraryNotice>", text)
            for entry in catalog()[section]:
                self.assertIn(entry["name"], text)
                self.assertIn(entry["license"], text)
                self.assertIn(entry["scope"], text)
        self.assertNotIn("bundled", text)

    def test_no_placeholder_catalog_exists_and_every_host_passes_its_own(self):
        portable = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortablePresentation.kt").read_text(encoding="utf-8")
        self.assertNotIn("PortableLibraryCatalog", portable)
        dialog = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/AboutDialog.kt").read_text(encoding="utf-8")
        self.assertNotIn("PortableLibraryCatalog", dialog)
        self.assertNotIn("libraries: List<PortableLibraryNotice> =", dialog,
                         "the libraries parameter must be explicit; a default is a placeholder")
        desktop = (ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt").read_text(encoding="utf-8")
        self.assertIn("AboutLibraries.desktop", desktop)
        unlock = (ROOT / "ui-foundation/src/iosMain/kotlin/com/fairuniversal/offlineotp/ui/vault/AboutViewController.kt").read_text(encoding="utf-8")
        vault = (ROOT / "ui-foundation/src/iosMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PortableVaultViewController.kt").read_text(encoding="utf-8")
        self.assertIn("AboutLibraries.ios", unlock)
        self.assertIn("AboutLibraries.ios", vault)


if __name__ == "__main__":
    unittest.main()
