import OfflineOTPKit
import OfflineOTPPresentation

/// Converts native entry equality into shared merge inputs and materializes the selected entries.
enum SharedRestoreMergeAdapter {
    enum MergeError: Error, Equatable { case duplicateEntries }

    static func plan(imported: [Entry], current: [Entry], replace: Bool) throws -> RestorePlan {
        let retained = Set(current)
        let decision = RestoreMergePolicy().plan(matchesCurrent: imported.map { KotlinBoolean(bool: retained.contains($0)) },
            currentCount: Int32(current.count), importedUnique: Set(imported).count == imported.count,
            currentUnique: retained.count == current.count, replace: replace)
        if let failure = decision.failure {
            if failure == .limit { throw PersistenceWriteFailure.invalidInput }
            throw MergeError.duplicateEntries
        }
        let fresh = decision.importedIndices.map { imported[Int($0.intValue)] }
        return RestorePlan(entries: fresh + (decision.retainCurrent ? current : []), added: fresh.count)
    }
}
