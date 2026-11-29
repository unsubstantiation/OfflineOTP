import Foundation

/// Transitional credential DTO vocabulary. Kotlin owns framing and CSV parsing.
public enum PasswordMaterial {
    public struct Field: Equatable {
        public let name: String
        public let value: String

        public init(name: String, value: String) {
            self.name = name
            self.value = value
        }
    }

    public struct Fields: Equatable {
        public let items: [Field]

        private let valuesByName: [String: String]
        public init(items: [Field], valuesByName: [String: String]) {
            self.items = items; self.valuesByName = valuesByName
        }
        public func value(_ canonicalName: String) -> String { valuesByName[canonicalName] ?? "" }

    }

}

public enum PasswordImport { public enum Mode { case individual, archive } }

public enum PasswordCredentialError: Error, Equatable { case invalidFraming, tooLarge, invalidCsv }
