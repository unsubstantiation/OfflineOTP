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
    static func reorderedIndices(_ entries: [Entry], query: EntryListQuery, origin: Int, destination: Int) -> [Int]? {
        guard let origin = Int32(exactly: origin), let destination = Int32(exactly: destination) else { return nil }
        return policy.reorderedIndices(rows: rows(entries), selection: selection(query),
                                       origin: origin, destination: destination)?.map { Int($0.intValue) }
    }
    static func canReorder(_ query: EntryListQuery) -> Bool { policy.canReorder(selection: selection(query)) }
    static func category(_ entry: Entry) -> EntryCategory {
        EntryCategory(rawValue: policy.category(kind: entry.kind?.rawValue ?? "")) ?? .otp
    }
    static func count(_ entries: [Entry], category: EntryCategory) -> Int {
        Int(policy.count(rows: rows(entries), category: category.rawValue))
    }
}
