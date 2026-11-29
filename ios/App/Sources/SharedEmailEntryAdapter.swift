import Foundation
import OfflineOTPKit
import OfflineOTPPresentation

/// Temporary form/model conversion only. Kotlin owns email material and complete-record assembly.
enum SharedEmailEntryAdapter {
    static func thunderbirdExportable(_ entry: Entry) -> Bool {
        guard let json = try? SharedEntryDocumentAdapter().encode([entry]) else { return false }
        return ThunderbirdEntryCodec().isExportable(document: json)
    }
    static func importThunderbird(_ data: Data, now: Int64 = EntryUsage.nowMillis()) throws -> [Entry] {
        guard !data.isEmpty, data.count <= 8 * 1024 * 1024 else { throw EmailCredentialError.invalidThunderbirdCsv }
        let bytes = KotlinByteArray(size: Int32(data.count))
        for (index, byte) in data.enumerated() { bytes.set(index: Int32(index), value: Int8(bitPattern: byte)) }
        defer { for index in 0..<bytes.size { bytes.set(index: index, value: 0) } }
        let result = ThunderbirdEntryCodec().importFile(bytes: bytes, now: now, uuid: { UUID().uuidString.lowercased() })
        guard result.error == nil, let json = result.json else { throw EmailCredentialError.invalidThunderbirdCsv }
        return try SharedEntryDocumentAdapter().decode(json).map { try SharedEntryMutationAdapter.setThumbnail($0, name: "") }
    }
    static func exportThunderbird(_ entries: [Entry]) throws -> Data {
        guard entries.contains(where: { thunderbirdExportable($0) }) else { throw EmailCredentialError.noExportableAccounts }
        guard let bytes = ThunderbirdEntryCodec().exportFile(document: try SharedEntryDocumentAdapter().encode(entries),
            uuid: { UUID().uuidString.lowercased() }) else { throw EmailCredentialError.invalidThunderbirdCsv }
        defer { for index in 0..<bytes.size { bytes.set(index: index, value: 0) } }
        return Data((0..<Int(bytes.size)).map { UInt8(bitPattern: bytes.get(index: Int32($0))) })
    }

    static func importBackup(_ data: Data, password: String? = nil, now: Int64 = EntryUsage.nowMillis()) throws -> [Entry] {
        var plain = try EmailMaterial.backupPlaintext(data, password: password)
        defer { for index in plain.indices { plain[index] = 0 } }
        let bytes = KotlinByteArray(size: Int32(plain.count))
        for (index, byte) in plain.enumerated() { bytes.set(index: Int32(index), value: Int8(bitPattern: byte)) }
        defer { for index in 0..<bytes.size { bytes.set(index: index, value: 0) } }
        let result = FairEmailBackupCodec().importPlain(bytes: bytes, now: now)
        guard result.error == nil, let json = result.json else { throw EmailCredentialError.invalidBackup }
        return try SharedEntryDocumentAdapter().decode(json).map {
            try SharedEntryMutationAdapter.setThumbnail($0, name: "")
        }
    }
    static func manualAccount(existing: Entry? = nil, draft: [String: String]) throws -> EmailMaterial.Account {
        let document = try existing.map { try SharedEntryDocumentAdapter().encode([$0]) }
        let result = EmailEntryCodec().manualAccount(existingDocument: document, draft: draft,
            accountUuid: UUID().uuidString.lowercased(), identityUuid: UUID().uuidString.lowercased())
        guard result.error == nil, let json = result.materialJson else { throw EmailCredentialError.invalidAccount }
        var bytes = Array(json.utf8)
        defer { for index in bytes.indices { bytes[index] = 0 } }
        return try EmailMaterial.decode(bytes)
    }
    static func edit(_ source: Entry, input: EmailEditInput) throws -> Entry {
        func fields(_ values: [EmailFieldInput]) -> [EmailFieldDraft] {
            values.map { EmailFieldDraft(name: $0.name, value: $0.value, kind: $0.kind.rawValue) }
        }
        let account = fields(input.account)
        let identities = input.identities.map { EmailIdentityDraft(fields: fields($0)) }
        let tags = input.tags.split(whereSeparator: \.isNewline).map { String($0).trimmingCharacters(in: .whitespaces) }
        return try entry(EmailEntryCodec().editFields(document: SharedEntryDocumentAdapter().encode([source]),
            account: account, identities: identities,
            issuer: input.issuer, label: input.label, hiddenLabel: input.hiddenLabel,
            tags: tags, thumbnail: input.thumbnail))
    }
    static func passwords(_ source: Entry, input: EmailPasswordInput) throws -> Entry {
        try entry(EmailEntryCodec().passwords(document: SharedEntryDocumentAdapter().encode([source]),
            incoming: input.incoming, outgoing: input.outgoing))
    }
    static func settings(_ source: Entry, input: EmailSettingsInput) throws -> Entry {
        guard Int32(exactly: input.protocolMode) != nil,
              ([input.incoming] + input.outgoing + input.addedIdentities.map { $0.connection })
                .allSatisfy({ Int32(exactly: $0.encryption) != nil }),
              input.removedIdentities.allSatisfy({ Int32(exactly: $0) != nil }),
              input.primaryIdentityIndex.map({ Int32(exactly: $0) != nil }) ?? true else {
            throw EmailCredentialError.invalidAccount
        }
        func connection(_ value: EmailConnectionInput) -> EmailConnectionDraft {
            EmailConnectionDraft(host: value.host, port: value.port, encryption: Int32(value.encryption),
                username: value.username, authentication: value.authentication)
        }
        func sender(_ value: EmailIdentityInput) -> EmailSenderDraft { EmailSenderDraft(name: value.name, address: value.address) }
        let added = input.addedIdentities.map {
            EmailAddedIdentityDraft(sender: sender($0.identity), connection: connection($0.connection),
                password: $0.password, uuid: UUID().uuidString.lowercased())
        }
        return try entry(EmailEntryCodec().settings(document: SharedEntryDocumentAdapter().encode([source]),
            protocolMode: Int32(input.protocolMode), incoming: connection(input.incoming), outgoing: input.outgoing.map(connection),
            senders: input.identities?.map(sender), accountName: input.accountName,
            removed: input.removedIdentities.map { KotlinInt(int: Int32($0)) },
            primary: input.primaryIdentityIndex.map { KotlinInt(int: Int32($0)) }, added: added))
    }
    private static func entry(_ result: EntryMutationResult) throws -> Entry {
        guard result.error == nil, let json = result.json,
              let entry = try SharedEntryDocumentAdapter().decode(json).first else { throw EmailCredentialError.invalidAccount }
        return entry
    }
}
