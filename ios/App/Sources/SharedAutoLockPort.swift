import Foundation
import OfflineOTPKit
import OfflineOTPPresentation

/// Native preference I/O and timer publication. Kotlin owns admission/completion sequencing.
final class SharedAutoLockPort: NSObject, AutoLockPort {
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
        return store.isUnlocked && store.generation == epoch && isAuthorized()
    }
    func persist(seconds: Int32, relockOnBackground: Bool) -> Bool {
        guard authorized() else { return false }
        do {
            try store.persistAutoLockSettings(seconds: Int(seconds), relockOnBackground: relockOnBackground)
            return true
        } catch { return false }
    }
    func activate(seconds: Int32, relockOnBackground: Bool) -> Bool {
        guard authorized() else { return false }
        do { try store.activateAutoLockSettings(); return true }
        catch { return false }
    }
}
