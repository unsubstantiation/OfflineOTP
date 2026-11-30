package com.fairuniversal.offlineotp.domain

/** Capability validation must resolve a supplied bookmark without falling back to its path. */
interface AutomaticBackupConfigurationLocation {
    @Throws(Exception::class) fun validate(configuration: AutomaticBackupConfigurationRecord)
}

/** Typed remembered configuration owner. Authentication/schema validation precedes location use;
 * failed resolution never deletes or replaces credentials. Admission is rechecked at the actual
 * persistence mutation, not merely before potentially reentrant location/crypto operations.
 */
class RememberedAutomaticBackup(private val credentials: AutomaticBackupCredentialService) {
    fun load(store: BackupCredentialRecord, key: ByteArray, location: AutomaticBackupConfigurationLocation): AutomaticBackupConfigurationRecord? {
        val document = credentials.load(store, key) ?: return null
        val configuration = checkNotNull(AutomaticBackupConfigurationCodec().decode(document))
        location.validate(configuration)
        return configuration
    }
    fun save(store: BackupCredentialRecord, key: ByteArray, configuration: AutomaticBackupConfigurationRecord,
        location: AutomaticBackupConfigurationLocation, admission: BackupWorkAdmission) {
        check(admission.active())
        location.validate(configuration)
        check(admission.active())
        credentials.save(object : BackupCredentialRecord {
            override fun exists() = store.exists()
            override fun hasPending() = store.hasPending()
            override fun read() = store.read()
            override fun writeAtomic(bytes: ByteArray) { check(admission.active()); store.writeAtomic(bytes) }
            override fun remove() { error("Not a forget capability") }
        }, key, configuration.document())
        check(admission.active())
    }
    override fun toString() = "RememberedAutomaticBackup(redacted)"
}
