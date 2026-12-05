import XCTest
import Foundation
import OfflineOTPPresentation
@testable import OfflineOTP

/// The Foundation execution half of the automatic-backup coordinator, run where coordination is served.
///
/// The Kotlin `AppleBackupCoordinatorTest` can only assert the refusal branch: Gradle runs that test
/// binary as a bare `simctl spawn`ed executable, which the platform's coordination service does not
/// serve — every `NSFileCoordinator` call there returns Cocoa 512 with the accessor never invoked, while
/// plain POSIX writes in the same directory succeed. This test runs inside the installed app's
/// container, which is the environment production uses, and here success is a required outcome.
final class SharedCoordinatedBackupTests: XCTestCase {
    private final class Admission: NSObject, BackupWorkAdmission {
        private let allowed: Bool
        init(_ allowed: Bool) { self.allowed = allowed }
        func active() -> Bool { allowed }
    }

    private func kotlinBytes(_ values: [UInt8]) -> KotlinByteArray {
        let array = KotlinByteArray(size: Int32(values.count))
        for (index, value) in values.enumerated() {
            array.set(index: Int32(index), value: Int8(bitPattern: value))
        }
        return array
    }

    private func managedFiles(_ root: URL) throws -> [String] {
        try FileManager.default.contentsOfDirectory(atPath: root.path).filter { $0.hasSuffix(".aes") }.sorted()
    }

    func testCoordinationWritesReadsBackAndPrunes() throws {
        let root = FileManager.default.temporaryDirectory
            .appendingPathComponent("offlineotp-coordination-\(UUID().uuidString)", isDirectory: true)
        try FileManager.default.createDirectory(at: root, withIntermediateDirectories: true)
        defer { try? FileManager.default.removeItem(at: root) }

        let service = IosCoordinatedAutomaticBackup()
        let payload: [UInt8] = [7, 8, 9]

        XCTAssertTrue(service.write(directory: root, admission: Admission(true),
                                    encrypted: kotlinBytes(payload), keep: 2, fileExtension: "aes"),
                      "Coordinated write must succeed inside the app container")
        var names = try managedFiles(root)
        XCTAssertEqual(names.count, 1, "A coordinated write must create one managed file")
        let ciphertext = try Data(contentsOf: root.appendingPathComponent(names[0]))
        XCTAssertEqual(Array(ciphertext), payload, "Coordinated readback must return the written bytes")

        XCTAssertTrue(service.write(directory: root, admission: Admission(true),
                                    encrypted: kotlinBytes(payload), keep: 2, fileExtension: "aes"),
                      "A second coordinated write must succeed")
        names = try managedFiles(root)
        XCTAssertEqual(names.count, 2, "A second coordinated write must add a second managed file")

        XCTAssertFalse(service.write(directory: root, admission: Admission(false),
                                     encrypted: kotlinBytes(payload), keep: 1, fileExtension: "aes"),
                       "A revoked admission must reject the write")
        let afterRevoked = try managedFiles(root)
        XCTAssertEqual(afterRevoked, names, "A revoked write must leave managed files unchanged")

        XCTAssertTrue(service.prune(directory: root, admission: Admission(true), keep: 1, fileExtension: "aes"),
                      "Coordinated prune must succeed")
        let afterPrune = try managedFiles(root)
        XCTAssertEqual(afterPrune.count, 1, "Coordinated prune must enforce retention")
    }
}
