import Foundation
import XCTest
import OfflineOTPKit
import OfflineOTPPresentation
@testable import OfflineOTP

/// Executes the real Kotlin/Native projection with Foundation text comparison primitives.
/// The retained Swift projection is an oracle only, never a production fallback.
final class SharedEntryListAdapterTests: XCTestCase {
    private func entry(_ kind: String = "TOTP", label: String, used: Int64 = 0) throws -> Entry {
        var fields: [String: JSONValue] = [
            "type": .string(kind), "label": .string(label), "issuer": .string("Issuer"),
            // RFC 4648 Base32 of "note": the NOTE secret fixture, spelled out now that the
            // shared Kotlin codec owns the encoding and no Swift Base32 implementation remains.
            "secret": .string(kind == "NOTE" ? "NZXXIZI=" : "JBSWY3DPEHPK3PXP"),
            "last_used": .int(used)
        ]
        if kind == "HOTP" { fields["counter"] = .int(1) }
        return try fixtureEntry(.object(fields))
    }
    func testNativeProjectionMatchesOrderingSearchAndCategorySemantics() throws {
        let rows = try [
            entry(label: "Ápple", used: Int64.min),
            entry("HOTP", label: "apple", used: Int64.max),
            entry(label: "Ａpple", used: Int64.max),
            entry("NOTE", label: "note"),
            entry(label: "İstanbul")
        ]
        let categories: [EntryCategory?] = [nil, .otp, .notes]
        for category in categories {
            for text in ["", " \t\n", "APPLE", "i", "note"] {
                let query = EntryListQuery(category: category, text: text)
                XCTAssertEqual(EntryListProjection.visibleIndices(rows, query: query),
                               SharedEntryListAdapter.visibleIndices(rows, query: query))
                XCTAssertEqual(query.canReorder, SharedEntryListAdapter.canReorder(query))
            }
        }
        XCTAssertEqual(4, SharedEntryListAdapter.count(rows, category: .otp))
        XCTAssertEqual(EntryCategory.otp, SharedEntryListAdapter.category(rows[0]))
    }
    func testWhitespaceOnlySearchIsInactiveAndStillAllowsManualReordering() throws {
        let rows = try [entry(label: "alice"), entry(label: "bob")]
        let query = EntryListQuery(category: .otp, text: " \t\n")
        XCTAssertEqual([0, 1], SharedEntryListAdapter.visibleIndices(rows, query: query))
        XCTAssertTrue(query.canReorder)
        XCTAssertTrue(SharedEntryListAdapter.canReorder(query))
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
