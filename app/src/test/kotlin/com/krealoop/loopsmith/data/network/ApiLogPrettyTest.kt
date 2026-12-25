package com.krealoop.loopsmith.data.network

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ApiLogPrettyTest {

    @Test
    fun translatesKnownKeys() {
        val raw = """{"aiygtaghdjo":1,"fodvenhyzmv":"","tnvykmtxwho":{"jrrzpjiacld":true}}"""
        val out = ApiLogPretty.format(raw)
        assertTrue(out.contains("\"status\""))
        assertTrue(out.contains("\"message\""))
        assertTrue(out.contains("\"data\""))
        assertTrue(out.contains("\"polling\""))
        assertTrue(out.contains("true"))
    }

    @Test
    fun decodesUnicodeEscapes() {
        val out = ApiLogPretty.format("{\"fodvenhyzmv\":\"\\u00e9\"}")
        assertTrue(out.contains("\u00e9"))
        assertFalse(out.contains("\\u00e9"))
    }

    @Test
    fun leavesUnknownFieldsUntouched() {
        val out = ApiLogPretty.format("""{"not_an_api_key":1}""")
        assertTrue(out.contains("\"not_an_api_key\""))
    }
}
