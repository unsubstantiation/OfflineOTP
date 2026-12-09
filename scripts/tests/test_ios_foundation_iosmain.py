"""The `:ui-foundation` iOS bridge layer ships only classes the Swift app consumes
(twelfth-pass audit, finding 5).

Before this guard, `ui-foundation/src/iosMain` held five public bridge classes with zero
consumers anywhere — `AutoLockPresentation`, `BiometricEnablePresentation`,
`EntryConfirmationPresentation`, `PasswordChangePresentation`,
`PreferencesImportPresentation` — left over from the Compose cutover; the Swift host drives
the shared Compose surfaces directly instead. They were deleted; this guard fails if a
public bridge in that source set ever ships without a Swift consumer, or if one of the five
deleted classes returns.

Wiring a new iosMain presentation means a Swift call site must exist in `ios/App/Sources/`;
the two consumed bridges (`AboutPresentation`, `ScannerControlsPresentation`) and the shared
`PortableVaultViewController` remain valid because the Swift code opens them.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
IOSMAIN = ROOT / "ui-foundation/src/iosMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
IOSMAIN_PLATFORM = ROOT / "ui-foundation/src/iosMain/kotlin/com/fairuniversal/offlineotp/ui/platform"
SWIFT = ROOT / "ios/App/Sources"

DELETED = {
    "AutoLockViewController.kt",
    "BiometricEnableViewController.kt",
    "EntryConfirmationViewController.kt",
    "PasswordChangeViewController.kt",
    "PreferencesImportViewController.kt",
}
# Public classes this build exports that Swift does reference today; if one ever loses its
# last call site, this list must shrink in the same change.
CONSUMED = {
    "AboutViewController.kt",          # ios/App/Sources/ComposeUnlockHost.swift — AboutPresentation()
    "ScannerControlsViewController.kt",  # ios/App/Sources/QrCameraScanner.swift — ScannerControlsPresentation()
    "PortableVaultViewController.kt",  # every iOS surface the Swift host opens
}


def public_classes(path):
    text = path.read_text(encoding="utf-8")
    return re.findall(r"^(?:class|object|interface)\s+([A-Za-z_][A-Za-z0-9_]*)", text, re.M)


def swift_corpus():
    return "\n".join(p.read_text(encoding="utf-8") for p in SWIFT.rglob("*.swift"))


class IosFoundationIosmainTest(unittest.TestCase):
    def test_the_deleted_bridges_stay_deleted(self):
        for name in DELETED:
            self.assertFalse((IOSMAIN / name).exists(),
                             f"the never-wired {name} came back; the Swift host drives the shared surface")

    def test_every_iosmain_public_class_has_a_swift_consumer(self):
        corpus = swift_corpus()
        unconsumed = []
        for path in sorted(IOSMAIN.glob("*.kt")):
            for cls in public_classes(path):
                # An interface consumed from Swift must be referenced by name there.
                if not re.search(r"\b" + re.escape(cls) + r"\b", corpus):
                    unconsumed.append((path.name, cls))
        self.assertEqual([], unconsumed,
                         f"public iOS classes with no Swift consumer: {unconsumed}")

    def test_the_consumed_set_still_has_its_call_sites(self):
        corpus = swift_corpus()
        for name in CONSUMED:
            path = IOSMAIN / name
            self.assertTrue(path.is_file(), f"{name} vanished; update this guard")
            classes = public_classes(path)
            self.assertTrue(classes, f"{name} declares no public class")
            self.assertTrue(any(re.search(r"\b" + re.escape(cls) + r"\b", corpus) for cls in classes),
                            f"{name} lost its last Swift consumer")

    def test_no_other_iosmain_sources_hold_public_classes_without_a_consumer(self):
        if not IOSMAIN_PLATFORM.exists():
            return
        corpus = swift_corpus()
        unconsumed = []
        for path in sorted(IOSMAIN_PLATFORM.glob("*.kt")):
            for cls in public_classes(path):
                if not re.search(r"\b" + re.escape(cls) + r"\b", corpus):
                    unconsumed.append((path.name, cls))
        self.assertEqual([], unconsumed,
                         f"public classes with no Swift consumer under ui/platform: {unconsumed}")


if __name__ == "__main__":
    unittest.main()
