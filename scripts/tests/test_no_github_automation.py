"""Restrict repository automation to the reviewed per-platform build workflows.

The Apple lanes (`macos.yml`, `ios.yml`) are dispatch-only: no pull request spends a macOS
runner, because the Debian and Windows lanes already validate the shared desktop code on every
PR and the Apple runners are spent on demand instead.
"""
import os
import unittest

import yaml
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SKIP_DIRS = {".git", ".gradle", ".cache", ".venv", "build", "node_modules", "reports", "__pycache__"}


def published_stem(name):
    # Strip only a known terminal extension; keep the complete versioned artifact stem.
    # Retain compound-extension support for historical archive fixtures.
    for suffix in (".tar.gz", ".zip", ".ipa", ".apk"):
        if name.endswith(suffix):
            return name[: -len(suffix)]
    return Path(name).stem


class NoGithubAutomationTest(unittest.TestCase):
    def test_only_reviewed_workflows_and_no_local_actions(self):
        workflow_dir = ROOT / ".github/workflows"
        workflows = [path for pattern in ("*.yml", "*.yaml") for path in workflow_dir.glob(pattern)]
        actions = []
        for directory, dirs, files in os.walk(ROOT):
            dirs[:] = [name for name in dirs if name not in SKIP_DIRS]
            actions.extend(Path(directory) / name for name in files if name in {"action.yml", "action.yaml"})
        self.assertEqual({"android.yml", "windows.yml", "debian.yml", "macos.yml", "ios.yml"},
                         {path.name for path in workflows})
        self.assertEqual([], [str(path.relative_to(ROOT)) for path in actions])

    def test_workflows_are_read_only_pinned_and_upload_only_artifacts(self):
        workflows = ROOT / ".github/workflows"
        for name in ("android.yml", "windows.yml", "debian.yml", "macos.yml", "ios.yml"):
            text = (workflows / name).read_text(encoding="utf-8")
            self.assertIn("workflow_dispatch:", text)
            workflow = yaml.safe_load(text)
            events = workflow[True] if True in workflow else workflow['on']
            if name in ("macos.yml", "ios.yml"):
                # The Apple lanes spend a macOS runner, which the repository does not spend on
                # pull requests: dispatch-only, so no PR ever waits on one.
                self.assertNotIn("pull_request", events, f"{name} must not run Apple runners on PRs")
                self.assertNotIn("push", events)
            else:
                self.assertIn("pull_request", events, f"{name} must validate relevant PR changes")
                self.assertEqual(["master"], events["pull_request"]["branches"])
                paths = events["pull_request"]["paths"]
                for shared_root in ("shared-domain/**", "ui-contract/**", "ui-foundation/**"):
                    self.assertIn(shared_root, paths, f"{name} must build shared UI changes")
                platform_root = "app/**" if name == "android.yml" else "desktop-compose/**"
                self.assertIn(platform_root, paths, f"{name} must build its host changes")
                self.assertIn("push:\n    branches: [master]", text)
            self.assertIn("contents: read", text)
            self.assertNotIn("pull-requests: write", text)
            # A workflow may contain several jobs; every upload must use the single reviewed pin.
            uploads = text.count("actions/upload-artifact@")
            self.assertGreaterEqual(uploads, 1)
            self.assertEqual(
                uploads,
                text.count("actions/upload-artifact@cf430e030ddbb5b0abf93d22962f4752f3646cd9 # v7.0.2"))
            self.assertIn("if-no-files-found: error", text)
            # Windows, Debian and macOS publish a SHA256SUMS.txt beside the desktop archive; the
            # Android APKs are store-bound and the iOS .ipa is unsigned, so neither publishes one.
            if name in ("windows.yml", "debian.yml", "macos.yml"):
                self.assertIn("SHA256SUMS.txt", text)
            else:
                self.assertNotIn("SHA256SUMS.txt", text)
            self.assertNotIn("contents: write", text)
            self.assertNotIn("gh release", text)
            reviewed_tags = {
                "Swatinem/rust-cache@v2",
                "gradle/actions/setup-gradle@v4",
                "taiki-e/install-action@v2",
                "actions/cache@v4",
            }
            for line in text.splitlines():
                if "uses:" in line:
                    ref = line.split("uses:", 1)[1].strip().split()[0]
                    if ref not in reviewed_tags:
                        self.assertRegex(line, r"uses: [\w./-]+@[0-9a-f]{40}(?:\s|$)")

    def test_shared_ui_pull_requests_trigger_the_free_lanes_and_never_the_apple_ones(self):
        workflows = ROOT / ".github/workflows"
        for name in ("android.yml", "debian.yml", "windows.yml"):
            parsed = yaml.safe_load((workflows / name).read_text())
            events = parsed[True] if True in parsed else parsed["on"]
            self.assertEqual(["master"], events["pull_request"]["branches"], name)
        for name in ("macos.yml", "ios.yml"):
            parsed = yaml.safe_load((workflows / name).read_text())
            events = parsed[True] if True in parsed else parsed["on"]
            self.assertNotIn("pull_request", events, f"{name} must not run Apple runners on PRs")

        android = yaml.safe_load((workflows / "android.yml").read_text())
        android_jobs = android["jobs"]
        for job in ("debug-build", "compose-validation"):
            self.assertIn("github.event_name == 'pull_request'", android_jobs[job]["if"], job)

        # Release signing remains master-only even though unsigned PR validation is automatic.
        signing = (workflows / "android.yml").read_text(encoding="utf-8")
        self.assertIn("if: github.ref == 'refs/heads/master' && !inputs.backup-only", signing)

    def test_release_downloads_have_no_outer_archive_or_checksum(self):
        expected = {
            "android": ["offlineotp-android-fdroid-${{ env.BUILD_VERSION }}.apk", "offlineotp-android-play-${{ env.BUILD_VERSION }}.apk"],
            "windows": ["offlineotp-windows-x64-${{ env.BUILD_VERSION }}.zip", "SHA256SUMS.txt"],
            "debian": ["offlineotp-debian12-x64-${{ env.BUILD_VERSION }}.zip", "SHA256SUMS.txt"],
            "macos": ["offlineotp-macos-arm64-${{ env.BUILD_VERSION }}.zip", "SHA256SUMS.txt"],
            "ios": ["offlineotp-ios-unsigned-${{ env.BUILD_VERSION }}.ipa"],
        }
        for platform, files in expected.items():
            text = (ROOT / f".github/workflows/{platform}.yml").read_text()
            if platform in ("android", "ios"):
                self.assertNotIn("SHA256SUMS.txt", text)
            workflow = yaml.safe_load(text)
            uploads = [step["with"] for job in workflow["jobs"].values()
                       for step in job.get("steps", [])
                       if step.get("uses", "").startswith("actions/upload-artifact@")
                       and str(step.get("with", {}).get("path", "")).startswith("artifacts/")]
            paths = []
            for upload in uploads:
                paths.extend(line.strip() for line in str(upload["path"]).splitlines() if line.strip())
                self.assertIs(upload["archive"], False)
                self.assertEqual("error", upload["if-no-files-found"])
            self.assertEqual(sorted(f"artifacts/{file}" for file in files), sorted(paths))
            for upload, file in zip(uploads, files):
                if "name" in upload:
                    self.assertEqual(published_stem(file), upload["name"])

    def test_workflow_outputs_are_platform_specific(self):
        workflows = ROOT / ".github/workflows"
        android = (workflows / "android.yml").read_text(encoding="utf-8")
        windows = (workflows / "windows.yml").read_text(encoding="utf-8")
        debian = (workflows / "debian.yml").read_text(encoding="utf-8")
        self.assertIn(":app:assembleFdroidRelease", android)
        self.assertIn(":app:assemblePlayRelease", android)
        self.assertIn("apksigner", android)
        setup_pin = "android-actions/setup-android@be39fa834029ff78f1a44aa3bb0819b8fc2bd8fd # v4.0.4"
        setups = android.count("android-actions/setup-android@")
        self.assertGreaterEqual(setups, 1)
        self.assertEqual(setups, android.count(setup_pin))
        self.assertEqual(setups, android.count("cmdline-tools-version: '15859902'"))
        self.assertIn("runs-on: windows-2022", windows)
        self.assertIn(":desktop-compose:packageDesktop", windows)
        self.assertIn("OfflineOTP.exe", windows)
        self.assertIn("container: debian:bookworm-slim", debian)
        self.assertIn(":desktop-compose:packageDesktop", debian)
        self.assertIn("OfflineOTP/bin/OfflineOTP", debian)

    def test_the_macos_workflow_builds_and_packs_a_native_app_bundle(self):
        macos = (ROOT / ".github/workflows/macos.yml").read_text(encoding="utf-8")
        # Apple silicon runner, so the artifact name has to say arm64 rather than x64.
        self.assertIn("macos-15", macos)
        self.assertIn(":desktop-compose:packageDesktop", macos)
        self.assertIn("offlineotp-macos-arm64-${{ env.BUILD_VERSION }}", macos)
        # jpackage emits a .app bundle on macOS; its launcher is what proves the build worked.
        self.assertIn("desktop-compose/build/release/OfflineOTP.app", macos)
        self.assertIn("Contents/MacOS/OfflineOTP", macos)
        # The icon is generated, not committed, and handed to the task through a property.
        self.assertIn("python3 scripts/branding/generate-macos-icon.py --output build/offlineotp.icns", macos)
        self.assertIn('-PmacIconFile="$PWD/build/offlineotp.icns"', macos)
        # ditto keeps the bundle intact; a plain zip flattens its symlinks and exec bits.
        self.assertIn("ditto -c -k --sequesterRsrc --keepParent", macos)
        self.assertNotIn("zip -r", macos)
        self.assertIn("codesign --verify --strict", macos)
        # The macOS archive ships a checksum the way the Windows and Debian ones do.
        self.assertIn("SHA256SUMS.txt", macos)

    def test_the_macos_icon_is_generated_rather_than_committed(self):
        self.assertFalse((ROOT / "desktop/packaging/offlineotp.icns").exists(),
                         "the .icns is generated from offlineotp.png by the macOS job")
        gradle = (ROOT / "desktop-compose/build.gradle").read_text(encoding="utf-8")
        self.assertIn("project.hasProperty('macIconFile')", gradle)
        # Only macOS may use the .icns; Windows keeps the .ico and Linux the PNG.
        self.assertIn("osName.contains('mac') ? macIcon : null", gradle)


if __name__ == "__main__":
    unittest.main()
