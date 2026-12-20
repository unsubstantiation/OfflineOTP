import Foundation
import OfflineOTPKit
import OfflineOTPPresentation

/// Temporary settings value conversion. Kotlin owns the catalog, wire format and complete plan.
enum SharedPreferences {
    static func setting(_ key: String) -> PreferencesExport.Setting? {
        guard let kind = IosPreferencesCodec().kind(key: key), let value = PreferencesExport.Kind(rawValue: kind) else { return nil }
        return PreferencesExport.Setting(key: key, kind: value)
    }
    private static func plan(_ bytes: Data) throws -> IosPreferencesPlan {
        guard !bytes.isEmpty, bytes.count <= 512 * 1024 else { throw PreferencesExport.PreferencesError.invalidSize }
        guard let text = String(data: bytes, encoding: .utf8) else { throw PreferencesExport.PreferencesError.invalidEncoding }
        let plan = IosPreferencesCodec().plan(text: text)
        if plan.error == "PLATFORM" { throw PreferencesExport.PreferencesError.wrongPlatform(source: plan.source, target: "ios") }
        guard plan.error == nil else { throw PreferencesExport.PreferencesError.invalidDocument }
        return plan
    }
    private static func summary(_ plan: IosPreferencesPlan) -> PreferencesExport.Import {
        PreferencesExport.Import(applied: plan.values.count, unknownKeys: plan.unknown, refusedKeys: plan.refused, includesSecrets: false)
    }
    static func inspect(_ bytes: Data) throws -> PreferencesExport.Import { summary(try plan(bytes)) }
    static func apply(_ bytes: Data, into port: PreferencesExport.AtomicSettingsPort) throws -> PreferencesExport.Import {
        let ready = try plan(bytes)
        try port.writeBatch(nativeValues(ready.values))
        return summary(ready)
    }
    static func nativeValues(_ items: [PreferenceItem]) throws -> [String: PreferencesExport.Value] {
        var values: [String: PreferencesExport.Value] = [:]
        for item in items {
            switch item.kind {
            case "BOOLEAN": values[item.key] = .boolean(item.booleanValue)
            case "INTEGER": values[item.key] = .integer(Int(item.integerValue))
            case "STRING": values[item.key] = .text(item.text)
            case "STRING_SET": values[item.key] = .textSet(item.items)
            default: throw PreferencesExport.PreferencesError.invalidDocument
            }
        }
        return values
    }
    static func export(_ port: PreferencesExport.SettingsPort) throws -> PreferencesExport.Export {
        var snapshot: [PreferenceItem] = []
        for rule in IosPreferencesCodec().catalog {
            guard let value = port.read(rule.key) else { continue }
            let item: PreferenceItem
            switch value {
            case .boolean(let flag): item = PreferenceItem(key: rule.key, kind: "BOOLEAN", booleanValue: flag, integerValue: 0, text: "", items: [])
            case .integer(let number):
                guard let exact = Int32(exactly: number) else { throw PreferencesExport.PreferencesError.typeMismatch(rule.key) }
                item = PreferenceItem(key: rule.key, kind: "INTEGER", booleanValue: false, integerValue: exact, text: "", items: [])
            case .text(let text): item = PreferenceItem(key: rule.key, kind: "STRING", booleanValue: false, integerValue: 0, text: text, items: [])
            case .textSet(let items): item = PreferenceItem(key: rule.key, kind: "STRING_SET", booleanValue: false, integerValue: 0, text: "", items: items)
            }
            snapshot.append(item)
        }
        let result = IosPreferencesCodec().export(values: snapshot, storedKeys: Array(port.storedKeys()))
        guard result.error == nil, let json = result.json else { throw PreferencesExport.PreferencesError.invalidDocument }
        return PreferencesExport.Export(bytes: Data(json.utf8), keysWritten: result.accepted.count, skipped: result.unknown, includesSecrets: false)
    }
}
