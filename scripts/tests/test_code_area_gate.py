"""Guards for the one rule that decides whether a card reserves its code row.

Both adapters used to decide it. The JVM one asked "is this an OTP row", so a collapsed HOTP or mOTP
card printed the no-code line or the PIN hint before the card had been revealed — and a card the
projection had concealed printed the same, because the gate did not look at the token it was about to
mask. The Apple one asked "did a code get computed", so a revealed TOTP entry whose code was briefly
unavailable showed nothing where the other hosts say "No code yet".

`VaultCardContent.showsCodeArea` is that rule: a card with a code keeps the row while collapsed and
shows the mask (the cards then keep their height when revealed); a card with nothing to mask gets the
row only once revealed, and then for a reason — an OTP entry with no code yet, an mOTP entry waiting for
its PIN, or an HOTP counter line.

A guard failure means an adapter started deciding this again, or the shared card lost the flag the rule
needs to tell an OTP row from a note.
"""

import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
CONTRACT = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultRenderContract.kt"
PROJECTION = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultCardCodeProjection.kt"
APPLE_ADAPTER = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableCardPresentation.kt"
JVM_ADAPTER = ROOT / "ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultCardPresentation.kt"
CARD = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortablePresentation.kt"
APPLE_HOST = ROOT / "ios/App/Sources/ComposeVaultHost.swift"
TEST = ROOT / "ui-model/src/desktopTest/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultRenderContractTest.kt"


class CodeAreaGateGuardTest(unittest.TestCase):
    def test_the_rule_lives_once_in_the_contract(self):
        text = CONTRACT.read_text(encoding="utf-8")
        self.assertIn("fun showsCodeArea(hasCode: Boolean, isOtp: Boolean, revealed: Boolean,", text)
        self.assertIn("hasCode || (revealed && (isOtp || pinRequired || hasCounter))", text)

    def test_both_adapters_ask_the_rule(self):
        projection = PROJECTION.read_text(encoding="utf-8")
        self.assertIn("val showCodeArea: Boolean = VaultCardContent.showsCodeArea(", projection)
        self.assertIn("hasCode = facts.token != null, isOtp = facts.isOtp, revealed = facts.revealed,", projection)
        for path in (APPLE_ADAPTER, JVM_ADAPTER):
            adapter = path.read_text(encoding="utf-8")
            self.assertIn("VaultCardCodeProjection.from(VaultCardCodeFacts(", adapter)
            self.assertIn("VaultCardRenderProjection.project(", adapter)
        render = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultCardRenderProjection.kt").read_text(encoding="utf-8")
        self.assertIn("showCodeArea = code.showCodeArea", render)
        apple = APPLE_ADAPTER.read_text(encoding="utf-8")
        self.assertIn("token = card.code.takeIf { card.hasCode }", apple)
        jvm = JVM_ADAPTER.read_text(encoding="utf-8")
        self.assertIn("token = card.token, previousToken = card.previousToken, revealed = card.revealed", jvm)
        self.assertNotIn("showCodeArea = card.detailsVisible &&", jvm)

    def test_the_shared_card_can_tell_an_otp_row_from_a_note(self):
        text = CARD.read_text(encoding="utf-8")
        self.assertIn("val isOtp: Boolean = false", text)
        adapter = APPLE_ADAPTER.read_text(encoding="utf-8")
        self.assertIn("isOtp = card.isOtp,", adapter)
        host = APPLE_HOST.read_text(encoding="utf-8")
        # Last in the call, because the exported initializer declares it last and Kotlin/Native
        # matches a Swift call's labels as a sequence: named in the middle, it was "incorrect
        # argument labels in call" on the iOS runner.
        self.assertIn("isOtp: VaultCardPolicy.shared.isOtp(kind: kind),", host)
        self.assertIn("canEdit: entry.kind != .password", host)

    def test_the_rule_is_pinned_by_a_running_test(self):
        pinned = TEST.read_text(encoding="utf-8")
        self.assertIn("fun bothAdaptersReserveTheCodeRowForTheSameCards()", pinned)
        self.assertIn("a collapsed card with a code shows the mask", pinned)
        self.assertIn("a collapsed OTP entry with no code yet", pinned)
        self.assertIn("VaultCardContent.showsCodeArea(case.hasCode, case.isOtp, case.revealed,", pinned)


if __name__ == "__main__":
    unittest.main()
