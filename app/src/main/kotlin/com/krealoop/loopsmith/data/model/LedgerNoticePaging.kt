package com.krealoop.loopsmith.data.model

/**
 * Page walk used when a push notice points at a ledger record that is not on the first page
 * (the fund-history API only filters by page, so the record has to be paged in).
 *
 * The walk starts on page 2 — page 1 was just loaded — keeps going while each page comes back
 * full, and stops on a short/empty page or once [maxPages] extra pages were fetched.
 */
object LedgerNoticePaging {

    class Walk internal constructor(
        private val pageSize: Int,
        private val maxPages: Int,
    ) {
        /** First page to request after page 1. */
        val firstPage: Int = 2

        /** Next page to request, or null when the walk is over. */
        fun next(loadedRows: Int, pagesFetched: Int, page: Int): Int? = when {
            pagesFetched >= maxPages -> null
            loadedRows <= 0 || loadedRows < pageSize -> null
            else -> page + 1
        }
    }

    fun walk(pageSize: Int, maxPages: Int): Walk = Walk(pageSize, maxPages)
}
