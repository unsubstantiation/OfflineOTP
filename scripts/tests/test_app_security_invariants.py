"""Application security invariants the build must keep on its own, without root detection or nags.

The posture (see docs/vault-security-hardening.md) is that a rooted device is the user's choice and
is not blocked — but root is also not given any extra foothold by this application. Root can already
read the process and the private files; what it cannot be allowed to do is reach this app's IPC
surface without the signature, or find the app shipping a debuggable build, a network channel, or a
backup path. These are the invariants a release must never lose, pinned here so gaining one of them
is a deliberate, reviewable act rather than a quiet drift.

* the source manifest opts out of platform backup and transfer;
* nothing is declared that this app does not need to be: no services, no providers, and the single
  receiver carries the signature permission;
* the only exported activity is the launcher/import surface, and every other exported component is
  signature-permissioned;
* no build file turns on `debuggable`, and the release signing config stays on (v1 + v4);
* the manifest has no network-security-config and no cleartext-traffic opt-in.
"""

import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
MANIFEST = ROOT / "app/src/main/AndroidManifest.xml"


def manifest_text():
    return MANIFEST.read_text(encoding="utf-8")


def exported_components(text):
    components = []
    for match in re.finditer(r"<(activity|receiver|service|provider)\b([^>]*)>", text, re.DOTALL):
        tag, attrs = match.groups()
        if 'android:exported="true"' in attrs:
            name = re.search(r'android:name="([^"]+)"', attrs)
            components.append((tag, name.group(1) if name else "?", attrs))
    return components


class AppSecurityInvariantsTest(unittest.TestCase):
    def test_platform_backup_is_disabled(self):
        text = manifest_text()
        self.assertIn('android:allowBackup="false"', text)
        self.assertIn('android:fullBackupContent=', text)
        self.assertIn('android:dataExtractionRules=', text)

    def test_no_service_or_provider_is_declared(self):
        text = manifest_text()
        self.assertNotRegex(text, r"<service\b")
        self.assertNotRegex(text, r"<provider\b")

    def test_exported_components_are_launcher_or_signature_permissioned(self):
        for tag, name, attrs in exported_components(manifest_text()):
            if tag == "activity" and name == ".Activities.MainActivity":
                # The launcher and the otpauth import surface. Intentional, and its grants are
                # enforced by the confirmation flow after vault authentication.
                continue
            self.assertIn('android:permission="${applicationId}.permission.CONTROL_VAULT"', attrs,
                          "%s %s is exported without the signature permission" % (tag, name))

    def test_the_ipc_permission_is_signature_scoped(self):
        text = manifest_text()
        match = re.search(r"<permission\b[^>]*>", text)
        self.assertIsNotNone(match)
        self.assertIn('android:protectionLevel="signature"', match.group(0))

    def test_no_cleartext_network_opt_in_and_no_extra_network_config(self):
        text = manifest_text()
        self.assertNotIn("usesCleartextTraffic", text)
        self.assertNotIn("networkSecurityConfig", text)

    def test_no_build_file_enables_debuggable(self):
        for path in ROOT.rglob("*.gradle"):
            if any(part in (".git", "build", "node_modules") for part in path.parts):
                continue
            self.assertNotRegex(path.read_text(encoding="utf-8"), r"debuggable\s*(=|true)",
                                "%s enables a debuggable build" % path)

    def test_release_signing_stays_on(self):
        app_build = (ROOT / "app/build.gradle").read_text(encoding="utf-8")
        self.assertIn("enableV1Signing = true", app_build)
        self.assertIn("enableV4Signing = true", app_build)


if __name__ == "__main__":
    unittest.main()
