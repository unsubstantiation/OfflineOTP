"""The controller builds the surfaces, so the controller has to carry their words.

Each surface accepts its own wording through `var strings`, and `:ui-contract` builds those surfaces
itself: `PortableVaultController` constructs the operation, preference and SSHBoss surfaces twenty times
on its way to handing a host a `PortableSurfaceState`. Until this wiring existed, a host could translate
a surface it rendered and not the ones the controller built — so a phone with translated resources still
showed English dialogs, and nothing failed, because the default *is* English.

This guard pins the wiring rather than the wording: every construction inside the controller goes through
a helper that assigns `surfaceStrings`, and that value carries each catalogue. A new `VaultOperationSurfaces()`
inline in the controller fails here, because it would silently fall back to English again.

What this does not prove: that a host assigns `surfaceStrings`, or that any of this compiles for Android.
It reads Kotlin as text; the sandbox compiles the module separately.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
CONTRACT = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable"
CONTROLLER = CONTRACT / "PortableVaultController.kt"
HOLDER = CONTRACT / "VaultSurfaceStrings.kt"

SURFACES = ("VaultOperationSurfaces", "VaultPreferenceSurfaces", "VaultSshBossSurfaces")
CATALOGUES = ("operations", "preferences", "sshBoss", "settings", "automaticBackup", "card", "emptyState")


class ControllerCarriesTheSurfaceWordsTest(unittest.TestCase):
    def test_every_surface_the_controller_builds_reads_the_assigned_value(self):
        text = CONTROLLER.read_text(encoding="utf-8")
        for surface in SURFACES:
            constructions = re.findall(surface + r"\(\)", text)
            self.assertEqual(1, len(constructions),
                             f"{surface} is constructed inline; route it through a helper that assigns "
                             f"surfaceStrings, or the host's translation is skipped")
            self.assertIn(surface + "().also { it.strings = surfaceStrings.", text)

    def test_the_controller_exposes_one_value(self):
        text = CONTROLLER.read_text(encoding="utf-8")
        self.assertIn("var surfaceStrings: VaultSurfaceStrings = VaultSurfaceStrings()", text)

    def test_the_value_carries_every_catalogue_a_surface_reads(self):
        text = HOLDER.read_text(encoding="utf-8")
        self.assertIn("data class VaultSurfaceStrings(", text)
        for name in CATALOGUES:
            self.assertRegex(text, r"\bval " + name + r": \w+Strings\b", name)

    def test_each_catalogue_is_replaceable(self):
        # A `var strings` of the catalogue's own type is the seam every surface offers; a `val` would not
        # be assignable and this value would be decorative.
        for name, catalogue in (("VaultOperationSurfaces", "VaultOperationStrings"),
                                ("VaultPreferenceSurfaces", "VaultPreferenceStrings"),
                                ("VaultSshBossSurfaces", "VaultSshBossStrings")):
            text = (CONTRACT / f"{name}.kt").read_text(encoding="utf-8")
            self.assertIn(f"var strings: {catalogue} = {catalogue}()", text, name)


if __name__ == "__main__":
    unittest.main()
