import Foundation
import XCTest
import OfflineOTPKit
import OfflineOTPPresentation
@testable import OfflineOTP

final class SharedInterchangeAdapterTests: XCTestCase {
    private let policy = SharedInterchangeAdapter()

    func testSharedProvisioningRoundTripsTheNativeEntryWithoutLosingTagsOrCounter() throws {
        let source = "otpauth://hotp/Acme:alice%2Bwork?secret=JBSWY3DPEHPK3PXP&issuer=Acme&counter=42&tags=work&tags=mail"
        let parsed = try policy.otp(source)
        XCTAssertEqual(parsed.label, "alice+work"); XCTAssertEqual(parsed.counter, 42)
        let entry = try SharedInterchangeAdapter.entry(parsed, now: 0)
        let exported = try XCTUnwrap(policy.otpUri(entry))
        let reopened = try policy.otp(exported)
        XCTAssertEqual(reopened, parsed)
        XCTAssertFalse(exported.contains("alice+work"))
    }

    func testSharedCsvPreservesEveryColumnAndRejectsPartialOrAmbiguousRows() throws {
        let input = Data("name,url,username,password,note\r\nExample,example.invalid,alice,\"p,\"\"w\"\"\",\"café\nline\"\r\n".utf8)
        let table = try policy.csv(input, thunderbird: false)
        XCTAssertEqual(table.rows[0][3], "p,\"w\"")
        XCTAssertEqual(table.rows[0][4], "café\nline")
        let encoded = try policy.exportCsv(columns: table.columns, rows: table.rows)
        XCTAssertEqual(try policy.csv(encoded, thunderbird: false).rows, table.rows)
        XCTAssertThrowsError(try policy.csv(Data("name,url,username,password\nx,y,z".utf8), thunderbird: false))
        XCTAssertThrowsError(try policy.csv(Data([0xc3, 0x28]), thunderbird: false))
        XCTAssertNil(policy.browserDialect(["url", "URL", "username", "password"]))
        XCTAssertFalse(policy.browserCommonEdit(["url", "username", "password", "login_uri"]))
    }

    func testMaterialBridgeRejectsTrailingBytesAndMalformedSecretFraming() {
        let material = CredentialMaterialCodec()
        let bad = KotlinByteArray(size: 8)
        XCTAssertNil(material.passwordDecode(bytes: bad))
        XCTAssertNil(material.sshDecode(bytes: bad))
        XCTAssertFalse(material.validateEncoded(kind: "PASSWORD", base32: "AAAA"))
    }
}
