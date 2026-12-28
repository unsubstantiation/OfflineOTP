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

extension EntryListQuery {
    /// The reorder gate as this oracle states it, for comparison with the Kotlin one. Nothing
    /// shipped reads this: production asks `EntryMovePolicy.canMove` through
    /// `SharedEntryListAdapter.canMove`, and `SharedEntryListAdapterTests` asserts the two agree.
    var canReorderOracle: Bool {
        text.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
    }
}

/// The list projection: category and live search in stored order.
///
/// A pure function over the vault's entries, returning **source indices** rather than copies. That
/// keeps the vault's own order addressable (an edit or a delete needs it) and keeps the projection
/// from owning entries, which is the rule `EntryListPresentation` states on the JVM side: clearing a
/// projection must never destroy vault data.
///
public enum EntryListProjection {
    /// Source indices of the entries to show, in display order.
    public static func visibleIndices(_ entries: [Entry], query: EntryListQuery) -> [Int] {
        var candidates: [Int]
        // Blank searches do not filter or suspend reordering. Nonblank text stays literal.
        if !query.canReorderOracle {
            let text = query.text
            let includes = query.includes
            candidates = entries.indices.filter {
                matchesSearch(entries[$0], text: text, includes: includes)
            }
        } else {
            candidates = Array(entries.indices)
        }
        if let category = query.category {
            candidates = candidates.filter { EntryCategory.of(entries[$0]) == category }
        }
        return candidates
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
        return false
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
