import Foundation
import OfflineOTPKit
import OfflineOTPPresentation

/// Read-only Kotlin model handle. No native defaults, validation, identity policy or serialization.
private struct SharedEntryModelView: EntryModelView {
    let snapshot: EntryModelSnapshot
    var kindName: String { snapshot.kind }
    var algorithmName: String { snapshot.algorithm }
    var digits: Int { Int(snapshot.digits) }
    var period: Int { Int(snapshot.period) }
    var counter: Int64 { snapshot.counter }
    var issuer: String { snapshot.issuer }
    var label: String { snapshot.label }
    var hiddenLabel: String { snapshot.hiddenLabel }
    var thumbnail: String { snapshot.thumbnail }
    var pin: String { snapshot.pin }
    var lastUsed: Int64 { snapshot.lastUsed }
    var usedFrequency: Int64 { snapshot.usedFrequency }
    var detailsVisible: Bool { snapshot.detailsVisible }
    var encodedPayload: String { snapshot.encodedPayload }
    var recordJson: String { snapshot.recordJson }
    var accountHash: Int { Int(snapshot.accountHash()) }
    func sameAccount(_ other: EntryModelView) -> Bool {
        guard let other = other as? SharedEntryModelView else { return false }
        return snapshot.sameAccount(other: other.snapshot)
    }
    var sshHost: String? { snapshot.sshConnection?.host }
    var sshPort: Int? { snapshot.sshConnection.map { Int($0.port) } }
    var sshUsername: String? { snapshot.sshConnection?.username }
    var sshPassword: String? { snapshot.sshConnection?.password }
    var noteText: String? { snapshot.noteText() }
    var rawSecretText: String? { snapshot.rawSecretText() }
    var extensionFieldsJson: [String: String] { snapshot.extensionFieldsJson }
    func payloadBytes() -> [UInt8] {
        let bytes = snapshot.payloadBytes()
        defer { for index in 0..<bytes.size { bytes.set(index: index, value: 0) } }
        return (0..<Int(bytes.size)).map { UInt8(bitPattern: bytes.get(index: Int32($0))) }
    }
}

/// Kotlin validates complete documents all-or-nothing. Foundation values are compatibility views
/// only: exact fields and opaque numbers stay in the immutable Kotlin snapshot through every save.
struct SharedEntryDocumentAdapter: EntryDocumentAdapter {
    func decode(_ text: String) throws -> [Entry] {
        guard let models = EntryModelCodec().decode(text: text).models else { throw VaultDocumentError.invalidEntry }
        return try models.map { snapshot in
            let single = "[" + snapshot.recordJson + "]"
            let projectionCodec = CredentialPresentationCodec()
            let password = projectionCodec.passwordFields(document: single).map { value in
                PasswordMaterial.Fields(items: zip(value.names, value.values).map { PasswordMaterial.Field(name: $0.0, value: $0.1) },
                    valuesByName: projectionCodec.passwordValues(document: single))
            }
            let email = try projectionCodec.email(document: single).map { try SharedEmailEntryAdapter.account($0) }
            let projection = EntryCredentialProjection(passwordFields: password, emailAccount: email,
                accountToCopy: projectionCodec.accountToCopy(document: single),
                passwordChoices: projectionCodec.passwordChoices(document: single).map { (label: $0.label, secret: $0.secret) })
            guard var fields = try JSONValue.decode(snapshot.materialJson).objectValue else { throw VaultDocumentError.invalidEntry }
            for (name, json) in snapshot.extensionFieldsJson { fields[name] = try? JSONValue.decode(json) }
            return Entry(model: SharedEntryModelView(snapshot: snapshot), fields: fields, credentialProjection: projection)
        }
    }
    func encode(_ entries: [Entry]) throws -> String {
        guard let json = EntryModelCodec().encodeRecords(records: entries.map { $0.compact() }) else {
            throw VaultDocumentError.invalidEntry
        }
        return json
    }
}
