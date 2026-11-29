import XCTest
import OfflineOTPKit
@testable import OfflineOTP

/// Real framework parity tests; Linux source guards do not establish their execution.
final class SharedPasswordEntryAdapterTests: XCTestCase {
    func testCreateMatchesLegacyColumnFramingAndDisplayFields() throws {
        let expected = try PasswordCsvExport.create(issuer: " Site ", url: " example.test/path ",
            username: " alice ", password: "secret", note: "note", tags: [" work ", "work"], now: 9007199254740997)
        let actual = try SharedPasswordEntryAdapter.create(issuer: " Site ", url: " example.test/path ",
            username: " alice ", password: "secret", note: "note", tags: [" work ", "work"], now: 9007199254740997)
        XCTAssertEqual(expected.fields, actual.fields)
        XCTAssertThrowsError(try SharedPasswordEntryAdapter.create(password: "", now: 0))
        XCTAssertThrowsError(try SharedPasswordEntryAdapter.create(password: "secret", now: 0))
    }

    func testCommonEditorPreservesBlankPasswordAndExtraColumnPositions() throws {
        let source = try PasswordCsvExport.create(issuer: "Site", url: "old-url", username: "alice",
            password: "secret", note: "note", now: 9007199254740997)
        var expected = try PasswordCsvExport.withEditedFields(source, url: "new-url", username: "bob")
        expected.setTags(["work", "work"])
        expected.setThumbnail(source.thumbnail)
        let actual = try SharedPasswordEntryAdapter.edit(source, draft: ["url": "new-url", "username": "bob", "password": ""],
            tags: ["work", "work"], thumbnail: "")
        XCTAssertEqual(expected.fields, actual.fields)
    }
    func testBrowserExportMatchesLegacyCsvBytes() throws {
        let source = try PasswordCsvExport.create(issuer: "Site", url: "example.test/path", username: "alice",
            password: "p,\"word", note: "line1\nline2", now: 1)
        for dialect in PasswordCsvExport.Dialect.allCases {
            XCTAssertEqual(try PasswordCsvExport.exportCsv(entries: [source], dialect: dialect),
                try SharedPasswordEntryAdapter.exportCsv(entries: [source], dialect: dialect))
        }
    }

    func testImportMatchesLegacyAssemblyForBrowserAndArchive() throws {
        let data = Data("name,url,username,password,note,future\nSite,example.test,alice,secret,note,9007199254740995\n".utf8)
        let expected = try PasswordImport.entries(filename: "passwords.csv", data: data, mode: .individual)
        let actual = try SharedPasswordEntryAdapter.importFile(filename: "passwords.csv", data: data, mode: .individual, now: 42)
        XCTAssertEqual(expected.count, actual.count)
        for (legacy, shared) in zip(expected, actual) {
            var expectedFields = legacy.fields
            expectedFields["last_used"] = .int(42)
            XCTAssertEqual(expectedFields, shared.fields)
        }
        let raw = Data([0, 1, 255, 10, 13])
        let archived = try SharedPasswordEntryAdapter.importFile(filename: " raw.bin ", data: raw, mode: .archive, now: 42)
        let legacyArchive = try Entry.passwordArchive(filename: " raw.bin ", data: raw, now: 42)
        XCTAssertEqual(legacyArchive.fields, archived.first?.fields)
        XCTAssertThrowsError(try SharedPasswordEntryAdapter.importFile(filename: "empty", data: Data(), mode: .archive))
    }

}
