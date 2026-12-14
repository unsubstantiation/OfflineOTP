"""Guards for the words a card draws for itself.

The same HOTP card read "Counter 42" on the phone and "Counter: 42" on the iPhone, because the phone
formatted the line from `VaultStrings` (Android fills it from translated resources) while the Apple host
built the whole sentence in Swift, colon included and untranslatable. The label shown when a card has no
code at all also disagreed: "No code yet" on the phone, an em dash on the iPhone, because the Apple
adapter took the Kotlin default of the render contract instead of the wording the other host uses.

`PortableCardText` now holds those three labels and the only format of the counter line, `VaultStrings`'
defaults are those constants (so a host that translates them still overrides them, but no host invents a
different shape), the render contract's defaults come from the same place, and both adapters format
through `PortableCardText.counter`.

A guard failure means a host spelled one of these labels again, or the counter line was reformatted
somewhere other than the shared function.
"""

import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
TEXT = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableCardText.kt"
CONTRACT = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultRenderContract.kt"
APPLE_ADAPTER = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableCardPresentation.kt"
JVM_ADAPTER = ROOT / "ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultCardPresentation.kt"
STRINGS = ROOT / "ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultStrings.kt"
APPLE_HOST = ROOT / "ios/App/Sources/ComposeVaultHost.swift"
CARD_STRINGS = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableCardStrings.kt"
TEST = ROOT / "ui-model/src/desktopTest/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultRenderContractTest.kt"


class CardWordingGuardTest(unittest.TestCase):
    def test_the_labels_live_in_one_catalogue(self):
        # The words are in `PortableCardStrings` (the value a host can replace); `PortableCardText`
        # keeps the three names the contract and both hosts already refer to, now as getters.
        catalogue = CARD_STRINGS.read_text(encoding="utf-8")
        self.assertIn('val pinRequired: String = "PIN required"', catalogue)
        self.assertIn('val noCode: String = "No code yet"', catalogue)
        self.assertIn('val counter: String = "Counter"', catalogue)
        text = TEXT.read_text(encoding="utf-8")
        for constant, member in (("PIN_REQUIRED", "pinRequired"), ("NO_CODE", "noCode"), ("COUNTER", "counter")):
            self.assertIn("val %s: String get() = strings.%s" % (constant, member), text)
        self.assertIn('fun counter(label: String, value: String): String = "$label $value"', text)

    def test_the_contract_defaults_and_the_jvm_catalogue_use_them(self):
        contract = CONTRACT.read_text()
        self.assertIn("val pinRequiredLabel: String = PortableCardText.PIN_REQUIRED,", contract)
        self.assertIn("val noCodeLabel: String = PortableCardText.NO_CODE,", contract)
        strings = STRINGS.read_text()
        for field, constant in (("pinRequired", "PIN_REQUIRED"), ("counterLabel", "COUNTER"),
                                ("noCode", "NO_CODE")):
            self.assertIn("val %s: String = PortableCardText.%s," % (field, constant), strings,
                          "%s no longer comes from the shared catalogue" % field)
        self.assertIn("fun counterText(value: String): String = PortableCardText.counter(counterLabel, value)",
                      strings)

    def test_both_adapters_format_the_counter_line_the_same_way(self):
        apple = APPLE_ADAPTER.read_text()
        self.assertIn("?.let { PortableCardText.counter(PortableCardText.COUNTER, it) },", apple)
        self.assertIn('counterText = card.counterLabel.takeIf { card.revealed && it.isNotEmpty() }', apple)
        jvm = JVM_ADAPTER.read_text()
        self.assertIn("counterText = card.counter?.let { strings.counterText(it.toString()) },", jvm)
        self.assertNotIn('"${strings.counterLabel} $it"', jvm,
                         "the JVM adapter formats the counter line itself again")

    def test_the_apple_host_passes_the_counter_and_not_a_sentence(self):
        host = APPLE_HOST.read_text()
        self.assertIn('let counterLabel = VaultCardPolicy.shared.counterLabel(kind: kind, counter: entry.counter, revealed: revealed)',
                      host)
        self.assertNotIn('"Counter: \\(entry.counter)"', host,
                         "the Apple host is building the line itself again")

    def test_the_pinned_test_compares_the_two_hosts(self):
        test = TEST.read_text()
        self.assertIn('assertEquals("Counter 42", portable.counterText)', test)
        self.assertIn('assertEquals("Counter 42", jvm.counterText)', test)
        self.assertIn("assertEquals(jvm.noCodeLabel, portable.noCodeLabel)", test)


if __name__ == "__main__":
    unittest.main()
