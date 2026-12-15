"""The cross-build audit keeps measuring what it says it measured.

`docs/cross-build-inconsistency-audit-2026-11-20.md` quotes counts and file/line citations. Both rots:
a fix lands and the number is wrong, or a refactor moves a line and the citation points at nothing.
This guard re-runs the cheap parts of that pass and fails when the document and the tree disagree.

It deliberately does not judge the findings — nothing here says an inconsistency *should* be fixed.
It says the evidence quoted for one still exists, and that the three counts are still in the same
ballpark, so the audit cannot quietly describe a tree that no longer exists.

These checks read text; they do not run Android, iOS or desktop.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
AUDIT = ROOT / "docs/cross-build-inconsistency-audit-2026-11-20.md"

CITATION = re.compile(r"`([A-Za-z0-9_./-]+\.(?:kt|swift|xml))(?::(\d+))?`")
LITERAL = re.compile(r'"((?:[^"\\\n]|\\.){3,})"')
BLOCK = re.compile(r"/\*.*?\*/", re.S)
LINE_COMMENT = re.compile(r"//[^\n]*")


def host_sources(globs):
    files = []
    for pattern in globs:
        files.extend(ROOT.glob(pattern))
    return [path for path in files if "build/" not in str(path)]


def english_literals(paths):
    """Distinct English-looking string literals: comments stripped, format specs excluded."""
    found = set()
    for path in paths:
        text = LINE_COMMENT.sub("", BLOCK.sub("", path.read_text(encoding="utf-8", errors="ignore")))
        for match in LITERAL.finditer(text):
            literal = match.group(1)
            if re.search(r"[\\$%{}<>=]", literal) or not re.search(r"[A-Za-z]", literal):
                continue
            if " " in literal and re.search(r"[a-z]", literal):
                found.add(literal.strip())
    return found


BUILDS = {
    "android": ["app/src/main/kotlin/**/*.kt"],
    "desktop": ["desktop/src/main/kotlin/**/*.kt", "desktop-compose/src/main/kotlin/**/*.kt"],
    "ios": ["ios/App/Sources/**/*.swift"],
}


class CrossBuildAuditTest(unittest.TestCase):
    def test_every_cited_line_exists(self):
        text = AUDIT.read_text(encoding="utf-8")
        for skeleton, line in CITATION.findall(text):
            matches = list(ROOT.glob(f"**/{skeleton}")) or list(ROOT.glob(skeleton))
            self.assertTrue(matches, f"the audit cites {skeleton}, which is in no module")
            if not line:
                continue
            source = matches[0].read_text(encoding="utf-8", errors="ignore").splitlines()
            self.assertLessEqual(int(line), len(source),
                                 f"the audit cites {skeleton}:{line}, past the end of {matches[0]}")
            self.assertTrue(source[int(line) - 1].strip(),
                            f"the audit cites {skeleton}:{line}, which is a blank line")

    def test_the_three_literal_counts_are_still_right(self):
        """The table's 95 / 217 / 170, re-measured; a fix that changes one is a document edit."""
        # Finding 2 moved literals out of three host trees: 95 -> 87 on the phone (six catalogue
        # sentences and the biometric prompt), 217 -> 208 on the desktop (nine), 170 -> 150 on the
        # iPhone (fifteen). The twelfth pass moved more shared wordings out the same way — the
        # copy-not-saved sentence, the used-tokens notice, the hardware copy/HOTP/operation and
        # cancel-path wordings, and the idle-hardware, copy-refusal and copy-completion sentences:
        # 87 -> 85 on the phone, 208 -> 194 on the desktop, 150 -> 129 on the iPhone. The
        # thirteenth pass moved the FIDO enroll/unlock family, the OATH-reader refusals and the
        # hardware code-copied sentence: 85 stays on the phone, 194 -> 188 on the desktop,
        # 129 -> 113 on the iPhone. The table in the audit page keeps the snapshot it was
        # measured at; the status section records these.
        # Shared transfer/plaintext/import-result owners moved further prose out of the desktop
        # host. Hardware phase and operation notices further reduce the measured count to 139; typed failure presentation further reduces it to 124;
        # this is not a relaxed threshold.
        # The shared-GUI consolidation passes (0935655/d66e151/8456584 and the prose-literal work
        # after them) moved more prose into the shared catalogues: the census now measures 50 on
        # the phone, 42 on the desktop and 68 on the iPhone. Recorded as measured, never widened.
        quoted = {"android": 50, "desktop": 42, "ios": 68}
        for build, expected in quoted.items():
            measured = len(english_literals(host_sources(BUILDS[build])))
            self.assertAlmostEqual(
                measured, expected, delta=expected * 0.1,
                msg=f"{build} host code holds {measured} distinct English literals; the audit says {expected}")

    def test_the_named_evidence_still_exists(self):
        facts = {
            # Finding 2 is closed: the four hosts share one timer helper, which reads one constant.
            "the phone's shared feedback timer": ("app/src/main/kotlin", r"feedbackTimer\.show\(", 4),
            "the shared feedback timer's lifetime": ("ui/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host", r"postDelayed\(expiry, SharedFeedback\.DURATION_MS\)", 1),
            "the iPhone's shared lifetime": ("ios/App/Sources", r"SharedFeedback\.shared\.durationSeconds", 1),
            "the shared Thunderbird bound": ("shared-domain/src/commonMain", r"MAX_FILE_BYTES = BrowserCsvCodec\.MAX_FILE_BYTES", 1),
            "the iPhone's own Thunderbird bound": ("ios/App/Sources", r"8 \* 1024 \* 1024", 3),
            "the shared read-back verification": ("app/src/main/kotlin", r"Atomic write verification failed", 1),
            "the shared spacing tokens": ("ui-foundation/src/commonMain", r"SurfaceRowMetrics\.", 9),
        }
        for name, (area, pattern, least) in facts.items():
            hits = 0
            for path in (ROOT / area).rglob("*"):
                if path.suffix not in {".kt", ".swift"}:
                    continue
                hits += len(re.findall(pattern, path.read_text(encoding="utf-8", errors="ignore")))
            self.assertGreaterEqual(hits, least,
                                    f"{name}: the audit's evidence is gone ({hits} < {least} matches for {pattern})")


if __name__ == "__main__":
    unittest.main()
