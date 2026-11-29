import Foundation

public enum VaultDocumentError: Error, Equatable {
    case invalidUTF8
    case notAnArray
    case tooManyEntries
    case tooLarge
    case invalidEntry
}

/// Engine-facing adapter boundary. Production Apple hosts provide the shared Kotlin codec;
/// no native document parser or serializer remains.
public protocol EntryDocumentAdapter {
    func decode(_ text: String) throws -> [Entry]
    func encode(_ entries: [Entry]) throws -> String
}
