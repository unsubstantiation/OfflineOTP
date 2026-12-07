import Foundation
import XCTest
import OfflineOTPKit
import OfflineOTPPresentation
@testable import OfflineOTP

final class SharedRestoreWorkflowTests: XCTestCase {
    func testExportedStateMachineRequiresConsentAndRejectsStaleOrRepeatedResults() {
        let flow = RestoreWorkflow()
        let old = flow.start(authority: 1, firstRun: false)
        let current = flow.start(authority: 2, firstRun: false)
        XCTAssertFalse(flow.decoded(ticket: old, authority: 1, permitted: true, count: 1, unique: true))
        XCTAssertEqual(flow.phase, .reading)
        XCTAssertFalse(flow.confirm(ticket: current, authority: 2, permitted: true, replace: true))
        XCTAssertTrue(flow.decoded(ticket: current, authority: 2, permitted: true, count: 1, unique: true))
        XCTAssertFalse(flow.beginInstall(ticket: current, authority: 2, permitted: true, resultCount: 1))
        XCTAssertTrue(flow.confirm(ticket: current, authority: 2, permitted: true, replace: false))
        XCTAssertTrue(flow.beginInstall(ticket: current, authority: 2, permitted: true, resultCount: 1))
        XCTAssertFalse(flow.beginInstall(ticket: current, authority: 2, permitted: true, resultCount: 1))
        XCTAssertFalse(flow.installed(ticket: current, success: false))
        XCTAssertEqual(flow.failure, .storage)
        flow.cancel()
        XCTAssertFalse(flow.installed(ticket: current, success: true))
    }

    func testFirstRunAllowsEmptyButNeverInstallsWithoutConsent() {
        let flow = RestoreWorkflow(); let ticket = flow.start(authority: 0, firstRun: true)
        XCTAssertTrue(flow.decoded(ticket: ticket, authority: 0, permitted: true, count: 0, unique: true))
        XCTAssertFalse(flow.beginInstall(ticket: ticket, authority: 0, permitted: true, resultCount: 0))
        XCTAssertTrue(flow.confirm(ticket: ticket, authority: 0, permitted: true, replace: false))
        XCTAssertTrue(flow.replace)
        XCTAssertFalse(flow.beginInstall(ticket: ticket, authority: 1, permitted: true, resultCount: 0))
        XCTAssertEqual(flow.failure, .stale)
    }

    func testPreviewIsReadOnlyBoundToTheFileAndCannotReplayAfterLock() throws {
        let folder = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
        defer { try? FileManager.default.removeItem(at: folder) }
        let store = VaultStore(directory: folder)
        store.unlock(password: "synthetic recovery", confirmation: "synthetic recovery", creating: true)
        XCTAssertTrue(store.isUnlocked)
        // A portable backup is the only unencrypted-and-reopenable fixture left: the unencrypted andOTP
        // document has no route, so every preview here goes through a real sealed backup.
        let backupPassword = "synthetic backup"
        let source = try EncryptedBackup.sealWithFreshParameters(crypto: SharedVaultCrypto.make(), password: backupPassword,
            plain: #"[{"type":"TOTP","secret":"JBSWY3DPEHPK3PXP","label":"synthetic import","digits":6,"algorithm":"SHA1","period":30}]"#)
        XCTAssertNil(store.restore(encrypted: source, replace: true, format: "vault-copy"))
        XCTAssertEqual(store.previewEncryptedBackupCount(encrypted: source, password: backupPassword, format: "vault-copy"), 1)
        XCTAssertTrue(store.entries.isEmpty)
        XCTAssertNil(store.restore(encrypted: source + Data(" ".utf8), replace: true, format: "vault-copy"))
        XCTAssertTrue(store.entries.isEmpty)
        XCTAssertEqual(store.previewEncryptedBackupCount(encrypted: source, password: backupPassword, format: "vault-copy"), 1)
        store.lock(); store.unlock(password: "synthetic recovery")
        XCTAssertNil(store.restore(encrypted: source, replace: true, format: "vault-copy"))
        XCTAssertTrue(store.entries.isEmpty)
        XCTAssertEqual(store.previewEncryptedBackupCount(encrypted: source, password: backupPassword, format: "vault-copy"), 1)
        XCTAssertNotNil(store.restore(encrypted: source, replace: false, format: "vault-copy"))
        XCTAssertNil(store.restore(encrypted: source, replace: true, format: "vault-copy"))
        XCTAssertEqual(store.entries.count, 1)
        let reopened = VaultStore(directory: folder); reopened.unlock(password: "synthetic recovery")
        XCTAssertEqual(reopened.entries.count, 1)
    }
}
