"""Guard for the Swift kit inventory in `docs/ios-swift-kit-inventory.md` (chunk 7a).

The inventory is only useful if it stays true: a new Swift file in `ios/Sources/OfflineOTPKit` that
nobody classified is exactly the situation the inventory was written to end. So the document's table
and the directory must agree, and the properties the document claims (no Swift cryptography, no token
generation, one deleted file) are asserted rather than described.

These are source checks. Nothing here builds Swift: an Apple toolchain is not available in this
environment, and the document says so.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
KIT = ROOT / "ios/Sources/OfflineOTPKit"
DOC = ROOT / "docs/ios-swift-kit-inventory.md"
ROW = re.compile(r"^\| `([A-Za-z0-9_]+\.swift)` \| ([^|]+) \| ([^|]+) \| ([^|]+) \|$", re.MULTILINE)


def read(path: Path) -> str:
    return path.read_text(encoding="utf-8")


class SwiftKitInventoryTest(unittest.TestCase):
    def test_every_kit_file_is_classified_and_the_document_agrees(self):
        rows = {match.group(1): match for match in ROW.finditer(read(DOC))}
        on_disk = {path.name for path in KIT.glob("*.swift")}
        self.assertEqual(sorted(on_disk), sorted(rows),
                         "every file in ios/Sources/OfflineOTPKit must have one inventory row")
        for name, match in rows.items():
            self.assertTrue(match.group(2).strip(), f"{name} needs a role")
            self.assertTrue(match.group(3).strip(), f"{name} needs its current consumers")
            self.assertTrue(match.group(4).strip(), f"{name} needs the shared owner it mirrors")

    def test_the_dead_parameter_file_is_gone_and_unreferenced(self):
        self.assertFalse((KIT / "KdfParameters.swift").exists())
        # A word-boundary match: the stale *test name* `...AndKdfParametersReject` is not a reference.
        usage = re.compile(r"\bKdfParameters\b")
        for path in (ROOT / "ios").rglob("*.swift"):
            self.assertIsNone(usage.search(read(path)), f"{path} still references the deleted type")

    def test_the_kit_holds_no_swift_cryptography_or_token_generation(self):
        crypto = read(KIT / "VaultCrypto.swift")
        self.assertIn("No Swift cryptographic implementation", crypto)
        self.assertIn("public protocol VaultCryptoProvider", crypto)
        app_crypto = read(ROOT / "ios/App/Sources/SharedVaultCrypto.swift")
        # The provider the protocol is implemented by is the shared Kotlin engine, not a Swift one.
        self.assertIn("IosVaultCrypto()", app_crypto)
        tokens = read(KIT / "TokenCalculator.swift")
        self.assertIn("Shared Kotlin owns token generation", tokens)
        for generator in ("func totp(", "func hotp(", "func generateToken("):
            self.assertNotIn(generator, tokens)

    def test_the_inventory_keeps_its_honest_limits(self):
        document = read(DOC)
        # The claims that make the document worth having: what could not be deleted, and why.
        for claim in ("Cannot be deleted from this environment", "Base32.swift",
                      "BoundedFileReader.swift", "BackupRestore.swift",
                      "compatibility oracles", "maintaining a second engine"):
            self.assertIn(claim, document)


if __name__ == "__main__":
    unittest.main()
