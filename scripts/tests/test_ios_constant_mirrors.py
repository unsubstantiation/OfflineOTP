"""The Swift kit's mirrored constants must still equal the Kotlin ones.

`VaultCrypto.swift` and `TokenCalculator.swift` restate a handful of numbers that make an iOS-written
vault, backup or token readable on Android and the desktop: the Argon2id parameters, the KDF names,
the legacy PBKDF2 bounds, the GCM nonce/tag sizes and the token defaults. Nothing in this repository
compiles Swift, so a change on either side of that mirror would only show up as an iOS build that
cannot read a JVM vault (or the reverse) — the exact failure the shared formats exist to prevent.

The last audit found no drift: every mirrored value matches today. This guard keeps it that way, and
it fails on a *new* mirrored constant that nobody mapped, so drift cannot arrive unmapped.
"""

import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
CORE = ROOT / "core/src/main/kotlin/com/fairuniversal/offlineotp/Utilities"
TIMING = ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/OtpTiming.kt"
SHARED = ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain"
SWIFT_KIT = ROOT / "ios/Sources/OfflineOTPKit"


def read(path: Path) -> str:
    return path.read_text()


def kotlin_constants(text: str) -> dict:
    found = {}
    pattern = r"(?:const )?val ([A-Za-z0-9_]+)\s*(?:: [A-Za-z0-9_]+)?\s*=\s*([^\n]+)"
    for match in re.finditer(pattern, text):
        value = match.group(2).split("//", 1)[0].strip().rstrip(",")
        found[match.group(1)] = value
    return found


def swift_block(text: str, header: str) -> str:
    start = text.index(header)
    depth = 0
    for index in range(start, len(text)):
        if text[index] == "{":
            depth += 1
        elif text[index] == "}":
            depth -= 1
            if depth == 0:
                return text[start:index]
    raise AssertionError(f"unterminated block: {header}")


def swift_constants(text: str, header: str) -> dict:
    found = {}
    pattern = r"(?:(?:public|private|internal|fileprivate) )?static let ([A-Za-z0-9_]+)" \
              r"(?:: [A-Za-z0-9_\[\]]+)?\s*=\s*([^\n]+)"
    for match in re.finditer(pattern, swift_block(text, header)):
        found[match.group(1)] = match.group(2).split("//", 1)[0].strip()
    return found


def bytes_of(value: str):
    """A byte sequence written either as `[0x4F, 79]` or `byteArrayOf(0x4F, 79)`."""
    value = value.strip()
    for opener, closer in (("[", "]"), ("byteArrayOf(", ")")):
        if value.startswith(opener) and value.endswith(closer):
            body = value[len(opener):-len(closer)]
            return [int(part, 0) for part in (piece.strip() for piece in body.split(",")) if part]
    return None


def normalise(value: str) -> str:
    value = value.strip().rstrip(",")
    # `"…".toByteArray(...)` and `Data("…".utf8)` are the same literal on both sides.
    if value.startswith('"') and ("toByteArray(" in value or ".utf8" in value):
        value = '"' + value[1:].split('"', 1)[0] + '"'
    if value.startswith('Data("'):
        value = '"' + value[len('Data("'):].split('"', 1)[0] + '"'
    return _strip_quotes(value)


def _strip_quotes(value: str) -> str:
    if value.startswith("Array(") and value.endswith(")"):
        value = value[len("Array("):-1]
    return value.replace("_", "").strip('"')


