import Foundation
import XCTest
import OfflineOTPKit
@testable import OfflineOTP

final class SharedEmailEntryAdapterTests: XCTestCase {
    private struct Corpus: Decodable { let valid: [Row] }
    private struct Row: Decodable { let kind: String; let document: String }
    private func email() throws -> Entry {
        let url = try XCTUnwrap(Bundle(for: Self.self).url(forResource: "portable-entry-documents", withExtension: "json"))
        let corpus = try JSONDecoder().decode(Corpus.self, from: Data(contentsOf: url))
        let row = try XCTUnwrap(corpus.valid.first { $0.kind == "EMAIL" })
        return try XCTUnwrap(VaultDocument.decode(row.document).first)
    }
    private func assertSame(_ expected: Entry, _ actual: Entry, file: StaticString = #filePath, line: UInt = #line) throws {
        var a = expected.fields; var b = actual.fields
        a.removeValue(forKey: "secret"); b.removeValue(forKey: "secret")
        XCTAssertEqual(a, b, file: file, line: line)
        XCTAssertEqual(try expected.emailAccount(), try actual.emailAccount(), file: file, line: line)
    }
    func testPasswordEditsMatchLegacyAndRetainBlankSecrets() throws {
        let source = try email()
        var input = try EmailPasswordInput.fromEntry(source)
        input.incoming = "new-incoming"
        try assertSame(input.build(existing: source), SharedEmailEntryAdapter.passwords(source, input: input))
        input.outgoing = []
        XCTAssertThrowsError(try SharedEmailEntryAdapter.passwords(source, input: input))
    }
    func testFullRecordEditMatchesLegacyMaterialAndMetadata() throws {
        let source = try email()
        var input = try EmailEditInput.fromEntry(source)
        input.issuer = "Edited issuer"; input.label = "Edited label"; input.hiddenLabel = ""
        input.tags = " work \nwork"; input.thumbnail = ""
        try assertSame(input.build(existing: source), SharedEmailEntryAdapter.edit(source, input: input))
    }
    func testTypedUnknownFieldsAndBadKindUseSharedParser() throws {
        let source = try email()
        var input = try EmailEditInput.fromEntry(source)
        input.account.append(EmailFieldInput(name: "future_number", value: "9007199254740997", kind: .number))
        input.account.append(EmailFieldInput(name: "future_object", value: "{\"n\":9007199254740995}", kind: .object))
        input.account.append(EmailFieldInput(name: "future_array", value: "[true,null]", kind: .array))
        try assertSame(input.build(existing: source), SharedEmailEntryAdapter.edit(source, input: input))
        input.account.append(EmailFieldInput(name: "invalid_number", value: "true", kind: .number))
        XCTAssertThrowsError(try SharedEmailEntryAdapter.edit(source, input: input))
    }

    func testConnectionSettingsMatchLegacyWithoutDiscardingCredentials() throws {
        let source = try email()
        var input = try EmailSettingsInput.fromEntry(source)
        input.accountName = "Edited account"
        input.protocolMode = 1
        input.incoming.host = " new.example.test "
        input.incoming.port = " 143 "
        input.incoming.encryption = 1
        input.primaryIdentityIndex = 0
        try assertSame(input.build(existing: source), SharedEmailEntryAdapter.settings(source, input: input))
        input.removedIdentities = [0]
        XCTAssertThrowsError(try SharedEmailEntryAdapter.settings(source, input: input))
        input.removedIdentities = []
        input.primaryIdentityIndex = Int.max
        XCTAssertThrowsError(try SharedEmailEntryAdapter.settings(source, input: input))
    }

    func testManualAccountDefaultsMatchLegacyApartFromFreshUuids() throws {
        let expected = try EmailMaterial.create(name: " Mail ", address: " alice@example.test ",
            incomingHost: " imap.example.test ", incomingPort: 993, incomingEncryption: 0, incomingProtocol: 0,
            incomingUser: " alice ", incomingPassword: "incoming", outgoingHost: " smtp.example.test ",
            outgoingPort: 465, outgoingEncryption: 0, outgoingUser: " alice ", outgoingPassword: "outgoing")
        let actual = try SharedEmailEntryAdapter.manualAccount(draft: ["name": " Mail ", "address": " alice@example.test ",
            "inHost": " imap.example.test ", "inPort": "993", "inEnc": "0", "inProto": "0", "inUser": " alice ",
            "inPass": "incoming", "outHost": " smtp.example.test ", "outPort": "465", "outEnc": "0",
            "outUser": " alice ", "outPass": "outgoing"])
        var a = expected.account; var b = actual.account
        a.removeValue(forKey: "uuid"); b.removeValue(forKey: "uuid")
        XCTAssertEqual(a, b)
        var x = expected.identity; var y = actual.identity
        x.removeValue(forKey: "uuid"); y.removeValue(forKey: "uuid")
        XCTAssertEqual(x, y)
    }

    func testPlainBackupImportMatchesLegacyMaterialAndEntryDefaults() throws {
        let source = try email()
        let material = try source.emailAccount()
        var account = material.account
        account["identities"] = .array(material.identities.map { .object($0) })
        let data = Data(JSONValue.object(["accounts": .array([.object(account)])]).compact().utf8)
        let legacyAccounts = try EmailMaterial.importBackup(data)
        let actual = try SharedEmailEntryAdapter.importBackup(data, now: 9007199254740997)
        XCTAssertEqual(legacyAccounts.count, actual.count)
        for (legacy, shared) in zip(legacyAccounts, actual) {
            try assertSame(Entry.email(account: legacy, now: 9007199254740997), shared)
        }
    }

}
