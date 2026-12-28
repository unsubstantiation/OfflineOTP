import Foundation
import OfflineOTPKit
import OfflineOTPPresentation

/// Only Foundation text primitives remain native; Kotlin owns filtering, counts and ordering.
/// The list no longer sorts — the user moves rows by hand — so the only rule left here is search:
/// a case-blind substring test, the same one the phone and the desktop apply.
private final class FoundationEntryText: NSObject, EntryTextPolicy {
    func contains(haystack: String, needle: String) -> Bool {
        haystack.range(of: needle, options: [.caseInsensitive], range: nil, locale: nil) != nil
    }
}

/// Temporary metadata conversion. No seed/private-key bytes cross the list projection boundary.
///
/// Every list rule is Kotlin's: `EntryListPolicy` decides which rows a tab shows, and the manual
/// move is `EntryMovePolicy` — the same object the desktop and the Android controller run. Nothing
/// here decides whether a row may move, which row a press names or what a refusal is; this adapter
/// only hands the shared rule the ids and kinds the vault already has.
enum SharedEntryListAdapter {
    private static var policy: EntryListPolicy { EntryListPolicy(text: FoundationEntryText()) }
    private static func rows(_ entries: [Entry]) -> [EntryListRow] {
        entries.map { entry in
            EntryListRow(kind: entry.kind?.rawValue ?? "", metadata: EntryMetadata(
                issuer: entry.issuer, label: entry.label, hiddenLabel: entry.hiddenLabel,
                lastUsed: entry.lastUsed, usedFrequency: entry.usedFrequency, detailsVisible: entry.detailsVisible))
        }
    }
    private static func selection(_ query: EntryListQuery) -> EntryListSelection {
        EntryListSelection(category: query.category?.rawValue, text: query.text,
            includes: query.includes.map { $0.rawValue })
    }
    static func visibleIndices(_ entries: [Entry], query: EntryListQuery) -> [Int] {
        policy.visibleIndices(rows: rows(entries), selection: selection(query)).map { Int($0.intValue) }
    }
    static func category(_ entry: Entry) -> EntryCategory {
        EntryCategory(rawValue: policy.category(kind: entry.kind?.rawValue ?? "")) ?? .otp
    }
    static func count(_ entries: [Entry], category: EntryCategory) -> Int {
        Int(policy.count(rows: rows(entries), category: category.rawValue))
    }

    /// The rows a move may touch: identity plus kind, which is all the shared rule reads.
    private static func moveRows(_ entries: [Entry], ids: [Int64]) -> [EntryMoveRow] {
        zip(ids, entries).map { (id, entry) in EntryMoveRow(id: id, kind: entry.kind?.rawValue ?? "") }
    }
    private static func moveIds(_ ids: [Int64], displayed: [Int]) -> [KotlinLong] {
        displayed.compactMap { ids.indices.contains($0) ? KotlinLong(longLong: ids[$0]) : nil }
    }

    /// Whether the arrows may be offered at all. This is `EntryMovePolicy.canMove`, so the row that
    /// is shown as movable is exactly the row the press would move.
    static func canMove(_ entries: [Entry], ids: [Int64], displayed: [Int], query: EntryListQuery) -> Bool {
        EntryMovePolicy.shared.canMove(stored: moveRows(entries, ids: ids), displayed: moveIds(ids, displayed: displayed),
                                       selection: selection(query))
    }

    /// The move itself, decided by `EntryMovePolicy`: `moved` plus the two vault positions to swap,
    /// or `moved == false` when the shared rule refuses the press. A host that has not bound the row
    /// it drew passes no neighbour, which the rule allows; the iPhone re-reads its own list at press
    /// time, so the neighbour it would pass is the neighbour the rule already has.
    static func moveAnswer(_ entries: [Entry], ids: [Int64], displayed: [Int], query: EntryListQuery,
                           pressed: Int64, direction: Int32) -> EntryMoveAnswer {
        EntryMovePolicy.shared.answer(
            stored: moveRows(entries, ids: ids),
            displayed: moveIds(ids, displayed: displayed),
            selection: selection(query),
            request: EntryMoveRequest(pressedId: pressed, direction: direction, neighbourId: nil))
    }
}
