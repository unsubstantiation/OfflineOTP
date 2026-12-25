import XCTest
import Foundation
import OfflineOTPKit
import OfflineOTPPresentation
@testable import OfflineOTP

final class SharedPersistenceAdapterTests: XCTestCase {
    func testNativeFileReadInheritsThrowingPortAcrossSwiftBridge() {
        let path = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
            .appendingPathComponent("missing-vault").path
        let file = IosAtomicFileStore(path: path)
        XCTAssertThrowsError(try file.read())
    }

    func testObjectValuedNativeQueriesPreserveFalseAndThrowOnInspectionFailure() throws {
        let directory = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
        try FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
        defer { try? FileManager.default.removeItem(at: directory) }
        let missing = IosAtomicFileStore(path: directory.appendingPathComponent("missing").path)
        XCTAssertFalse(try missing.exists().value)
        XCTAssertFalse(try missing.hasPending().value)
        let regularFile = directory.appendingPathComponent("not-a-directory")
        try Data([1]).write(to: regularFile)
        let invalid = IosAtomicFileStore(path: regularFile.appendingPathComponent("vault").path)
        XCTAssertThrowsError(try invalid.exists())
        XCTAssertThrowsError(try invalid.hasPending())
        let vault = FileByteStore(url: regularFile.appendingPathComponent("vault"))
        XCTAssertTrue(vault.exists())
        XCTAssertTrue(vault.hasPending())
        XCTAssertThrowsError(try SharedPersistenceAdapter().create(password: "synthetic password", document: "[]",
            vault: vault, backup: FileByteStore(url: directory.appendingPathComponent("backup"))))
    }

    func testProductionBlocksInitializationWhenRollbackOrPendingExists() throws {
        let directory = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
        try FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
        defer { try? FileManager.default.removeItem(at: directory) }
        let vault = FileByteStore(url: directory.appendingPathComponent("vault"))
        let backup = FileByteStore(url: directory.appendingPathComponent("backup"))
        let adapter = SharedPersistenceAdapter()
        let orphan = directory.appendingPathComponent("vault.pending.orphan")
        try Data([1]).write(to: orphan)
        XCTAssertThrowsError(try adapter.create(password: "synthetic password", document: "[]", vault: vault, backup: backup))
        XCTAssertFalse(vault.exists())
        try FileManager.default.removeItem(at: orphan)
        try SharedPersistenceAdapter().create(password: "synthetic password", document: "[]", vault: vault, backup: backup)
        XCTAssertTrue(vault.exists())
    }

    func testSharedJournalDoesNotDiscardAmbiguousOrCommittedWork() {
        let policy = PersistenceRecoveryPolicy.shared
        XCTAssertEqual(policy.journal(present: true, valid: true, markerMatches: true,
                                     livePromotion: false, expectedMatches: false, blocked: false), .promote)
        XCTAssertEqual(policy.journal(present: true, valid: true, markerMatches: false,
                                     livePromotion: false, expectedMatches: false, blocked: false), .discard)
        XCTAssertEqual(policy.journal(present: true, valid: false, markerMatches: false,
                                     livePromotion: false, expectedMatches: false, blocked: false), .block)
    }
}
