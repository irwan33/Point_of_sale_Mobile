package com.ubykasir.pos.ui.state

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class QueryTest {
    private fun TestScope.query(intervalMs: Long? = null, staleMs: Long = 10_000, fetch: suspend () -> Int) =
        Query(backgroundScope, intervalMs, staleMs, now = { testScheduler.currentTime }, fetch = fetch)

    @Test
    fun loadsWhenObservedAndPollsOnInterval() = runTest {
        var calls = 0
        val query = query(intervalMs = 10_000) { ++calls }
        assertEquals(0, calls)

        val job = backgroundScope.launch { query.state.collect {} }
        runCurrent()
        assertEquals(1, query.value.data)

        advanceTimeBy(10_001)
        assertEquals(2, query.value.data)

        // Tanpa pengamat (aplikasi di latar belakang) polling berhenti setelah 5 detik.
        job.cancel()
        advanceTimeBy(60_000)
        assertEquals(2, calls)
    }

    @Test
    fun retriesOnceThenKeepsOldDataWithError() = runTest {
        var calls = 0
        var failing = false
        val query = query { calls++; if (failing) error("Server sibuk") else calls }
        backgroundScope.launch { query.state.collect {} }
        runCurrent()
        assertEquals(1, query.value.data)

        failing = true
        query.refresh()
        runCurrent()
        advanceTimeBy(1_001)
        assertEquals(3, calls) // percobaan awal + satu ulangan
        assertEquals(1, query.value.data)
        assertEquals("Server sibuk", query.value.error)
    }

    @Test
    fun freshDataIsNotRefetchedOnResubscribeButRefreshIs() = runTest {
        var calls = 0
        val query = query(staleMs = 10_000) { ++calls }
        var job = backgroundScope.launch { query.state.collect {} }
        runCurrent()
        job.cancel()
        advanceTimeBy(6_000)

        job = backgroundScope.launch { query.state.collect {} }
        runCurrent()
        assertEquals(1, calls)

        query.refresh()
        runCurrent()
        assertEquals(2, calls)
        assertNull(query.value.error)
        job.cancel()
    }
}
