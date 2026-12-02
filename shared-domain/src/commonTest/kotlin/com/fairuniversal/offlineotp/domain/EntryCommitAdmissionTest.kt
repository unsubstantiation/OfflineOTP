package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class EntryCommitAdmissionTest {
    @Test fun successfulCompletionIsExactlyOnce() {
        val ticket = assertNotNull(EntryCommitAdmission.begin(2, 3, true))
        assertTrue(ticket.complete(2, 3, true))
        assertFalse(ticket.complete(2, 3, true))
        assertEquals("EntryCommitAdmission(redacted)", ticket.toString())
    }
    @Test fun staleSessionRevisionOrRevocationConsumesWithoutPublication() {
        for ((generation, revision, permitted) in listOf(Triple(3L, 3L, true), Triple(2L, 4L, true), Triple(2L, 3L, false))) {
            val ticket = assertNotNull(EntryCommitAdmission.begin(2, 3, true))
            assertFalse(ticket.complete(generation, revision, permitted))
            assertFalse(ticket.complete(2, 3, true))
        }
    }
    @Test fun cancelIsTerminalAndIdempotent() {
        val ticket = assertNotNull(EntryCommitAdmission.begin(0, 0, true))
        ticket.cancel(); ticket.cancel()
        assertFalse(ticket.complete(0, 0, true))
    }
    @Test fun invalidOrExhaustedRevisionNeverAuthorizesAWrite() {
        assertNull(EntryCommitAdmission.begin(0, 0, false))
        assertNull(EntryCommitAdmission.begin(-1, 0, true))
        assertNull(EntryCommitAdmission.begin(0, -1, true))
        assertNull(EntryCommitAdmission.begin(0, Long.MAX_VALUE, true))
        assertNotNull(EntryCommitAdmission.begin(Long.MAX_VALUE, Long.MAX_VALUE - 1, true))
    }
    private class Port : EntryCommitPort {
        var generation = 2L
        var revision = 3L
        var permitted = true
        var writes = 0
        var staleAfterWrite = false
        var failState = false
        var failWrite = false
        var result = EntryPersistenceDecision.SAVED
        override fun state(): EntryCommitState {
            if (failState) error("private state")
            return EntryCommitState(generation, revision, permitted)
        }
        override fun persist(): EntryPersistenceDecision {
            writes++
            if (failWrite) error("private path")
            if (staleAfterWrite) generation++
            return result
        }
    }
    @Test fun executorOwnsPreflightPersistAndConsumingCompletion() {
        val ticket = assertNotNull(EntryCommitAdmission.begin(2, 3, true))
        val port = Port()
        assertEquals(EntryPersistenceDecision.SAVED, EntryCommitExecutor().execute(ticket, port))
        assertEquals(1, port.writes)
        assertEquals(EntryPersistenceDecision.STALE, EntryCommitExecutor().execute(ticket, port))
        assertEquals(1, port.writes)
    }
    @Test fun staleBeforeWriteNeverPersistsAndStaleAfterWriteNeverPublishes() {
        for (after in listOf(false, true)) {
            val ticket = assertNotNull(EntryCommitAdmission.begin(2, 3, true))
            val port = Port().apply { if (after) staleAfterWrite = true else revision++ }
            assertEquals(EntryPersistenceDecision.STALE, EntryCommitExecutor().execute(ticket, port))
            assertEquals(if (after) 1 else 0, port.writes)
            assertFalse(ticket.current(2, 3, true))
        }
    }
    @Test fun failureAndRecoveryRemainDistinctAndAlwaysConsumeTicket() {
        for (decision in listOf(EntryPersistenceDecision.FAILED, EntryPersistenceDecision.RECOVERY_REQUIRED)) {
            val ticket = assertNotNull(EntryCommitAdmission.begin(2, 3, true))
            val port = Port().apply { result = decision }
            assertEquals(decision, EntryCommitExecutor().execute(ticket, port))
            assertFalse(ticket.complete(2, 3, true))
        }
        for (duringState in listOf(false, true)) {
            val ticket = assertNotNull(EntryCommitAdmission.begin(2, 3, true))
            val port = Port().apply { if (duringState) failState = true else failWrite = true }
            assertEquals(EntryPersistenceDecision.FAILED, EntryCommitExecutor().execute(ticket, port))
            assertFalse(ticket.complete(2, 3, true))
        }
    }

    @Test fun deletionStagesCompleteModelsAndRejectsStaleOrReentrantWrites() {
        val source = """[{"secret":"MY======","label":"one"},{"secret":"MZXQ====","label":"two","future":{"exact":9007199254740997}}]"""
        val executor = EntryCommitExecutor()
        var revision = 0L
        var mode = "success"
        var writes = 0
        val port = object : EntryDocumentCommitPort {
            override fun state() = EntryCommitState(1, revision, true)
            override fun persist(document: String): EntryPersistenceDecision {
                writes++
                val model = assertNotNull(EntryModelCodec().decode(document).models).single()
                assertEquals("two", model.label)
                assertTrue(model.recordJson.contains("9007199254740997"))
                assertEquals(EntryPersistenceDecision.STALE, executor.delete(source, 0, this))
                when (mode) {
                    "stale" -> revision++
                    "throw" -> error("IO")
                    "fail" -> return EntryPersistenceDecision.FAILED
                }
                return EntryPersistenceDecision.SAVED
            }
        }
        for (candidate in listOf("success", "stale", "throw", "fail")) {
            mode = candidate
            assertEquals(when (mode) {
                "success" -> EntryPersistenceDecision.SAVED
                "stale" -> EntryPersistenceDecision.STALE
                else -> EntryPersistenceDecision.FAILED
            }, executor.delete(source, 0, port))
        }
        assertEquals(4, writes)
        assertEquals(EntryPersistenceDecision.STALE, executor.delete(source, 9, port))
        assertEquals(EntryPersistenceDecision.FAILED, executor.delete("not JSON", 0, port))
        assertEquals(4, writes)
    }

    @Test fun explicitEditsValidateBeforeWriteAndPreserveUneditedLexemes() {
        val source = """[{"secret":"MY======","label":"test","type":"HOTP","counter":2,"future":{"exact":9007199254740997}}]"""
        val executor = EntryCommitExecutor()
        var generation = 1L
        var writes = 0
        var proposal = ""
        var invalidate = false
        val port = object : EntryDocumentCommitPort {
            override fun state() = EntryCommitState(generation, 0, true)
            override fun persist(document: String): EntryPersistenceDecision {
                writes++; proposal = document
                if (invalidate) generation++
                return EntryPersistenceDecision.SAVED
            }
        }
        assertEquals(EntryPersistenceDecision.SAVED, executor.setCounter(source, 0, 9007199254740993, port))
        assertTrue(proposal.contains("9007199254740993"))
        assertTrue(proposal.contains("9007199254740997"))
        assertEquals(EntryPersistenceDecision.SAVED, executor.setTags(source, 0, listOf(" work ", "work", ""), port))
        assertEquals(listOf("work"), EntryModelCodec().decode(proposal).models!!.single().tags)
        assertEquals(EntryPersistenceDecision.SAVED, executor.setThumbnail(source, 0, "Amazon", port))
        val before = writes
        assertEquals(EntryPersistenceDecision.FAILED, executor.setCounter(source, 0, -1, port))
        assertEquals(EntryPersistenceDecision.FAILED, executor.setCounter(source, 0, Long.MAX_VALUE, port))
        assertEquals(EntryPersistenceDecision.FAILED, executor.setCounter(source.replace("HOTP", "TOTP"), 0, 3, port))
        assertEquals(EntryPersistenceDecision.FAILED, executor.setTags(source, 0, listOf("x".repeat(129)), port))
        assertEquals(before, writes)
        invalidate = true
        assertEquals(EntryPersistenceDecision.STALE, executor.setTags(source, 0, listOf("other"), port))
    }

    @Test fun pinAndCounterEditsAreKindScopedAndDetached() {
        val hotp = """[{"secret":"MY======","label":"h","type":"HOTP","counter":2}]"""
        val motp = """[{"secret":"JBSWY3DPEHPK3PXP","label":"m","type":"MOTP"}]"""
        val executor = EntryCommitExecutor()
        var proposals = 0
        var last = ""
        val port = object : EntryDocumentCommitPort {
            override fun state() = EntryCommitState(1, 0, true)
            override fun persist(document: String): EntryPersistenceDecision {
                proposals++; last = document
                return EntryPersistenceDecision.SAVED
            }
        }
        assertEquals(EntryPersistenceDecision.SAVED, executor.setPin(motp, 0, "0123", port))
        assertEquals("0123", EntryModelCodec().decode(last).models!!.single().recordJson.let {
            Regex("\"pin\":\"([^\"]*)\"").find(it)!!.groupValues[1]
        })
        assertEquals(EntryPersistenceDecision.SAVED, executor.setCounter(hotp, 0, 3, port))
        val before = proposals
        assertEquals(EntryPersistenceDecision.FAILED, executor.setPin(hotp, 0, "0123", port))
        assertEquals(EntryPersistenceDecision.FAILED, executor.setCounter(motp, 0, 3, port))
        assertEquals(EntryPersistenceDecision.FAILED, executor.setPin(motp, 0, "", port))
        assertEquals(EntryPersistenceDecision.FAILED, executor.setPin(motp, 0, "1".repeat(129), port))
        assertEquals(before, proposals)
    }

    @Test fun advanceUsesTheSharedCeilingRule() {
        val executor = EntryCommitExecutor()
        var proposal = ""
        val port = object : EntryDocumentCommitPort {
            override fun state() = EntryCommitState(1, 0, true)
            override fun persist(document: String): EntryPersistenceDecision { proposal = document; return EntryPersistenceDecision.SAVED }
        }
        fun source(counter: Long) = """[{"secret":"MY======","label":"h","type":"HOTP","counter":$counter}]"""
        assertEquals(EntryPersistenceDecision.SAVED, executor.advanceCounter(source(7), 0, port))
        assertTrue(proposal.contains("\"counter\":8"))
        assertEquals(Long.MAX_VALUE - 2, CounterAdvance.next(Long.MAX_VALUE - 3))
        assertNull(CounterAdvance.next(Long.MAX_VALUE - 1))
        assertNull(CounterAdvance.next(-1))
        assertEquals(EntryPersistenceDecision.SAVED, executor.advanceCounter(source(Long.MAX_VALUE - 2), 0, port))
        assertEquals(EntryPersistenceDecision.FAILED, executor.advanceCounter(source(Long.MAX_VALUE - 1), 0, port))
        assertEquals(EntryPersistenceDecision.FAILED, executor.advanceCounter(source(7).replace("HOTP", "TOTP"), 0, port))
    }

    @Test fun documentInsertReplaceMoveAndRevealAreValidatedInCommon() {
        val executor = EntryCommitExecutor()
        val source = """[{"secret":"MY======","label":"one","type":"TOTP"},{"secret":"MZXQ====","label":"two","future":{"exact":9007199254740997}}]"""
        val other = """[{"secret":"GEZDGNBVGY3TQOJQ","label":"three"}]"""
        var generation = 1L
        var last = ""
        var writes = 0
        val port = object : EntryDocumentCommitPort {
            override fun state() = EntryCommitState(generation, 0, true)
            override fun persist(document: String): EntryPersistenceDecision { writes++; last = document; return EntryPersistenceDecision.SAVED }
        }
        assertEquals(EntryPersistenceDecision.SAVED, executor.add(source, other, port))
        assertEquals(3, EntryModelCodec().decode(last).models!!.size)
        assertEquals(EntryPersistenceDecision.FAILED, executor.add(source, """[{"secret":"MY======","label":"one"}]""", port))
        assertEquals(EntryPersistenceDecision.FAILED, executor.replace(source, 0, """[{"secret":"MZXQ====","label":"two"}]""", port))
        assertEquals(EntryPersistenceDecision.SAVED, executor.replace(source, 0, other, port))
        assertTrue(last.contains("9007199254740997"))
        assertEquals(EntryPersistenceDecision.SAVED, executor.swap(source, 0, 1, port))
        assertTrue(last.indexOf("\"two\"") < last.indexOf("\"one\""))
        assertEquals(EntryPersistenceDecision.STALE, executor.swap(source, 0, 0, port))
        assertEquals(EntryPersistenceDecision.STALE, executor.swap(source, 0, 5, port))
        assertEquals(EntryPersistenceDecision.SAVED, executor.setDetailsVisible(source, 0, true, port))
        assertTrue(last.contains("\"details_visible\":true"))
        val before = writes
        assertEquals(EntryPersistenceDecision.FAILED, executor.add("not JSON", other, port))
        assertEquals(EntryPersistenceDecision.STALE, executor.replace(source, 9, other, port))
        assertEquals(before, writes)
        val stale = object : EntryDocumentCommitPort {
            override fun state() = EntryCommitState(generation, 0, true)
            override fun persist(document: String): EntryPersistenceDecision { generation++; return EntryPersistenceDecision.SAVED }
        }
        assertEquals(EntryPersistenceDecision.STALE, executor.add(source, other, stale))
        assertEquals(EntryPersistenceDecision.STALE, executor.swap(source, 0, 1, stale))
    }

    @Test fun usageStampUpdatesBothFieldsAndRefusesOverflow() {
        val executor = EntryCommitExecutor()
        var last = ""
        var writes = 0
        var stale = false
        val port = object : EntryDocumentCommitPort {
            override fun state() = EntryCommitState(1, 0, true)
            override fun persist(document: String): EntryPersistenceDecision { writes++; last = document; return EntryPersistenceDecision.SAVED }
        }
        val source = """[{"secret":"MY======","label":"one","last_used":5,"used_frequency":9007199254740993,"future":{"exact":9007199254740997}}]"""
        assertEquals(EntryPersistenceDecision.SAVED, executor.recordUse(source, 0, 9007199254740999, port))
        assertTrue(last.contains("\"last_used\":9007199254740999"))
        assertTrue(last.contains("\"used_frequency\":9007199254740994"))
        assertTrue(last.contains("9007199254740997"))
        val before = writes
        assertEquals(EntryPersistenceDecision.FAILED, executor.recordUse(source, 0, -1, port))
        assertEquals(EntryPersistenceDecision.FAILED, executor.recordUse(
            source.replace("9007199254740993", Long.MAX_VALUE.toString()), 0, 1, port))
        assertEquals(before, writes)
        assertEquals(EntryPersistenceDecision.STALE, executor.recordUse(source, 9, 1, port))
        val stalePort = object : EntryDocumentCommitPort {
            override fun state() = EntryCommitState(1, 0, true)
            override fun persist(document: String): EntryPersistenceDecision { stale = true; return EntryPersistenceDecision.SAVED }
        }
        assertFalse(stale)
    }

    @Test fun batchImportDeduplicatesStampsAndReportsAcceptedIndices() {
        val executor = EntryCommitExecutor()
        var last = ""
        var writes = 0
        var generation = 1L
        val port = object : EntryDocumentCommitPort {
            override fun state() = EntryCommitState(generation, 0, true)
            override fun persist(document: String): EntryPersistenceDecision { writes++; last = document; return EntryPersistenceDecision.SAVED }
        }
        val existing = """[{"secret":"MY======","label":"one"}]"""
        val incoming = """[{"secret":"MY======","label":"one"},{"secret":"MZXQ====","label":"two"},{"secret":"MZXQ====","label":"two"}]"""
        val outcome = executor.importEntries(existing, incoming, 42, port)
        assertEquals(listOf(1), outcome.accepted)
        assertEquals(1, outcome.count)
        assertEquals(1, writes)
        assertEquals(2, EntryModelCodec().decode(last).models!!.size)
        assertTrue(last.contains("\"last_used\":42"))
        assertEquals(0, executor.importEntries(existing, """[{"secret":"MY======","label":"one"}]""", 42, port).count)
        assertEquals(1, writes)
        assertEquals(0, executor.importEntries(existing, "[]", 42, port).count)
        assertEquals(1, writes)
        assertEquals(EntryPersistenceDecision.FAILED, executor.importEntries(existing, "not JSON", 42, port).decision)
        assertEquals(EntryPersistenceDecision.FAILED, executor.importEntries(existing, incoming, -1, port).decision)
        assertEquals(1, writes)
        val stale = object : EntryDocumentCommitPort {
            override fun state() = EntryCommitState(generation, 0, true)
            override fun persist(document: String): EntryPersistenceDecision { generation++; return EntryPersistenceDecision.SAVED }
        }
        assertEquals(EntryPersistenceDecision.STALE,
            executor.importEntries(existing, """[{"secret":"GEZDGNBVGY3TQOJQ","label":"new"}]""", 42, stale).decision)
        val ceiling = (1..EntryDocumentCodec.MAX_ENTRIES).joinToString(",", "[", "]") {
            """{"secret":"MY======","label":"entry$it"}"""
        }
        val overflow = executor.importEntries(ceiling, """[{"secret":"GEZDGNBVGY3TQOJQ","label":"extra"}]""", 42, port)
        assertEquals(EntryPersistenceDecision.FAILED, overflow.decision)
        assertEquals(0, overflow.count)
    }

    @Test fun preparedProposalsCarryTheirOwnSingleUseAdmission() {
        val executor = EntryCommitExecutor()
        val state = EntryCommitState(2, 3, true)
        val source = """[{"secret":"MY======","label":"one"}]"""
        val proposal = assertNotNull(executor.prepareDelete(source, 0, state))
        assertTrue(proposal.document == "[]")
        assertTrue(proposal.current(2, 3, true))
        assertFalse(proposal.current(3, 3, true))
        assertFalse(proposal.current(2, 4, true))
        assertFalse(proposal.current(2, 3, false))
        assertTrue(proposal.complete(2, 3, true))
        assertFalse(proposal.complete(2, 3, true))
        assertNull(executor.prepareDelete(source, 9, state))
        assertNull(executor.prepareDelete("not JSON", 0, state))
        assertNull(executor.prepareDelete(source, 0, EntryCommitState(2, 3, false)))
        val add = assertNotNull(executor.prepareAdd("[]", """[{"secret":"MY======","label":"x"}]""", state))
        assertTrue(add.document.contains("\"x\""))
        val cancelled = assertNotNull(executor.prepareDelete(source, 0, state))
        cancelled.cancel()
        assertFalse(cancelled.complete(2, 3, true))
        assertEquals("EntryProposal(redacted)", add.toString())
    }

    @Test fun wholeDocumentReplacementValidatesBeforeAdmission() {
        val executor = EntryCommitExecutor()
        var last = ""
        var writes = 0
        val port = object : EntryDocumentCommitPort {
            override fun state() = EntryCommitState(1, 0, true)
            override fun persist(document: String): EntryPersistenceDecision {
                writes++; last = document; return EntryPersistenceDecision.SAVED
            }
        }
        assertEquals(EntryPersistenceDecision.SAVED, executor.replaceAll("[]", port))
        assertEquals("[]", last)
        val restored = """[{"secret":"MY======","label":"one"},{"secret":"MZXQ====","label":"two"}]"""
        assertEquals(EntryPersistenceDecision.SAVED, executor.replaceAll(restored, port))
        assertEquals(2, EntryModelCodec().decode(last).models!!.size)
        assertEquals(EntryPersistenceDecision.FAILED, executor.replaceAll("not JSON", port))
        assertEquals(2, writes)
        val stale = object : EntryDocumentCommitPort {
            override fun state() = EntryCommitState(1, 0, true)
            override fun persist(document: String): EntryPersistenceDecision { return EntryPersistenceDecision.SAVED }
        }
        val proposal = assertNotNull(executor.prepareReplaceAll(restored, EntryCommitState(1, 0, true)))
        assertTrue(proposal.current(1, 0, true))
        assertFalse(proposal.current(1, 1, true))
        assertNull(executor.prepareReplaceAll("not JSON", EntryCommitState(1, 0, true)))
        assertFalse(stale.state().permitted.not())
    }

}
