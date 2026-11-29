import Foundation
import OfflineOTPKit
import OfflineOTPPresentation

/// Binary/admission bridge only. Kotlin owns provider coordination, naming and write/retention execution.
enum SharedAutomaticBackup {
    static func prepareDirectory(_ root: URL) throws -> URL {
        URL(fileURLWithPath: try IosAutomaticBackupServices().prepareDirectory(rootPath: root.path), isDirectory: true)
    }
    private final class Admission: NSObject, BackupWorkAdmission {
        let check: () -> Bool
        init(_ check: @escaping () -> Bool) { self.check = check }
        func active() -> Bool { check() }
    }
    static func write(directory: URL, encrypted: Data, keep: Int, fileExtension: String,
                      active: @escaping () -> Bool) throws {
        guard encrypted.count <= InputPolicy.maxDocumentBytes, let boundedKeep = Int32(exactly: keep) else { throw CocoaError(.fileWriteUnknown) }
        let bytes = KotlinByteArray(size: Int32(encrypted.count))
        for (index, value) in encrypted.enumerated() { bytes.set(index: Int32(index), value: Int8(bitPattern: value)) }
        defer { for index in 0..<bytes.size { bytes.set(index: index, value: 0) } }
        let saved = IosCoordinatedAutomaticBackup().write(directory: directory,
            admission: Admission(active), encrypted: bytes, keep: boundedKeep, fileExtension: fileExtension)
        guard saved else { throw CocoaError(.fileWriteUnknown) }
    }
    static func prune(_ directory: URL, keep: Int, fileExtension: String) throws {
        guard let boundedKeep = Int32(exactly: keep) else { throw CocoaError(.fileWriteUnknown) }
        let saved = IosCoordinatedAutomaticBackup().prune(directory: directory,
            admission: Admission({ true }), keep: boundedKeep, fileExtension: fileExtension)
        guard saved else { throw CocoaError(.fileWriteUnknown) }
    }
}
