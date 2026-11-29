import Foundation
import OfflineOTPKit
import OfflineOTPPresentation

// Temporary Entry projection only; all framing, target rules and presentation are shared.
extension Entry {
    var sshConnection: SshDestination? {
        guard kind == .sshKey else { return nil }
        return SshEntryCodec().connection(document: "[" + compact() + "]")
    }
    func sshKeys() throws -> (publicKey: String, privateKey: String) {
        guard kind == .sshKey, let fields = SshEntryCodec().keys(document: "[" + compact() + "]"),
              fields.values.count == 2 else { throw EntryError.invalidSecret }
        return (fields.values[0], fields.values[1])
    }
}
