import Foundation
import OfflineOTPKit

// The Swift list projection, kept as an oracle and never shipped.
//
// It has no production caller: the iPhone's live list path is Kotlin — `SharedEntryListAdapter`
// bridges each query into `EntryListPolicy` in `:shared-domain` — and this file exists so
// `SharedEntryListAdapterTests` can compare the two implementations case by case instead of trusting
// the Kotlin one on its own. It lived in `OfflineOTPKit` until finding 5 of the 2026-11-20 second-pass
// audit: a second engine inside the shipped library is a second answer waiting for a caller, and one
// appeared in the test that claimed to check it away.

/// The list projection: category, live search, tag filter and the five orders.
///
/// A pure function over the vault's entries, returning **source indices** rather than copies. That
/// keeps the vault's own order addressable (an edit or a delete needs it) and keeps the projection
/// from owning entries, which is the rule `EntryListPresentation` states on the JVM side: clearing a
/// projection must never destroy vault data.
///
/// Search replaces the tag filter while it has text, exactly as `EntryListPresentation.refreshTags`
/// does, and it covers the whole vault before the tab is applied — the sandbox check
/// *"the adapter keeps a live search across tag and sort refreshes"* pins that rule for both clients.
public enum EntryListProjection {
    /// Source indices of the entries to show, in display order.
    public static func visibleIndices(_ entries: [Entry], query: EntryListQuery) -> [Int] {
        var candidates: [Int]
        if !query.text.isEmpty {
            let text = query.text
            let includes = query.includes
            candidates = entries.indices.filter {
                matchesSearch(entries[$0], text: text, includes: includes)
            }
        } else if !query.selectedTags.isEmpty || query.includeUntagged {
            let tags = query.selectedTags
            let untagged = query.includeUntagged
            let functionality = query.tagFunctionality
            candidates = entries.indices.filter {
                EntryTagFilter.matches(entries[$0], tags: tags, includeUntagged: untagged,
                                       functionality: functionality)
            }
        } else {
            candidates = Array(entries.indices)
        }
        if let category = query.category {
            candidates = candidates.filter { EntryCategory.of(entries[$0]) == category }
        }
        return ordered(candidates, entries: entries, sortMode: query.sortMode)
    }

    /// Whether `entry` answers `text`, over the selected fields.
    ///
    /// Case-insensitive substring, locale-independent — the same match `contains(ignoreCase = true)`
    /// makes on the JVM, and deliberately not `lowercased()`, which made the Android search depend on
    /// the device language (under Turkish, `"I"` folds to `"ı"`).
    public static func matchesSearch(_ entry: Entry, text: String, includes: Set<SearchInclude>) -> Bool {
        guard !text.isEmpty else { return true }
        if includes.contains(.label) {
            if contains(entry.label, text) { return true }
            if contains(entry.hiddenLabel, text) { return true }
        }
        if includes.contains(.issuer), contains(entry.issuer, text) { return true }
        if includes.contains(.tags), entry.tags.contains(where: { contains($0, text) }) { return true }
        return false
    }

    /// Reorders `indices` without dropping any: the five sort modes, stable.
    ///
    /// `unsorted` keeps the vault's order, so choosing it again restores what the file says rather
    /// than freezing the previous order. The comparisons mirror the JVM comparators: `issuer` and
    /// `label` compare at collator *primary* strength (case- and accent-insensitive), `last_used`
    /// and `most_used` are descending. Ties keep the vault order, which is what a stable
    /// `Collections.sort` gives the other clients.
    public static func ordered(_ indices: [Int], entries: [Entry], sortMode: SortMode) -> [Int] {
        guard sortMode != .unsorted else { return indices }
        return indices.sorted { first, second in
            let a = entries[first]
            let b = entries[second]
            switch sortMode {
            case .issuer:
                return compareText(a.issuer, b.issuer, first, second)
            case .label:
                return compareText(a.label, b.label, first, second)
            case .lastUsed:
                if a.lastUsed != b.lastUsed { return a.lastUsed > b.lastUsed }
                return first < second
            case .mostUsed:
                if a.usedFrequency != b.usedFrequency { return a.usedFrequency > b.usedFrequency }
                return first < second
            case .unsorted:
                return first < second
            }
        }
    }

    private static func compareText(_ first: String, _ second: String,
                                    _ firstIndex: Int, _ secondIndex: Int) -> Bool {
        let result = folded(first).compare(folded(second), options: [], range: nil, locale: nil)
        if result != .orderedSame { return result == .orderedAscending }
        return firstIndex < secondIndex
    }

    /// Collator primary strength: base letters only, so `"apple"`, `"Apple"` and `"Ápple"` compare
    /// equal and fall back to the vault order instead of sorting by byte value.
    private static func folded(_ value: String) -> String {
        value.folding(options: [.caseInsensitive, .diacriticInsensitive, .widthInsensitive],
                      locale: nil)
    }

    private static func contains(_ haystack: String, _ needle: String) -> Bool {
        haystack.range(of: needle, options: [.caseInsensitive], range: nil, locale: nil) != nil
    }
}
