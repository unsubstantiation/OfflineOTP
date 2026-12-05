"""The dialog keys are declared in the contract, and the host that answers them must agree.

`PortableVaultController.open(key:)` takes a plain string, and the iPhone is the host that answers it:
`VaultCoordinator.buildSurfaceState(_:)` is a 234-line dispatch over those keys. A key the host does not
handle is not an error — the surface simply never appears, which is the quietest way a dialog can be
missing. So the names live in `VaultSurfaceKeys`, and this guard holds both ends together:

* every key the host's dispatch handles, and every key the host opens, is a declared name — a typo in
  Swift fails here instead of failing on a phone;
* every declared name is one the host handles — a name nothing answers is dead vocabulary;
* the two sets the navigation cleanup uses (`HARDWARE`, `IMPORTS`) are subsets of `ALL`, because a key
  spelled differently there would silently skip a buffer release.

The desktop and Android hosts do not use this protocol (each builds its own dialogs from the shared
declarations), so this file reads the Swift host only. What it does not prove: that a surface compiles,
renders, or cleans up on a device — it reads source.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SWIFT = ROOT / "ios/App/Sources/ComposeVaultHost.swift"
KEYS = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultSurfaceKeys.kt"

DISPATCH = "private func buildSurfaceState(_ key: String)"
OPENED = re.compile(r'openSurface\("([A-Za-z0-9]+)"')
CASE = re.compile(r'\n {8}case ([A-Za-z0-9", ]+):')
COMPARED = re.compile(r'key == "([A-Za-z0-9]+)"')
CONSTANT = re.compile(r'const val [A-Z_0-9]+ = "([A-Za-z0-9]+)"')


def braced(text, marker):
    """The body of the first `{...}` block after `marker`."""
    start = text.index(marker)
    opening = text.index("{", start)
    depth = 0
    for index in range(opening, len(text)):
        if text[index] == "{":
            depth += 1
        elif text[index] == "}":
            depth -= 1
            if depth == 0:
                return text[opening:index]
    raise AssertionError(f"unbalanced braces after {marker}")


def handled_keys(dispatch):
    """Every key the dispatch answers: `case` lists (which may hold several) and `key == "..."`."""
    keys = set(COMPARED.findall(dispatch))
    for group in CASE.findall(dispatch):
        keys.update(re.findall(r'"([A-Za-z0-9]+)"', group))
    return keys


def declared_keys():
    source = KEYS.read_text(encoding="utf-8")
    return set(CONSTANT.findall(source))


def declared_set(name):
    source = KEYS.read_text(encoding="utf-8")
    body = source[source.index(f"val {name}: Set<String> = setOf("):]
    body = body[body.index("(") + 1:body.index(")")]
    names = re.findall(r"\b([A-Z_0-9]+)\b", body)
    constants = dict(re.findall(r'const val ([A-Z_0-9]+) = "([A-Za-z0-9]+)"',
                                KEYS.read_text(encoding="utf-8")))
    return {constants[name] for name in names}


class SurfaceVocabularyTest(unittest.TestCase):
    def test_every_key_the_host_handles_is_declared(self):
        dispatch = braced(SWIFT.read_text(encoding="utf-8"), DISPATCH)
        handled = handled_keys(dispatch)
        self.assertGreater(len(handled), 20, "the dispatch was not found or lost its cases")
        self.assertEqual([], sorted(handled - declared_keys()),
                         "the iPhone handles a key the contract does not name")

    def test_every_key_the_host_opens_is_declared(self):
        opened = set(OPENED.findall(SWIFT.read_text(encoding="utf-8")))
        self.assertEqual([], sorted(opened - declared_keys()),
                         "the iPhone opens a surface the contract does not name")

    def test_every_declared_key_is_answered(self):
        dispatch = braced(SWIFT.read_text(encoding="utf-8"), DISPATCH)
        handled = handled_keys(dispatch)
        self.assertEqual([], sorted(declared_keys() - handled),
                         "a declared surface is handled by nothing")

    def test_the_host_never_opens_a_surface_it_cannot_build(self):
        dispatch = braced(SWIFT.read_text(encoding="utf-8"), DISPATCH)
        handled = handled_keys(dispatch)
        opened = set(OPENED.findall(SWIFT.read_text(encoding="utf-8")))
        self.assertEqual([], sorted(opened - handled),
                         "the host opens a key its own dispatch has no case for")

    def test_the_cleanup_sets_are_declared_subsets(self):
        everything = declared_set("ALL")
        for name in ("HARDWARE", "IMPORTS"):
            subset = declared_set(name)
            self.assertTrue(subset, name)
            self.assertEqual([], sorted(subset - everything), name)

    def test_all_is_every_constant_exactly_once(self):
        everything = declared_set("ALL")
        self.assertEqual(sorted(declared_keys()), sorted(everything),
                         "ALL must list every key, once")
        self.assertEqual(len(everything), len(declared_keys()), "a key is declared twice")

    def test_the_navigation_uses_the_declared_names(self):
        navigation = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/"
                      "PortableSurfaceNavigation.kt").read_text(encoding="utf-8")
        self.assertNotIn('setOf("', navigation,
                         "a surface key is spelled again in the navigation instead of named")
        for name in ("VaultSurfaceKeys.RESTORE", "VaultSurfaceKeys.AUTOMATIC_BACKUP",
                     "VaultSurfaceKeys.URI_IMPORT", "VaultSurfaceKeys.LIN_SCP_IMPORT",
                     "VaultSurfaceKeys.HARDWARE", "VaultSurfaceKeys.IMPORTS"):
            self.assertIn(name, navigation)


if __name__ == "__main__":
    unittest.main()
