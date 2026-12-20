package com.fairuniversal.offlineotp.Utilities

import com.fairuniversal.offlineotp.domain.OperationHandoff
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.Callable
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * The shared handoff under real contention.
 *
 * `PortableOperationHandoffTest` pins the rules one call at a time; these pin them when two threads
 * disagree, which is the situation the locks exist for. Every desktop and Android hardware operation
 * now crosses this object with a live PIN, a vault key or a detached entry inside it, and a race that
 * delivered twice or wiped a buffer the worker was reading would be invisible to a single-threaded
 * test.
 *
 * The races are repeated because most interleavings only appear some of the time; a failure here is
 * still a real failure, not a flaky test, because every assertion is an invariant that holds for
 * *all* interleavings.
 */
class OperationHandoffConcurrencyTest {
    /** A stand-in secret that records how often it was wiped. */
    private class Secret {
        val wipes = AtomicInteger(0)
        val pin = charArrayOf('1', '2', '3', '4')
    }

    private fun handoff(secret: Secret, released: AtomicInteger = AtomicInteger()) =
        OperationHandoff<Secret, String>(
            secret, JvmOperationLock(),
            wipe = { tracked -> tracked.wipes.incrementAndGet(); tracked.pin.fill(' ') },
            discard = { released.incrementAndGet() }
        )

    /** Runs [action] on [threads] threads released together, returning their results in order. */
    private fun <T> race(threads: Int, action: (Int) -> T): List<T> {
        val pool = Executors.newFixedThreadPool(threads)
        val start = CountDownLatch(1)
        val waiting = CountDownLatch(threads)
        try {
            val futures = (0 until threads).map { index ->
                pool.submit(Callable {
                    waiting.countDown()
                    start.await(5, TimeUnit.SECONDS)
                    action(index)
                })
            }
            assertTrue("all racers must reach the start line", waiting.await(5, TimeUnit.SECONDS))
            start.countDown()
            return futures.map { it.get(10, TimeUnit.SECONDS) }
        } finally {
            pool.shutdownNow()
        }
    }

    @Test
    fun onlyOneThreadEverTakesTheInput() {
        repeat(200) {
            val secret = Secret()
            val handoff = handoff(secret)
            val winners = race(8) { handoff.take() }
            assertEquals("exactly one racer takes the input", 1, winners.count { it != null })
            assertEquals("a taken input is not wiped from under its owner", 0, secret.wipes.get())
        }
    }

    @Test
    fun aResultIsEitherDeliveredOrReleasedExactlyOnce() {
        repeat(200) {
            val released = AtomicInteger()
            val handoff = handoff(Secret(), released)
            val offered = race(2) { index ->
                if (index == 0) handoff.offer("result") else { handoff.cancel(); false }
            }
            val delivered = if (handoff.takeResult() != null) 1 else 0
            assertEquals(
                "an offered result is delivered once or released once, never both or neither",
                1, delivered + released.get()
            )
            // `offered[0]` is false only when the cancel won the race first.
            assertTrue(offered[0] || released.get() == 1)
        }
    }

    @Test
    fun theInputIsEitherTakenOrWipedAndNeverBoth() {
        repeat(200) {
            val secret = Secret()
            val handoff = handoff(secret)
            val taken = race(2) { index -> if (index == 0) handoff.take() else { handoff.cancel(); null } }[0]
            if (taken == null) {
                assertEquals("an input nobody took is wiped once", 1, secret.wipes.get())
            } else {
                assertEquals("an input a worker holds is never wiped by a cancel", 0, secret.wipes.get())
                taken.pin.fill(' ')
            }
        }
    }

    @Test
    fun concurrentCancellationWipesAtMostOnce() {
        repeat(100) {
            val secret = Secret()
            val handoff = handoff(secret)
            race(4) { handoff.cancel(); true }
            assertEquals("idempotent cancellation holds under contention", 1, secret.wipes.get())
            assertNull(handoff.take())
        }
    }

    @Test
    fun noPathLeavesTheLockHeld() {
        // A leaked lock is a deadlock, and the `race` timeouts are what catch it: each round must
        // finish within ten seconds even though all four entry points contend at once.
        for (round in 0 until 20) {
            val handoff = handoff(Secret())
            race(4) { index ->
                when (index) {
                    0 -> handoff.take()
                    1 -> handoff.offer("result")
                    2 -> handoff.takeResult()
                    else -> handoff.cancel()
                }
                true
            }
            // Every entry point stays reachable after a contended round.
            handoff.take()
            handoff.takeResult()
            handoff.cancel()
            assertTrue("round $round", handoff.isCanceled())
        }
    }
}
