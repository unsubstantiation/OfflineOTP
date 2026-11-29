import XCTest
import OfflineOTPPresentation
@testable import OfflineOTP

/// Compile against the real generated Kotlin framework, not Swift stand-ins.
final class SharedSwiftExportTests: XCTestCase {
    func testExpiredClipboardValueIsRejectedWithoutWritingPasteboard() {
        XCTAssertFalse(IosClipboard.shared.writeCodeUntil(code: "expired", expiresAtEpochSeconds: 0))
    }

    func testUserLockInvalidatesPriorGeneration() {
        let authority = SessionAuthority()
        let ticket = authority.beginUnlock()
        XCTAssertNil(authority.activate(expected: ticket, keyChanged: false))
        let unlocked = authority.generation
        XCTAssertEqual(unlocked + 1, authority.lockByUser())
        XCTAssertFalse(authority.isUnlocked(expected: unlocked))
    }
}
