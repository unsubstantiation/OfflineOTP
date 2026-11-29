import Foundation
import XCTest
import OfflineOTPKit
import OfflineOTPPresentation
@testable import OfflineOTP

/// Executes the real Kotlin/Native projection with Foundation text comparison primitives.
/// The retained Swift projection is an oracle only, never a production fallback.
final class SharedEntryListAdapterTests: XCTestCase {
    private func entry(_ kind: String = "TOTP", label: String, tags: [String] = [], used: Int64 = 0) throws -> Entry {
        var fields: [String: JSONValue] = [
            "type": .string(kind), "label": .string(label), "issuer": .string("Issuer"),
            "secret": .string(kind == "NOTE" ? Base32.encode(Array("note".utf8)) : "JBSWY3DPEHPK3PXP"), "tags": .array(tags.map { .string($0) }),
            "last_used": .int(used)
        ]
        if kind == "HOTP" { fields["counter"] = .int(1) }
        return try fixtureEntry(.object(fields))
    }
    func testNativeProjectionMatchesLegacyOrderingSearchAndTagSemantics() throws {
        let rows = try [
            entry(label: "Ápple", tags: ["é", "e\u{301}", "a", "a"], used: Int64.min),
            entry("HOTP", label: "apple", tags: ["e\u{301}"], used: Int64.max),
            entry(label: "Ａpple", used: Int64.max),
            entry("NOTE", label: "note", tags: ["note"]),
            entry(label: "İstanbul", tags: ["b"])
        ]
        let categories: [EntryCategory?] = [nil, .otp, .notes]
        for sort in SortMode.allCases {
            for category in categories {
                for text in ["", "APPLE", "i", "note"] {
                    for mode in [TagFunctionality.or, .and, .single] {
                        let query = EntryListQuery(category: category, text: text, selectedTags: ["é", "a"],
                                                   includeUntagged: true, tagFunctionality: mode, sortMode: sort)
                        XCTAssertEqual(EntryListProjection.visibleIndices(rows, query: query),
                                       SharedEntryListAdapter.visibleIndices(rows, query: query))
                        XCTAssertEqual(query.canReorder, SharedEntryListAdapter.canReorder(query))
                    }
                }
            }
        }
        XCTAssertEqual(EntryTagFilter.sortedNames(rows.flatMap { $0.tags }), SharedEntryListAdapter.allTags(rows))
        XCTAssertEqual(["é": 2, "a": 1, "b": 1], SharedEntryListAdapter.tagCounts(rows, category: .otp))
        XCTAssertEqual(4, SharedEntryListAdapter.count(rows, category: .otp))
        XCTAssertEqual(EntryCategory.otp, SharedEntryListAdapter.category(rows[0]))
    }
    func testSharedReorderPreservesInterleavedCategorySlotsAndRejectsFilteredMoves() throws {
        let rows = try [entry(label: "a"), entry("NOTE", label: "note"),
                        entry(label: "b"), entry("HOTP", label: "c")]
        XCTAssertEqual([2, 1, 3, 0], SharedEntryListAdapter.reorderedIndices(rows,
            query: EntryListQuery(category: .otp), origin: 0, destination: 2))
        XCTAssertEqual([3, 1, 0, 2], SharedEntryListAdapter.reorderedIndices(rows,
            query: EntryListQuery(category: .otp), origin: 2, destination: 0))
        XCTAssertNil(SharedEntryListAdapter.reorderedIndices(rows,
            query: EntryListQuery(category: .otp, text: "a"), origin: 0, destination: 1))
        XCTAssertNil(SharedEntryListAdapter.reorderedIndices(rows,
            query: EntryListQuery(category: .otp), origin: Int.max, destination: 0))
    }

}
