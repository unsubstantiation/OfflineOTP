import Foundation
import OfflineOTPKit
import OfflineOTPPresentation

/// Only Foundation text primitives remain native; Kotlin owns filtering, counts and ordering.
/// The options and the locale are the shared collation intent in `EntryTextPolicy`'s documentation:
/// accent-, case- and width-blind, in the device's language.
private final class FoundationEntryText: NSObject, EntryTextPolicy {
    func contains(haystack: String, needle: String) -> Bool {
        haystack.range(of: needle, options: [.caseInsensitive], range: nil, locale: nil) != nil
    }
    func comparePrimary(first: String, second: String) -> Int32 {
        // Case, accents and width do not reorder anything; the *device's* language decides where a
        // letter sorts, which is what the phone and the desktop get from `Collator.getInstance()`.
        // `locale: nil` folded the accents away and compared bytes, so `Åsa` sorted before `Zebra`
        // here and after it on the other two builds.
        let options: String.CompareOptions = [.caseInsensitive, .diacriticInsensitive, .widthInsensitive]
        return sign(first.compare(second, options: options, range: nil, locale: Locale.current))
    }
    func compareTag(first: String, second: String) -> Int32 {
        let result = first.compare(second, options: [.caseInsensitive], range: nil, locale: nil)
        if result != .orderedSame { return sign(result) }
        return first == second ? 0 : (first < second ? -1 : 1)
    }
    func identity(value: String) -> String {
        // Swift String equality is canonically equivalent. This key never replaces stored tags.
        value.precomposedStringWithCanonicalMapping
    }
    private func sign(_ comparison: ComparisonResult) -> Int32 {
        comparison == .orderedSame ? 0 : (comparison == .orderedAscending ? -1 : 1)
    }
}

/// Temporary metadata conversion. No seed/private-key bytes cross the list projection boundary.
enum SharedEntryListAdapter {
    private static var policy: EntryListPolicy { EntryListPolicy(text: FoundationEntryText()) }
    private static func rows(_ entries: [Entry]) -> [EntryListRow] {
        entries.map { entry in
            EntryListRow(kind: entry.kind?.rawValue ?? "", metadata: EntryMetadata(
                issuer: entry.issuer, label: entry.label, hiddenLabel: entry.hiddenLabel, tags: entry.tags,
                lastUsed: entry.lastUsed, usedFrequency: entry.usedFrequency, detailsVisible: entry.detailsVisible))
        }
    }
    private static func selection(_ query: EntryListQuery) -> EntryListSelection {
        EntryListSelection(category: query.category?.rawValue, text: query.text,
            includes: query.includes.map { $0.rawValue }, tags: query.selectedTags,
            includeUntagged: query.includeUntagged, tagFunctionality: query.tagFunctionality.rawValue,
            sortMode: query.sortMode.rawValue)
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
    static func allTags(_ entries: [Entry]) -> [String] { policy.allTags(rows: rows(entries)) }
    static func tags(_ entries: [Entry], category: EntryCategory) -> [String] {
        policy.tags(rows: rows(entries), category: category.rawValue)
    }
    static func tagCounts(_ entries: [Entry], category: EntryCategory) -> [String: Int] {
        policy.tagCounts(rows: rows(entries), category: category.rawValue).mapValues { Int($0.intValue) }
    }
    static func count(_ entries: [Entry], category: EntryCategory) -> Int {
        Int(policy.count(rows: rows(entries), category: category.rawValue))
    }
}
