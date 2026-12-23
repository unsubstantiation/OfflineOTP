"""A shared dialog says the same words on every build.

`app/.../ui/Android*Strings.kt` decides which resource holds each field; `generate-shared-wording.py` turns
that into the resolvers every other build uses, and `SharedWordingLocale` says which language they answer in.
These checks keep the three from drifting back into a mapping per host.

What this does not prove: that a language has the translation. A key a locale lacks is English on every build.
"""
import importlib.util
import re
import subprocess
import sys
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
FOUNDATION = ROOT / "ui-foundation/src"
UI = FOUNDATION / "commonMain/kotlin/com/fairuniversal/offlineotp/ui"
GENERATED = [UI / package / "SharedWording.kt" for package in ("vault", "unlock")]


def load(script):
    spec = importlib.util.spec_from_file_location(script.replace("-", "_"), ROOT / "scripts" / (script + ".py"))
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def comparable(text):
    """A sentence with its placeholders levelled: `$count`, `${...}` and `%1$d` are the same hole."""
    return re.sub(r"\$\{[^}]*\}|\$\w+|%(?:\d+\$)?[sd]", "#", text)


def english_defaults():
    """{(class, field): default}, for the fields whose default is spelled as literals."""
    found = {}
    for path in UI.rglob("*.kt"):
        text = re.sub(r"/\*.*?\*/", "", path.read_text(encoding="utf-8"), flags=re.S)
        text = re.sub(r"(?m)^\s*//.*$", "", text)
        for match in re.finditer(r"^(?:data )?class (\w+Strings)\(", text, re.M):
            body = WORDING.call_body(text, match.end() - 1)
            for field, value in re.findall(r"val (\w+):[^=\n]*?= (.*?)(?=,?\s*(?:val |\Z))", body, re.S):
                literals = re.findall(r'"((?:[^"\\]|\\.)*)"', value)
                if literals:
                    found[match.group(1), field] = "".join(literals).replace('\\"', '"').replace("\\n", "\n")
    return found


def english_resources():
    """{resource: text}, array items as `name_0`, read the way the phone's `getString` reads them."""
    android_string, found = load("generate-shared-compose-locales").android_string, {}
    for path in sorted((ROOT / "app/src/main/res/values").glob("*.xml")):
        text = path.read_text(encoding="utf-8")
        for name, body in re.findall(r'<string name="(\w+)"[^>]*>(.*?)</string>', text, re.S):
            found[name] = android_string(body)
        for name, body in re.findall(r'<string-array name="(\w+)"[^>]*>(.*?)</string-array>', text, re.S):
            for index, item in enumerate(re.findall(r"<item[^>]*>(.*?)</item>", body, re.S)):
                found[f"{name}_{index}"] = android_string(item)
    return found


WORDING = load("generate-shared-wording")


def resolved():
    """Every `*Strings` class that has a generated resolver."""
    return {name for path in GENERATED
            for name in re.findall(r"tag\): (\w+Strings) \{", path.read_text(encoding="utf-8"))}


class SharedWordingTest(unittest.TestCase):
    def test_the_generated_resolvers_are_current(self):
        for script in ("generate-shared-wording.py", "generate-shared-compose-locales.py"):
            result = subprocess.run([sys.executable, str(ROOT / "scripts" / script), "--check"],
                                    capture_output=True, text=True)
            self.assertEqual(0, result.returncode, script + result.stdout + result.stderr)

    def test_the_english_is_the_phones_english(self):
        """An untranslated field shows the shared default off the phone and the resource on it."""
        defaults, resources = english_defaults(), english_resources()
        compared, different = 0, []
        for name, _, fields in WORDING.faces():
            for field, value in fields:
                keys = [f"{array}_{index}" for array, index in re.findall(WORDING.ARRAY, value)]
                keys += re.findall(r"R\.string\.(\w+)", value)
                if (name, field) in WORDING.KEEP_DEFAULT or (name, field) not in defaults:
                    continue
                compared += 1
                phone = "".join(resources[key] for key in keys)
                if comparable(defaults[name, field]) != comparable(phone):
                    different.append((name, field, defaults[name, field], phone))
        self.assertGreater(compared, 380)
        self.assertEqual([], different)

    def test_styling_markup_is_not_shown_as_text(self):
        """The phone drops `<b>`; the catalogue must too, and must keep an escaped bracket."""
        read = load("generate-shared-compose-locales").android_string
        self.assertEqual("Welcome to OfflineOTP <now>", read("Welcome to <b>OfflineOTP</b> &lt;now&gt;"))

    def test_no_shared_surface_defaults_to_english(self):
        """`strings: X = X()` is English forever; `XWording.of()` is the user's language."""
        names = resolved()
        self.assertGreater(len(names), 20)
        offenders = []
        for root in (FOUNDATION, ROOT / "desktop-compose/src/main"):
            for path in sorted(root.rglob("*.kt")):
                if "Test" in str(path) or path in GENERATED:
                    continue
                for number, line in enumerate(path.read_text(encoding="utf-8").splitlines(), 1):
                    offenders += ["%s:%d %s()" % (path.name, number, name)
                                  for name in re.findall(r"\b(\w+Strings)\(\)", line) if name in names]
        self.assertEqual([], offenders)

    def test_every_host_publishes_its_language(self):
        """Without this the shared default is English on that build, whatever the user chose."""
        for path in ("app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/ThemedActivity.kt",
                     "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SecureCaptureActivity.kt",
                     "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/DesktopStrings.kt",
                     "ios/App/Sources/AppRootViewController.swift"):
            self.assertRegex((ROOT / path).read_text(encoding="utf-8"),
                             r"SharedWordingLocale(\.shared)?\.publish\(", path)


if __name__ == "__main__":
    unittest.main()
