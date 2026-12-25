package com.krealoop.loopsmith.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Page walk used when a notice points at a ledger record that is not on the first page:
 * start at page 2, keep going while pages come back full, and stop on a short page or the cap.
 */
class LedgerNoticePagingTest {

    @Test
    fun `starts on the second page`() {
        val walk = LedgerNoticePaging.walk(pageSize = 20, maxPages = 5)
        assertEquals(2, walk.firstPage)
    }

    @Test
    fun `a full page advances the walk`() {
        val walk = LedgerNoticePaging.walk(pageSize = 20, maxPages = 5)
        assertEquals(3, walk.next(loadedRows = 20, pagesFetched = 1, page = 2))
    }

    @Test
    fun `a short page ends the walk`() {
        val walk = LedgerNoticePaging.walk(pageSize = 20, maxPages = 5)
        assertNull(walk.next(loadedRows = 7, pagesFetched = 1, page = 2))
        assertNull(walk.next(loadedRows = 0, pagesFetched = 1, page = 2))
    }

    @Test
    fun `the cap ends the walk even on full pages`() {
        val walk = LedgerNoticePaging.walk(pageSize = 20, maxPages = 5)
        assertNull(walk.next(loadedRows = 20, pagesFetched = 5, page = 6))
    }
}
