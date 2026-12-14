import Foundation
import OfflineOTPKit
import OfflineOTPPresentation

/// Native codec/Data capability only. Common code owns transfer routing and completion admission.
final class SharedPreferencesTransferPort: NSObject, PreferencesTransferPort {
    private let store: VaultStore
    private let epoch: Int
    private let isAuthorized: () -> Bool
    private let input: Data
    private(set) var exported: Data?

    init(store: VaultStore, input: Data, isAuthorized: @escaping () -> Bool) {
        self.store = store
        self.epoch = store.generation
        self.input = input
        self.isAuthorized = isAuthorized
    }
    func generation() -> Int64 { Int64(store.generation) }
    func authorized() -> Bool {
        store.checkInactivityAutoLock()
        return isAuthorized() && store.isUnlocked && store.generation == epoch
    }
    func hasImportData() -> Bool { !input.isEmpty }
    func exportPreferences() -> PreferencesTransferResult {
        guard authorized() else { return PreferencesTransferResult(outcome: "failed", importedCount: 0) }
        do {
            exported = try SharedPreferences.export(store.preferencesPort).bytes
            return PreferencesTransferResult(outcome: "saved", importedCount: 0)
        } catch {
            return PreferencesTransferResult(outcome: "failed", importedCount: 0)
        }
    }
    func importPreferences() -> PreferencesTransferResult {
        guard authorized() else { return PreferencesTransferResult(outcome: "failed", importedCount: 0) }
        do {
            let result = try SharedPreferences.apply(input, into: store.preferencesPort)
            return PreferencesTransferResult(outcome: "saved", importedCount: Int64(result.applied))
        } catch is PreferencesExport.PreferencesError {
            return PreferencesTransferResult(outcome: "invalid", importedCount: 0)
        } catch {
            return PreferencesTransferResult(outcome: "failed", importedCount: 0)
        }
    }
}
