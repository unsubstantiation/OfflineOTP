"""Contract table for the Apple boundary that no gate here compiles.

Nothing in this sandbox builds Swift or Kotlin/Native, so a rename on either side of the
`ios/App/Sources/SharedVaultCrypto.swift` -> `IosVaultCrypto` bridge would only surface on an Apple
machine. This guard pins the names Swift actually depends on, in both directions: every provider
requirement must map to a Kotlin `fun` that exists, and every mapped Kotlin `fun` must still be the
one the Swift side calls.

It is a text contract, not compilation and not runtime evidence — it cannot prove the framework
links, that the argument labels still type-check, or that the Kotlin/Native export kept its shape.
It catches renames and silent omissions, which is exactly the drift an Apple-only build would find
weeks later.
"""

import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SWIFT_APP = ROOT / "ios/App/Sources"
SWIFT_KIT = ROOT / "ios/Sources/OfflineOTPKit"
SHARED_DOMAIN = ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain"
IOS_DOMAIN = ROOT / "shared-domain/src/iosMain/kotlin/com/fairuniversal/offlineotp/domain"

# Swift `VaultCryptoProvider` requirement -> Kotlin declaration in IosVaultCrypto.kt. The two aliases
# are deliberate vocabulary: the Swift side names the effect, Kotlin names the primitive.
CRYPTO_BRIDGE = {
    "sealFreshBackup": "sealFreshBackup",
    "openPre063Backup": "openPre063Backup",
    "openBackupPassword": "openBackupPassword",
    "openContainer": "openContainer",
    "sealContainer": "sealContainer",
    "headerFromSettings": "headerFromSettings",
    "openContainerPassword": "openContainerPassword",
    "argon2id": "argon2id",
    "argon2idCredentials": "argon2idCredentials",
    "pbkdf2": "pbkdf2",
    "credentials": "credentials",
    "seal": "seal",
    "open": "open",
    "sealWithRandomNonce": "sealRandom",
    "randomBytes": "random",
    "sha256": "sha256",
    "hmacSha256": "hmacSha256",
    "constantTimeEquals": "constantTimeEquals",
}

# Swift protocol adapter / OATH policy calls -> Kotlin declaration files.
POLICY_BRIDGE = {
    "vaultHeader": "VaultProtocol.kt",
    "backupHeader": "VaultProtocol.kt",
    "route": "VaultProtocol.kt",
    "permitsCalculation": "OathOperationPolicy.kt",
    "uniqueMatch": "OathOperationPolicy.kt",
    "codeValidity": "OathOperationPolicy.kt",
    "names": "OathRenamePolicy.kt",
}

# Result members the Swift side reads off Kotlin objects.
RESULT_MEMBERS = {
    "BackupWriteResult": ["bytes", "failure"],
    "BackupPasswordOpenResult": ["bytes", "failure", "unsupportedVersion"],
    "VaultContainerCryptoResult": ["bytes", "failure"],
    "VaultCredentials": ["keyBytes", "verifierBytes"],
}


def read(path: Path) -> str:
    return path.read_text()


class IosKotlinBridgeContractTest(unittest.TestCase):
    def setUp(self):
        self.swift_crypto = read(SWIFT_APP / "SharedVaultCrypto.swift")
        self.swift_provider = read(SWIFT_KIT / "VaultCrypto.swift")
        self.kotlin_crypto = read(IOS_DOMAIN / "IosVaultCrypto.kt")

    def test_every_provider_requirement_is_mapped(self):
        provider = self.swift_provider.split("public protocol VaultCryptoProvider {", 1)[1].split("}", 1)[0]
        requirements = set(re.findall(r"func ([a-zA-Z0-9]+)\(", provider))
        self.assertEqual(sorted(CRYPTO_BRIDGE), sorted(requirements),
                         "the Swift crypto provider and the contract table disagree")

    def test_every_mapped_primitive_exists_in_the_kotlin_bridge(self):
        for swift_name, kotlin_name in CRYPTO_BRIDGE.items():
            self.assertIn(f"fun {kotlin_name}(", self.kotlin_crypto,
                          f"{swift_name} has no Kotlin `fun {kotlin_name}`")
            # The Swift side must call the Kotlin name it is mapped to, not a lookalike.
            self.assertIn(f"engine.{kotlin_name}(", self.swift_crypto,
                          f"SharedVaultCrypto no longer calls engine.{kotlin_name}(")

    def test_the_apple_adapter_and_oath_policies_still_match_kotlin(self):
        swift = self.swift_crypto + read(SWIFT_APP / "SharedVaultProtocolAdapter.swift") \
            + read(SWIFT_APP / "HardwareOathReader.swift")
        for name, file in POLICY_BRIDGE.items():
            self.assertIn(f"fun {name}(", read(SHARED_DOMAIN / file), f"{file} lost fun {name}(")
            self.assertIn(f"{name}(", swift, f"the Swift side no longer calls {name}(")

    def test_result_members_the_swift_side_reads_still_exist(self):
        sources = {path.stem: read(path) for path in SHARED_DOMAIN.glob("*.kt")}
        for type_name, members in RESULT_MEMBERS.items():
            declaring = [text for text in sources.values() if f"class {type_name} " in text]
            self.assertTrue(declaring, f"{type_name} is no longer declared in shared-domain")
            body = declaring[0]
            for member in members:
                self.assertTrue(f"fun {member}(" in body or f"val {member}" in body,
                                f"{type_name} lost {member}, which Swift reads")

    def test_the_swift_side_keeps_no_cryptographic_implementation(self):
        for path in list(SWIFT_KIT.glob("*.swift")) + list(SWIFT_APP.glob("*.swift")):
            text = read(path)
            self.assertNotIn("import CryptoKit", text, f"{path.name} implements crypto in Swift")
            self.assertNotIn("import CommonCrypto", text, f"{path.name} implements crypto in Swift")
        self.assertIn("No Swift cryptographic implementation", read(SWIFT_KIT / "VaultCrypto.swift"))


if __name__ == "__main__":
    unittest.main()
