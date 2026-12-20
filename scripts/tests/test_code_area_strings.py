"""The shared OTP code area takes the words it adds around the digits from a value.

Three of the four members were glued on in Kotlin:

    text = "${remainingSeconds}s"                                  // the countdown's unit suffix
    "Code " + digits                                               // accessibility, in the renderer
    "Previous token " + digits                                     // accessibility, in the code area

Each fixed a word order and a separator in English. A language may want the unit with a space, a different word,
or the description *after* the digits — impossible while the prefix is written first in code.

The digits themselves arrive already spaced (`1 2 3 4 5 6`) so a screen reader reads them one at a time; that is
a property of the code, not of the language, so it stays a parameter rather than becoming translatable text.

The value reaches the JVM/Android side through `VaultStrings`, which already carries the rest of the vault
dictionary and is built from resources by `AndroidVaultStrings`. The iOS host still takes the defaults, because
its card text comes from `PortableCardText`, which this slice does not touch.

What this does not prove: no Android build, no device, no screen reader. Nothing here listens to a TalkBack
utterance or watches a countdown, so the spacing that makes the digits readable is assumed, not heard.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
VAULT = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
STRINGS = VAULT / "SharedCodeAreaStrings.kt"
COMPONENTS = VAULT / "SharedVaultComponents.kt"
RENDERER = VAULT / "SharedVaultRenderer.kt"
MAPPER = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidSharedCodeAreaStrings.kt"
JVM_STRINGS = ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultStrings.kt"
JVM_COMPONENTS = ROOT / "ui-foundation/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultComponents.kt"
ANDROID_STRINGS = ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedVaultStrings.kt"
VALUES = ROOT / "app/src/main/res/values"

PLAIN = {"pinRequired"}
FORMATTERS = {"codeDescription": "%1$s", "previousTokenDescription": "%1$s",
              "secondsRemaining": "%1$d"}


def field_names():
    return {line.strip()[4:line.strip().index(":")]
            for line in STRINGS.read_text(encoding="utf-8").splitlines()
            if line.strip().startswith("val ")}


def mapped():
    return dict(re.findall(r'(\w+) = (?:res\.getString|\{ [a-z]+ ->\s*\n?\s*res\.getString)\(R\.string\.(\w+)',
                           MAPPER.read_text(encoding="utf-8")))


def resources():
    found = {}
    for path in sorted(VALUES.glob("*.xml")):
        for match in re.finditer(r'<string name="([a-z0-9_]+)"[^>]*>(.*?)</string>',
                                 path.read_text(encoding="utf-8"), re.S):
            found[match.group(1)] = match.group(2)
    return found


class CodeAreaStringsParityTest(unittest.TestCase):
    def test_every_field_is_mapped_on_android(self):
        self.assertEqual(sorted(field_names()), sorted(mapped()))

    def test_every_mapped_resource_exists(self):
        res = resources()
        self.assertEqual([], sorted("R.string.%s" % n for n in mapped().values() if n not in res))

    def test_the_plain_member_agrees_with_the_default(self):
        res = resources()
        defaults = dict(re.findall(r'val (\w+): String = "([^"]*)"',
                                   STRINGS.read_text(encoding="utf-8")))
        self.assertEqual([], sorted(f for f in PLAIN if defaults[f] != res[mapped()[f]]))

    def test_each_formatter_keeps_its_placeholder(self):
        res = resources()
        for field, placeholder in sorted(FORMATTERS.items()):
            self.assertIn(placeholder, res[mapped()[field]], field)

    def test_the_pin_label_reuses_the_vault_dictionary_entry(self):
        self.assertEqual("compose_pin_required", mapped()["pinRequired"])


class CodeAreaTest(unittest.TestCase):
    def test_the_components_no_longer_glue_the_descriptions(self):
        text = COMPONENTS.read_text(encoding="utf-8")
        self.assertNotIn('"Code " +', text)
        self.assertNotIn('"Previous token " +', text)
        self.assertNotIn('"${remainingSeconds}s"', text)
        self.assertIn("strings.codeDescription(", text)
        self.assertIn("strings.previousTokenDescription(", text)
        self.assertIn("strings.secondsRemaining(remainingSeconds)", text)

    def test_the_renderer_uses_the_value_for_its_own_description(self):
        text = RENDERER.read_text(encoding="utf-8")
        self.assertNotIn('"Code " +', text)
        self.assertIn("strings.codeDescription(token.toCharArray().joinToString(\" \"))", text)

    def test_the_code_area_label_is_an_override_with_the_value_behind_it(self):
        text = COMPONENTS.read_text(encoding="utf-8")
        self.assertIn("pinRequiredLabel: String? = null", text)
        self.assertIn("pinRequiredLabel ?: strings.pinRequired", text)

    def test_the_jvm_dictionary_carries_the_same_three_formatters(self):
        text = JVM_STRINGS.read_text(encoding="utf-8")
        for field in ("codeDescription", "previousCodeDescription", "secondsRemaining"):
            self.assertIn("val %s:" % field, text)
        self.assertIn('val codeDescription: (String) -> String', text)
        self.assertIn('val secondsRemaining: (Int) -> String', text)
        self.assertIn("SharedCodeAreaStrings(", JVM_COMPONENTS.read_text(encoding="utf-8"))
        android = ANDROID_STRINGS.read_text(encoding="utf-8")
        self.assertIn("compose_code_description", android)
        self.assertIn("compose_code_previous_description", android)
        self.assertIn("compose_code_seconds", android)


if __name__ == "__main__":
    unittest.main()
