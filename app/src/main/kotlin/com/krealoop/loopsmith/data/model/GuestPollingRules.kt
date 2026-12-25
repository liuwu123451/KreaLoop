package com.krealoop.loopsmith.data.model

/** Pure guest rollout polling rules shared by startup and home polling. */
object GuestPollingRules {

    /**
     * HideMode 1 ends guest-account polling immediately. Any other hide mode keeps the
     * previous status / should-poll rules, which stay open until hide mode becomes 1.
     */
    fun shouldKeepPolling(status: Long, polling: Boolean, hideMode: Long): Boolean {
        if (hideMode == 1L) return false
        return status == 0L || polling || hideMode != 1L
    }

    /** The rollout is complete only for status=1, polling=false and hide mode=1. */
    fun isTerminal(status: Long, polling: Boolean, hideMode: Long): Boolean =
        status == 1L && !polling && hideMode == 1L
}
