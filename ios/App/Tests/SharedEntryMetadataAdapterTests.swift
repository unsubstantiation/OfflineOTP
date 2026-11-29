import Foundation
import XCTest
import OfflineOTPKit
import OfflineOTPPresentation
@testable import OfflineOTP

final class SharedEntryMetadataAdapterTests: XCTestCase {
    private struct Corpus: Decodable { let cases: [Row] }
    private struct Row: Decodable { let name: String; let document: String }

    func testSharedKotlinMetadataRoundTripPreservesEveryOriginalField() throws {
        let fixture = try XCTUnwrap(Bundle(for: Self.self).url(forResource: "portable-entry-metadata", withExtension: "json"))
        let corpus = try JSONDecoder().decode(Corpus.self, from: Data(contentsOf: fixture))
        for row in corpus.cases {
            let entry = try XCTUnwrap(SharedEntryDocumentAdapter().decode(row.document).first)
            let model = EntryMetadata(issuer: entry.issuer, label: entry.label, hiddenLabel: entry.hiddenLabel,
                tags: entry.tags, lastUsed: entry.lastUsed, usedFrequency: entry.usedFrequency,
                detailsVisible: entry.detailsVisible)
            XCTAssertNil(model.validationError(), row.name)
            let patch = try JSONValue.decode(model.toJson())
            XCTAssertEqual(entry.lastUsed, patch.objectValue?["last_used"]?.intValue)
            XCTAssertEqual(entry.usedFrequency, patch.objectValue?["used_frequency"]?.intValue)
            let documents = SharedEntryDocumentAdapter()
            let restored = try XCTUnwrap(documents.decode(documents.encode([entry])).first)
            XCTAssertEqual(entry.fields, restored.fields, row.name)
            let reloaded = try XCTUnwrap(SharedEntryDocumentAdapter().decode(SharedEntryDocumentAdapter().encode([restored])).first)
            XCTAssertEqual(entry.fields, reloaded.fields, row.name)
        }
    }

    func testKotlinBoundsUseUtf16AndDoNotExposeMetadataInDescription() {
        let model = EntryMetadata(issuer: String(repeating: "😀", count: 513), label: "private-label",
            hiddenLabel: "private-hidden", tags: [], lastUsed: 0, usedFrequency: 0, detailsVisible: false)
        XCTAssertNotNil(model.validationError())
        XCTAssertFalse(model.description.contains("private-label"))
        XCTAssertFalse(model.description.contains("private-hidden"))
    }
    func testSharedReplacementKeepsOriginalOpaqueFieldsAndEditedKnownFields() throws {
        let originalText = """
        [{"type":"HOTP","label":"old","secret":"JBSWY3DPEHPK3PXP","counter":9007199254740993,"future":{"n":9007199254740995}}]
        """
        let replacementText = """
        [{"type":"TOTP","label":"edited","secret":"MZXW6YTBOI","future":"collision","new_field":[true,9007199254740997]}]
        """
        let documents = SharedEntryDocumentAdapter()
        let original = try XCTUnwrap(documents.decode(originalText).first)
        let replacement = try XCTUnwrap(documents.decode(replacementText).first)
        let actual = try SharedEntryMutationAdapter.replacing(original, with: replacement)
        let actualDocument = try documents.encode([actual])
        let parsed = try JSONValue.decode(actualDocument)
        let fields = try XCTUnwrap(parsed.arrayValue?.first?.objectValue)
        XCTAssertEqual("edited", fields["label"]?.stringValue)
        XCTAssertEqual("TOTP", fields["type"]?.stringValue)
        XCTAssertEqual("MZXW6YTBOI", fields["secret"]?.stringValue)
        XCTAssertNil(fields["counter"])
        XCTAssertEqual(9007199254740995, fields["future"]?.objectValue?["n"]?.intValue)
        XCTAssertEqual(9007199254740997, fields["new_field"]?.arrayValue?.last?.intValue)
        XCTAssertEqual("old", original.label)
    }



}
