import Foundation
import OfflineOTPKit
import OfflineOTPPresentation

/// Temporary settings protocol bridge. Kotlin owns snapshots, serialization and verified storage.
final class PropertyListSettings: KeyValueSettings {
    private let engine: IosPropertyListSettings
    init(url: URL) { engine = IosPropertyListSettings(path: url.path) }
    func string(_ key: String) -> String? { engine.string(key: key) }
    func integer(_ key: String) -> Int? {
        guard let value = engine.integer(key: key) else { return nil }
        return Int(exactly: value.int64Value)
    }
    func keys() -> Set<String> { Set(engine.keys()) }
    func setString(_ key: String, _ value: String) { try? engine.setString(key: key, value: value) }
    func setInteger(_ key: String, _ value: Int) { try? engine.setInteger(key: key, value: Int64(value)) }
    func remove(_ key: String) { try? engine.remove(key: key) }
    func publish(strings: [String: String], integers: [String: Int]) throws {
        var changes: [String: Any] = strings.mapValues { $0 as Any }
        for (key, value) in integers { changes[key] = NSNumber(value: Int64(value)) }
        try engine.merge(changes: changes)
    }
    func mergeAtomic(_ changes: [String: Any]) throws { try engine.merge(changes: changes) }
}
