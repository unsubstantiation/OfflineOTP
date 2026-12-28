"""`VaultSentences` must be a pointer, and every reference to it must land.

The second step of the third-pass audit's finding 2 replaced 26 sentences that a host spelled for
itself with reads of the catalogue that already stated them. The desktop and the iPhone have no
resource mapping to resolve a catalogue through, so the shared layer gained one value they can read:
`VaultSentences` in `:ui-contract`, whose members are the five catalogues themselves and whose
functions exist for the Apple host (`VaultSentences.shared.controllerStrings()`, a method on the
shared instance, the same shape as `OtpTiming.periodSeconds`).

Three things can go wrong that no JVM gate would catch, and this file is the check for each:

* the pointer grows a sentence of its own — a literal in `VaultSentences.kt` means the "one place" is
  two places again;
* a reference names a member the catalogue does not have. In Kotlin the compiler says so; the iOS
  pull-request lane now compiles the Swift call sites, while this source guard remains a fast check of
  the *shape* of the reference — object, function, member — against the Kotlin source;
* a translated resource and the catalogue drift apart. `BiometricWording.enableQuestion` is now this
  catalogue's value, and the string resource beside it is its translated face; if someone edits one
  and not the other, the phone shows a sentence no other build shares, which is the finding.

What this cannot prove: that the Swift compiles. It proves the names exist and are asked for in the
form the framework exports them, not that the export rules agree; `Analyze (swift)` and a dispatched
`ios.yml` are the gates for that.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
CONTRACT = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable"
SENTENCES = CONTRACT / "VaultSentences.kt"
HOST_TREES = ("app/src/main/kotlin", "desktop/src/main", "desktop-compose/src/main", "ios/App/Sources",
              "ui-foundation/src/commonMain/kotlin", "ui-foundation/src/jvmHostMain/kotlin",
              "ui-foundation/src/androidMain/kotlin")
KOTLIN_SUFFIXES = (".kt",)
SWIFT_SUFFIXES = (".swift",)
COMMENT = re.compile(r"/\*.*?\*/|//[^\n]*", re.S)

PROPERTY = re.compile(r"^\s*val (\w+): (Vault\w+Strings) = (Vault\w+Strings)\(\)", re.M)
FUNCTION = re.compile(r"^\s*fun (\w+)\(\): (Vault\w+Strings) = (\w+)\s*$", re.M)
# Members are plain sentences and formatters: `val resetTo: (String) -> String` is a sentence the
# catalogue states with a slot in it, so the read `VaultSentences.operations.resetTo(...)` is a real one.
MEMBER = re.compile(r"^\s*(?:val|var) (\w+): (?:String|\([^)]*\)\s*->\s*String)\b", re.M)
# A formatter may also be stated as a function: the counted-messages guard in
# test_contract_prose_literals pins the lambda-valued formatters of VaultControllerStrings by name,
# so a new one (`fun duplicateIssuerMessage(issuer: String): String`) states the same kind of
# member in the other shape, and a host calling it names a real member here too.
FUNCTION_MEMBER = re.compile(r"^\s*fun (\w+)\([^)]*\): String\b", re.M)
KOTLIN_READ = re.compile(r"VaultSentences\.(\w+)\.(\w+)")
SWIFT_READ = re.compile(r"VaultSentences\.shared\.(\w+)\(\)\.(\w+)")
RESOURCE = re.compile(r'<string name="settings_dialog_biometric_enable">(.*?)</string>', re.S)


def source(path: Path) -> str:
    return COMMENT.sub("", path.read_text(encoding="utf-8"))


def catalogues() -> dict:
    """catalogue class name -> the String members it states."""
    found = {}
    for path in sorted(CONTRACT.glob("Vault*Strings.kt")):
        text = source(path)
        name = re.search(r"^(?:data )?class (\w+)\b", text, re.M).group(1)
        found[name] = set(MEMBER.findall(text)) | set(FUNCTION_MEMBER.findall(text))
    return found


def pointer() -> tuple:
    """property name -> catalogue, and function name -> catalogue."""
    text = source(SENTENCES)
    properties = {}
    for name, declared, assigned in PROPERTY.findall(text):
        assert declared == assigned, f"{name} is declared {declared} but assigned {assigned}"
        properties[name] = declared
    functions = {}
    for name, returned, target in FUNCTION.findall(text):
        functions[name] = properties[target]
    return properties, functions


class VaultSentencesTest(unittest.TestCase):
    def test_the_pointer_states_nothing_of_its_own(self):
        literals = [m for m in re.findall(r'"((?:[^"\\]|\\.)*)"', source(SENTENCES))]
        prose = [text for text in literals if len(text.split()) >= 3]
        self.assertEqual([], prose, "VaultSentences must point at a catalogue, never restate one")

    def test_every_catalogue_a_host_needs_is_here(self):
        properties, functions = pointer()
        self.assertEqual({"controller", "operations", "preferences", "export", "hardware", "failure"},
                         set(properties))
        self.assertEqual({"controllerStrings", "preferenceStrings",
                          "exportStrings", "hardwareStrings", "failureStrings"}, set(functions))
        catalogues()  # parses, and fails loudly if a catalogue lost its shape

    def test_every_kotlin_read_names_a_real_member(self):
        stated = catalogues()
        properties, _ = pointer()
        reads = []
        for tree in HOST_TREES:
            for path in sorted((ROOT / tree).rglob("*")):
                if path.suffix not in KOTLIN_SUFFIXES or not path.is_file():
                    continue
                for line_number, line in enumerate(source(path).splitlines(), 1):
                    for group, member in KOTLIN_READ.findall(line):
                        reads.append((path.relative_to(ROOT).as_posix(), line_number, group, member))
        self.assertGreater(len(reads), 5, "the measurement found almost nothing; is the pattern stale?")
        for path, line_number, group, member in reads:
            self.assertIn(group, properties, f"{path}:{line_number} reads VaultSentences.{group}, which is not here")
            self.assertIn(member, stated[properties[group]],
                          f"{path}:{line_number} reads {properties[group]}.{member}, which the catalogue does not state")

    def test_every_swift_read_names_a_real_member(self):
        stated = catalogues()
        _, functions = pointer()
        reads = []
        for tree in HOST_TREES:
            for path in sorted((ROOT / tree).rglob("*.swift")):
                for line_number, line in enumerate(source(path).splitlines(), 1):
                    for function, member in SWIFT_READ.findall(line):
                        reads.append((path.relative_to(ROOT).as_posix(), line_number, function, member))
        self.assertGreater(len(reads), 5, "the Apple host reads almost nothing; the pattern or the files moved")
        for path, line_number, function, member in reads:
            self.assertIn(function, functions,
                          f"{path}:{line_number} reads VaultSentences.shared.{function}(), which is not here")
            self.assertIn(member, stated[functions[function]],
                          f"{path}:{line_number} reads {functions[function]}.{member}, which the catalogue does not state")

    def test_the_apple_host_reads_functions_and_the_kotlin_hosts_read_properties(self):
        swift_text = "".join(source(p) for p in (ROOT / "ios/App/Sources").glob("*.swift"))
        self.assertNotIn("VaultSentences.shared.controller.", swift_text,
                         "the Apple host reads the shared instance through a function, not a property")
        kotlin_text = "".join(source(p) for tree in ("app/src/main/kotlin", "desktop/src/main",
                                                    "desktop-compose/src/main")
                              for p in (ROOT / tree).rglob("*.kt"))
        self.assertNotIn("controllerStrings()", kotlin_text,
                         "Kotlin reads the properties; only the Apple host needs the functions")

    def test_the_unlock_failure_sentence_is_one_sentence_everywhere(self):
        stated = catalogues()["VaultControllerStrings"]
        self.assertIn("authenticationFailed", stated)
        value = re.search(r'^\s*val authenticationFailed: String = "(.*?)",', source(
            CONTRACT / "VaultControllerStrings.kt"), re.M).group(1)
        resource = (ROOT / "app/src/main/res/values/strings_settings.xml").read_text(encoding="utf-8")
        face = re.search(r'<string name="settings_toast_biometric_wrong_password">(.*?)</string>',
                         resource, re.S).group(1)
        self.assertEqual(value, face,
                         "the phone's wrong-password toast and the shared sentence must be the same words")
        for path in ("ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultFailureStrings.kt",
                     "app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/BiometricKeyStore.kt"):
            self.assertIn("authenticationFailed", source(ROOT / path),
                          f"{path} went back to spelling its own copy")
        # The retry policy is the one place that names the sentence for an unlock page, so the Apple
        # host reads it from there instead of reaching into the catalogue itself.
        self.assertIn("strings.controller.authenticationFailed",
                      source(ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/UnlockRetryPolicy.kt"))
        # The Apple host reads it through the shared retry policy, which owns the sentence and the
        # decision; the Kotlin hosts read the catalogue property directly.
        self.assertIn("UnlockRetryPolicy.companion.shared.wrongPasswordMessage()",
                      source(ROOT / "ios/App/Sources/BiometricUnlock.swift"))
        desktop_dir = ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose"
        desktop = "\n".join(source(p) for p in sorted(desktop_dir.glob("*.kt")))
        # The desktop asks the same shared policy for the sentence, so a wrong password is described
        # as a retryable attempt on every build rather than only on the two that kept the page.
        self.assertIn("UnlockRetryPolicy.shared.message(failure.toUnlockFailure())", desktop)
        self.assertIn("VaultController.Failure.AUTHENTICATION_FAILED -> UnlockFailureKind.WRONG_PASSWORD", desktop)
        failure = source(CONTRACT / "VaultFailureStrings.kt")
        self.assertIn("VaultOpenFailureKind.AUTHENTICATION_FAILED -> controller.authenticationFailed", failure)
        self.assertIn("val controller: VaultControllerStrings = VaultSentences.controller", failure)

    def test_the_biometric_resource_says_what_the_catalogue_says(self):
        stated = catalogues()["VaultOperationStrings"]
        self.assertIn("enableQuickUnlockDetail", stated)
        value = re.search(r'^\s*val enableQuickUnlockDetail: String = "(.*?)",', source(
            CONTRACT / "VaultOperationStrings.kt"), re.M).group(1)
        resource = (ROOT / "app/src/main/res/values/strings_settings.xml").read_text(encoding="utf-8")
        self.assertEqual(value, RESOURCE.search(resource).group(1),
                         "the phone's biometric prompt and the shared sentence must be the same words")

    def test_the_hosts_that_were_migrated_read_the_pointer(self):
        for path in ("desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt",
                     "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopEntryActions.kt",
                     "app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/BiometricKeyStore.kt"):
            self.assertIn("VaultSentences", source(ROOT / path), f"{path} went back to spelling its own copy")


if __name__ == "__main__":
    unittest.main()
