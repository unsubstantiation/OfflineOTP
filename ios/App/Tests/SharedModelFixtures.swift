import Foundation
import XCTest
import OfflineOTPKit
import OfflineOTPPresentation
@testable import OfflineOTP

// Fixture construction only, always through the production Kotlin validator. Not a native oracle.
func fixtureEntry(_ value: JSONValue) throws -> Entry {
    try XCTUnwrap(SharedEntryDocumentAdapter().decode(JSONValue.array([value]).compact()).first)
}
func fixturePatch(_ source: Entry, _ name: String, _ value: JSONValue) throws -> Entry {
    let snapshot = try XCTUnwrap(EntryModelCodec().replacingField(record: source.compact(), name: name, valueJson: value.compact()))
    return try XCTUnwrap(SharedEntryDocumentAdapter().decode("[" + snapshot.recordJson + "]").first)
}

// Framed kinds must contain valid material: base32("material") is not a password or email.
// Use the same independently generated, bundled corpus as the document-adapter tests.
private final class SharedModelFixtureResources: NSObject {}
private struct SharedModelFixtureCorpus: Decodable {
    struct Record: Decodable {
        let kind: String
        let document: String
    }
    let valid: [Record]
}

func fixtureEntry(kind: EntryKind) throws -> Entry {
    let bundle = Bundle(for: SharedModelFixtureResources.self)
    let url = try XCTUnwrap(bundle.url(forResource: "portable-entry-documents", withExtension: "json"))
    let corpus = try JSONDecoder().decode(SharedModelFixtureCorpus.self, from: Data(contentsOf: url))
    let record = try XCTUnwrap(corpus.valid.first { $0.kind == kind.rawValue })
    let entries = try SharedEntryDocumentAdapter().decode(record.document)
    XCTAssertEqual(entries.count, 1, kind.rawValue)
    let entry = try XCTUnwrap(entries.first)
    XCTAssertEqual(entry.kind, kind)
    return entry
}
