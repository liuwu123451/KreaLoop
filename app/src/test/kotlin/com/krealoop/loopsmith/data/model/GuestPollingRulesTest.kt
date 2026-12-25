package com.krealoop.loopsmith.data.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GuestPollingRulesTest {

    @Test
    fun statusZeroKeepsPollingWhenHideModeIsNotOne() {
        assertTrue(GuestPollingRules.shouldKeepPolling(status = 0L, polling = false, hideMode = 0L))
        assertFalse(GuestPollingRules.shouldKeepPolling(status = 0L, polling = false, hideMode = 1L))
        assertFalse(GuestPollingRules.isTerminal(status = 0L, polling = false, hideMode = 1L))
    }

    @Test
    fun hideModeOneStopsPollingEvenWhileShouldPollIsTrue() {
        assertFalse(GuestPollingRules.shouldKeepPolling(status = 1L, polling = true, hideMode = 1L))
        assertFalse(GuestPollingRules.shouldKeepPolling(status = 0L, polling = true, hideMode = 1L))
        assertTrue(GuestPollingRules.shouldKeepPolling(status = 1L, polling = true, hideMode = 0L))
        assertFalse(GuestPollingRules.isTerminal(status = 1L, polling = true, hideMode = 1L))
    }

    @Test
    fun hideModeNotOneKeepsPolling() {
        assertTrue(GuestPollingRules.shouldKeepPolling(status = 1L, polling = false, hideMode = 0L))
        assertTrue(GuestPollingRules.shouldKeepPolling(status = 1L, polling = false, hideMode = 2L))
    }

    @Test
    fun onlyStatusOnePollFalseHideOneIsTerminal() {
        assertTrue(GuestPollingRules.isTerminal(status = 1L, polling = false, hideMode = 1L))
        assertFalse(GuestPollingRules.shouldKeepPolling(status = 1L, polling = false, hideMode = 1L))
    }
}
