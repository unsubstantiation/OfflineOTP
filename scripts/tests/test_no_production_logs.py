"""No production code prints to a log, a console, or a stack-trace sink.

The rule this pins is absolute: this application has no log output at all. A log is the cheapest
way to move a secret across a trust boundary the app does not control — logcat is readable by other
apps' tooling, desktop consoles end up in terminal scrollback, CI logs are retained and often
public — so the cheapest complete answer is: there are no logs to leak. This test is the reason the
absence is a fact of the build rather than a convention someone remembers.
"""

import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
PRODUCTION_ROOTS = [ROOT / "app", ROOT / "jvm-adapters", ROOT / "desktop", ROOT / "desktop-compose",
                    ROOT / "shared-domain", ROOT / "ui", ROOT / "ui-foundation", ROOT / "jvm-adapters",
                    ROOT / "ios" / "App", ROOT / "ios" / "Sources"]

# Source-set segments that hold test or tooling code, not the shipped application.
NON_PRODUCTION_SEGMENTS = {"test", "tests", "commontest", "androidtest", "desktoptest",
                           "jvmhosttest", "iostest", "nativetest", "integrationtest"}

PATTERNS = [
    (re.compile(r"\bLog\.(v|d|i|w|e|wtf)\s*\("), "android.util.Log"),
    (re.compile(r"\bprintStackTrace\s*\("), "printStackTrace"),
    (re.compile(r"\bSystem\.(out|err)\b"), "System.out/err"),
    (re.compile(r"\bprintln\s*\("), "println"),
    (re.compile(r"\bprint\s*\("), "print"),
    (re.compile(r"\bNSLog\s*\("), "NSLog"),
    (re.compile(r"\bos_log\w*\s*\("), "os_log"),
    (re.compile(r"\bConsole\.(log|info|warn|error|debug)\s*\("), "console"),
]


def production_sources():
    for root in PRODUCTION_ROOTS:
        if not root.is_dir():
            continue
        for path in root.rglob("*"):
            if path.suffix not in (".kt", ".swift", ".java"):
                continue
            if any(part.lower() in NON_PRODUCTION_SEGMENTS for part in path.parts):
                continue
            yield path


class NoProductionLogsTest(unittest.TestCase):
    def test_no_production_source_logs_anything(self):
        offenders = []
        for path in production_sources():
            for number, line in enumerate(path.read_text(encoding="utf-8").splitlines(), 1):
                for pattern, name in PATTERNS:
                    if pattern.search(line):
                        offenders.append("%s:%d: %s" % (path.relative_to(ROOT), number, name))
        self.assertEqual([], offenders, "production code must not log:\n" + "\n".join(offenders))


if __name__ == "__main__":
    unittest.main()
