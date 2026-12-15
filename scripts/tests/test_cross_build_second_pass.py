"""The second cross-build pass, re-measured.

`docs/cross-build-inconsistency-audit-2026-11-20-second-pass.md` records five things that exist more than
once for no platform reason: the iPhone's copy of `InputPolicy`, three tables of default export file
names, two vector-document parsers, the SSHBoss rule in two Kotlin modules, and the iPhone's list rule
twice in Swift. A document about a tree goes stale the moment the tree moves, so each claim is checked
here instead of trusted.

The first check is the one that matters most: the iPhone's `InputPolicy.swift` is a hand-kept copy of
portable limits owned by `shared-domain`, it is live on import and unlock paths, and the two must agree.
The Kotlin/JVM and Compose adapters now alias the shared policy; Swift remains a deliberately checked
language boundary because `OfflineOTPKit` does not link the Kotlin framework.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
KOTLIN_POLICY = ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/PortableInputLimits.kt"
KOTLIN_ADAPTER_POLICY = ROOT / "core/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/InputPolicy.kt"
SWIFT_POLICY = ROOT / "ios/Sources/OfflineOTPKit/InputPolicy.swift"
SWIFT_ENTRY = ROOT / "ios/Sources/OfflineOTPKit/Entry.swift"
SHARED_ENTRY = ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/EntryRecord.kt"

EXPORT_NAMES = ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/ExportFileNames.kt"
SWIFT_EXPORT_NAMES = ROOT / "ios/Sources/OfflineOTPKit/ExportFileNames.swift"

# Every save sheet in the app, and the constant it must reach for. Finding 2: the same export was
# named three ways, so a file the phone wrote was not findable under the desktop's name.
EXPORT_SITES = {
    "android browser csv": ("app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/MainActivityImportExport.kt",
                            "ExportFileNames.BROWSER_PASSWORDS"),
    "android thunderbird csv": ("app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/MainActivityImportExport.kt",
                                "ExportFileNames.THUNDERBIRD_CREDENTIALS"),
    "android fairemail json": ("app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/MainActivityImportExport.kt",
                               "ExportFileNames.FAIR_EMAIL_ACCOUNTS"),
    "android preferences json": ("app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt",
                                 "ExportFileNames.PREFERENCES"),
    "desktop browser csv": ("ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/FilePickerPresentation.kt",
                            "ExportFileNames.BROWSER_PASSWORDS"),
    "desktop thunderbird csv": ("ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/FilePickerPresentation.kt",
                                "ExportFileNames.THUNDERBIRD_CREDENTIALS"),
    "desktop fairemail json": ("ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/FilePickerPresentation.kt",
                               "ExportFileNames.FAIR_EMAIL_ACCOUNTS"),
    "desktop preferences json": ("ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/FilePickerPresentation.kt",
                                 "ExportFileNames.PREFERENCES"),
    "ios browser csv": ("ios/App/Sources/VaultStore.swift", "ExportFileNames.browserPasswords"),
    "ios browser csv group": ("ios/App/Sources/VaultStore.swift", "ExportFileNames.browserPasswords"),
    # The compose host asks the store for the group; the store names the file (VaultStore.swift's
    # `ExportedBackup(name: ExportFileNames.browserPasswords)`), so the host holds no name of its own.
    "ios compose browser csv": ("ios/App/Sources/ComposeVaultHost.swift", "store.exportBrowserPasswordsCsvGroup("),
    "ios thunderbird csv": ("ios/App/Sources/VaultStore.swift", "ExportFileNames.thunderbirdCredentials"),
    "ios fairemail json": ("ios/App/Sources/VaultStore.swift", "ExportFileNames.fairEmailAccounts"),
}

# The named exports, and the two places that state a name rather than import it: `:ui-contract`
# declares no engine dependency on purpose, and `OfflineOTPKit` does not link the Kotlin framework.
MIRRORS = {
    "ui-contract/…/PortableVaultController.kt": (
        "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableVaultController.kt",
        '"offlineotp-preferences.json"'),
}

# Strings that look like these names but are not save-sheet names: the label an imported browser CSV
# is filed under when the file arrived without one. Recorded so the sweep below does not have to pretend
# they are gone — closing them is the import-label question, not this finding.
IMPORT_LABELS = {
    "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/MainActivityImportExport.kt",
    "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableVaultController.kt",
    "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/PasswordEntryCodec.kt",
}

PORTABLE_VECTOR = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableVectorDocument.kt"
DESKTOP_VECTOR = ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/ui/VectorArtwork.kt"


def read(path: Path) -> str:
    return path.read_text(encoding="utf-8")


def kotlin_policy():
    """The canonical portable bounds as {MAX_NAME: int}."""
    found = {}
    for name, value in re.findall(r"const val (MAX_[A-Z_0-9]+)\s*=\s*([0-9_ *+()]+)", read(KOTLIN_POLICY)):
        found[name] = eval(value.replace("_", "").strip())
    return found


def swift_policy():
    """`InputPolicy.swift`'s constants as {propertyName: int}, arithmetic and local aliases resolved."""
    found = {}
    for name, value in re.findall(r"static let (\w+)\s*(?::\s*\w+)?\s*=\s*([^\n]+)", read(SWIFT_POLICY)):
        value = value.split("//", 1)[0].strip()
        if value in found:
            found[name] = found[value]
        elif re.fullmatch(r"[0-9_ *+()]+", value):
            found[name] = eval(value.replace("_", "").strip())
    return found


