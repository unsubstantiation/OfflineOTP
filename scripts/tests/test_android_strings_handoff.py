"""A shared dialog the phone draws must be handed the phone's words.

Every shared `Shared*Dialog` takes its wording as a `…Strings` parameter with an English default, so
the dialog can be previewed and the desktop — which has no translation — can call it as it is. On
Android that default is a bug with no visible symptom in English: the dialog renders, in a build that
ships thirty-two translations, forty lines of English. It was already true of two surfaces the
screenshots cannot tell apart from their translated siblings — the artwork picker opened from the
entry dialogs, and the password-creation form's picker — until this test named them.

The rule: an adapter function in `:ui` (`ui-foundation/src/jvmHostMain`) that defaults a `…Strings` parameter
must be called with that parameter by every Android host. `:ui`'s `androidMain` has no `R.string`
(a deliberate boundary: it receives words, never resources), so the value comes from `app`'s
`Android…Strings` mappers — which is exactly the handoff this checks.
"""

import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
ADAPTERS = ROOT / "ui-foundation/src/jvmHostMain"
ANDROID_HOSTS = [ROOT / "app/src/main", ROOT / "ui-foundation/src/androidMain"]

# An adapter parameter a caller can leave to its default: `strings: XStrings = XWording.of()`, or
# `XStrings()` for a value no Android face maps.
STRING_PARAM = re.compile(r"(\w+): ((\w*)Strings) = (?:\2\(\)|\3Wording\.of\(\))")


def adapters() -> dict[str, str]:
    found: dict[str, str] = {}
    for path in ADAPTERS.rglob("*.kt"):
        text = path.read_text(encoding="utf-8")
        for match in re.finditer(r"fun (\w+)\((.*?)\n\)", text, re.S):
            param = STRING_PARAM.search(match.group(2))
            if param:
                found[match.group(1)] = param.group(1)
    return found


def call_text(text: str, start: int, name: str) -> str:
    index = start + len(name)
    depth = 0
    while index < len(text):
        if text[index] == "(":
            depth += 1
        elif text[index] == ")":
            depth -= 1
            if depth == 0:
                return text[start:index + 1]
        index += 1
    raise AssertionError(f"unbalanced call to {name}")


class AndroidStringsHandoffTest(unittest.TestCase):
    def test_every_defaulted_strings_parameter_reaches_the_android_dialog(self):
        known = adapters()
        self.assertIn("PasswordEntryDialog", known, "the adapter scan stopped finding its inputs")
        missing = []
        for root in ANDROID_HOSTS:
            for path in root.rglob("*.kt"):
                text = path.read_text(encoding="utf-8")
                for name, param in known.items():
                    # `openEmailDetailsDialog(` is a different function; only a call whose own name it is.
                    for match in re.finditer(r"(?<![\w])" + re.escape(name) + r"\(", text):
                        body = call_text(text, match.start(), name)
                        if f"{param} =" not in body and f"{param}=" not in body:
                            line = text[:match.start()].count("\n") + 1
                            missing.append(f"{path.relative_to(ROOT)}:{line} {name}(…) has no {param} =")
        self.assertEqual([], missing, "Android draws a shared dialog in English:\n" + "\n".join(missing))

    def test_the_rule_can_fail(self):
        """The scan above is text, so prove it sees a missing argument rather than passing vacuously."""
        name, param = "PasswordEntryDialog", "pickerStrings"
        satisfied = call_text("PasswordEntryDialog(a, b, pickerStrings = x)", 0, name)
        unsatisfied = call_text("PasswordEntryDialog(a, b)", 0, name)
        self.assertIn(f"{param} =", satisfied)
        self.assertNotIn(f"{param} =", unsatisfied)


if __name__ == "__main__":
    unittest.main()