# Swift mirror -> (Kotlin file, Kotlin constant). Only pairs with a real Kotlin counterpart.
MIRRORS = {
    "VaultCrypto": {
        "kdfArgon2id": (CORE / "Constants.kt", "KDF_ARGON2ID"),
        "kdfPbkdf2": (CORE / "Constants.kt", "KDF_PBKDF2"),
        "argon2MemoryKiB": (CORE / "Constants.kt", "ARGON2_MEMORY_KIB"),
        "argon2Iterations": (CORE / "Constants.kt", "ARGON2_ITERATIONS"),
        "argon2Parallelism": (CORE / "Constants.kt", "ARGON2_PARALLELISM"),
        "argon2SaltBytes": (CORE / "Constants.kt", "ARGON2_SALT_LENGTH"),
        "argon2AuthDerivedBytes": (CORE / "Constants.kt", "ARGON2_AUTH_HASH_LENGTH"),
        "minAuthIterations": (CORE / "Constants.kt", "PBKDF2_MIN_AUTH_ITERATIONS"),
        "minBackupIterations": (CORE / "Constants.kt", "PBKDF2_MIN_BACKUP_ITERATIONS"),
        "maxBackupIterations": (CORE / "Constants.kt", "PBKDF2_MAX_BACKUP_ITERATIONS"),
        "saltBytes": (CORE / "Constants.kt", "PBKDF2_SALT_LENGTH"),
        "nonceBytes": (CORE / "Constants.kt", "ENCRYPTION_IV_LENGTH"),
        "maxIterations": (SHARED / "VaultProtocol.kt", "MAX_VAULT_PBKDF2"),
    },
    "EncryptedBackup": {
        "magic": (SHARED / "VaultProtocol.kt", "BACKUP_MAGIC"),
        "formatVersionArgon2id": (CORE / "EncryptedBackupHeader.kt", "FORMAT_VERSION_ARGON2ID"),
        "iterationBytes": (CORE / "EncryptedBackupHeader.kt", "ITERATION_BYTES"),
        "saltBytes": (CORE / "EncryptedBackupHeader.kt", "SALT_BYTES"),
        "argon2SaltBytes": (CORE / "EncryptedBackupHeader.kt", "ARGON2_SALT_BYTES"),
        "maxReadIterations": (CORE / "EncryptedBackupHeader.kt", "MAX_ITERATIONS"),
    },
    "VaultContainer": {
        "magic": (SHARED / "VaultProtocol.kt", "VAULT_MAGIC"),
        "headerBytes": (SHARED / "VaultProtocol.kt", "HEADER_BYTES"),
        "overheadBytes": (SHARED / "VaultProtocol.kt", "OVERHEAD_BYTES"),
    },
    "HardwareUnlockEnvelope": {
        "magic": (CORE / "HardwareUnlockEnvelope.kt", "magic"),
        "domain": (CORE / "HardwareUnlockEnvelope.kt", "domain"),
    },
    "PreferencesExport": {
        "format": (CORE / "PreferencesExport.kt", "FORMAT"),
        "version": (CORE / "PreferencesExport.kt", "VERSION"),
        "platformAndroid": (CORE / "PreferencesExport.kt", "PLATFORM_ANDROID"),
        "platformDesktop": (CORE / "PreferencesExport.kt", "PLATFORM_DESKTOP"),
        "platformIos": (CORE / "PreferencesExport.kt", "PLATFORM_IOS"),
    },
    "TokenCalculator": {
        "totpDefaultPeriod": (TIMING, "PERIOD_SECONDS"),
        "totpDefaultDigits": (CORE / "TokenCalculator.kt", "TOTP_DEFAULT_DIGITS"),
        "hotpInitialCounter": (CORE / "TokenCalculator.kt", "HOTP_INITIAL_COUNTER"),
        "steamDefaultDigits": (CORE / "TokenCalculator.kt", "STEAM_DEFAULT_DIGITS"),
        "motpStepSeconds": (TIMING, "MOTP_STEP_SECONDS"),
        "steamAlphabet": (SHARED / "OtpEngine.kt", "STEAM"),
    },
}

# Swift-only shape constants with no Kotlin constant to compare against. They are listed so a *new*
# unmapped mirror fails instead of slipping through.
SHAPE_ONLY = {
    "VaultCrypto": {"derivedKeyBytes", "vaultKeyBytes", "halfBytes", "tagBytes"},
    "EncryptedBackup": {"nonceBytes", "tagBytes", "minBytes", "minArgon2Bytes", "argon2HeaderBytes"},
    "VaultContainer": {"maxPlaintextBytes"},
    "HardwareUnlockEnvelope": set(),
    # One entry per stored preference key; the key sharing is checked as a set below, not pair by pair.
    "PreferencesExport": {"sortModeKey", "inactivityLockKey", "cardLayoutKey", "labelDisplayKey",
                          "labelSizeSpKey", "tagFunctionalityKey", "hideIssuerKey", "showPrevTokenKey",
                          "showIndividualTimeoutsKey", "hideGlobalTimeoutKey", "showThumbnailsKey",
                          "thumbnailSizeDpKey", "highlightTokenKey", "tapSingleKey", "tapDoubleKey",
                          "tapToRevealTimeoutKey", "focusSearchOnStartKey", "relockBackgroundKey",
                          "backupAppendDateTimeKey", "splitGroupSizeKey", "searchIncludesKey",
                          "selectedTagsKey", "untaggedSelectedKey", "quickUnlockKey",
                          "usedTokensShownKey", "themeKey", "maxBytes", "maxKeys", "maxStringChars", "maxSetValues"},
    "TokenCalculator": set(),
}

