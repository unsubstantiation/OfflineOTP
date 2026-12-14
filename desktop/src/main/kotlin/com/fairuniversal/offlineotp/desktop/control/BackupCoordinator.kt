package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Database.VaultJson
import com.fairuniversal.offlineotp.Utilities.EncryptedBackupCodec
import com.fairuniversal.offlineotp.Utilities.MigrationBatchCollector
import com.fairuniversal.offlineotp.Utilities.MigrationBatchStatus
import com.fairuniversal.offlineotp.Utilities.MigrationParseResult
import com.fairuniversal.offlineotp.Utilities.VaultRestoreMerge
import com.fairuniversal.offlineotp.Utilities.QrImageDecoder
import com.fairuniversal.offlineotp.Utilities.QrImport
import com.fairuniversal.offlineotp.desktop.qr.ZxingQrDecoder

import com.fairuniversal.offlineotp.domain.RestoreWorkflow
import java.io.IOException
import java.security.GeneralSecurityException

/**
 * Headless backup, restore and QR-import workflows for the unlocked vault. The Swing dialogs only
 * collect passwords, key files and image files; every byte-level operation lives here and is
 * covered by headless tests. Password backups use the shared [EncryptedBackupCodec], and QR images a [QrImageDecoder] whose text
 * is routed by the portable [QrImport].
 *
 * QR import mirrors the Android flow: a duplicate issuer is only imported when
 * [duplicateIssuerPolicy] confirms it, and a multi-QR Google Authenticator export is accumulated in
 * a [MigrationBatchCollector] until the whole batch is present — a partial batch is never committed.
 */
