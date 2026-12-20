"""How much English the iPhone still owns, and the fact that it can only be moved, not grown.

The contract has eight catalogues a host can assign (`VaultControllerStrings` 139 members,
`PortableAutomaticBackupStrings`, `PortableCardStrings`, `PortableEmptyStateStrings`,
`VaultSshBossStrings`, `VaultOperationStrings`, `VaultPreferenceStrings`, `VaultSettingsStrings`).
**The phone assigns all eight now**, through one object (`VaultHostWording` in the contract), which is
what the first test below holds; the rest of this page records what that leaves — the sentences still
spelled in Swift:
the phone still builds its words in Swift, inside `ComposeVaultHost` (220 multi-word literals),
`VaultStore` (81) and five smaller files, for 349 in all, with no `NSLocalizedString` and no `.lproj`
anywhere in `ios/`. That is the largest single gap in the audit and the only one whose real proof is an
iOS build this workspace cannot run.

So this guard does the two things that hold while the migration is still ahead of us:

* **ceilings.** Every file's count is recorded; a file may shrink, never grow, and a new Swift file with
  prose in it fails until someone names it here.
* **the duplicates.** Eighteen sentences are spelled both in Swift and in a contract catalogue — the
  same sentence in two places, one of which a translation can reach. They are the migration's first
  targets, and the count may only go down.

`test_the_ios_side_has_no_localisation_yet` is deliberately a record of the gap rather than a rule to
keep: when the Swift seam lands it *should* go red, and the fix is to delete it, not to add an
`NSLocalizedString` call to satisfy it.

What this does not prove: that any Swift compiles, that the phone renders, or that a translated value
would reach the screen. It reads Swift as text.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SOURCES = ROOT / "ios/App/Sources"
CONTRACT = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable"

# Multi-word string literals per Swift file: a ceiling, not a target. Each is the count at the time this
# guard was written; the chunk that migrates a file lowers its number in the same commit.
CEILINGS = {
    "ComposeVaultHost.swift": 220,
    "VaultStore.swift": 81,
    "BiometricUnlock.swift": 21,
    "ComposeUnlockHost.swift": 9,
    "HardwareOathReader.swift": 9,
    "HardwareFidoReader.swift": 4,
    "HardwareOathWriter.swift": 2,
    "AppRootViewController.swift": 1,
    "QrCameraScanner.swift": 1,
    # Byte bridge over the shared hardware-unlock envelope: no sentence of its own.
    "SharedHardwareUnlockEnvelope.swift": 0,
}

# Sentences spelled in Swift *and* in a contract catalogue: the same words in two places, one of which a
# host could translate. Measured at the last audit; the migration lowers this, nothing raises it.
DUPLICATED_SENTENCES = 18

STRING = re.compile(r'"((?:[^"\\]|\\.)*)"')


def swift_literals(path):
    return [match.group(1) for match in STRING.finditer(path.read_text(encoding="utf-8", errors="replace"))]


def prose(path):
    return [text for text in swift_literals(path)
            if len(text.split()) >= 2 and not text.startswith("http")]


def catalogue_defaults():
    """Every multi-word sentence a contract catalogue offers a host."""
    found = set()
    for path in sorted(CONTRACT.glob("*Strings.kt")):
        for match in re.finditer(r'val \w+(?:: String)?(?: = )?"((?:[^"\\]|\\.)*)"', path.read_text(encoding="utf-8")):
            text = match.group(1).replace('\\"', '"')
            if len(text.split()) >= 3:
                found.add(text)
    return found


class IosStringSurfaceTest(unittest.TestCase):
    def test_no_swift_file_grew(self):
        actual = {path.name: len(prose(path)) for path in SOURCES.glob("*.swift")}
        for name, count in sorted(CEILINGS.items()):
            self.assertLessEqual(actual.get(name, 0), count,
                                 f"{name} gained an English sentence; move it to a value a host can replace")
        unnamed = sorted(name for name, count in actual.items() if count and name not in CEILINGS)
        self.assertEqual([], unnamed, "a new Swift file holds prose; name it here with its count")

    def test_the_total_only_shrinks(self):
        self.assertLessEqual(sum(len(prose(path)) for path in SOURCES.glob("*.swift")), sum(CEILINGS.values()))

    def test_no_sentence_is_spelled_in_both_places(self):
        defaults = catalogue_defaults()
        duplicated = {text for path in SOURCES.glob("*.swift") for text in prose(path) if text in defaults}
        self.assertLessEqual(len(duplicated), DUPLICATED_SENTENCES,
                             "another sentence is now written in Swift and in a catalogue: %s"
                             % sorted(duplicated)[:3])

    def test_the_ios_host_assigns_every_catalogue_through_the_one_object(self):
        host = (SOURCES / "ComposeVaultHost.swift").read_text(encoding="utf-8")
        for call in ("assignController(to: PortableVaultController())",
                     "assignPreferences(to: VaultPreferenceSurfaces())",
                     "assignOperations(to: VaultOperationSurfaces())",
                     "assignSettings(to: VaultSettingsSurfaces())"):
            self.assertIn("wording." + call, host, call)
        # The surfaces may only be constructed as the argument of that assignment: a bare
        # `VaultPreferenceSurfaces()` would render the English defaults again.
        for factory in ("PortableVaultController()", "VaultPreferenceSurfaces()",
                        "VaultOperationSurfaces()", "VaultSettingsSurfaces()"):
            self.assertEqual(1, host.count(factory), factory)
        wording = (CONTRACT / "VaultLocalizedWording.kt").read_text(encoding="utf-8")
        for field in ("surface", "controller", "assignController", "assignPreferences",
                      "assignOperations", "assignSettings"):
            self.assertIn(field, wording, field)

    def test_the_catalogues_the_seam_would_consume_exist(self):
        # If a chunk moves one of these, this guard should move with it rather than silently pass.
        for name in ("VaultControllerStrings", "PortableCardStrings", "PortableEmptyStateStrings"):
            text = (CONTRACT / f"{name}.kt").read_text(encoding="utf-8")
            self.assertIn(f"data class {name}(", text)

    def test_the_ios_vault_resolves_the_system_locale_with_fallbacks(self):
        host = (SOURCES / "ComposeVaultHost.swift").read_text(encoding="utf-8")
        self.assertIn("VaultWordingResolver.shared.of(locale: Locale.preferredLanguages.first)", host)
        self.assertIn("presentation.updateWording(wording: wording", host)
        resolver = (CONTRACT / "VaultLocalizedWording.kt").read_text(encoding="utf-8")
        self.assertIn("ComposeLocales.of(locale, key) ?: fallback", resolver)
        self.assertNotIn("PortableCardStrings.current", resolver)
        test = ROOT / "ui-contract/src/commonTest/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultWordingResolverTest.kt"
        self.assertTrue(test.is_file())


if __name__ == "__main__":
    unittest.main()