SWIFT_FILES = {
    "VaultCrypto": SWIFT_KIT / "VaultCrypto.swift",
    "TokenCalculator": SWIFT_KIT / "TokenCalculator.swift",
    "EncryptedBackup": SWIFT_KIT / "EncryptedBackup.swift",
    "VaultContainer": SWIFT_KIT / "VaultContainer.swift",
    "HardwareUnlockEnvelope": SWIFT_KIT / "HardwareUnlockEnvelope.swift",
    "PreferencesExport": SWIFT_KIT / "PreferencesSettings.swift",
}

HEADERS = {
    "VaultCrypto": "public struct VaultCrypto {",
    "TokenCalculator": "public enum TokenCalculator {",
    "EncryptedBackup": "public enum EncryptedBackup {",
    "VaultContainer": "public enum VaultContainer {",
    "HardwareUnlockEnvelope": "public enum HardwareUnlockEnvelope {",
    "PreferencesExport": "public enum PreferencesExport {",
}


class IosConstantMirrorsTest(unittest.TestCase):
    def test_every_mirrored_constant_still_matches_its_kotlin_value(self):
        kotlin_cache = {}
        for mirror, pairs in MIRRORS.items():
            swift = swift_constants(read(SWIFT_FILES[mirror]), HEADERS[mirror])
            for swift_name, (kotlin_file, kotlin_name) in pairs.items():
                self.assertIn(swift_name, swift, f"{mirror}.{swift_name} disappeared")
                if kotlin_file not in kotlin_cache:
                    kotlin_cache[kotlin_file] = kotlin_constants(read(kotlin_file))
                self.assertIn(kotlin_name, kotlin_cache[kotlin_file],
                              f"{kotlin_file.name} lost {kotlin_name}")
                expected = kotlin_cache[kotlin_file][kotlin_name]
                expected_bytes = bytes_of(expected)
                actual_bytes = bytes_of(swift[swift_name])
                if expected_bytes is not None or actual_bytes is not None:
                    self.assertEqual(expected_bytes, actual_bytes,
                                     f"{mirror}.{swift_name} no longer mirrors {kotlin_name}")
                else:
                    self.assertEqual(normalise(expected), normalise(swift[swift_name]),
                                     f"{mirror}.{swift_name} no longer mirrors {kotlin_name}")

    def test_no_mirrored_constant_is_left_unmapped(self):
        for mirror in MIRRORS:
            swift = set(swift_constants(read(SWIFT_FILES[mirror]), HEADERS[mirror]))
            mapped = set(MIRRORS[mirror])
            declared = set(SHAPE_ONLY[mirror])
            self.assertEqual(swift, mapped | declared,
                             f"{mirror} declared {sorted(swift - mapped - declared)} without a mapping; "
                             "map it to its Kotlin constant or list it as shape-only")

    def test_the_shape_only_allow_list_does_not_go_stale(self):
        for mirror, names in SHAPE_ONLY.items():
            swift = set(swift_constants(read(SWIFT_FILES[mirror]), HEADERS[mirror]))
            for name in names:
                self.assertIn(name, swift, f"{mirror}.{name} is no longer declared; drop it")

    def test_the_preference_keys_the_kit_writes_are_keys_kotlin_knows(self):
        # A key the shared catalog does not know would make an iOS preferences export unimportable.
        swift = swift_constants(read(SWIFT_FILES["PreferencesExport"]), HEADERS["PreferencesExport"])
        kotlin = read(CORE / "PreferencesExport.kt")
        keys = {name: value for name, value in swift.items() if name.endswith("Key") and value.startswith('"')}
        self.assertTrue(keys, "the kit no longer declares preference keys")
        for name, value in keys.items():
            self.assertIn(value, kotlin, f"{name} writes {value}, which the shared catalog does not know")

    def test_the_kit_still_says_where_token_generation_lives(self):
        text = read(SWIFT_KIT / "TokenCalculator.swift")
        self.assertIn("Shared Kotlin owns token generation", text)
        self.assertNotIn("func totp", text)
        self.assertNotIn("func hotp", text)


if __name__ == "__main__":
    unittest.main()
