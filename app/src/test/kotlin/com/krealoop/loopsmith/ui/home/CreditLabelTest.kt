package com.krealoop.loopsmith.ui.home

import org.junit.Assert.assertEquals
import org.junit.Test

class CreditLabelTest {

    @Test
    fun zero_uses_singular() {
        assertEquals("Credit", creditLabel(0.0))
    }

    @Test
    fun one_uses_singular() {
        assertEquals("Credit", creditLabel(1.0))
    }

    @Test
    fun decimals_above_one_use_plural() {
        assertEquals("Credits", creditLabel(1.5))
    }

    @Test
    fun whole_numbers_above_one_use_plural() {
        assertEquals("Credits", creditLabel(2.0))
    }
}
