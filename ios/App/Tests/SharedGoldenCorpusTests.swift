import CryptoKit
import Foundation
import XCTest
@testable import OfflineOTP

/// App-hosted tests must read bundled copies of the canonical, test-only fixture bytes.
final class SharedGoldenCorpusTests: XCTestCase {
    func testBundledGoldenFilesMatchTheirManifest() throws {
        let manifest = try GoldenCorpus.goldenText("MANIFEST.sha256")
        let rows = manifest.split(whereSeparator: \.isNewline)
        XCTAssertFalse(rows.isEmpty)
        for row in rows {
            let parts = String(row).components(separatedBy: "  ")
            XCTAssertEqual(parts.count, 2, "invalid manifest row")
            guard parts.count == 2 else { continue }
            let bytes = try GoldenCorpus.golden(parts[1])
            let digest = SHA256.hash(data: bytes).map { String(format: "%02x", $0) }.joined()
            XCTAssertEqual(digest, parts[0], "fixture drift: \(parts[1])")
        }
    }

    func testPackageFixtureIsBundledAndMissingFilesFail() throws {
        let data = try GoldenCorpus.fixture("token-vectors.json")
        XCTAssertNoThrow(try JSONSerialization.jsonObject(with: data))
        XCTAssertThrowsError(try GoldenCorpus.golden("does-not-exist.json"))
    }
}
