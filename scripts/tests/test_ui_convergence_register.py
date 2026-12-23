"""The UI convergence plan and the iOS host must not drift apart.

`docs/ui-convergence-plan.md` is the register of known presentation divergences
(DV-01…) and the chunk plan (C0…) for fixing them. Its appendix lists the settings
rows the iPhone currently draws disabled; the authority for that list in code is
`unavailableSettingsRows` in `ComposeVaultHost.swift`. Chunk C5 moves rows between
the two states, so this guard pins the plan's list to the code's: wiring a row in
Swift without updating the plan (or editing the plan without wiring it) fails here
instead of leaving two truths behind.

This proves only that the register and the Swift set agree. It does not prove any
screen renders the same on both builds; that evidence is the Kotlin parity tests,
the sandbox compile and, for the iPhone, a macOS CI run.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
PLAN = ROOT / "docs/ui-convergence-plan.md"
IOS_HOST = ROOT / "ios/App/Sources/ComposeVaultHost.swift"


def plan_unavailable_rows():
    text = PLAN.read_text(encoding="utf-8")
    appendix = text.split("## Appendix: iOS unavailable settings rows (C5)", 1)[1]
    return set(re.findall(r"- `([a-zA-Z]+)`", appendix))


def swift_unavailable_rows():
    text = IOS_HOST.read_text(encoding="utf-8")
    match = re.search(r"unavailableSettingsRows: Set<String> = \[(.*?)\]", text, re.S)
    if match is None:
        raise AssertionError("unavailableSettingsRows not found in ComposeVaultHost.swift")
    return set(re.findall(r'"([^"]+)"', match.group(1)))


class UiConvergenceRegisterTest(unittest.TestCase):
    def test_plan_lists_exactly_the_rows_ios_disables(self):
        self.assertEqual(
            swift_unavailable_rows(), plan_unavailable_rows(),
            "docs/ui-convergence-plan.md appendix and ComposeVaultHost.swift "
            "unavailableSettingsRows disagree; update both in the same change (chunk C5)",
        )

    def test_every_register_entry_is_present(self):
        text = PLAN.read_text(encoding="utf-8")
        for number in range(1, 17):
            self.assertIn("DV-%02d" % number, text, "divergence DV-%02d lost from the register" % number)

    def test_every_chunk_is_present(self):
        text = PLAN.read_text(encoding="utf-8")
        for number in range(0, 10):
            self.assertIn("C%d —" % number, text, "chunk C%d lost from the plan" % number)


if __name__ == "__main__":
    unittest.main()
