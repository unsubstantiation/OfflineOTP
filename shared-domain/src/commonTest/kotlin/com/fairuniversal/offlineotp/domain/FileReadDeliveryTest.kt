package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class FileReadDeliveryTest {
    @Test fun cancellationWipesAndRejectsLateWork() {
        val delivery = FileReadDelivery(8)
        val bytes = byteArrayOf(1, 2)
        assertTrue(delivery.offer(bytes))
        delivery.cancel()
        assertContentEquals(byteArrayOf(0, 0), bytes)
        val late = byteArrayOf(3)
        assertFalse(delivery.offer(late))
        assertEquals(0, late[0].toInt(), "late bytes wiped")
        assertNull(delivery.take())
    }
    @Test fun boundedDeliveryTransfersExactlyOnceAndRejectsDuplicates() {
        val delivery = FileReadDelivery(2)
        val bytes = byteArrayOf(1, 2)
        assertTrue(delivery.offer(bytes))
        val duplicate = byteArrayOf(3)
        assertFalse(delivery.offer(duplicate))
        assertEquals(0, duplicate[0].toInt(), "duplicate bytes wiped")
        assertTrue(bytes === delivery.take())
        assertNull(delivery.take())
        val oversized = byteArrayOf(1, 2, 3)
        val next = FileReadDelivery(2)
        assertTrue(next.offer(oversized))
        assertContentEquals(ByteArray(3), oversized)
        assertNull(next.take())
        assertFailsWith<IllegalArgumentException> { FileReadDelivery(0) }
    }
}
