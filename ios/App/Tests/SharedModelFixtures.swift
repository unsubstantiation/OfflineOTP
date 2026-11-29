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
