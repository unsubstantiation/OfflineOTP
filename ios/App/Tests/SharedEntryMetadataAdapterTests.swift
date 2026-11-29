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
            let entry = try XCTUnwrap(VaultDocument.decode(row.document).first)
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
            let reloaded = try XCTUnwrap(VaultDocument.decode(VaultDocument.encode([restored])).first)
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
    func testSharedRecordPatchesMatchLegacyMutationsAcrossAllFixtureKinds() throws {
        let fixture = try XCTUnwrap(Bundle(for: Self.self).url(forResource: "portable-entry-metadata", withExtension: "json"))
        let corpus = try JSONDecoder().decode(Corpus.self, from: Data(contentsOf: fixture))
        for row in corpus.cases {
            let entry = try XCTUnwrap(VaultDocument.decode(row.document).first)
            let tags = [" a ", "é", "e\u{301}", "a", "a"]
            var expected = entry
            expected.setTags(tags)
            var actual = try SharedEntryMutationAdapter.setTags(entry, tags: tags)
            XCTAssertEqual(expected.fields, actual.fields, row.name)
            expected.setThumbnail("")
            actual = try SharedEntryMutationAdapter.setThumbnail(actual, name: "")
            XCTAssertEqual(expected.fields, actual.fields, row.name)
            for visible in [true, false] {
                expected.setDetailsVisible(visible)
                actual = try SharedEntryMutationAdapter.setDetailsVisible(actual, visible: visible)
                XCTAssertEqual(expected.fields, actual.fields, row.name)
            }
            XCTAssertThrowsError(try SharedEntryMutationAdapter.setThumbnail(entry, name: "not-an-artwork-name"))
            XCTAssertThrowsError(try SharedEntryMutationAdapter.setTags(entry, tags: Array(repeating: "a", count: 33)))
        }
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

    func testSharedEmailFactoryMatchesLegacyFixtureAssembly() throws {
        struct EmailCorpus: Decodable { let valid: [EmailRow] }
        struct EmailRow: Decodable { let kind: String; let document: String }
        let fixture = try XCTUnwrap(Bundle(for: Self.self).url(forResource: "portable-entry-documents", withExtension: "json"))
        let corpus = try JSONDecoder().decode(EmailCorpus.self, from: Data(contentsOf: fixture))
        var tested = 0
        for row in corpus.valid {
            let original = try XCTUnwrap(VaultDocument.decode(row.document).first)
            guard original.kind == .email else { continue }
            let account = try original.emailAccount()
            let expected = try Entry.email(account: account, tags: [" work ", "work"], now: 9007199254740997)
            let actual = try SharedEntryDraftAdapter.email(account: account, tags: [" work ", "work"], now: 9007199254740997)
            var expectedFields = expected.fields
            var actualFields = actual.fields
            expectedFields.removeValue(forKey: "secret")
            actualFields.removeValue(forKey: "secret")
            XCTAssertEqual(expectedFields, actualFields, row.kind)
            XCTAssertEqual(try expected.emailAccount(), try actual.emailAccount(), row.kind)
            tested += 1
        }
        XCTAssertGreaterThan(tested, 0)
    }

}
