package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.Utilities.InputPolicy
import java.awt.image.BufferedImage
import java.io.File
import java.nio.file.Files
import java.util.concurrent.Executor
import java.util.concurrent.RejectedExecutionException
import org.junit.Assert.assertNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopQrImageReadTest {
    private class TrackingImage : BufferedImage(4, 4, TYPE_INT_RGB) {
        var flushed = false
        override fun flush() {
            flushed = true
            super.flush()
        }
    }

    @Test fun cameraCaptureUsesExplicitReviewAndDropsCancelledResults() {
        val worker = ManualExecutor(); val ui = ManualExecutor()
        val reader = DesktopQrImageRead(worker, ui::execute, {})
        var captures = 0
        assertTrue(reader.submitCapture({ true }) { permitted -> captures++; assertTrue(permitted()); "camera-uri" })
        worker.run(); assertFalse(reader.ready)
        ui.run(); assertTrue(reader.ready)
        assertEquals("camera-uri", reader.take()); assertNull(reader.take())
        reader.submitCapture({ true }) { permitted ->
            reader.clear(); assertFalse(permitted()); "late-secret"
        }
        worker.run()
        assertFalse(reader.ready)
        assertEquals(1, captures)
        reader.close()
    }
    @Test fun workerResultRequiresUiDeliveryAndExplicitOneTimeConsumption() {
        val worker = ManualExecutor(); val ui = ManualExecutor(); var decodes = 0
        val reader = DesktopQrImageRead(worker, ui::execute, {}, { decodes++; "secret-uri" })
        assertTrue(reader.submit(File("unused")) { true })
        assertTrue(reader.busy)
        assertFalse(reader.submit(File("duplicate")) { true })
        assertEquals(0, decodes)
        worker.run(); assertFalse(reader.ready)
        ui.run(); assertTrue(reader.ready); assertFalse(reader.busy)
        assertEquals("secret-uri", reader.take()); assertTrue(reader.take() == null)
        reader.close()
    }
    @Test fun cancellationBeforeWorkAndBeforeDeliveryDropsResults() {
        for (beforeWork in listOf(false, true)) {
            val worker = ManualExecutor(); val ui = ManualExecutor(); var decodes = 0
            val reader = DesktopQrImageRead(worker, ui::execute, {}, { decodes++; "secret" })
            reader.submit(File("unused")) { true }
            if (beforeWork) reader.clear()
            worker.run()
            if (!beforeWork) { reader.clear(); ui.run() }
            assertEquals(if (beforeWork) 0 else 1, decodes)
            assertFalse(reader.ready); assertFalse(reader.busy); assertTrue(reader.take() == null)
            reader.close()
        }
    }
    @Test fun closeDuringDecodeAndExpiredDeliveryNeverExposePayload() {
        for (duringDecode in listOf(false, true)) {
            val worker = ManualExecutor(); val ui = ManualExecutor(); var active = true
            lateinit var reader: DesktopQrImageRead
            reader = DesktopQrImageRead(worker, ui::execute, {}, {
                if (duringDecode) reader.close()
                "secret"
            })
            reader.submit(File("unused")) { active }
            worker.run(); active = false
            if (!duringDecode) ui.run()
            assertFalse(reader.ready); assertTrue(reader.take() == null)
            reader.close()
            assertFalse(reader.submit(File("unused")) { true })
        }
    }
    @Test fun staleDeliveryCannotOverwriteNewSelection() {
        val worker = ManualExecutor(); val ui = ManualExecutor()
        val reader = DesktopQrImageRead(worker, ui::execute, {}, { it.name })
        reader.submit(File("old")) { true }; worker.run(); reader.clear()
        reader.submit(File("new")) { true }; worker.run()
        ui.run(); assertFalse(reader.ready)
        ui.run(); assertEquals("new", reader.take())
        reader.close()
    }
    @Test fun invalidNullOversizedAndThrowingDecodersReportOnlyFailure() {
        for (result in listOf(null, "", " ", "x".repeat(InputPolicy.MAX_URI_CHARS + 1))) {
            val worker = ManualExecutor(); val ui = ManualExecutor()
            val reader = DesktopQrImageRead(worker, ui::execute, {}, { result })
            reader.submit(File("unused")) { true }; worker.run(); ui.run()
            assertTrue(reader.failed); assertFalse(reader.ready); assertFalse(reader.busy)
            reader.close()
        }
        val worker = ManualExecutor(); val ui = ManualExecutor()
        val reader = DesktopQrImageRead(worker, ui::execute, {}, { throw IllegalArgumentException("private") })
        reader.submit(File("unused")) { true }; worker.run(); ui.run()
        assertTrue(reader.failed); assertTrue(reader.take() == null); reader.close()
    }
    @Test fun rejectedWorkerAndDispatcherCannotPublishSecrets() {
        val reader = DesktopQrImageRead(Executor { throw RejectedExecutionException() }, {}, {}, { "secret" })
        reader.submit(File("unused")) { true }
        assertTrue(reader.failed); assertFalse(reader.busy); assertFalse(reader.ready); reader.close()
        val worker = ManualExecutor()
        val rejected = DesktopQrImageRead(worker, { throw RejectedExecutionException() }, {}, { "secret" })
        rejected.submit(File("unused")) { true }; worker.run()
        assertFalse(rejected.ready); assertTrue(rejected.take() == null); rejected.close()
    }
    @Test fun reentrantBusyNotificationCannotStartASecondCapture() {
        val worker = ManualExecutor(); val ui = ManualExecutor()
        lateinit var reader: DesktopQrImageRead
        var checking = false
        reader = DesktopQrImageRead(worker, ui::execute, {
            if (!checking) {
                checking = true
                try { assertFalse(reader.submit(File("nested")) { true }) }
                finally { checking = false }
            }
        }, { it.name })
        assertTrue(reader.submit(File("first")) { true })
        assertEquals(1, worker.tasks.size)
        // Stop observing before normal completion, where a new capture is legitimately allowed.
        checking = true
        worker.run(); ui.run()
        assertEquals("first", reader.take())
        reader.close()
    }

    @Test fun authorizationReplacementCannotClearANewerCapture() {
        val worker = ManualExecutor(); val ui = ManualExecutor()
        val reader = DesktopQrImageRead(worker, ui::execute, {}, { it.name })
        var replace = false
        reader.submit(File("old")) {
            if (replace) {
                replace = false
                reader.clear()
                assertTrue(reader.submit(File("new")) { true })
            }
            true
        }
        worker.run(); replace = true; ui.run()
        assertTrue(reader.busy)
        worker.run(); ui.run()
        assertEquals("new", reader.take())
        reader.close()
    }

    @Test fun capturedBitmapUsesExplicitReviewAndReleasesAfterDecode() {
        val worker = ManualExecutor(); val ui = ManualExecutor(); val image = TrackingImage()
        var decodes = 0
        val reader = DesktopQrImageRead(worker, ui::execute, {}, decodeImage = {
            decodes++
            "screen-region-uri"
        })
        assertTrue(reader.submitImage(image) { true })
        worker.run()
        assertFalse(reader.ready)
        assertTrue(image.flushed)
        ui.run()
        assertTrue(reader.ready)
        assertEquals("screen-region-uri", reader.take())
        assertEquals(1, decodes)
        reader.close()
    }

    @Test fun cancelledCapturedBitmapIsReleasedWithoutPublishingPayload() {
        for (cancelBeforeWork in listOf(false, true)) {
            val worker = ManualExecutor(); val ui = ManualExecutor(); val image = TrackingImage()
            var decodes = 0
            val reader = DesktopQrImageRead(worker, ui::execute, {}, decodeImage = {
                decodes++
                "late-secret"
            })
            assertTrue(reader.submitImage(image) { true })
            if (cancelBeforeWork) reader.clear()
            worker.run()
            if (!cancelBeforeWork) { reader.clear(); ui.run() }
            assertEquals(if (cancelBeforeWork) 0 else 1, decodes)
            assertTrue(image.flushed)
            assertFalse(reader.ready)
            assertNull(reader.take())
            reader.close()
        }
    }

    @Test fun realReaderRejectsNonImageWithoutDependingOnZxing() {
        val file = Files.createTempFile("qr-invalid-", ".txt").toFile()
        val worker = ManualExecutor(); val ui = ManualExecutor()
        val reader = DesktopQrImageRead(worker, ui::execute, {})
        try {
            file.writeText("not an image")
            reader.submit(file) { true }; worker.run(); ui.run()
            assertTrue(reader.failed); assertFalse(reader.ready)
        } finally { reader.close(); file.delete() }
    }
}
