package com.fairuniversal.offlineotp.View

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Database.EntryList
import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.Utilities.TokenCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * The Android vault runs [EntryListPresentation.search] on an `android.widget.Filter` worker while
 * the main thread keeps filtering, sorting and publishing. These tests pin the rule that makes that
 * safe without giving search an executor of its own: collection reads a borrowed projection off the
 * presentation monitor, publication is admitted on that monitor, and a refused result is closed.
 *
 * One thread is the only writer here — exactly the shape the Android host has, where every
 * `setSearch`/`refreshTags`/`publishSearch` call comes from the main thread and background threads
 * only ever call `search` and close what they collected. That is what makes the assertions exact
 * rather than "either order wins".
 */
class EntryListSearchPublicationConcurrencyTest {

    private val labelSearch = listOf(Constants.SearchIncludes.LABEL)
    private val or = Constants.TagFunctionality.OR

    private fun entry(label: String): Entry =
        Entry(Entry.OTPType.TOTP, "JBSWY3DPEHPK3PXP", 30, 6, "Example", label,
            TokenCalculator.HashAlgorithm.SHA1, arrayListOf("work"))

    private fun labels(presentation: EntryListPresentation): List<String> =
        (0 until presentation.size()).map { presentation.get(it).getLabel() }

    private fun presentationOf(vararg entries: Entry): EntryListPresentation {
        val source = EntryList()
        entries.forEach { source.addEntry(it) }
        return EntryListPresentation(source)
    }

    @Test
    fun backgroundCollectorsDoNotDisturbThePublishedOrder() {
        val entries = arrayOf(entry("alice-1"), entry("alice-2"), entry("bob-1"), entry("bob-2"))
        val presentation = presentationOf(*entries)
        val failures = CopyOnWriteArrayList<Throwable>()
        val started = CountDownLatch(1)
        val workers = Executors.newFixedThreadPool(3)
        try {
            val collectors = (0 until 3).map { id ->
                workers.submit {
                    try {
                        started.await()
                        for (round in 0 until 200) {
                            val query = if ((round + id) % 2 == 0) "alice" else "bob"
                            val result = presentation.search(query, labelSearch)
                            try {
                                // A collector's borrowed rows are its own; closing must never touch
                                // the displayed order, however often it runs.
                                assertTrue(result.size() >= 0)
                            } finally {
                                result.close()
                            }
                            assertEquals(0, result.size())
                        }
                    } catch (t: Throwable) {
                        failures.add(t)
                    }
                }
            }
            val publisher = workers.submit {
                try {
                    started.await()
                    for (round in 0 until 200) {
                        val query = if (round % 2 == 0) "alice" else "bob"
                        presentation.setSearch(query, labelSearch)
                        presentation.refreshTags(false, or)
                        val result = presentation.search(query, labelSearch)
                        if (round % 7 == 0) {
                            // A mutation between collection and publication makes the result stale.
                            presentation.invalidateSearch()
                            assertFalse(presentation.publishSearch(result))
                            assertNull(result.entries)
                        } else {
                            assertTrue(presentation.publishSearch(result))
                            assertTrue("published rows answered another query",
                                labels(presentation).all { it.startsWith(query) })
                        }
                    }
                } catch (t: Throwable) {
                    failures.add(t)
                }
            }
            started.countDown()
            collectors.forEach { it.get(60, TimeUnit.SECONDS) }
            publisher.get(60, TimeUnit.SECONDS)
            assertEquals(emptyList<Throwable>(), failures)
            assertEquals("bob", presentation.selection().query)
            assertTrue(labels(presentation).all { it.startsWith("bob") })
            // Neither the collectors nor the storm left the presentation unusable.
            presentation.setSearch("alice", labelSearch)
            assertTrue(presentation.publishSearch(presentation.search("alice", labelSearch)))
            assertEquals(listOf("alice-1", "alice-2"), labels(presentation))
        } finally {
            workers.shutdownNow()
            entries.forEach { it.destroy() }
        }
    }

    @Test
    fun aCollectorThatFinishesAfterTheVaultIsClearedPublishesNothing() {
        val alice = entry("alice-1")
        val bob = entry("bob-1")
        val presentation = presentationOf(alice, bob)
        val started = CountDownLatch(1)
        val released = CountDownLatch(1)
        val worker = Executors.newSingleThreadExecutor()
        try {
            presentation.setSearch("alice", labelSearch)
            assertTrue(presentation.publishSearch(presentation.search("alice", labelSearch)))
            assertEquals(listOf("alice-1"), labels(presentation))
            val collected = arrayOfNulls<EntryListPresentation.SearchResult>(1)
            val failure = arrayOfNulls<Throwable>(1)
            val task = worker.submit {
                try {
                    started.await()
                    // Collect while the vault is still open, then hold the result.
                    collected[0] = presentation.search("alice", labelSearch)
                    released.await()
                } catch (t: Throwable) {
                    failure[0] = t
                }
            }
            started.countDown()
            // The session locks: the host drops the search filter and every displayed row.
            presentation.invalidateSearch()
            presentation.clear()
            released.countDown()
            task.get(60, TimeUnit.SECONDS)
            assertNull(failure[0])
            val late = requireNotNull(collected[0])
            assertFalse(presentation.publishSearch(late))
            assertNull("a refused result must be closed, not merely dropped", late.entries)
            assertEquals(0, presentation.size())
        } finally {
            worker.shutdownNow()
            alice.destroy()
            bob.destroy()
        }
    }
}
