@testable import OfflineOTP
import Foundation
import XCTest
@testable import OfflineOTPKit

final class FullBackupRestoreContractTests: XCTestCase {
    private struct Corpus: Decodable { let vectors: [Vector]; let retired: [Retired] }
    private struct Vector: Decodable {
        let format: String
        let password: String
        let dataHex: String
        let plaintext: String
    }
    private struct Retired: Decodable {
        let password: String
        let dataHex: String
    }
    private func bytes(_ hex: String) -> Data {
        let chars = Array(hex)
        return Data(stride(from: 0, to: chars.count, by: 2).map {
            UInt8(String(chars[$0...($0 + 1)]), radix: 16)!
        })
    }

    func testIndependentAndOtpVectorAndExplicitSelection() throws {
        let corpus = try JSONDecoder().decode(Corpus.self,
            from: GoldenCorpus.golden("full-backup-restore.json"))
        for row in corpus.vectors {
            let data = bytes(row.dataHex)
            let text = try SharedBackupDocumentOpen.openSelected(password: row.password, data: data, format: row.format, documents: SharedEntryDocumentAdapter())
            XCTAssertEqual(text, row.plaintext)
            let entries = try SharedEntryDocumentAdapter().decode(text)
            XCTAssertEqual(entries.count, 2)
            XCTAssertEqual(entries[1].counter, 9)
            XCTAssertThrowsError(try SharedBackupDocumentOpen.openSelected(password: row.password, data: data, format: "vault-copy", documents: SharedEntryDocumentAdapter()))
            XCTAssertThrowsError(try SharedBackupDocumentOpen.openSelected(password: "wrong", data: data, format: row.format, documents: SharedEntryDocumentAdapter()))
            var tampered = data
            tampered[tampered.count - 1] ^= 1
            XCTAssertThrowsError(try SharedBackupDocumentOpen.openSelected(password: row.password, data: tampered, format: row.format, documents: SharedEntryDocumentAdapter()))
        }
    }

    func testRetiredAndOtpShapesAreRefusedByEveryEntryPoint() throws {
        let corpus = try JSONDecoder().decode(Corpus.self,
            from: GoldenCorpus.golden("full-backup-restore.json"))
        XCTAssertGreaterThanOrEqual(corpus.retired.count, 2)
        for row in corpus.retired {
            let data = bytes(row.dataHex)
            XCTAssertThrowsError(try SharedBackupDocumentOpen.openSelected(password: row.password, data: data, format: "andotp", documents: SharedEntryDocumentAdapter()))
            XCTAssertThrowsError(try SharedBackupDocumentOpen.open(password: row.password, data: data))
        }
    }

    func testInvalidPlaintextAndUnknownSelectionAreRejected() throws {
        for text in ["[{},{}]", "[] trailing", "[]"] {
            XCTAssertThrowsError(try SharedBackupDocumentOpen.openSelected(password: "", data: Data(text.utf8), format: "andotp", documents: SharedEntryDocumentAdapter()))
            XCTAssertThrowsError(try SharedBackupDocumentOpen.open(password: "", data: Data(text.utf8)))
        }
        XCTAssertThrowsError(try SharedBackupDocumentOpen.openSelected(password: "", data: Data([0xc0, 0xaf]), format: "andotp", documents: SharedEntryDocumentAdapter()))
        XCTAssertThrowsError(try SharedBackupDocumentOpen.openSelected(password: "", data: Data("[]".utf8), format: "unknown", documents: SharedEntryDocumentAdapter()))
    }
}
