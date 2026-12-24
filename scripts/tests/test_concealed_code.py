"""Guards for the one rule that conceals a code the user has not revealed.

Three spellings of "hide the digits" shipped: the JVM frame adapter pre-masked each card with its own
copy of the mask character, the render contract masked again, and the Apple adapter substituted the
fixed string `"••• •••"` — six dots for every code, whatever its length or grouping. So a concealed
8-digit code read `•• ••• •••` on the phone and the desktop and six dots on the iPhone, and the two
mask characters had to be kept in step by hand.

`VaultCardContent` is now the only masker: it replaces every character of the grouped code with
`MASK_CHARACTER`, keeps the grouping spaces, and drops the previous code outright. Both frames carry
the code and the visibility flag and let the contract decide what may be drawn.

A guard failure means a host started concealment itself again — a second mask character, a fixed
placeholder, or a frame that pre-masks before the contract sees it.
"""

import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
CONTRACT = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultRenderContract.kt"
PROJECTION = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultCardCodeProjection.kt"
APPLE_ADAPTER = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableCardPresentation.kt"
JVM_ADAPTER = ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultCardPresentation.kt"
TOKEN_DISPLAY = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/TokenDisplay.kt"
APPLE_HOST = ROOT / "ios/App/Sources/ComposeVaultHost.swift"
CONTRACT_TEST = ROOT / "jvm-adapters/src/test/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultRenderContractTest.kt"
RENDERER = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedVaultComponents.kt"


class ConcealedCodeGuardTest(unittest.TestCase):
    def setUp(self):
        self.contract = CONTRACT.read_text()

    def test_the_contract_owns_the_mask_character(self):
        self.assertIn("const val MASK_CHARACTER = '\\u2022'", self.contract)
        self.assertIn("if (tokenVisible) value else mask(value)", self.contract)
        self.assertIn("code.map { if (it == ' ') ' ' else MASK_CHARACTER }", self.contract)
        self.assertIn("val previousToken: String? = previousToken?.takeIf { tokenVisible }", self.contract)

    def test_the_apple_adapter_passes_the_code_instead_of_a_placeholder(self):
        adapter = APPLE_ADAPTER.read_text()
        self.assertIn("token = card.code.takeIf { card.hasCode }", adapter)
        self.assertNotIn("••• •••", adapter, "a fixed placeholder cannot match every code shape")
        self.assertIn("VaultCardRenderProjection.project(", adapter)
        render = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultCardRenderProjection.kt").read_text()
        self.assertIn("token = code.token, tokenVisible = code.tokenVisible", render)
        self.assertIn("val tokenVisible: Boolean = facts.token != null && facts.revealed", PROJECTION.read_text())

    def test_the_jvm_adapter_passes_the_code_and_the_flag(self):
        adapter = JVM_ADAPTER.read_text()
        self.assertIn("token = card.token, previousToken = card.previousToken, revealed = card.revealed", adapter)
        self.assertIn("VaultCardRenderProjection.project(", adapter)
        render = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultCardRenderProjection.kt").read_text()
        self.assertIn("token = code.token, tokenVisible = code.tokenVisible", render)
        self.assertIn("val tokenVisible: Boolean = facts.token != null && facts.revealed", PROJECTION.read_text())
        self.assertNotIn("TokenDisplay.mask", adapter, "the frame adapter masks before the contract sees it")
        self.assertNotIn("mask(", adapter)

    def test_no_second_mask_character_exists(self):
        display = TOKEN_DISPLAY.read_text()
        self.assertNotIn("fun mask(", display)
        self.assertNotIn("MASK_CHARACTER", display)
        cards = (ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultCards.kt").read_text()
        self.assertIn("VaultCardContent::mask", cards, "the JVM frame must use the contract's mask")
        self.assertNotIn("\u2022", cards)

    def test_the_apple_host_hands_over_the_code_and_the_visibility_flag(self):
        host = APPLE_HOST.read_text()
        self.assertIn('code: PortableCodeFormat.shared.grouped(code: code ?? "", '
                      'groupSize: Int32(store.tokenGroupSize)),', host)
        self.assertNotIn('revealed ? PortableCodeFormat.shared.grouped', host,
                         "the host must let the contract conceal the code")

    def test_the_renderer_draws_what_the_contract_gives_it(self):
        renderer = RENDERER.read_text()
        self.assertIn("text = displayedToken", renderer)
        self.assertIn("if (tokenVisible) codeColor else ForestPalette.textHint", renderer)

    def test_the_pinned_test_asserts_the_shaped_mask(self):
        test = CONTRACT_TEST.read_text()
        self.assertIn('"18 948 850" to "•• ••• •••"', test)
        self.assertIn('"123 456" to "••• •••"', test)
        self.assertIn("theFramesCarryTheCodeAndOnlyTheContractMasksIt", test)


if __name__ == "__main__":
    unittest.main()