class BackupCoordinator(
    private val controller: VaultController,
    private val state: DesktopVaultState,
    private val qrDecoder: QrImageDecoder = ZxingQrDecoder(),
    private val duplicateIssuerPolicy: DuplicateIssuerPolicy = DuplicateIssuerPolicy { false }
) {

    /** UI seam for the Android "add anyway?" duplicate-issuer confirmation. */
    fun interface DuplicateIssuerPolicy {
        fun allowDuplicateIssuer(issuer: String): Boolean
    }

    sealed class ImportResult {
        data class Imported(val count: Int) : ImportResult()
        object NotRecognized : ImportResult()
        data class Invalid(val reason: String) : ImportResult()
        /** An entry equal to one already in the vault. */
        object DuplicateEntry : ImportResult()
        /** The issuer already existed and the policy did not authorize another account. */
        data class DuplicateIssuerRejected(val issuer: String) : ImportResult()
        /** The in-memory import worked but the vault write failed; the memory change was rolled back. */
        object PersistenceFailed : ImportResult()
        /** One more QR of a multi-part export was accepted; [received] of [expected] parts are buffered. */
        data class MigrationPart(val received: Int, val expected: Int) : ImportResult()
        enum class MigrationRejection { DUPLICATE_PART, DIFFERENT_EXPORT, TOO_MANY, STALE, EXPECTED_MIGRATION }
        data class MigrationRejected(val why: MigrationRejection) : ImportResult()
    }

    /**
     * The desktop session has no Android-style generation counter; the collector is rebuilt per
     * unlocked session (the coordinator itself is) and always runs in the ready state.
     */
    private val sessionGeneration = 0L
    private var migration: MigrationBatchCollector? = null

    fun encryptedBackup(password: String): ByteArray =
        EncryptedBackupCodec.seal(password, VaultJson.entriesToString(state.entries()))

    /** Restores a password backup and persists the imported entries. */
    @Throws(GeneralSecurityException::class, IOException::class)
    fun restoreEncrypted(password: String, data: ByteArray, replace: Boolean = false): Int {
        return restoreDocument(EncryptedBackupCodec.open(password, data), replace)
    }

    /**
     * Save before replacing the live state; a failed restore must not discard the current entries.
     * With [replace] false the backup is merged into the current vault, new entries first and
     * entries the vault already holds left untouched — the default on both clients, where Android's
     * "Replace existing entries" switch starts off.
     */
    private fun restoreDocument(document: String, replace: Boolean): Int {
        return restoreEntries(VaultJson.stringToEntries(document), replace)
    }

    /** UI-thread ownership transfer: consumes detached entries on success AND failure. */
    fun restoreEntries(imported: ArrayList<Entry>, replace: Boolean = false): Int {
        var installed = false
        val workflow = RestoreWorkflow()
        val ticket = workflow.start(0, false)
        try {
            check(!state.isLocked) { "Vault is locked" }
            // Android also rejects an empty import rather than replacing a vault with it.
            require(workflow.decoded(ticket, 0, !state.isLocked, imported.size, imported.toHashSet().size == imported.size)) {
                when {
                    imported.isEmpty() -> "Backup contains no entries"
                    workflow.failure == com.fairuniversal.offlineotp.domain.RestoreFailure.DUPLICATE -> "Backup contains duplicate accounts"
                    else -> "Invalid restore preview"
                }
            }
            check(workflow.confirm(ticket, 0, !state.isLocked, replace))

            // One merge rule for both clients: imported entries first, entries the vault already
            // holds kept as they are (counters, metadata), or replaced wholesale.
            val merged = VaultRestoreMerge.plan(imported, state.entries(), replace)

            check(workflow.beginInstall(ticket, 0, !state.isLocked, merged.size)) { "Restore authorization expired" }
            check(state.commitRestored(merged, destroyPrevious = replace) { proposed ->
                controller.save(state.key, proposed)
            }) {
                "Vault persistence failed"
            }
            installed = true
            workflow.installed(ticket, true)
            return imported.size
        } finally {
            if (!installed) { workflow.installed(ticket, false); imported.forEach { it.destroy() } }
        }
    }

    private var confirmationEntries: List<Entry>? = null
    private var confirmationPolicy: DuplicateIssuerPolicy? = null
    private var confirmationGeneration: Long? = null
    var migrationPreview: String? = null
        private set

    /** Consumes the exact prepared batch once; callers retain their native session authority. */
    fun confirmMigrationImport(): ImportResult {
        val entries = confirmationEntries ?: return ImportResult.NotRecognized
        val policy = confirmationPolicy ?: return ImportResult.NotRecognized
        val generation = confirmationGeneration
        confirmationEntries = null; confirmationPolicy = null; confirmationGeneration = null; migrationPreview = null
        if (state.isLocked || state.generation != generation) { entries.forEach { it.destroy() }; return ImportResult.NotRecognized }
        return try { commitBatch(entries, policy) }
        finally { destroyUnpublished(entries) }
    }

    /** True while a multi-part Google export is waiting for more QR images. */
    fun migrationInProgress(): Boolean = migration != null

    /** Abandons a multi-part import and wipes every buffered seed. */
    fun cancelMigrationImport() {
        migration?.close()
        migration = null
        confirmationEntries?.forEach { it.destroy() }
        confirmationEntries = null; confirmationPolicy = null; confirmationGeneration = null; migrationPreview = null
    }

    /** Decodes an image file, classifies its QR text and imports any recognized accounts. */
    fun importQrImage(imageBytes: ByteArray): ImportResult =
        importQrImage(imageBytes, duplicateIssuerPolicy)

    /** Same as [importQrImage], but with a call-specific duplicate-issuer policy (the Swing
     *  confirmation dialog uses this; headless tests inject a fixed policy). */
    fun importQrImage(imageBytes: ByteArray, policy: DuplicateIssuerPolicy): ImportResult {
        val decoded = qrDecoder.decode(imageBytes) ?: return ImportResult.NotRecognized
        return importQrPayload(decoded, policy)
    }

    /** Classifies and imports a pasted `otpauth://` or `otpauth-migration://` URI string. */
    @JvmOverloads
    fun importQrPayload(payload: String, policy: DuplicateIssuerPolicy = duplicateIssuerPolicy,
                        deferMigrationConfirmation: Boolean = false): ImportResult {
        val outcome = QrImport.classify(payload.trim())
        // While a multi-part export is open, only another migration QR may join it (Android parity).
        if (confirmationEntries != null || (migration != null && outcome !is QrImport.Outcome.Migration)) {
            if (outcome is QrImport.Outcome.Otp) outcome.result.value.close()
            if (outcome is QrImport.Outcome.Migration) outcome.result.payload.close()
            return ImportResult.MigrationRejected(ImportResult.MigrationRejection.EXPECTED_MIGRATION)
        }
        return when (outcome) {
            is QrImport.Outcome.Unrecognized -> ImportResult.NotRecognized
            is QrImport.Outcome.Invalid -> ImportResult.Invalid(outcome.reason)
            is QrImport.Outcome.Otp -> {
                // The parser result owns a seed; the Entry copies it, so close it in every branch.
                try {
                    importSingle(Entry(outcome.result.value), policy)
                } finally {
                    outcome.result.value.close()
                }
            }
            is QrImport.Outcome.Migration -> handleMigration(outcome.result, policy, deferMigrationConfirmation)
        }
    }

    private fun importSingle(entry: Entry, policy: DuplicateIssuerPolicy): ImportResult {
        val issuer = entry.getIssuer().trim()
        if (issuer.isNotEmpty() && state.hasIssuer(issuer) &&
            !policy.allowDuplicateIssuer(issuer)) {
            entry.destroy()
            return ImportResult.DuplicateIssuerRejected(issuer)
        }
        val count = try {
            state.importEntries(arrayListOf(entry), System.currentTimeMillis()) { proposed -> controller.save(state.key, proposed) }
        } finally { destroyUnpublished(arrayListOf(entry)) }
        return when {
            count == null -> ImportResult.PersistenceFailed
            count == 0 -> ImportResult.DuplicateEntry
            else -> ImportResult.Imported(count)
        }
    }

    private fun handleMigration(parsed: MigrationParseResult.Success,
                                policy: DuplicateIssuerPolicy, deferConfirmation: Boolean): ImportResult {
        // While collecting, a non-migration QR can never join the batch (Android parity).
        val collector = migration ?: MigrationBatchCollector(sessionGeneration).also { migration = it }
        // collector.add() consumes the payload (including its seed) on every branch.
        return when (val status = collector.add(parsed.payload, sessionGeneration, true)) {
            MigrationBatchStatus.ADDED ->
                ImportResult.MigrationPart(collector.received, collector.expected)
            MigrationBatchStatus.COMPLETE -> completeMigration(collector, policy, deferConfirmation)
            MigrationBatchStatus.DUPLICATE ->
                ImportResult.MigrationRejected(ImportResult.MigrationRejection.DUPLICATE_PART)
            MigrationBatchStatus.DIFFERENT_EXPORT ->
                ImportResult.MigrationRejected(ImportResult.MigrationRejection.DIFFERENT_EXPORT)
            MigrationBatchStatus.TOO_MANY -> {
                migration = null
                ImportResult.MigrationRejected(ImportResult.MigrationRejection.TOO_MANY)
            }
            MigrationBatchStatus.STALE -> {
                migration = null
                ImportResult.MigrationRejected(ImportResult.MigrationRejection.STALE)
            }
        }
    }

    private fun completeMigration(collector: MigrationBatchCollector,
                                  policy: DuplicateIssuerPolicy, deferConfirmation: Boolean): ImportResult {
        migration = null
        val accounts = collector.takeAccounts(sessionGeneration, true)
            ?: return ImportResult.MigrationRejected(ImportResult.MigrationRejection.STALE)
        val entries = ArrayList<Entry>(accounts.size)
        try {
            for (account in accounts) {
                try {
                    entries.add(Entry(account))
                } catch (_: RuntimeException) {
                    // Skip an account the Entry model rejects; its validated seed is closed below.
                }
            }
        } finally {
            accounts.forEach { runCatching { it.close() } }
        }
        if (deferConfirmation) {
            val preview = try {
                com.fairuniversal.offlineotp.domain.MigrationPresentation.preview(
                    entries.map { it.getIssuer() }, entries.map { it.getLabel() })
            } catch (error: Exception) { entries.forEach { it.destroy() }; throw error }
            confirmationEntries?.forEach { it.destroy() }
            confirmationEntries = entries
            confirmationPolicy = policy
            confirmationGeneration = state.generation
            migrationPreview = preview.replace(
                com.fairuniversal.offlineotp.domain.MigrationPresentation.duplicateNotice,
                com.fairuniversal.offlineotp.ui.portable.VaultSentences.controller.payloadConfirmationPolicy)
            return ImportResult.MigrationPart(collector.received, collector.expected)
        }
        return commitBatch(entries, policy)
    }

    /**
     * Adds the batch in one transaction-like step: duplicate issuers go through the same policy,
     * exact duplicates are skipped by the common import proposal, and nothing is published until
     * that single document write is accepted.
     */
    private fun commitBatch(entries: List<Entry>, policy: DuplicateIssuerPolicy): ImportResult {
        val accepted = ArrayList<Entry>()
        for (entry in entries) {
            val issuer = entry.getIssuer().trim()
            val duplicateIssuer = issuer.isNotEmpty() && !policy.allowDuplicateIssuer(issuer) &&
                (state.hasIssuer(issuer) || accepted.any { it.getIssuer().trim() == issuer })
            if (duplicateIssuer) {
                entry.destroy()
                continue
            }
            accepted.add(entry)
        }
        if (accepted.isEmpty()) return ImportResult.Imported(0)
        val count = try {
            state.importEntries(accepted, System.currentTimeMillis()) { proposed -> controller.save(state.key, proposed) }
        } finally { destroyUnpublished(accepted) }
        return if (count == null) ImportResult.PersistenceFailed else ImportResult.Imported(count)
    }

    /** Only entries common published are retained; every other owned input is wiped. */
    private fun destroyUnpublished(candidates: List<Entry>) {
        val owned = state.entries()
        candidates.forEach { entry -> if (owned.none { it === entry }) entry.destroy() }
    }
}
