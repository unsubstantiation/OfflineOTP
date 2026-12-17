import Foundation
import XCTest
@testable import OfflineOTP
@testable import OfflineOTPKit

final class PropertyListSettingsAtomicTests: XCTestCase {
    func testMergePreservesUnmentionedAndVaultKeysAndReopens() throws {
        let directory = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
        defer { try? FileManager.default.removeItem(at: directory) }
        let url = directory.appendingPathComponent("settings.plist")
        let settings = PropertyListSettings(url: url)
        settings.setString("auth_salt", "synthetic-vault-material")
        settings.setString("future_key", "keep")
        try settings.mergeAtomic(["ui_card_layout": "full", "ui_inactivity_lock_seconds": 45])
        let reopened = PropertyListSettings(url: url)
        XCTAssertEqual("synthetic-vault-material", reopened.string("auth_salt"))
        XCTAssertEqual("keep", reopened.string("future_key"))
        XCTAssertEqual("full", reopened.string("ui_card_layout"))
        XCTAssertEqual(45, reopened.integer("ui_inactivity_lock_seconds"))
    }
    func testFailedWritePreservesCacheAndRequiresReopenBeforeRetry() throws {
        let directory = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
        defer { try? FileManager.default.removeItem(at: directory) }
        let blocker = directory.appendingPathComponent("parent")
        try FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
        let settings = PropertyListSettings(url: blocker.appendingPathComponent("settings.plist"))
        try Data([1]).write(to: blocker)
        XCTAssertThrowsError(try settings.mergeAtomic(["ui_card_layout": "full"]))
        XCTAssertTrue(settings.keys().isEmpty)
        try FileManager.default.removeItem(at: blocker)
        XCTAssertThrowsError(try settings.mergeAtomic(["ui_card_layout": "full"]))
        let recovered = PropertyListSettings(url: blocker.appendingPathComponent("settings.plist"))
        try recovered.mergeAtomic(["ui_card_layout": "full"])
        XCTAssertEqual("full", recovered.string("ui_card_layout"))
        XCTAssertEqual("full", PropertyListSettings(url: blocker.appendingPathComponent("settings.plist")).string("ui_card_layout"))
    }
}
