"""One rule for the text a host accepts as an HOTP counter.

`CounterAdvance.isValidText` is the only copy. Before it existed the phone asked
`text.isNotEmpty() && text.toLong() in 0 until Long.MAX_VALUE` and the desktop asked
`text.trim().toLongOrNull() in 0L until EntryUsage.MAX_COUNTER`, so `" 42"` was refused on one
build and accepted on the other, and the ceiling was stated twice in two different ways.

This guard fails if either host grows a rule of its own again, or if the shared rule stops being
the thing they call.

These checks read text; they do not run Android, desktop or iOS.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
RULE = ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/CounterAdvance.kt"
HOSTS = {
    "the phone's counter dialog": ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/View/EntryActionDialogs.kt",
    "the desktop's counter action": ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopEntryActions.kt",
}


def code_only(path):
    """The file with its comments removed: a comment may name the rule it replaced."""
    text = path.read_text(encoding="utf-8")
    text = re.sub(r"/\*.*?\*/", "", text, flags=re.S)
    return re.sub(r"//[^\n]*", "", text)


class CounterInputTest(unittest.TestCase):
    def test_the_rule_is_declared_once(self):
        rule = RULE.read_text(encoding="utf-8")
        self.assertIn("fun isValidText(text: String): Boolean", rule)
        self.assertIn("fun isValidValue(counter: Long): Boolean = counter in 0L..MAX_COUNTER", rule)

    def test_querying_hosts_ask_the_shared_rule(self):
        for name, path in HOSTS.items():
            source = code_only(path)
            self.assertTrue("CounterAdvance.isValidText" in source or "CounterAdvance.isValidValue" in source,
                            f"{name} does not call the shared counter rule")

    def test_no_host_parses_counter_text_itself(self):
        for name, path in HOSTS.items():
            source = code_only(path)
            # Parsing is the host's business (it needs the number); deciding the range is not.
            for pattern in (r"until\s+Long\.MAX_VALUE", r"[<>]=?\s*EntryUsage\.MAX_COUNTER",
                            r"until\s+EntryUsage\.MAX_COUNTER"):
                self.assertIsNone(re.search(pattern, source),
                                  f"{name} re-implements the counter range ({pattern})")

    def test_the_ceiling_is_the_advance_ceiling(self):
        rule = RULE.read_text(encoding="utf-8")
        self.assertIn("const val MAX_COUNTER: Long = Long.MAX_VALUE - 1", rule)
        self.assertIn("counter in 0L..MAX_COUNTER", rule,
                      "the accepted range is no longer stated in terms of the shared ceiling")


if __name__ == "__main__":
    unittest.main()
