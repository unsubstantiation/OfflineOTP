import XCTest
@testable import OfflineOTPKit

final class InputPolicyTests: XCTestCase {
    func testTextBoundsCountUtf16UnitsLikeKotlin() throws {
        try InputPolicy.validateText(String(repeating: "🔐", count: 512), limit: 1024)
        XCTAssertThrowsError(try InputPolicy.validateText(String(repeating: "🔐", count: 513), limit: 1024)) { error in
            XCTAssertEqual(error as? InputPolicyError, .textTooLong)
        }
    }
}
