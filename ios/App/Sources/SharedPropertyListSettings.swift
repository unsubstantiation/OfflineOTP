import Foundation
import OfflineOTPKit
import OfflineOTPPresentation

/// Temporary settings protocol bridge. Kotlin owns snapshots, serialization and verified storage.
final class PropertyListSettings: KeyValueSettings {
    private let engine: IosPropertyListSettings
    private let failureLock = NSLock()
    private var writeFailed = false

    init(url: URL) { engine = IosPropertyListSettings(path: url.path) }
    func string(_ key: String) -> String? { engine.string(key: key) }
    func integer(_ key: String) -> Int? {
        guard let value = engine.integer(key: key) else { return nil }
        return Int(exactly: value.int64Value)
    }
    func keys() -> Set<String> { Set(engine.keys()) }
    // Every write records whether it persisted, so a UI announcement of success can tell the
    // truth. A silent try? here once made a failed save indistinguishable from a saved one.
    private func attempt(_ body: () throws -> Void) {
        do { try body() } catch { noteFailure() }
    }
    private func noteFailure() {
        failureLock.lock(); writeFailed = true; failureLock.unlock()
    }
    public func consumePersistFailure() -> Bool {
        failureLock.lock(); let failed = writeFailed; writeFailed = false; failureLock.unlock()
        return failed
    }
    func setString(_ key: String, _ value: String) { attempt { try engine.setString(key: key, value: value) } }
    func setInteger(_ key: String, _ value: Int) { attempt { try engine.setInteger(key: key, value: Int64(value)) } }
    func remove(_ key: String) { attempt { try engine.remove(key: key) } }
    func publish(strings: [String: String], integers: [String: Int]) throws {
        var changes: [String: Any] = strings.mapValues { $0 as Any }
        for (key, value) in integers { changes[key] = NSNumber(value: Int64(value)) }
        try engine.merge(changes: changes)
    }
    func mergeAtomic(_ changes: [String: Any]) throws { try engine.merge(changes: changes) }
}
