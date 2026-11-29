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

    static func backupNeedsPassword(_ data: Data) -> Bool {
        guard !data.isEmpty, data.count <= 8 * 1024 * 1024 else { return false }
        let bytes = KotlinByteArray(size: Int32(data.count))
        for (index, byte) in data.enumerated() { bytes.set(index: Int32(index), value: Int8(bitPattern: byte)) }
        defer { for index in 0..<bytes.size { bytes.set(index: index, value: 0) } }
        return IosFairEmailImporter().needsPassword(bytes: bytes)
    }
    static func importBackup(_ data: Data, password: String? = nil, now: Int64 = EntryUsage.nowMillis()) throws -> [Entry] {
        guard !data.isEmpty, data.count <= 8 * 1024 * 1024 else { throw EmailCredentialError.tooLarge }
        let bytes = KotlinByteArray(size: Int32(data.count))
        for (index, byte) in data.enumerated() { bytes.set(index: Int32(index), value: Int8(bitPattern: byte)) }
        defer { for index in 0..<bytes.size { bytes.set(index: index, value: 0) } }
        let result = IosFairEmailImporter().importFile(bytes: bytes, password: password, now: now)
        switch result.error {
        case nil: break
        case "PASSWORD_REQUIRED": throw EmailCredentialError.passwordRequired
        case "DECRYPTION_FAILED": throw EmailCredentialError.decryptionFailed
        case "TOO_LARGE": throw EmailCredentialError.tooLarge
        default: throw EmailCredentialError.invalidBackup
        }
        guard let json = result.json else { throw EmailCredentialError.invalidBackup }
        return try SharedEntryDocumentAdapter().decode(json).map {
            try SharedEntryMutationAdapter.setThumbnail($0, name: "")
        }
    }
    static func manualAccount(existing: Entry? = nil, draft: [String: String]) throws -> EmailMaterial.Account {
        let document = try existing.map { try SharedEntryDocumentAdapter().encode([$0]) }
        let result = EmailEntryCodec().manualAccount(existingDocument: document, draft: draft,
            accountUuid: UUID().uuidString.lowercased(), identityUuid: UUID().uuidString.lowercased())
        guard result.error == nil, let json = result.materialJson else { throw EmailCredentialError.invalidAccount }
        guard let value = CredentialPresentationCodec().emailMaterial(json: json) else { throw EmailCredentialError.invalidAccount }
        return try account(value)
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

/// Thin temporary DTO conversions. All derivation and linked-field rules are Kotlin-owned.
extension SharedEmailEntryAdapter {
    static func account(_ view: EmailAccountView) throws -> EmailMaterial.Account {
        guard let account = try JSONValue.decode(view.accountJson).objectValue else { throw EmailCredentialError.invalidAccount }
        return try EmailMaterial.Account(account: account, identities: view.identitiesJson.map {
            guard let value = try JSONValue.decode($0).objectValue else { throw EmailCredentialError.invalidAccount }
            return value
        }, name: view.name, address: view.address)
    }
    private static func view(_ entry: Entry) throws -> EmailAccountView {
        guard let value = CredentialPresentationCodec().email(document: try SharedEntryDocumentAdapter().encode([entry])) else {
            throw EmailCredentialError.invalidAccount
        }
        return value
    }
    private static func fields(_ values: [EmailFieldDraft]) -> [EmailFieldInput] {
        values.map { EmailFieldInput(name: $0.name, value: $0.value, kind: EmailFieldInput.Kind(rawValue: $0.kind)!) }
    }
    static func editInput(_ entry: Entry) throws -> EmailEditInput {
        let value = try view(entry)
        return EmailEditInput(issuer: entry.issuer, label: entry.label, hiddenLabel: entry.hiddenLabel,
            tags: entry.tags.joined(separator: "\n"), thumbnail: entry.thumbnail,
            account: fields(value.accountFields), identities: value.identityFields.map { fields($0.fields) })
    }
    static func passwordInput(_ entry: Entry) throws -> EmailPasswordInput {
        let value = try view(entry)
        return EmailPasswordInput(incoming: "", outgoing: value.identitiesJson.map { _ in "" })
    }
    static func settingsInput(_ entry: Entry) throws -> EmailSettingsInput {
        let value = try view(entry)
        func connection(_ value: EmailConnectionDraft) -> EmailConnectionInput {
            EmailConnectionInput(host: value.host, port: value.port, encryption: Int(value.encryption),
                username: value.username, authentication: value.authentication)
        }
        return EmailSettingsInput(protocolMode: Int(value.protocolMode), incoming: connection(value.incoming),
            outgoing: value.outgoing.map(connection), identities: value.senders.map { EmailIdentityInput(name: $0.name, address: $0.address) },
            accountName: value.accountName, removableIdentities: Set(value.removable.map { $0.intValue }))
    }
    static func updated(_ fields: [EmailFieldInput], index: Int, value: String) -> [EmailFieldInput] {
        guard let index = Int32(exactly: index) else { return fields }
        return self.fields(CredentialPresentationCodec().updatedFields(fields: fields.map {
            EmailFieldDraft(name: $0.name, value: $0.value, kind: $0.kind.rawValue)
        }, index: index, value: value))
    }
    static func details(_ entry: Entry, revealSecrets: Bool) -> [CredentialDetail] {
        guard let document = try? SharedEntryDocumentAdapter().encode([entry]) else { return [] }
        return CredentialPresentationCodec().emailDetails(document: document, revealSecrets: revealSecrets)
    }
}
