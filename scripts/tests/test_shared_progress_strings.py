"""The shared generic dialogs take their in-flight verb from a value.

Four dialogs take every word from their caller — title, message, button labels — and each had one hardcoded
verb: "Working…" in the entry confirmation, "Saving…" in the counter editor, the multi-choice picker and the PIN
form, "Exporting…" in the preferences export. They had no `strings` parameter to fall back on, so the verb was
the only English left in an otherwise fully caller-driven dialog.

One `SharedProgressStrings` serves all four: these are verbs, not dialog chrome, and the same action should read
the same way wherever it is reported. Screens that own a full dictionary (`SharedPasswordEntryStrings`,
`EmailDialogStrings`, …) keep their own `saving`; their names appear in the roster alongside
`compose_progress_saving`, which is a duplication this slice records rather than hides.

**A design note that failed and was kept as a lesson.** The first attempt avoided threading a parameter through
eleven Android call sites by widening `ComposeDialogHost.activity` to `protected` and resolving the value inside
each view's `Content()`. That does not compile: `:ui` is built (and checked) without the `app` module on its
classpath, so an `:ui` source cannot name `AndroidSharedProgressStrings`. The parameter is required instead, and
the Android call sites pass it — which is why every earlier slice did the same.

What this does not prove: no Android build, no device, no desktop window. Nothing here waits for a real save, so
the verbs are verified as rendered source, never as a spinner a user has watched.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
VAULT = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
STRINGS = VAULT / "SharedProgressStrings.kt"
MAPPER = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidSharedProgressStrings.kt"
HOST_VIEWS = ROOT / "ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt"
VALUES = ROOT / "app/src/main/res/values"
APP = ROOT / "app/src/main/kotlin"

DIALOGS = {
    "EntryConfirmationDialog.kt": ("working", "Working…"),
    "EntryCounterDialog.kt": ("saving", "Saving…"),
    "MultiChoiceSelectionDialog.kt": ("saving", "Saving…"),
    "SharedEntryPinDialog.kt": ("saving", "Saving…"),
    "PreferencesExportDialog.kt": ("exporting", "Exporting…"),
}
ANDROID_VIEWS = ("CounterEntryComposeView", "MultiChoiceSelectionComposeView",
                 "PinEntryComposeView", "PreferencesExportComposeView")


def balanced_call(text, open_paren):
    """The argument list starting at `open_paren`, closing on its matching `)`."""
    depth = 0
    for index in range(open_paren, len(text)):
        if text[index] == "(":
            depth += 1
        elif text[index] == ")":
            depth -= 1
            if depth == 0:
                return text[open_paren:index + 1]
    raise AssertionError("unbalanced call")


def field_names():
    return {line.strip()[4:line.strip().index(":")]
            for line in STRINGS.read_text(encoding="utf-8").splitlines()
            if line.strip().startswith("val ")}


def mapped():
    return dict(re.findall(r'(\w+) = res\.getString\(R\.string\.(\w+)',
                           MAPPER.read_text(encoding="utf-8")))


def resources():
    found = {}
    for path in sorted(VALUES.glob("*.xml")):
        for match in re.finditer(r'<string name="([a-z0-9_]+)"[^>]*>(.*?)</string>',
                                 path.read_text(encoding="utf-8"), re.S):
            found[match.group(1)] = match.group(2)
    return found


class SharedProgressStringsParityTest(unittest.TestCase):
    def test_every_field_is_mapped_on_android(self):
        self.assertEqual(sorted(field_names()), sorted(mapped()))

    def test_every_mapped_resource_exists(self):
        res = resources()
        self.assertEqual([], sorted("R.string.%s" % n for n in mapped().values() if n not in res))

    def test_the_plain_english_agrees_with_the_default(self):
        res = resources()
        defaults = dict(re.findall(r'val (\w+): String = "([^"]*)"',
                                   STRINGS.read_text(encoding="utf-8")))
        self.assertEqual([], sorted(f for f, n in mapped().items()
                                    if f in defaults and defaults[f] != res[n]))

    def test_the_screen_specific_saving_names_still_exist(self):
        """Recorded on purpose: folding them into this value is a separate question."""
        names = resources()
        for name in ("compose_email_saving", "compose_thumbnail_picker_saving", "compose_progress_saving"):
            self.assertIn(name, names)
            self.assertEqual("Saving…", names[name])


class SharedProgressDialogsTest(unittest.TestCase):
    def test_each_dialog_renders_the_value_instead_of_a_literal(self):
        for name, (field, text) in sorted(DIALOGS.items()):
            body = (VAULT / name).read_text(encoding="utf-8")
            self.assertNotIn(text, body, name)
            self.assertIn("strings.%s" % field if name != "PreferencesExportDialog.kt"
                          else "progress.%s" % field, body)

    def test_each_dialog_takes_the_value_with_a_default(self):
        for name in sorted(DIALOGS):
            body = (VAULT / name).read_text(encoding="utf-8")
            self.assertRegex(body, r"(strings|progress): SharedProgressStrings = SharedProgressWording\.of\(\)", name)

    def test_each_android_view_takes_the_value(self):
        """`:ui` cannot resolve Android resources itself, so the value arrives as a constructor parameter."""
        hosts = HOST_VIEWS.read_text(encoding="utf-8")
        self.assertEqual(4, hosts.count("private val strings: SharedProgressStrings"))
        self.assertNotIn("AndroidSharedProgressStrings", hosts)
        for view in ANDROID_VIEWS:
            block = hosts[hosts.index("class %s(" % view):]
            block = block[:block.index("\n}\n")]
            self.assertIn("private val strings: SharedProgressStrings", block, view)
            self.assertRegex(block, r"\n\s+(strings|progress) = strings[,\n)]", view)

    def test_every_android_caller_passes_it(self):
        """Each constructor call of a progress-taking view supplies the mapper's value.

        Counted structurally rather than by a fixed tally: the shared flows that replaced the
        Android multi-choice dialogs in 0935655 took their own progress words with them, so the
        remaining callers are the views still built directly from an Activity. Every one passes
        `AndroidSharedProgressStrings.of(...)`; a new caller that forgets it is what this pins.
        """
        hosts = HOST_VIEWS.read_text(encoding="utf-8")
        views = [match.group(1) for match in
                 re.finditer(r"(?:open )?class (\w+)\((.*?)\)\s*(?::|\{)", hosts, re.S)
                 if "SharedProgressStrings" in match.group(2)]
        self.assertEqual(sorted(list(ANDROID_VIEWS) + ["CredentialExportSelectionComposeView"]), sorted(views))
        callers = "".join(path.read_text(encoding="utf-8") for path in APP.rglob("*.kt"))
        calls = []
        for view in views:
            for match in re.finditer(r"(?<!class )\b" + view + r"\s*\(", callers):
                calls.append((view, balanced_call(callers, match.end() - 1)))
        self.assertGreaterEqual(len(calls), 5)
        missing = [view for view, block in calls if "AndroidSharedProgressStrings.of(" not in block]
        self.assertEqual([], missing)


if __name__ == "__main__":
    unittest.main()
