@testable import OfflineOTP
import XCTest
import OfflineOTPPresentation
@testable import OfflineOTPKit

/// Backups and restores: the file-name rule, the strict plain-text reader, and the merge the other
/// two clients perform through shared policy.
final class BackupRestoreTests: XCTestCase {
    private let seed = "JBSWY3DPEHPK3PXP"

    private func entry(_ label: String, issuer: String = "Issuer",
                       used: Int64 = 0, frequency: Int64 = 0) throws -> Entry {
        var entry = try fixtureEntry(.object(["type": .string("TOTP"), "secret": .string(seed),
            "issuer": .string(issuer), "label": .string(label)]))
        entry = try fixturePatch(entry, "last_used", .int(used))
        entry = try fixturePatch(entry, "used_frequency", .int(frequency))
        return entry
    }

    // MARK: - File names

    func testABackupNameIsDatedInTheOtherClientsFormat() {
        // 2026-10-30 12:34:56 UTC. The pattern is `yyyy-MM-dd_HH-mm-ss`, the JVM's
        // `BackupFileNames.TIMESTAMP_PATTERN`, so a file written here sorts with theirs.
        let date = Date(timeIntervalSince1970: 1793363696)
        let name = BackupExportNaming.shared.encrypted(timestamp: BackupTimestamp.format(date, timeZone: TimeZone(identifier: "UTC")!))
        XCTAssertEqual(name, "otp_accounts_2026-10-30_12-34-56.json.aes")
    }

    func testTheTimestampIsAsciiWhateverTheDeviceLanguage() {
        // `en_US_POSIX` keeps the digits ASCII; a locale-aware formatter could emit non-ASCII digits
        // in some languages and produce a file name the other clients cannot parse.
        let stamp = BackupTimestamp.format(Date(timeIntervalSince1970: 0), timeZone: TimeZone(identifier: "UTC")!)
        let name = BackupExportNaming.shared.encrypted(timestamp: stamp)
        XCTAssertEqual(name, "otp_accounts_1970-01-01_00-00-00.json.aes")
        XCTAssertTrue(name.unicodeScalars.allSatisfy { $0.isASCII })
    }

    // MARK: - Merging

    func testAMergePutsTheImportedEntriesFirstAndKeepsTheRest() throws {
        let kept = try entry("kept")
        let shared = try entry("shared", used: 1_700_000_000, frequency: 7)
        let fresh = try entry("fresh")
        // The same entry in both vaults keeps the counters of the vault it was already in.
        let plan = try SharedRestoreMergeAdapter.plan(imported: [shared, fresh], current: [kept, shared],
                                              replace: false)
        XCTAssertEqual(plan.entries.map(\.label), ["fresh", "kept", "shared"])
        XCTAssertEqual(plan.added, 1)
        XCTAssertEqual(plan.entries.first { $0.label == "shared" }?.usedFrequency, 7)
    }

    func testAMergeThatAddsNothingIsNotAnError() throws {
        let existing = try entry("one")
        let plan = try SharedRestoreMergeAdapter.plan(imported: [existing], current: [existing],
                                              replace: false)
        XCTAssertEqual(plan.entries, [existing])
        XCTAssertEqual(plan.added, 0)
    }

    func testAReplaceTakesTheImportVerbatim() throws {
        let current = try entry("current")
        let imported = try entry("imported")
        let plan = try SharedRestoreMergeAdapter.plan(imported: [imported], current: [current],
                                              replace: true)
        XCTAssertEqual(plan.entries, [imported])
        XCTAssertEqual(plan.added, 1)
    }

    func testDuplicateEntriesInABackupAreRefused() throws {
        let twice = try entry("twice")
        // Replacing: the import is written as it stands, so a repeated entry is refused.
        XCTAssertThrowsError(try SharedRestoreMergeAdapter.plan(imported: [twice, twice], current: [],
                                                        replace: true)) {
            XCTAssertEqual($0 as? SharedRestoreMergeAdapter.MergeError, .duplicateEntries)
        }
        // Merging: a repeated entry the vault does not hold would land twice, so it is refused too.
        XCTAssertThrowsError(try SharedRestoreMergeAdapter.plan(imported: [twice, twice], current: [],
                                                        replace: false)) {
            XCTAssertEqual($0 as? SharedRestoreMergeAdapter.MergeError, .duplicateEntries)
        }
        // A duplicate import is invalid even if the vault already holds the entry.
        XCTAssertThrowsError(try SharedRestoreMergeAdapter.plan(imported: [twice, twice], current: [twice],
                                                               replace: false)) {
            XCTAssertEqual($0 as? SharedRestoreMergeAdapter.MergeError, .duplicateEntries)
        }
    }

    // MARK: - The encrypted envelope, as a restore uses it

    func testABackupSealedHereOpensAndMerges() throws {
        let original = [try entry("one"), try entry("two")]
        let document = try SharedEntryDocumentAdapter().encode(original)
        let sealed = try EncryptedBackup.sealWithFreshParameters(crypto: SharedVaultCrypto.make(), password: "backup pass",
                                                                plain: document)
        let reopened = try SharedEntryDocumentAdapter().decode(EncryptedBackup.open(crypto: SharedVaultCrypto.make(), documents: SharedEntryDocumentAdapter(), password: "backup pass",
                                                                     data: sealed, protocolPolicy: SharedVaultProtocolAdapter()))
        XCTAssertEqual(reopened, original)
        let plan = try SharedRestoreMergeAdapter.plan(imported: reopened, current: [], replace: false)
        XCTAssertEqual(plan.entries, original)
    }

    func testAWrongPasswordDoesNotOpenABackup() throws {
        let sealed = try EncryptedBackup.sealWithFreshParameters(crypto: SharedVaultCrypto.make(),
            password: "backup pass", plain: try SharedEntryDocumentAdapter().encode([try entry("one")]))
        XCTAssertThrowsError(try EncryptedBackup.open(crypto: SharedVaultCrypto.make(), documents: SharedEntryDocumentAdapter(), password: "backup pasS", data: sealed, protocolPolicy: SharedVaultProtocolAdapter()))
    }
}