# The Swift file spells the same limits with Swifty names; the mapping is the point of the check.
SWIFT_NAMES = {
    "MAX_NOTE_CHARACTERS": "maxNoteCharacters",
    "MAX_ENTRIES": "maxEntries",
    "MAX_JSON_DEPTH": "maxJSONDepth",
    "MAX_TEXT_CHARS": "maxTextChars",
    "MAX_SECRET_BYTES": "maxSecretBytes",
}


class InputPolicyMirrorTest(unittest.TestCase):
    def test_the_iphone_states_the_same_limits(self):
        kotlin, swift = kotlin_policy(), swift_policy()
        kotlin_adapter = read(KOTLIN_ADAPTER_POLICY)
        for name, swift_name in SWIFT_NAMES.items():
            self.assertIn(name, kotlin, f"`PortableInputLimits` no longer states {name}")
            self.assertIn(f"const val {name} = com.fairuniversal.offlineotp.domain.PortableInputLimits.{name}",
                          kotlin_adapter, f"the JVM adapter no longer delegates {name}")
            self.assertIn(swift_name, swift, f"`InputPolicy.swift` no longer states {swift_name}")
            self.assertEqual(kotlin[name], swift[swift_name],
                             f"{name} is {kotlin[name]} in Kotlin and {swift[swift_name]} in Swift")

    def test_the_iphone_states_the_same_document_cap(self):
        expected = kotlin_policy()["MAX_DOCUMENT_BYTES"]
        protocol = read(ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/VaultProtocol.kt")
        self.assertIn("const val MAX_DOCUMENT_BYTES = PortableInputLimits.MAX_DOCUMENT_BYTES", protocol)
        self.assertIn("const val MAX_DOCUMENT_BYTES = com.fairuniversal.offlineotp.domain.PortableInputLimits.MAX_DOCUMENT_BYTES",
                      read(KOTLIN_ADAPTER_POLICY))
        self.assertEqual(expected, swift_policy()["maxDocumentBytes"])

    def test_the_image_bounds_are_one_rule_that_three_builds_apply(self):
        """The audit's finding 1, closed: one statement in `:shared-domain`, three builds reading it.

        It was two bounds in `:core` — visible to the phone and the desktop and not to the iPhone's
        reader, which is Kotlin in `:ui-foundation` and could not see `:core` — so a 12 000-pixel
        photograph was refused by two builds and decoded by the third.
        """
        shared = read(ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/ImageLimits.kt")
        self.assertIn("const val MAX_DIMENSION = 8192", shared)
        self.assertIn("const val MAX_PIXELS = 4_000_000L", shared)
        self.assertIn("fun valid(width: Int, height: Int): Boolean", shared)
        # `:core` delegates instead of restating; the iPhone's reader applies the shared Kotlin bounds.
        policy = read(ROOT / "core/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/InputPolicy.kt")
        self.assertIn("const val MAX_IMAGE_DIMENSION = com.fairuniversal.offlineotp.domain.ImageLimits.MAX_DIMENSION", policy)
        self.assertIn("com.fairuniversal.offlineotp.domain.ImageLimits.valid(width, height)", policy)
        # Every reader applies it: the phone, the desktop, and — the one that did not — the iPhone.
        for path, call in (
            ("app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/ScanQRCodeFromFile.kt", "InputPolicy.validImage("),
            ("desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/qr/ZxingQrDecoder.kt", "InputPolicy.validImage("),
            ("ui-foundation/src/iosMain/kotlin/com/fairuniversal/offlineotp/ui/platform/IosQrImageReader.kt", "ImageLimits.valid("),
        ):
            self.assertIn(call, read(ROOT / path), f"{path} no longer applies the image bounds")

    def test_text_bounds_count_utf16_units_on_both_language_boundaries(self):
        swift = read(SWIFT_POLICY)
        self.assertIn("value.utf16.count <= limit", swift)
        store = read(ROOT / "ios/App/Sources/VaultStore.swift")
        self.assertIn("password.utf16.count <= InputPolicy.maxVaultPasswordChars", store)
        kotlin = read(KOTLIN_ADAPTER_POLICY)
        self.assertIn("value.length > limit", kotlin)

    def test_the_password_range_agrees(self):
        # Swift states a floor and a ceiling for the vault password; Kotlin states the same two numbers
        # in two modules. The floor is the pair that would bite: a shorter password accepted on one
        # build and refused on another.
        swift = swift_policy()
        self.assertEqual(8, swift["minVaultPasswordChars"])
        self.assertEqual(1024, swift["maxVaultPasswordChars"])
        self.assertEqual(8, eval(re.search(r"const val MIN_VAULT_PASSWORD_CHARS = ([0-9_]+)", read(KOTLIN_POLICY)).group(1).replace("_", "")))
        self.assertIn("AUTH_MIN_PASSWORD_LENGTH = com.fairuniversal.offlineotp.domain.PortableInputLimits.MIN_VAULT_PASSWORD_CHARS",
                      read(ROOT / "core/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/Constants.kt"))
        rekey = read(ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableRekeyInput.kt")
        self.assertIn("const val MIN_PASSWORD_CHARS = PortableInputBounds.MIN_PASSWORD_CHARS", rekey)
        self.assertIn("const val MAX_PASSWORD_CHARS = PortableInputBounds.MAX_TEXT_CHARS", rekey)
        self.assertIn("MIN_PASSWORD_CHARS: Int = com.fairuniversal.offlineotp.domain.PortableInputLimits.MIN_VAULT_PASSWORD_CHARS",
                      read(ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableInputBounds.kt"))

    def test_the_per_kind_secret_limits_match_kotlin(self):
        swift = read(SWIFT_ENTRY)
        self.assertIn("public static let otp = InputPolicy.maxSecretBytes", swift)
        self.assertIn("public static let sshKey = 2 * (32 * 1024) + 8", swift)
        self.assertIn("public static let password = 4 * 1024 * 1024", swift)
        self.assertIn("public static let email = 128 * 1024", swift)
        # The Kotlin side states the same four as one table, owned by the shared material codec.
        codec = read(ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/CredentialMaterialCodec.kt")
        self.assertIn("const val MAX_PASSWORD_BYTES = 4 * 1024 * 1024", codec,
                      "the shared per-kind password limit moved")
        # The record reader applies that table rather than restating it.
        record = read(SHARED_ENTRY)
        self.assertIn("CredentialMaterialCodec.MAX_PASSWORD_BYTES", record,
                      "the entry reader must take the per-kind limit from the material codec")


class ExportNamesTest(unittest.TestCase):
    def test_every_save_sheet_reaches_the_one_name_table(self):
        """The audit's finding 2, closed: five answers, one table, and no host typing a name."""
        table = dict(re.findall(r'const val (\w+) = "([^"]+)"', read(EXPORT_NAMES)))
        self.assertEqual(
            {"BROWSER_PASSWORDS": "browser-passwords.csv",
             "THUNDERBIRD_CREDENTIALS": "thunderbird-credentials.csv",
             "FAIR_EMAIL_ACCOUNTS": "fairemail-accounts.json",
             "PREFERENCES": "offlineotp-preferences.json"},
            table)
        for what, (path, reference) in EXPORT_SITES.items():
            self.assertIn(reference, read(ROOT / path),
                          f"{what} stopped naming its file through `ExportFileNames`")
        # The two mirrors state the same four names, in the same order, spelling for spelling.
        swift = dict(re.findall(r'public static let (\w+) = "([^"]+)"', read(SWIFT_EXPORT_NAMES)))
        self.assertEqual(
            {"browserPasswords": table["BROWSER_PASSWORDS"],
             "thunderbirdCredentials": table["THUNDERBIRD_CREDENTIALS"],
             "fairEmailAccounts": table["FAIR_EMAIL_ACCOUNTS"],
             "preferences": table["PREFERENCES"]}, swift)
        for where, (path, literal) in MIRRORS.items():
            self.assertIn(literal, read(ROOT / path), f"{where} no longer mirrors the name table")

    def test_no_other_source_types_one_of_those_names(self):
        # The next copy is what this fails on: a sixth answer added beside the table, in any build.
        names = re.findall(r'const val \w+ = "([^"]+)"', read(EXPORT_NAMES))
        offenders = []
        for pattern in ("**/*.kt", "**/*.swift"):
            for path in ROOT.rglob(pattern):
                relative = path.relative_to(ROOT).as_posix()
                if relative in IMPORT_LABELS or relative in (
                    "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/ExportFileNames.kt",
                    "ios/Sources/OfflineOTPKit/ExportFileNames.swift",
                    "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableVaultController.kt",
                ):
                    continue
                segments = relative.split("/")
                if any(s in ("test", "Tests") or s.endswith("Test") for s in segments):
                    continue
                if relative.startswith("scripts/"):
                    continue
                text = read(path)
                offenders += [(relative, name) for name in names if name in text]
        self.assertEqual([], offenders, "an export name is typed outside the one table")

    def test_only_the_encrypted_backup_shares_one_naming_rule(self):
        shared = read(ROOT / "core/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/BackupFileNames.kt")
        self.assertIn('const val TIMESTAMP_PATTERN = "yyyy-MM-dd_HH-mm-ss"', shared)
        swift = read(ROOT / "ios/Sources/OfflineOTPKit/BackupRestore.swift")
        self.assertIn('public static let timestampPattern = "yyyy-MM-dd_HH-mm-ss"', swift,
                      "the iPhone's backup stamp no longer matches the shared pattern")


class ArtworkParserTest(unittest.TestCase):
    def test_one_parser_reads_the_marks_and_three_render_them(self):
        """The audit's finding 3, closed: the desktop stopped parsing.

        It carried a second XML parser with no bounds at all, so the same 466 bundled marks were read
        by two readers and one of them could not refuse anything. `PortableVectorDocument` is the
        reader on every build now; what differs per build is the thing that legitimately differs —
        Android's `VectorDrawable`, the shared Compose canvas, and Java2D.
        """
        portable = read(PORTABLE_VECTOR)
        self.assertIn("MAX_VECTOR_XML_CHARS: Int = 256 * 1024", portable)
        self.assertIn("MAX_TREE_DEPTH: Int = 16", portable)
        self.assertIn("MAX_PATH_OPS: Int = 16_384", portable)
        desktop = read(DESKTOP_VECTOR)
        for bound in ("MAX_TREE_DEPTH", "MAX_PATH_OPS", "MAX_VECTOR_XML_CHARS"):
            self.assertNotIn(bound, desktop,
                             "the desktop states a bound of its own: it parses again instead of reading")
        for second_parser in ("DocumentBuilderFactory", "org.w3c.dom", "PathDataParser", "PathDataReader"):
            self.assertNotIn(second_parser, desktop,
                             "the desktop grew a parser again; `PortableVectorDocument` is the one reader")
        self.assertIn("PortableVectorDocument.parse(", desktop)
        self.assertIn("VectorPaths.of(", desktop)

    def test_no_build_reads_path_data_with_its_own_reader(self):
        # The one reader is public so the desktop's rasteriser and its tests reach it; a second copy
        # anywhere is the finding coming back.
        self.assertIn("fun parsePathData(data: String): List<PortablePathOp>?", read(PORTABLE_VECTOR))
        self.assertIn("VectorPaths.of(", read(DESKTOP_VECTOR))
        readers = [path.relative_to(ROOT).as_posix() for path in ROOT.rglob("*.kt")
                   if "class PathDataReader" in read(path) or "class PathDataParser" in read(path)]
        self.assertEqual(["ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/"
                          "PortableVectorDocument.kt"], readers,
                         "a second path-data reader exists")

    def test_the_three_builds_still_render_artwork_through_three_paths(self):
        self.assertIn("BundledVectorVaultArtwork(loader)",
                      read(ROOT / "ui-foundation/src/iosMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PortableVaultViewController.kt"))
        self.assertIn("VectorArtwork.render(", read(ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/ui/IssuerIcons.kt"))
        self.assertIn("EntryThumbnail.loadBundledMark(",
                      read(ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/View/AndroidIssuerArtwork.kt"))


class SshBossRuleTest(unittest.TestCase):
    def test_the_sshboss_rule_is_one_statement_three_builds_call(self):
        """The audit's finding 4, closed: the calendar arithmetic and the name live once.

        They were two character-identical copies — one in `:core` behind `java.text`, one in
        `:shared-domain` — that agreed only for as long as nobody edited either.
        """
        core_dir = ROOT / "core/src/main/kotlin/com/fairuniversal/offlineotp/Utilities"
        core = "".join((core_dir / name).read_text() for name in
                       ("SshBossCredentials.kt", "SshBossVault.kt", "SshBossIni.kt",
                        "SshBoss1Codec.kt", "SshBossText.kt"))
        shared = read(ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/SshBossInterchangeCodec.kt")
        self.assertIn("fun sessionFilename(epochMillis: Long, plainText: Boolean): String", shared)
        self.assertIn("private fun civilFromDays(", shared)
        self.assertIn("key_session_", shared)
        self.assertNotIn("civilFromDays", core, "the core copy of the calendar rule came back")
        self.assertNotIn("key_session_", core, "the core copy of the name pattern came back")
        self.assertIn("SshBossInterchangeCodec.sessionFilename(epochMillis, plainText)", core,
                      "`:core` stopped delegating the session name")
        # All three builds still reach that one statement: the phone and the desktop through `:core`,
        # which is compiled for both, and the iPhone directly.
        self.assertIn("SshBossInterchangeCodec().filename(",
                      read(ROOT / "ios/App/Sources/SharedSshBoss.swift"))
        for path in ("desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/DesktopSavePicker.kt",
                     "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/MainActivityImportExport.kt"):
            self.assertIn("SshBossCredentials.exportFilename(", read(ROOT / path),
                          f"{path} stopped naming its session files through `:core`")


class SwiftListMirrorTest(unittest.TestCase):
    def test_the_live_path_is_the_kotlin_policy_and_the_oracle_is_not_shipped(self):
        """The audit's finding 5, closed: the second engine left the library.

        `EntryListProjection` was a full Swift list implementation inside `OfflineOTPKit` with no
        production caller — the live path bridges into Kotlin's `EntryListPolicy` — kept as its own
        test's oracle. A second engine in the shipped library is a second answer waiting for a caller,
        so it lives in the test target now and the library keeps only the vocabulary production reads.
        """
        adapter = read(ROOT / "ios/App/Sources/SharedEntryListAdapter.swift")
        self.assertIn("policy.visibleIndices(", adapter, "the iPhone stopped bridging to the Kotlin list rule")
        self.assertFalse((ROOT / "ios/Sources/OfflineOTPKit/EntryListProjection.swift").exists(),
                         "the shipped library has a second list engine again")
        self.assertNotIn("enum EntryListProjection",
                         read(ROOT / "ios/Sources/OfflineOTPKit/EntryListVocabulary.swift"),
                         "the library states the projection again")
        oracle = read(ROOT / "ios/Tests/OfflineOTPKitTests/EntryListProjectionOracle.swift")
        self.assertIn("public enum EntryListProjection", oracle)
        self.assertIn("import OfflineOTPKit", oracle, "the oracle stopped using the shared vocabulary")
        # No production file may reach it, and both the differential test and its own tests may.
        callers = [p.relative_to(ROOT).as_posix() for p in (ROOT / "ios/App/Sources").rglob("*.swift")
                   if "EntryListProjection." in read(p)]
        self.assertEqual([], callers, "the Swift oracle acquired a production caller")
        self.assertIn("EntryListProjection.visibleIndices(",
                      read(ROOT / "ios/App/Tests/SharedEntryListAdapterTests.swift"),
                      "the oracle no longer compares the Kotlin policy against the Swift projection")
        self.assertIn("EntryListProjection.visibleIndices(",
                      read(ROOT / "ios/Tests/OfflineOTPKitTests/EntryListProjectionTests.swift"))
        # The app test bundle compiles it, or neither of those two tests would see it.
        self.assertIn("Tests/OfflineOTPKitTests/EntryListProjectionOracle.swift",
                      read(ROOT / "ios/project.yml"))


if __name__ == "__main__":
    unittest.main()
