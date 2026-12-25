package com.krealoop.loopsmith.attribution

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AttributionPayloadTest {

    @Test
    fun `parses payload json object and keeps primitive types`() {
        val map = AttributionPayload.parseJsonObject(
            """{"media_source":"googleadwords_int","campaign":"winter","is_first_launch":true,"rev":1.5}""",
        )
        assertEquals("googleadwords_int", map?.get("media_source"))
        assertEquals(true, map?.get("is_first_launch"))
        assertEquals(1.5, (map?.get("rev") as Number).toDouble(), 0.0)
    }

    @Test
    fun `rejects plain strings`() {
        assertEquals(null, AttributionPayload.parseJsonObject("not json"))
    }

    @Test
    fun `finds appsflyer id from aliases`() {
        assertEquals("abc", AttributionPayload.appsflyerIdOf(mapOf("appsflyer_id" to "abc")))
        assertEquals("xyz", AttributionPayload.appsflyerIdOf(mapOf("uid" to "xyz")))
        assertEquals("", AttributionPayload.appsflyerIdOf(emptyMap()))
    }

    @Test
    fun `adds platform without dropping payload fields`() {
        val merged = AttributionPayload.withPlatform(mapOf("media_source" to "google"), "appsflyer")
        assertEquals("appsflyer", merged["adPlatform_type"])
        assertEquals("google", merged["media_source"])
        assertTrue(merged.size == 2)
    }

    @Test
    fun `extracts platform and payload from mock data object`() {
        val data = com.google.gson.JsonParser.parseString(
            """{"jkjggardird":"appsflyer","gwkevbailfa":{"media_source":"googleadwords_int","campaign":"c1"}}""",
        ).asJsonObject
        val payload = AttributionPayload.findPayload(data)
        assertEquals("googleadwords_int", payload["media_source"])
        assertEquals("c1", payload["campaign"])
        assertEquals("appsflyer", AttributionPayload.findPlatform(data))
    }

    @Test
    fun `mock response envelope is parsed generically`() {
        val root = com.google.gson.JsonParser.parseString(
            """{"aiygtaghdjo":1,"fodvenhyzmv":"","tnvykmtxwho":{"jkjggardird":"appsflyer",
               "gwkevbailfa":{"media_source":"googleadwords_int","is_first_launch":true}}}""",
        ).asJsonObject
        val data = root.getAsJsonObject("tnvykmtxwho")!!
        val payload = AttributionPayload.withPlatform(
            AttributionPayload.findPayload(data),
            AttributionPayload.findPlatform(data),
        )
        assertEquals("appsflyer", payload["adPlatform_type"])
        assertEquals("googleadwords_int", payload["media_source"])
        assertEquals(true, payload["is_first_launch"])
    }

    @Test
    fun `mock payload may be a json string instead of an object`() {
        val data = com.google.gson.JsonParser.parseString(
            """{"platform":"google","fields":"{\"media_source\":\"google\",\"campaign\":\"c2\"}"}""",
        ).asJsonObject
        val payload = AttributionPayload.findPayload(data)
        assertEquals("google", payload["media_source"])
        assertEquals("c2", payload["campaign"])
    }
}
