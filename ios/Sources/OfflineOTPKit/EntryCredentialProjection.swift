import Foundation

/// Temporary immutable model projection supplied by the shared validated-document boundary.
/// No native decoder or fallback. Retired with the native Entry model.
public struct EntryCredentialProjection: CustomStringConvertible {
    public let passwordFields: PasswordMaterial.Fields?
    public let emailAccount: EmailMaterial.Account?
    public let accountToCopy: String
    public let passwordChoices: [(label: String, secret: String)]
    public init(passwordFields: PasswordMaterial.Fields?, emailAccount: EmailMaterial.Account?,
                accountToCopy: String, passwordChoices: [(label: String, secret: String)]) {
        self.passwordFields = passwordFields; self.emailAccount = emailAccount
        self.accountToCopy = accountToCopy; self.passwordChoices = passwordChoices
    }
    public var description: String { "EntryCredentialProjection(redacted)" }
}
