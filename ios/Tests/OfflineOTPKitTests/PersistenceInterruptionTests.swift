@testable import OfflineOTP
import Foundation
import XCTest
@testable import OfflineOTPKit

final class PersistenceInterruptionTests: XCTestCase {
    private enum Failure: Error { case interrupted }
    private final class Store: AtomicByteStore {
        var bytes: Data?
        var failBefore = false
        var failAfter = false
        func exists() -> Bool { bytes != nil }
        func read() throws -> Data { guard let bytes else { throw Failure.interrupted }; return bytes }
        func writeAtomic(_ data: Data) throws {
            if failBefore { throw Failure.interrupted }
            bytes = data
            if failAfter { throw Failure.interrupted }
        }
        func delete() { bytes = nil }
    }

    func testFailedCreateLeavesNoVault() {
        let file = Store(); file.failBefore = true
        let vault = PasswordVault(documents: SharedEntryDocumentAdapter(), vaultFile: file, backupFile: Store(), protocolPolicy: SharedVaultProtocolAdapter(), persistence: SharedPersistenceAdapter())
        XCTAssertThrowsError(try vault.create(password: "original-password"))
        XCTAssertFalse(file.exists())
    }

    func testFailedRekeyKeepsTheOriginalVaultAndABackup() throws {
        let file = Store(), backup = Store()
        let vault = PasswordVault(documents: SharedEntryDocumentAdapter(), vaultFile: file, backupFile: backup, protocolPolicy: SharedVaultProtocolAdapter(), persistence: SharedPersistenceAdapter())
        try vault.create(password: "original-password")
        let prior = try file.read()
        file.failBefore = true
        XCTAssertThrowsError(try vault.changePassword(currentPassword: "original-password", newPassword: "replacement-password"))
        XCTAssertEqual(try file.read(), prior); XCTAssertEqual(try backup.read(), prior)
        XCTAssertNoThrow(try vault.open(password: "original-password"))
    }

    func testAcknowledgmentFailureAfterRekeyDoesNotOverwriteRecoverableCandidate() throws {
        let file = Store(), backup = Store()
        let vault = PasswordVault(documents: SharedEntryDocumentAdapter(), vaultFile: file, backupFile: backup, protocolPolicy: SharedVaultProtocolAdapter(), persistence: SharedPersistenceAdapter())
        try vault.create(password: "original-password")
        let prior = try file.read()
        file.failAfter = true
        XCTAssertThrowsError(try vault.changePassword(currentPassword: "original-password", newPassword: "replacement-password"))
        XCTAssertEqual(try backup.read(), prior)
        let recovered = PasswordVault(documents: SharedEntryDocumentAdapter(), vaultFile: file, backupFile: Store(), protocolPolicy: SharedVaultProtocolAdapter(), persistence: SharedPersistenceAdapter())
        XCTAssertNoThrow(try recovered.open(password: "replacement-password"))
    }
}
