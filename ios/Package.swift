// swift-tools-version:5.9
import PackageDescription

// Transitional native service/persistence package. Shared Kotlin owns entry models and crypto.
// Remaining independent service tests can run in SwiftPM; model/crypto-dependent integration
// suites below are registered in ios/project.yml against the app's actual Kotlin framework.

let targets: [Target] = [
    .target(name: "OfflineOTPKit"),
    .testTarget(name: "OfflineOTPKitTests", dependencies: ["OfflineOTPKit"],
                // Read from the source tree through #filePath, not bundled.
                exclude: ["Fixtures", "AutomaticBackupCredentialCodecTests.swift", "BackupRestoreTests.swift", "EntryListProjectionTests.swift", "FullBackupRestoreContractTests.swift", "GoldenBackupTests.swift", "GoldenVaultTests.swift", "HardwareUnlockEnvelopeTests.swift", "PersistenceInterruptionTests.swift", "PropertyListSettingsAtomicTests.swift", "VaultContainerTests.swift", "VaultRoundTripTests.swift"]),
]

let package = Package(
    name: "OfflineOTPKit",
    platforms: [
        .iOS(.v17),
        .macOS(.v14),
    ],
    products: [
        .library(name: "OfflineOTPKit", targets: ["OfflineOTPKit"]),
    ],
    targets: targets
)
