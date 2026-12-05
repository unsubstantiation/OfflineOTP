"""Every shared Compose source is in a Kotlin gate, or on a short list that says why not.

The hardware transport slice found a dialog that no Kotlin gate had ever compiled: it lives in
`ui-foundation/src/commonMain` like all the others, but its path was missing from `run.sh`'s source list,
so nothing type-checked it and only the iOS build ever saw it. A file outside every gate is a file whose
wording can go back to being literals without a single test noticing, which is the whole subject of this
migration.

So the rule here is: every `.kt` under `ui-foundation/src/commonMain/kotlin` is either compiled by
`scripts/kotlin-sandbox/run.sh` or in `EXCLUDED` with a reason. Adding a shared file without listing it
fails; removing one from `run.sh` fails.

The two exclusions are real: both read types from `:ui-model` and `ui-foundation` may not depend on it, so
the JVM sandbox cannot resolve them. The Android and desktop Gradle builds compile them, and the Python
guards still read them as text — which is exactly why `PortableVaultScreen`'s literals are still counted
there while `CameraCaptureDialog`'s are now compiled as well.

What this does not prove: that the listed files compile *in the real build*. This is the sandbox's list,
not Gradle's, and nothing here runs an Android or iOS compile.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SHARED = ROOT / "ui-foundation/src/commonMain/kotlin"
RUN_SH = ROOT / "scripts/kotlin-sandbox/run.sh"

EXCLUDED = {
    "com/fairuniversal/offlineotp/ui/vault/AutomaticBackupDialog.kt":
        "reads PortableAutomaticBackupPolicy from :ui-model, which ui-foundation may not depend on",
    "com/fairuniversal/offlineotp/ui/vault/PortableVaultScreen.kt":
        "reads portableCardContent from :ui-model, same reason",
}


def listed_in_run_sh():
    text = RUN_SH.read_text(encoding="utf-8")
    return set(re.findall(r'"\$ROOT/ui-foundation/src/commonMain/kotlin/([^"]+)"', text))


def shared_files():
    return {str(path.relative_to(SHARED)) for path in SHARED.rglob("*.kt")}


class SharedSourcesAreCompiledTest(unittest.TestCase):
    def test_every_shared_file_is_compiled_or_excluded(self):
        listed = listed_in_run_sh()
        missing = sorted(name for name in shared_files() - listed if name not in EXCLUDED)
        self.assertEqual([], missing, "shared sources no Kotlin gate compiles: %s" % missing)

    def test_every_excluded_file_still_exists(self):
        self.assertEqual([], sorted(name for name in EXCLUDED if name not in shared_files()))

    def test_every_excluded_file_is_still_out_of_the_gate(self):
        listed = listed_in_run_sh()
        self.assertEqual([], sorted(name for name in EXCLUDED if name in listed),
                         "an excluded file compiles now; remove it from EXCLUDED and its reason")

    def test_every_listed_file_exists(self):
        self.assertEqual([], sorted(name for name in listed_in_run_sh() if name not in shared_files()))

    def test_the_exclusion_list_stays_small(self):
        self.assertLessEqual(len(EXCLUDED), 3, "the gate's blind spots are growing")


if __name__ == "__main__":
    unittest.main()
