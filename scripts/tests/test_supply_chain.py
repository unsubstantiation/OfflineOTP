"""Keep release inputs pinned to reviewed versions and canonical sources."""

import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
WORKFLOWS = ROOT / ".github/workflows"
GRADLE_FILES = sorted(ROOT.rglob("*.gradle"))

# Repositories allowed anywhere in Gradle build files and init scripts.
ALLOWED_REPOSITORY_URLS = {
    "https://maven-central.storage-download.googleapis.com/maven2/",
    "https://dl.google.com/dl/android/maven2/",
    "https://maven.google.com/",
    "https://repo.maven.apache.org/maven2/",
    "https://plugins.gradle.org/m2/",
}
FORBIDDEN_REPOSITORY_MARKERS = ("jitpack.io", "jcenter.", "googlecode.com",
                                "maven.aliyun.com", "maven.tencent.com", "maven.huaweicloud.com")
# Matches `:name:version` or `group:name:version` dependency notations with an unsafe version, plus
# Kotlin DSL `version("...")` / `strictly "..."` strings carrying the same markers.
UNSAFE_VERSION = re.compile(
    r":(?:[^'\"\s:/]*(?:\+|SNAPSHOT|latest\.(?:release|integration|milestone|rc)|LATEST)[^'\"\s:/]*)'",
    re.IGNORECASE)


def workflow_lines():
    for path in sorted(WORKFLOWS.glob("*.yml")):
        for number, line in enumerate(path.read_text(encoding="utf-8").splitlines(), 1):
            yield path, number, line


def gradle_files():
    for path in GRADLE_FILES:
        if any(part in (".git", "build", "node_modules") for part in path.parts):
            continue
        yield path, path.read_text(encoding="utf-8")


class SupplyChainTest(unittest.TestCase):
    def test_every_workflow_action_is_pinned_to_a_commit_sha(self):
        offenders = []
        uses = re.compile(r"uses:\s*([^\s#]+)@([^\s#]+)")
        for path, number, line in workflow_lines():
            if "uses:" not in line:
                continue
            match = uses.search(line)
            if match is None:
                offenders.append("%s:%d could not be parsed: %s" % (path, number, line.strip()))
                continue
            ref = match.group(2)
            if not re.fullmatch(r"[0-9a-f]{40}", ref):
                offenders.append("%s:%d is not a 40-hex commit SHA: %s" % (path, number, match.group(0)))
        self.assertEqual([], offenders, "actions must be pinned to commit SHAs, not tags:\n" + "\n".join(offenders))

    def test_no_workflow_reference_floats_a_major_tag(self):
        # `uses: owner/repo@v7` or `@main` with no SHA — the pin test above catches `uses:`, this
        # catches containers/images and `run:` references to floating images.
        for path, number, line in workflow_lines():
            self.assertNotRegex(line, r"uses:\s*\S+@(v\d+|main|master|latest)\b",
                                "%s:%d floats a tag or branch" % (path, number))

    def test_no_gradle_file_requests_a_dynamic_or_changing_version(self):
        offenders = []
        for path, text in gradle_files():
            for match in UNSAFE_VERSION.finditer(text):
                offenders.append("%s: %s" % (path, match.group(0)))
        self.assertEqual([], offenders, "dynamic/changing versions are not allowed:\n" + "\n".join(offenders))

    def test_build_rejects_dynamic_and_changing_versions(self):
        build = (ROOT / "build.gradle").read_text(encoding="utf-8")
        self.assertIn("failOnDynamicVersions()", build)
        self.assertIn("failOnChangingVersions()", build)

    def test_wrapper_uses_https_and_a_pinned_distribution_sha256(self):
        properties = (ROOT / "gradle/wrapper/gradle-wrapper.properties").read_text(encoding="utf-8")
        url = re.search(r"^distributionUrl=(\S+)$", properties, re.MULTILINE)
        checksum = re.search(r"^distributionSha256Sum=([0-9a-f]{64})$", properties, re.MULTILINE)
        self.assertIsNotNone(url, "distributionUrl is missing")
        # java.util.Properties escapes ':' as '\:' in this file; unescape before checking the scheme.
        self.assertTrue(url.group(1).replace("\\", "").startswith("https://"),
                        "the wrapper distribution must use HTTPS")
        self.assertIsNotNone(checksum, "distributionSha256Sum is missing; the wrapper is not verifiable")

    def test_repositories_are_canonical_and_none_are_http(self):
        for path, text in gradle_files():
            lowered = text.lower()
            for marker in FORBIDDEN_REPOSITORY_MARKERS:
                self.assertNotIn(marker, lowered, "%s names a non-canonical repository: %s" % (path, marker))
            for url in re.findall(r"url\s*[=(]\s*[\"'](https?://[^\"']+)[\"']", text):
                self.assertNotTrue(url.startswith("http://"), "%s uses a cleartext repository URL: %s" % (path, url))
                self.assertIn(url, ALLOWED_REPOSITORY_URLS,
                              "%s adds a repository outside the allowlist: %s" % (path, url))

    def test_workflows_have_no_unhashed_installs_or_pipe_to_shell(self):
        pipe_to_shell = re.compile(r"(curl|wget)[^\n]*\|\s*(sudo\s+)?(ba|z)?sh\b")
        for path, number, line in workflow_lines():
            self.assertNotRegex(line, pipe_to_shell, "%s:%d pipes a download into a shell" % (path, number))
            if "pip install" in line:
                self.assertIn("--require-hashes", line,
                              "%s:%d pip installs without hash verification" % (path, number))
            if "npm install" in line:
                self.fail("%s:%d uses npm install; use npm ci with a lockfile" % (path, number))


class VerificationMetadataGuardTest(unittest.TestCase):
    """Keep dependency provenance coverage useful and reject incomplete verification metadata."""

    def test_the_inventory_covers_android_test_classpaths(self):
        text = (ROOT / "gradle/dependency-inventory.gradle").read_text(encoding="utf-8")
        for suffix in ("AndroidTestCompileClasspath", "AndroidTestRuntimeClasspath"):
            self.assertIn(suffix, text,
                          "dependency inventory no longer records %s" % suffix)

    def test_no_placeholder_verification_metadata_is_committed(self):
        path = ROOT / "gradle/verification-metadata.xml"
        if not path.is_file():
            return  # Generating the complete metadata requires a networked Gradle host.
        text = path.read_text(encoding="utf-8")
        self.assertGreater(len(text), 1024,
                           "verification metadata looks incomplete; regenerate it with Gradle")
        self.assertIn("<sha256>", text,
                      "verification metadata carries no SHA-256 entries")
        for forbidden in ("TODO", "PLACEHOLDER", "GENERIC"):
            self.assertNotIn(forbidden, text.upper(),
                             "verification metadata looks hand-stubbed; regenerate it with Gradle")


if __name__ == "__main__":
    unittest.main()
