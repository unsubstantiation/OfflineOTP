"""Guards for the one rule that groups a displayed one-time code.

The same code read three ways on the three hosts:

* the phone grouped from the right at the configured size — `18948850` was `18 948 850`, a Steam code
  `7BCDF` was `7B CDF`;
* the Apple host chunked the same string **from the left** — `189 488 50` and `7BC DF`;
* the desktop, when the user had never chosen a size, split 6- and 8-digit numeric codes into halves
  and left every other code alone — `1894 8850` and `7BCDF`.

All three settings keys are the same portable preference (`ui_split_group_size`, `0`/`2`/`3`), so the
hosts disagreed about what the user had chosen. `ui-contract` `PortableCodeFormat.grouped` is now the
one rule (right-aligned at the size, `DEFAULT_GROUP_SIZE` when nothing was chosen), the desktop and the
Apple host call it, `core` `TokenFormat` only formats counters, and the Android facade `Tools.formatToken`
delegates to it as well.

A guard failure means a host started grouping codes itself again — halves, left chunks, or a fourth
default — or the stored-size readers stopped agreeing with [`normalizeGroupSize`].
"""

import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
RULE = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableCodeFormat.kt"
CORE_FORMAT = ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/TokenFormat.kt"
TOKEN_DISPLAY = ROOT / "ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/TokenDisplay.kt"
TOOLS = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/Tools.kt"
SETTINGS = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/Settings.kt"
ANDROID_RES = ROOT / "app/src/main/res/values/settings.xml"
DESKTOP_CONTROLLER = ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/VaultController.kt"
APPLE_STORE = ROOT / "ios/App/Sources/VaultStore.swift"
APPLE_HOST = ROOT / "ios/App/Sources/ComposeVaultHost.swift"
RULE_TEST = ROOT / "ui-model/src/desktopTest/kotlin/com/fairuniversal/offlineotp/ui/vault/PortableCodeFormatTest.kt"
DISPLAY_TEST = ROOT / "ui-model/src/desktopTest/kotlin/com/fairuniversal/offlineotp/ui/vault/TokenDisplayTest.kt"


class CodeGroupingGuardTest(unittest.TestCase):
    def setUp(self):
        self.rule = RULE.read_text()
        self.display = TOKEN_DISPLAY.read_text()

    def test_the_rule_is_one_shared_right_aligned_chunker(self):
        self.assertIn("const val DEFAULT_GROUP_SIZE = 3", self.rule)
        self.assertIn("fun grouped(code: String, groupSize: Int): String", self.rule)
        # Right-aligned: the chunk boundary is counted from the end of the code.
        self.assertIn("var end = code.length", self.rule)
        self.assertIn("maxOf(end - groupSize, 0)", self.rule)
        self.assertIn("asReversed().joinToString(\" \")", self.rule)
        # And not the left-chunking that the Apple host used to show.
        self.assertNotIn("code.chunked(", self.rule)

    def test_a_stored_size_means_the_same_thing_everywhere(self):
        self.assertIn("fun normalizeGroupSize(raw: Int?): Int", self.rule)
        self.assertIn("if (raw != null && (raw == 0 || raw == 2 || raw == 3)) raw else DEFAULT_GROUP_SIZE",
                      self.rule)
        # The three readers of the same preference keep the same 0/2/3 vocabulary and the same
        # answer for anything else.
        settings = SETTINGS.read_text()
        self.assertIn("?.takeIf { it == 0 || it == 2 || it == 3 } ?: 3", settings)
        store = APPLE_STORE.read_text()
        self.assertIn("CardDisplayFields.shared.storedGroupSize(value: Int32(clamping: raw ?? 3))", store)
        shared = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/CardDisplayFlow.kt").read_text()
        self.assertIn("PortableCodeFormat.normalizeGroupSize(value)", shared)
        controller = DESKTOP_CONTROLLER.read_text()
        self.assertIn("raw.toIntOrNull()?.takeIf { it == 0 || it == 2 || it == 3 }", controller)

    def test_the_default_size_is_the_number_every_host_starts_from(self):
        # The phone's default resource, the Apple fallback and the shared constant are one value.
        resources = ANDROID_RES.read_text()
        self.assertIn('<string name="settings_default_split_group_size" translatable="false">3</string>',
                      resources)
        self.assertIn("storedGroupSize(value: Int32(clamping: raw ?? 3))", APPLE_STORE.read_text())
        self.assertIn("DEFAULT_GROUP_SIZE = 3", self.rule)

    def test_the_desktop_and_the_apple_host_call_the_rule(self):
        self.assertIn("PortableCodeFormat.grouped(code, chunkSize ?: PortableCodeFormat.DEFAULT_GROUP_SIZE)",
                      self.display)
        self.assertNotIn("MAX_GROUPED_DIGITS", self.display, "the halves rule is back")
        self.assertNotIn("TokenFormat", self.display, "the frame layer reaches into core to group a code")
        host = APPLE_HOST.read_text()
        self.assertEqual(2, host.count("PortableCodeFormat.shared.grouped(code:"),
                         "the Apple card must group through the shared rule")
        self.assertEqual(2, host.count("groupSize: Int32(store.tokenGroupSize)"),
                         "the Apple card must pass the stored group size")

    def test_no_second_grouping_implementation_is_left(self):
        self.assertNotIn("groupFromRight", CORE_FORMAT.read_text(),
                         "core must not own a second grouping rule")
        self.assertIn("PortableCodeFormat.grouped(it, chunkSize)", TOOLS.read_text(),
                      "the Android facade must delegate instead of grouping")

    def test_the_pinned_tests_assert_the_shared_answer(self):
        rule_test = RULE_TEST.read_text()
        self.assertIn('"18948850" to "18 948 850"', rule_test)
        self.assertIn('"2KM2P" to "2K M2P"', rule_test)
        display_test = DISPLAY_TEST.read_text()
        self.assertIn('assertEquals("12 345 678", TokenDisplay.group("12345678"))', display_test)
        self.assertIn('assertEquals("7B CDF", TokenDisplay.group("7BCDF"))', display_test)
        self.assertIn("PortableCodeFormat.grouped(code, PortableCodeFormat.DEFAULT_GROUP_SIZE)",
                      display_test, "the test must compare the host answer to the shared rule")


if __name__ == "__main__":
    unittest.main()
