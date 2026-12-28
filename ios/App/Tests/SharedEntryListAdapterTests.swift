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
        let ids = rows.indices.map { Int64($0) }
        let categories: [EntryCategory?] = [nil, .otp, .notes]
        for category in categories {
            for text in ["", " \t\n", "APPLE", "i", "note"] {
                let query = EntryListQuery(category: category, text: text)
                XCTAssertEqual(EntryListProjection.visibleIndices(rows, query: query),
                               SharedEntryListAdapter.visibleIndices(rows, query: query))
                // The Swift vocabulary is an oracle; production asks Kotlin, and the two must agree.
                XCTAssertEqual(query.canReorderOracle, SharedEntryListAdapter.canMove(
                    rows, ids: ids, displayed: SharedEntryListAdapter.visibleIndices(rows, query: query),
                    query: query))
            }
        }
        XCTAssertEqual(4, SharedEntryListAdapter.count(rows, category: .otp))
        XCTAssertEqual(EntryCategory.otp, SharedEntryListAdapter.category(rows[0]))
    }
    func testWhitespaceOnlySearchIsInactiveAndStillAllowsManualReordering() throws {
        let rows = try [entry(label: "alice"), entry(label: "bob")]
        let query = EntryListQuery(category: .otp, text: " \t\n")
        XCTAssertEqual([0, 1], SharedEntryListAdapter.visibleIndices(rows, query: query))
        XCTAssertTrue(query.canReorderOracle)
        XCTAssertTrue(SharedEntryListAdapter.canMove(rows, ids: [0, 1], displayed: [0, 1], query: query))
    }

    /// The move answer is `EntryMovePolicy`'s, on a vault whose tabs interleave: the two positions
    /// it hands back are vault positions, so applying them keeps every other tab's rows in place.
    /// Nothing here is a Swift implementation of the rule; this test reads the answer Kotlin gives.
    func testSharedMoveAnswerSwapsTheStoredPositionsOfTheDisplayedNeighbours() throws {
        let rows = try [entry(label: "a"), entry("NOTE", label: "note"),
                        entry(label: "b"), entry("HOTP", label: "c")]
        let ids = rows.indices.map { Int64($0) }
        let otp = EntryListQuery(category: .otp)
        XCTAssertEqual([0, 2, 3], SharedEntryListAdapter.visibleIndices(rows, query: otp))
        XCTAssertTrue(SharedEntryListAdapter.canMove(rows, ids: ids, displayed: [0, 2, 3], query: otp))

        // "a" pressed down: the neighbour on screen is "b", which sits two vault positions along.
        let down = SharedEntryListAdapter.moveAnswer(rows, ids: ids, displayed: [0, 2, 3], query: otp,
                                                     pressed: 0, direction: 1)
        XCTAssertTrue(down.moved)
        XCTAssertEqual([0, 2], [Int(down.fromSource), Int(down.toSource)])

        // "c" pressed up: the same rule, in the other direction.
        let up = SharedEntryListAdapter.moveAnswer(rows, ids: ids, displayed: [0, 2, 3], query: otp,
                                                   pressed: 3, direction: -1)
        XCTAssertTrue(up.moved)
        XCTAssertEqual([3, 2], [Int(up.fromSource), Int(up.toSource)])

        // A search narrows the list, so the shared rule refuses and the store keeps its order.
        let filtered = EntryListQuery(category: .otp, text: "a")
        XCTAssertFalse(SharedEntryListAdapter.canMove(rows, ids: ids,
            displayed: SharedEntryListAdapter.visibleIndices(rows, query: filtered), query: filtered))
        XCTAssertFalse(SharedEntryListAdapter.moveAnswer(rows, ids: ids,
            displayed: SharedEntryListAdapter.visibleIndices(rows, query: filtered), query: filtered,
            pressed: 0, direction: 1).moved)

        // A destination that is not one step away is not a move this rule makes.
        XCTAssertFalse(SharedEntryListAdapter.moveAnswer(rows, ids: ids, displayed: [0, 2, 3], query: otp,
                                                        pressed: 0, direction: 5).moved)
        XCTAssertFalse(SharedEntryListAdapter.moveAnswer(rows, ids: ids, displayed: [0, 2, 3], query: otp,
                                                        pressed: 0, direction: -1).moved)
    }
}
