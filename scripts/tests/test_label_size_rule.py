"""Guards for the one reading of a stored card-label size.

The setting is `ui_label_size_sp` / `pref_label_size_sp`: `0` means "no explicit size" and any other
number is a size in the supported 12..24 sp band. Three hosts read it, and they read it three ways.

The phone clamped a stored value up to 12 before the shared rule saw it, so a stored `0` — what an
imported preferences file carries for "default" — reached the card display dialog as an explicit 12 sp,
a size that is not even one of the dialog's options, while the cards themselves rendered at the phone's
default of 18. The desktop and the iPhone kept their own copy of the band test and *threw away* an
out-of-band value instead of clamping it: a stored 7 rendered at 12 sp on the shared rule and at the
host default on those two, and a stored 99 at 24 sp against the default.

`PortableTapMode.normalizeLabelSizeSp` is that rule and it already existed — the presenter and the
shared dialog call it. The readers now call it too. A guard failure means a host started interpreting a
stored size itself again.
"""

import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
RULE = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortablePresentation.kt"
ANDROID_PORT = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/AndroidPreferencesPort.kt"
DESKTOP_CONTROL = ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/VaultController.kt"
IOS_STORE = ROOT / "ios/App/Sources/VaultStore.swift"
APPLE_CARD = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableCardPresentation.kt"
PRESENTER = ROOT / "ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultPresenter.kt"
UI_STATE = ROOT / "ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultUiState.kt"
DESKTOP_TEST = ROOT / "desktop/src/test/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopCardDisplayAtomicTest.kt"
RULE_TEST = ROOT / "ui-model/src/desktopTest/kotlin/com/fairuniversal/offlineotp/ui/vault/PortablePresentationTest.kt"


class LabelSizeRuleGuardTest(unittest.TestCase):
    def test_the_rule_lives_once_and_says_what_zero_means(self):
        text = RULE.read_text(encoding="utf-8")
        self.assertIn("fun normalizeLabelSizeSp(value: Int): Int =", text)
        self.assertIn("if (value <= 0) 0 else value.coerceIn(12, 24)", text)

    def test_the_phone_reads_a_stored_size_through_the_rule(self):
        text = ANDROID_PORT.read_text(encoding="utf-8")
        self.assertIn("labelSizeSp = PortableTapMode.normalizeLabelSizeSp(getLabelSize()),", text)
        self.assertNotIn("coerceAtLeast(12)", text,
                         "the phone clamps a stored size before the shared rule sees it again")

    def test_the_desktop_reads_a_stored_size_through_the_rule(self):
        text = DESKTOP_CONTROL.read_text(encoding="utf-8")
        self.assertIn("fun savedLabelSizeSp(): Int = try {", text)
        self.assertIn("com.fairuniversal.offlineotp.ui.portable.PortableTapMode.normalizeLabelSizeSp(", text)
        self.assertNotIn("if (raw == 0 || raw in 12..24) raw else 0", text,
                         "the desktop controller tests the band itself again")

    def test_the_iphone_reads_a_stored_size_through_the_rule(self):
        text = IOS_STORE.read_text(encoding="utf-8")
        self.assertIn(
            "Int(PortableTapMode.companion.normalizeLabelSizeSp(value: raw.map { Int32(clamping: $0) } ?? displayDefaults.labelSizeSp))", text)
        self.assertNotIn("guard let raw, raw == 0 || (12...24).contains(raw) else { return 0 }", text,
                         "the iPhone carries its own band test again")

    def test_zero_still_means_no_explicit_size_where_the_card_is_built(self):
        # The readers normalise; the two card builders — the Apple card and the one mapper the JVM
        # hosts share — must keep treating 0 as "no explicit size", not as a size of its own.
        for path in (APPLE_CARD, UI_STATE):
            self.assertIn("takeIf { it > 0 }", path.read_text(encoding="utf-8"), path.name)
        # The presenter applies a stored selection through that mapper instead of building the
        # appearance field by field, so the 0 rule cannot be bypassed on either JVM host.
        self.assertIn("appearance = VaultAppearance.from(selection", PRESENTER.read_text(encoding="utf-8"))

    def test_the_reading_is_pinned_by_running_tests(self):
        self.assertIn("fun aStoredLabelSizeIsReadThroughTheSharedRule()",
                      DESKTOP_TEST.read_text(encoding="utf-8"))
        rule_test = RULE_TEST.read_text(encoding="utf-8")
        for value in ("normalizeLabelSizeSp(18)", "normalizeLabelSizeSp(0)", "normalizeLabelSizeSp(7)",
                      "normalizeLabelSizeSp(99)"):
            self.assertIn(value, rule_test)


if __name__ == "__main__":
    unittest.main()
