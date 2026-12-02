@testable import OfflineOTP
import Foundation
import XCTest
@testable import OfflineOTPKit

final class FullBackupRestoreContractTests: XCTestCase {
    private struct Corpus: Decodable { let vectors: [Vector] }
    private struct Vector: Decodable {
        let format: String
        let variant: String
        let password: String
        let dataHex: String
        let plaintext: String
    }
    private func bytes(_ hex: String) -> Data {
        let chars = Array(hex)
        return Data(stride(from: 0, to: chars.count, by: 2).map {
            UInt8(String(chars[$0...($0 + 1)]), radix: 16)!
        })
    }

    func testIndependentAndOtpVectorsAndExplicitSelection() throws {
        let corpus = try JSONDecoder().decode(Corpus.self,
            from: GoldenCorpus.golden("full-backup-restore.json"))
        for row in corpus.vectors {
            let data = bytes(row.dataHex)
            let text = try EncryptedBackup.openSelected(crypto: SharedVaultCrypto.make(), documents: SharedEntryDocumentAdapter(), password: row.password, data: data,
                format: row.format, andOtpVariant: row.variant, protocolPolicy: SharedVaultProtocolAdapter())
            XCTAssertEqual(text, row.plaintext)
            let entries = try SharedEntryDocumentAdapter().decode(text)
            XCTAssertEqual(entries.count, 2)
            XCTAssertEqual(entries[1].counter, 9)
            XCTAssertThrowsError(try EncryptedBackup.openSelected(crypto: SharedVaultCrypto.make(), documents: SharedEntryDocumentAdapter(), password: row.password,
                data: data, format: "vault-copy", protocolPolicy: SharedVaultProtocolAdapter()))
            if row.variant != "plain" {
                XCTAssertThrowsError(try EncryptedBackup.openSelected(crypto: SharedVaultCrypto.make(), documents: SharedEntryDocumentAdapter(), password: "wrong", data: data,
                    format: row.format, andOtpVariant: row.variant, protocolPolicy: SharedVaultProtocolAdapter()))
                var tampered = data
                tampered[tampered.count - 1] ^= 1
                XCTAssertThrowsError(try EncryptedBackup.openSelected(crypto: SharedVaultCrypto.make(), documents: SharedEntryDocumentAdapter(), password: row.password,
                    data: tampered, format: row.format, andOtpVariant: row.variant, protocolPolicy: SharedVaultProtocolAdapter()))
            }
        }
    }

    func testInvalidPlaintextAndUnknownSelectionAreRejected() throws {
        for text in ["[{},{}]", "[] trailing"] {
            XCTAssertThrowsError(try EncryptedBackup.openSelected(crypto: SharedVaultCrypto.make(), documents: SharedEntryDocumentAdapter(), password: "",
                data: Data(text.utf8), format: "andotp", andOtpVariant: "plain", protocolPolicy: SharedVaultProtocolAdapter()))
        }
        XCTAssertThrowsError(try EncryptedBackup.openSelected(crypto: SharedVaultCrypto.make(), documents: SharedEntryDocumentAdapter(), password: "",
            data: Data([0xc0, 0xaf]), format: "andotp", andOtpVariant: "plain", protocolPolicy: SharedVaultProtocolAdapter()))
        XCTAssertThrowsError(try EncryptedBackup.openSelected(crypto: SharedVaultCrypto.make(), documents: SharedEntryDocumentAdapter(), password: "",
            data: Data("[]".utf8), format: "unknown", protocolPolicy: SharedVaultProtocolAdapter()))
        XCTAssertEqual(try EncryptedBackup.openSelected(crypto: SharedVaultCrypto.make(), documents: SharedEntryDocumentAdapter(), password: "", data: Data("[]".utf8),
            format: "andotp", andOtpVariant: "plain", protocolPolicy: SharedVaultProtocolAdapter()), "[]")
    }
}
