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

    func testLocalizedVaultWordingCrossesTheGeneratedFrameworkBoundary() {
        let words = VaultWordingResolver.shared.of(locale: "de-DE")
        XCTAssertEqual(words.surface.operations.save, "Speichern")
        XCTAssertEqual(words.surface.card.counter, "Zähler")
        let controller = words.assignController(to: PortableVaultController())
        XCTAssertEqual(controller.surfaceStrings.operations.save, "Speichern")
        let fallback = VaultWordingResolver.shared.of(locale: "zz")
        XCTAssertEqual(fallback.surface.operations.save, "Save")
    }

}
