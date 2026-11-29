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

    func testProductionBlocksInitializationWhenRollbackOrPendingExists() throws {
        let directory = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
        try FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
        defer { try? FileManager.default.removeItem(at: directory) }
        let vault = FileByteStore(url: directory.appendingPathComponent("vault"))
        let backup = FileByteStore(url: directory.appendingPathComponent("backup"))
        let adapter = SharedPersistenceAdapter()
        XCTAssertTrue(adapter.canInitialize(vault: vault, backup: backup))
        try Data([1]).write(to: directory.appendingPathComponent("vault.pending.orphan"))
        XCTAssertFalse(adapter.canInitialize(vault: vault, backup: backup))
        XCTAssertFalse(vault.exists())
    }

    func testSharedJournalDoesNotDiscardAmbiguousOrCommittedWork() {
        let policy = PersistenceRecoveryPolicy.shared
        XCTAssertEqual(policy.journal(present: true, valid: true, markerMatches: true,
                                     livePromotion: false, expectedMatches: false, blocked: false), .promote)
        XCTAssertEqual(policy.journal(present: true, valid: true, markerMatches: false,
                                     livePromotion: false, expectedMatches: false, blocked: false), .discard)
        XCTAssertEqual(policy.journal(present: true, valid: false, markerMatches: false,
                                     livePromotion: false, expectedMatches: false, blocked: false), .block)
        let flow = PersistenceWorkflow(requiresBackup: false, metadataTransaction: true)
        XCTAssertTrue(flow.verified(permitted: true)); XCTAssertTrue(flow.staged())
        XCTAssertFalse(flow.metadataCommitted(decision: .unknown, markerMatches: true))
        XCTAssertEqual(flow.phase, .recoveryRequired)
        XCTAssertFalse(flow.promoted())
    }
}
