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
            let text = try EncryptedBackup.openSelected(crypto: SharedVaultCrypto.make(), documents: SharedEntryDocumentAdapter(), password: row.password, data: data,
                format: row.format, protocolPolicy: SharedVaultProtocolAdapter())
            XCTAssertEqual(text, row.plaintext)
            let entries = try SharedEntryDocumentAdapter().decode(text)
            XCTAssertEqual(entries.count, 2)
            XCTAssertEqual(entries[1].counter, 9)
            XCTAssertThrowsError(try EncryptedBackup.openSelected(crypto: SharedVaultCrypto.make(), documents: SharedEntryDocumentAdapter(), password: row.password,
                data: data, format: "vault-copy", protocolPolicy: SharedVaultProtocolAdapter()))
            XCTAssertThrowsError(try EncryptedBackup.openSelected(crypto: SharedVaultCrypto.make(), documents: SharedEntryDocumentAdapter(), password: "wrong", data: data,
                format: row.format, protocolPolicy: SharedVaultProtocolAdapter()))
            var tampered = data
            tampered[tampered.count - 1] ^= 1
            XCTAssertThrowsError(try EncryptedBackup.openSelected(crypto: SharedVaultCrypto.make(), documents: SharedEntryDocumentAdapter(), password: row.password,
                data: tampered, format: row.format, protocolPolicy: SharedVaultProtocolAdapter()))
        }
    }

    func testRetiredAndOtpShapesAreRefusedByEveryEntryPoint() throws {
        let corpus = try JSONDecoder().decode(Corpus.self,
            from: GoldenCorpus.golden("full-backup-restore.json"))
        XCTAssertGreaterThanOrEqual(corpus.retired.count, 2)
        for row in corpus.retired {
            let data = bytes(row.dataHex)
            XCTAssertThrowsError(try EncryptedBackup.openSelected(crypto: SharedVaultCrypto.make(), documents: SharedEntryDocumentAdapter(), password: row.password,
                data: data, format: "andotp", protocolPolicy: SharedVaultProtocolAdapter()))
            XCTAssertThrowsError(try EncryptedBackup.open(crypto: SharedVaultCrypto.make(), documents: SharedEntryDocumentAdapter(), password: row.password,
                data: data, protocolPolicy: SharedVaultProtocolAdapter()))
        }
    }

    func testInvalidPlaintextAndUnknownSelectionAreRejected() throws {
        for text in ["[{},{}]", "[] trailing", "[]"] {
            XCTAssertThrowsError(try EncryptedBackup.openSelected(crypto: SharedVaultCrypto.make(), documents: SharedEntryDocumentAdapter(), password: "",
                data: Data(text.utf8), format: "andotp", protocolPolicy: SharedVaultProtocolAdapter()))
            XCTAssertThrowsError(try EncryptedBackup.open(crypto: SharedVaultCrypto.make(), documents: SharedEntryDocumentAdapter(), password: "",
                data: Data(text.utf8), protocolPolicy: SharedVaultProtocolAdapter()))
        }
        XCTAssertThrowsError(try EncryptedBackup.openSelected(crypto: SharedVaultCrypto.make(), documents: SharedEntryDocumentAdapter(), password: "",
            data: Data([0xc0, 0xaf]), format: "andotp", protocolPolicy: SharedVaultProtocolAdapter()))
        XCTAssertThrowsError(try EncryptedBackup.openSelected(crypto: SharedVaultCrypto.make(), documents: SharedEntryDocumentAdapter(), password: "",
            data: Data("[]".utf8), format: "unknown", protocolPolicy: SharedVaultProtocolAdapter()))
    }
}
