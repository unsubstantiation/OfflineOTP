import Foundation
import OfflineOTPKit
import OfflineOTPPresentation

/// Atomic native preference conversion only; shared code owns validation and completion.
final class SharedCardDisplayPort: NSObject, CardDisplayWritePort {
    private let store: VaultStore
    private let epoch: Int
    private let isAuthorized: () -> Bool

    init(store: VaultStore, isAuthorized: @escaping () -> Bool) {
        self.store = store
        self.epoch = store.generation
        self.isAuthorized = isAuthorized
    }

    func generation() -> Int64 { Int64(store.generation) }
    func authorized() -> Bool {
        store.checkInactivityAutoLock()
        return isAuthorized() && store.isUnlocked && store.generation == epoch
    }
    func persist(values: [String: String]) -> Bool {
        guard authorized() else { return false }
        do {
            try store.persistCardDisplaySettings(values)
            return true
        } catch { return false }
    }
}
