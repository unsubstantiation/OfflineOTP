import Foundation
import YubiKit
import OfflineOTPKit
import OfflineOTPPresentation

/// Native OATH only. No seed export/import, password changes, reset, or FIDO/PIN substitution.
final class HardwareOathReader {
    typealias Transport = HardwareTransport
    struct Account {
        fileprivate let credential: OATHSession.Credential
        var canRename: Bool {
            Data(OathRenamePolicy().sdkIdentifier(counterBased: counterBased, period: Int64(period),
                issuer: credential.issuer, account: credential.name).utf8) == credential.id
        }
        func permitsRename(issuer: String, account: String) -> Bool {
            canRename && OathRenamePolicy().names(counterBased: counterBased, period: Int64(period),
                issuer: issuer, account: account) != nil
        }
        var counterBased: Bool { credential.type.period == nil }
        fileprivate var period: UInt { UInt(credential.type.period ?? 0) }
        fileprivate var identity: OathCredentialIdentity {
            .init(deviceID: credential.deviceId, rawID: credential.id.base64EncodedString(), account: credential.name,
                  issuer: credential.issuer, type: Int64(credential.type.code), period: Int64(period))
        }
        /// The name the Calculate, Delete and Rename rows offer: the shared rule the desktop client
        /// renders the same rows with (`AccountName.of`), not a Swift join with its own character set
        /// and bound. `named` is the entry point for hosts that cannot pass the rule's default bound.
        var label: String {
            AccountName.shared.named(issuer: credential.issuer, account: credential.name,
                                     unnamed: VaultSentences.shared.hardwareStrings().unnamedAccount)
        }
    }
    struct Rename {
        let issuer: String
        let account: String
    }
    struct Result {
        let accounts: [Account]
        let code: String?
        let expires: Date?
    }
    private let native = HardwareNativeOperation()
    deinit { native.cancel() }
    func cancel() { native.cancel() }
    func start(_ transport: Transport, password: String = "", account: Account? = nil,
               allowCounterAdvance: Bool = false, deleteConfirmed: Bool = false, rename: Rename? = nil, completion: @escaping (Result?, String?) -> Void) {
        guard password.utf16.count <= Int(PortableInputLimits.shared.maxTextChars) else { completion(nil, VaultSentences.shared.hardwareStrings().oathPasswordTooLong); return }
        guard !deleteConfirmed || account != nil else { completion(nil, VaultSentences.shared.hardwareStrings().deleteRequiresAccount); return }
        guard rename == nil || (!deleteConfirmed && account != nil) else { completion(nil, VaultSentences.shared.hardwareStrings().selectOneOperation); return }
        if let rename, account?.permitsRename(issuer: rename.issuer, account: rename.account) != true {
            completion(nil, VaultSentences.shared.hardwareStrings().renameRefused); return
        }
        guard rename != nil || deleteConfirmed || (account.map({ OathOperationPolicy().permitsCalculation(period: Int64($0.period), counterConsent: allowCounterAdvance) }) ?? true) else {
            completion(nil, VaultSentences.shared.hardwareStrings().oathConsentRequired); return
        }
        native.start(transport, operation: { connection in
            let session = try await OATHSession.makeSession(connection: connection)
            let deviceID = await session.deviceId
            guard !deviceID.isEmpty, deviceID.utf8.count <= 4096,
                  account == nil || account?.credential.deviceId == deviceID else { throw CocoaError(.coderInvalidValue) }
            try Task.checkCancellation()
            if !password.isEmpty { try await session.unlock(password: password) }
            try Task.checkCancellation()
            let credentials = try await session.listCredentials()
            let oathPolicy = OathOperationPolicy()
            guard credentials.count <= 1024, credentials.allSatisfy({ credential in
                guard let period = credential.type.period else { return true }
                return oathPolicy.validTimeBasedPeriod(periodSeconds: period)
            }) else { throw CocoaError(.coderInvalidValue) }
            let accounts = credentials.map { Account(credential: $0) }
            guard let selected = account else { return Result(accounts: accounts, code: nil, expires: nil) }
            let match = OathOperationPolicy().uniqueMatch(selected: selected.identity, candidates: accounts.map({ $0.identity }))
            guard match >= 0 else {
                throw CocoaError(.coderInvalidValue)
            }
            let index = Int(match)
            if let rename {
                guard selected.canRename,
                      let names = OathRenamePolicy().names(counterBased: selected.counterBased, period: Int64(selected.period),
                          issuer: rename.issuer, account: rename.account) else { throw CocoaError(.coderInvalidValue) }
                let newID = Data(names.identifier.utf8)
                guard newID != selected.credential.id, !credentials.contains(where: { $0.id == newID }) else {
                    throw CocoaError(.coderInvalidValue)
                }
                try Task.checkCancellation() // One rename only, never retry an uncertain mutation.
                try await session.renameCredential(credentials[index], newName: names.account, newIssuer: names.issuer)
                return Result(accounts: [], code: nil, expires: nil)
            }
            if deleteConfirmed {
                try Task.checkCancellation() // Last cancellation fence before irreversible command; never retry.
                try await session.deleteCredential(credentials[index])
                return Result(accounts: [], code: nil, expires: nil)
            }
            try Task.checkCancellation() // One calculation only, never retry an uncertain HOTP result.
            let requested = Date()
            let code = try await session.calculateCredentialCode(for: credentials[index], timestamp: requested)
            try Task.checkCancellation()
            guard let validity = OathOperationPolicy().codeValidity(otp: code.code, period: Int64(selected.period),
                requested: requested.timeIntervalSince1970, validUntil: code.validTo.timeIntervalSince1970,
                now: Date().timeIntervalSince1970) else { throw CocoaError(.coderInvalidValue) }
            return Result(accounts: accounts, code: code.code, expires: Date(timeIntervalSince1970: validity.expiresAtSeconds))
        }, completion: { result in
            switch result {
            case .success(let value): completion(value, nil)
            case .failure:
                completion(nil, rename != nil ? VaultSentences.shared.hardwareStrings().renameUncertain : deleteConfirmed ? VaultSentences.shared.hardwareStrings().deleteUncertain : VaultSentences.shared.hardwareStrings().oathOperationFailed)
            }
        })
    }
}
