"""Guards against dependencies and build features nothing uses.

The app is unreleased and its floor is `minSdk = 28`, so the compatibility layers that exist to
serve older platforms are dead weight: they still run in every build and still get packaged. Each
test pins one removal together with the premise that made it safe, so a setting can come back only
with the thing that needs it.

The last test is the audit itself: every external artifact the app compiles against must be reached
by an import in `app/src/main`. That is what found `lifecycle-common-java8` (no import, and empty
since lifecycle 2.6.0) and the two YubiKit artifacts the adapters module already exports.
"""

import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
APP = ROOT / "app"
APP_GRADLE = (APP / "build.gradle").read_text(encoding="utf-8")
PROPERTIES = (ROOT / "gradle.properties").read_text(encoding="utf-8")


def gradle_settings() -> dict:
    """The active `key=value` settings; comments and blank lines are not settings."""
    settings = {}
    for line in PROPERTIES.splitlines():
        stripped = line.strip()
        if not stripped or stripped.startswith("#") or "=" not in stripped:
            continue
        key, value = stripped.split("=", 1)
        settings[key.strip()] = value.strip()
    return settings

# Artifact -> the package it provides to this app, in `app/build.gradle`. Every one must be reached
# by an import under app/src/main, or it is not a dependency: it is an extra artifact in the APK.
APP_ARTIFACTS = {
    "androidx.appcompat:appcompat": "androidx.appcompat",
    "androidx.documentfile:documentfile": "androidx.documentfile",
    "androidx.lifecycle:lifecycle-process": "androidx.lifecycle",
    "androidx.biometric:biometric": "androidx.biometric",
    "com.journeyapps:zxing-android-embedded": "com.journeyapps",
    "com.google.zxing:core": "com.google.zxing",
    "com.yubico.yubikit:android": "com.yubico.yubikit.android",
}


def app_sources() -> str:
    return "\n".join(path.read_text(encoding="utf-8")
                     for path in sorted((APP / "src/main/kotlin").rglob("*.kt")))


class DependencyHygieneTest(unittest.TestCase):
    def test_every_app_artifact_is_imported(self):
        sources = app_sources()
        unused = [artifact for artifact, package in APP_ARTIFACTS.items()
                  if not re.search(r"(?m)^import " + re.escape(package) + r"\.", sources)]
        self.assertEqual([], unused, "declared but never imported: " + ", ".join(unused))
        declared = set(re.findall(
            r"(?m)^\s*(?:implementation|api)\s*\(?\s*['\"]([\w.\-]+:[\w.\-]+)", APP_GRADLE))
        # The stdlib pin is build-wide policy, not an artifact this app chooses.
        declared.discard("org.jetbrains.kotlin:kotlin-stdlib")
        self.assertEqual(sorted(APP_ARTIFACTS), sorted(declared),
                         "the artifact table and the app's declarations have drifted apart")

    def test_no_core_library_desugaring_at_the_current_floor(self):
        # Desugaring exists for Java 8+ APIs the platform lacks. `minSdk = 28` has java.time (26),
        # java.util.function/Optional/stream (24) and java.util.Base64 (26) itself, and the app
        # imports nothing newer; enabling it would add a second copy of those classes to the APK.
        floor = int(re.search(r"minSdk = (\d+)", APP_GRADLE).group(1))
        self.assertGreaterEqual(floor, 26, "the desugaring premise no longer holds")
        self.assertNotIn("coreLibraryDesugaringEnabled", APP_GRADLE)
        self.assertNotIn("coreLibraryDesugaring ", APP_GRADLE)
        self.assertNotIn("desugar_jdk_libs", APP_GRADLE)
        newer = re.findall(r"(?m)^import (java\.time\..*|java\.util\.stream\..*|java\.util\.Optional)$",
                           app_sources())
        self.assertEqual([], newer, "the app now needs desugaring: " + ", ".join(newer))

    def test_no_data_binding_without_layouts(self):
        self.assertFalse((APP / "src/main/res/layout").exists(), "the app gained layout XML")
        self.assertNotIn("dataBinding", APP_GRADLE)
        self.assertNotIn("viewBinding", APP_GRADLE)

    def test_no_legacy_vector_loader(self):
        # `vectorDrawables.useSupportLibrary` routes VectorDrawable through the support library for
        # platforms below API 21. Nothing here runs below API 28, and no view uses `app:srcCompat`.
        self.assertNotIn("vectorDrawables.useSupportLibrary", APP_GRADLE)
        src_compat = [str(path.relative_to(ROOT)) for path in (APP / "src/main/res").rglob("*.xml")
                      if "app:srcCompat" in path.read_text(encoding="utf-8")]
        self.assertEqual([], src_compat, "a view now loads its vector through srcCompat")

    def test_no_legacy_r_class_optout(self):
        # `android.nonTransitiveRClass=false` was the pre-AGP-8 default: every module's R carries
        # every dependency's resources. Nothing here reads another module's R.
        self.assertNotIn("android.nonTransitiveRClass", gradle_settings())
        foreign = [path for path in (APP / "src/main/kotlin").rglob("*.kt")
                   if re.search(r"(?m)^import com\.fairuniversal\.offlineotp\.(ui|domain)\.[\w.]*\.R$",
                                path.read_text(encoding="utf-8"))]
        self.assertEqual([], foreign)

    def test_org_json_is_declared_once_where_it_is_exported(self):
        # :jvm-adapters exports org.json as api because Entry and the email material carry
        # JSONObject in their public surface; that puts the real implementation on every consumer's
        # compile, runtime and test classpath. Restating it in a test configuration states a
        # dependency the build already has.
        adapters = (ROOT / "jvm-adapters/build.gradle").read_text(encoding="utf-8")
        self.assertEqual(1, adapters.count("org.json:json:"), "org.json is declared twice")
        self.assertIn("api 'org.json:json:", adapters)
        for build in sorted(ROOT.glob("*/build.gradle")):
            text = build.read_text(encoding="utf-8")
            self.assertNotIn("testImplementation 'org.json", text,
                             str(build.relative_to(ROOT)) + " restates the exported org.json")
        # The app's unit tests read the platform org.json as "not mocked"; the api edge supplies it.
        self.assertIn("implementation project(':jvm-adapters')", APP_GRADLE)

    def test_no_legacy_support_library_machinery(self):
        # AGP 9 dropped Jetifier and the tree is AndroidX-only, so there is nothing left to keep
        # out: the exclusion only made a reappearing `com.android.support` artifact silent.
        for build in sorted(ROOT.glob("*/build.gradle")) + [ROOT / "build.gradle"]:
            self.assertNotIn("com.android.support", build.read_text(encoding="utf-8"),
                             str(build.relative_to(ROOT)))
        # App Indexing was removed from Android; its lint check does not exist to be silenced.
        manifest = (APP / "src/main/AndroidManifest.xml").read_text(encoding="utf-8")
        self.assertNotIn("GoogleAppIndexingWarning", manifest)

    def test_lifecycle_java8_artifact_is_gone(self):
        # androidx.lifecycle:lifecycle-common-java8 became an empty artifact in 2.6.0: the default
        # methods it existed for live in lifecycle-common, which lifecycle-process brings in.
        for build in sorted(ROOT.glob("*/build.gradle")):
            self.assertNotIn("lifecycle-common-java8", build.read_text(encoding="utf-8"),
                             str(build.relative_to(ROOT)))


if __name__ == "__main__":
    unittest.main()
