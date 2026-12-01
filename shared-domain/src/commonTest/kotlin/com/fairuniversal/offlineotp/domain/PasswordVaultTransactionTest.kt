package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class PasswordVaultTransactionTest {
    private class Port : PasswordVaultTransactionPort {
        val events = mutableListOf<String>()
        var available = true
        var failAt: String? = null
        var transfer: Boolean? = null
        var backupAllowed = true
        private fun step(name: String) {
            events.add(name)
            if (failAt == name) throw IllegalStateException("private path")
        }
        override fun canInitialize(): PersistenceFlag { step("available"); return PersistenceFlag(available) }
        override fun authenticate() = step("authenticate")
        override fun backup(): PersistenceFlag { step("backup"); return PersistenceFlag(backupAllowed) }
        override fun prepare() = step("prepare")
        override fun promote() = step("promote")
        override fun publish() = step("publish")
        override fun finish(transfer: Boolean) { events.add("finish"); this.transfer = transfer }
    }
    @Test fun createPublishesOnlyAfterPromotionAndTransfersExactlyOnce() {
        val port = Port()
        assertTrue(PasswordVaultTransaction().create("password", port).saved)
        assertEquals(listOf("available", "prepare", "promote", "publish", "finish"), port.events)
        assertEquals(true, port.transfer)
    }
    @Test fun rekeyAuthenticatesAndPreservesRollbackBeforePreparingAndPublishing() {
        val port = Port()
        assertTrue(PasswordVaultTransaction().rekey("password", port).saved)
        assertEquals(listOf("authenticate", "backup", "prepare", "promote", "publish", "finish"), port.events)
        assertEquals(true, port.transfer)
    }
    @Test fun failedPromotionNeverPublishesAndNeverTransfers() {
        for (rekey in listOf(false, true)) {
            val port = Port().apply { failAt = "promote" }
            val result = if (rekey) PasswordVaultTransaction().rekey("password", port)
                else PasswordVaultTransaction().create("password", port)
            assertEquals(PersistenceWriteFailure.IO_FAILURE, result.failure)
            assertFalse("publish" in port.events)
            assertEquals(false, port.transfer)
            assertEquals(1, port.events.count { it == "finish" })
        }
    }
    @Test fun failureAtEveryBoundaryStopsSubsequentEffectsAndCleansUp() {
        for (stage in listOf("authenticate", "backup", "prepare", "publish")) {
            val port = Port().apply { failAt = stage }
            val result = PasswordVaultTransaction().rekey("password", port)
            assertEquals(if (stage == "backup") PersistenceWriteFailure.BACKUP_FAILED else PersistenceWriteFailure.IO_FAILURE, result.failure)
            assertEquals(false, port.transfer)
            assertEquals("finish", port.events.last())
            assertEquals(1, port.events.count { it == "finish" })
            if (stage != "publish") assertFalse("publish" in port.events)
            assertEquals("PasswordVaultTransactionResult(redacted)", result.toString())
        }
    }
    @Test fun invalidNewPasswordCannotAuthenticateOrWriteAndExistingCreateTakesPrecedence() {
        for (password in listOf("", "x".repeat(1025), "\uD800")) {
            val port = Port()
            assertEquals(PersistenceWriteFailure.INVALID_INPUT, PasswordVaultTransaction().rekey(password, port).failure)
            assertEquals(listOf("finish"), port.events)
        }
        val port = Port().apply { available = false }
        assertEquals(PersistenceWriteFailure.ALREADY_EXISTS, PasswordVaultTransaction().create("", port).failure)
        assertEquals(listOf("available", "finish"), port.events)
    }
    @Test fun backupRefusalCannotPrepareOrPromote() {
        val port = Port().apply { backupAllowed = false }
        assertEquals(PersistenceWriteFailure.BACKUP_FAILED, PasswordVaultTransaction().rekey("password", port).failure)
        assertEquals(listOf("authenticate", "backup", "finish"), port.events)
        assertEquals(false, port.transfer)
    }
    @Test fun publicationFailureBlocksCreateRekeyAndSaveAcrossSharedOwners() {
        val admission = VaultMutationAdmission()
        val failed = Port().apply { failAt = "publish" }
        assertFalse(PasswordVaultTransaction(admission).rekey("password", failed).saved)
        assertTrue(admission.blocked)
        for (rekey in listOf(false, true)) {
            val retry = Port()
            val owner = PasswordVaultTransaction(admission)
            assertFalse((if (rekey) owner.rekey("password", retry) else owner.create("password", retry)).saved)
            assertEquals(listOf("finish"), retry.events)
            assertEquals(false, retry.transfer)
        }
        val untouched = object : VaultSavePort {
            override fun seal(plaintext: ByteArray): ByteArray = error("must not prepare")
            override fun open(candidate: ByteArray): ByteArray = error("must not authenticate")
            override fun writeAtomic(candidate: ByteArray) = error("must not write")
            override fun read(): ByteArray = error("must not read")
        }
        assertEquals(VaultSaveStage.RECOVERY_REQUIRED,
            assertFailsWith<VaultSaveException> { VaultSaveExecutor(admission).save("[]", untouched) }.stage)
    }

    @Test fun typedAuthenticationFailureSurvivesButPostPromotionFailureIsUncertainIo() {
        for (after in listOf(false, true)) {
            val events = mutableListOf<String>()
            val port = object : PasswordVaultTransactionPort {
                override fun canInitialize() = PersistenceFlag(true)
                override fun authenticate() {
                    if (!after) throw PasswordVaultTransactionException(PersistenceWriteFailure.AUTHENTICATION_FAILED)
                }
                override fun backup() = PersistenceFlag(true)
                override fun prepare() { events.add("prepare") }
                override fun promote() { events.add("promote") }
                override fun publish() { throw PasswordVaultTransactionException(PersistenceWriteFailure.INVALID_INPUT) }
                override fun finish(transfer: Boolean) { assertFalse(transfer); events.add("finish") }
            }
            val result = PasswordVaultTransaction().rekey("password", port)
            assertEquals(if (after) PersistenceWriteFailure.IO_FAILURE else PersistenceWriteFailure.AUTHENTICATION_FAILED, result.failure)
            assertEquals("finish", events.last())
        }
    }
}
