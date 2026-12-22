import OfflineOTPKit

// The Swift kit and the exported Kotlin framework both declare these names, so an unqualified
// use in a file that imports both is ambiguous. The app means the kit's Swift types; declaring
// them here, in the app module, wins the lookup for every file at once.
typealias EntryRecordAlgorithm = OfflineOTPKit.EntryRecordAlgorithm
typealias PersistenceWriteFailure = OfflineOTPKit.PersistenceWriteFailure
