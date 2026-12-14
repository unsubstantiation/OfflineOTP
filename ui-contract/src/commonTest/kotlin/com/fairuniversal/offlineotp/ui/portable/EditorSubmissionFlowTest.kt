package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.*

class EditorSubmissionFlowTest {
    @Test fun invalidAndFailedSubmissionsPermitExplicitRetryButSuccessIsTerminal() {
        val flow = EditorSubmissionFlow()
        var releases = 0; var writes = 0
        fun submit(valid: Boolean, saved: Boolean) = flow.execute({ true }, { true },
            { require(valid); Any() }, { writes++; saved }, { releases++ })
        assertEquals(EditorSubmissionOutcome.INVALID, submit(false, false))
        assertEquals(EditorSubmissionOutcome.FAILED, submit(true, false))
        assertEquals(EditorSubmissionOutcome.SAVED, submit(true, true))
        assertEquals(EditorSubmissionOutcome.STALE, submit(true, true))
        assertEquals(2, writes); assertEquals(2, releases)
    }
    @Test fun reentrantBuildSaveAndCleanupCannotSubmitAgain() {
        val flow = EditorSubmissionFlow()
        fun nested() = flow.execute({ true }, { true }, { Any() }, { error("must not write") }, {})
        val outcome = flow.execute({ true }, { true }, {
            assertEquals(EditorSubmissionOutcome.BUSY, nested()); Any()
        }, {
            assertEquals(EditorSubmissionOutcome.BUSY, nested()); true
        }, { assertEquals(EditorSubmissionOutcome.BUSY, nested()) })
        assertEquals(EditorSubmissionOutcome.SAVED, outcome)
    }
    @Test fun revocationAfterSaveSuppressesSuccessWithoutRepeatingTheWrite() {
        val flow = EditorSubmissionFlow(); var authorized = true; var writes = 0; var cleaned = false
        val result = flow.execute({ authorized }, { authorized }, { Any() }, {
            writes++; authorized = false; true
        }, { cleaned = true })
        assertEquals(EditorSubmissionOutcome.STALE, result)
        assertTrue(cleaned)
        authorized = true
        assertEquals(EditorSubmissionOutcome.STALE, flow.execute({ true }, { true }, { Any() }, { writes++; true }, {}))
        assertEquals(1, writes)
    }
    @Test fun closedDuringBuildNeverPersistsAndThrowingAuthorityNeverLeaksCandidate() {
        val flow = EditorSubmissionFlow(); var cleaned = false
        assertEquals(EditorSubmissionOutcome.STALE, flow.execute({ true }, { true }, { flow.close(); Any() },
            { error("closed") }, { cleaned = true }))
        assertTrue(cleaned)
        val fresh = EditorSubmissionFlow()
        assertEquals(EditorSubmissionOutcome.STALE, fresh.execute({ error("authority") }, { true },
            { error("not admitted") }, { _: Any -> false }, {}))
    }
    @Test fun portableCompletionUsesTheSameCloseVersusRetryDecision() {
        val retry = EditorSubmissionPresentation.completion(EditorSubmissionOutcome.INVALID, "invalid", "failed", "saved", null)
        assertTrue(retry.accepted); assertFalse(retry.closeSurface); assertEquals("invalid", retry.message)
        val saved = EditorSubmissionPresentation.completion(EditorSubmissionOutcome.SAVED, "invalid", "failed", "saved", "not shown")
        assertTrue(saved.closeSurface); assertEquals("saved", saved.message)
    }
}
