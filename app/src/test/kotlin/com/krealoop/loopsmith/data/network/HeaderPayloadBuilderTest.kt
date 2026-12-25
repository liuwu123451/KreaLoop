package com.krealoop.loopsmith.data.network

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Header packaging is a pure function. The sample value assertion structure in KreaVideo.txt is used here:
 * There are three obfuscation headers, the field within the group is the obfuscation name, and the nested group itself is a JSON string.
 */
class HeaderPayloadBuilderTest {

    private val values = HeaderValues(
        authorization = "Bearer abc",
        language = "EN",
        version = "1.0.0",
        packageName = "com.krealoop.loopsmith",
        realPackageName = "com.krealoop.loopsmith",
        localTime = "2024-01-01 12:13:14",
        localTimezone = "-5.5",
        deviceId = "123456",
        adPlatformId = 1,
        adPlatformParam = """{"media_source":"googleadwords_int"}""",
        afMock = true,
    )

    @Test
    fun `packs exactly the three obfuscated groups`() {
        val headers = HeaderPayloadBuilder.build(values)
        assertEquals(
            setOf(HeaderNames.GROUP_SESSION, HeaderNames.GROUP_PACKAGE, HeaderNames.GROUP_DEVICE),
            headers.keys,
        )
    }

    @Test
    fun `session group carries bearer token language and version`() {
        val group = json(HeaderPayloadBuilder.build(values).getValue(HeaderNames.GROUP_SESSION))
        assertEquals("Bearer abc", group.get(HeaderNames.AUTHORIZATION).asString)
        assertEquals("EN", group.get(HeaderNames.LANGUAGE).asString)
        assertEquals("1.0.0", group.get(HeaderNames.VERSION).asString)
    }

    @Test
    fun `package group carries package name`() {
        val group = json(HeaderPayloadBuilder.build(values).getValue(HeaderNames.GROUP_PACKAGE))
        assertEquals(
            "com.krealoop.loopsmith",
            group.get(HeaderNames.PACKAGE_NAME).asString,
        )
    }

    @Test
    fun `device group keeps numeric platform id and nested json string`() {
        val group = json(HeaderPayloadBuilder.build(values).getValue(HeaderNames.GROUP_DEVICE))
        assertEquals(1, group.get(HeaderNames.AD_PLATFORM_ID).asInt)
        assertEquals("1", group.get(HeaderNames.AF_MOCK).asString)
        assertEquals("2024-01-01 12:13:14", group.get(HeaderNames.LOCAL_TIME).asString)

        // Nested groups are strings, not objects: the server parses one layer further based on the string.
        val nestedRaw = group.get(HeaderNames.NESTED_GROUP).asString
        assertTrue(nestedRaw.startsWith("{"))
        val nested = json(nestedRaw)
        assertEquals("123456", nested.get(HeaderNames.DEVICE_ID).asString)
        assertEquals("-5.5", nested.get(HeaderNames.LOCAL_TIMEZONE).asString)
        assertEquals(
            "com.krealoop.loopsmith",
            nested.get(HeaderNames.REAL_PACKAGE_NAME).asString,
        )
        assertEquals(
            """{"media_source":"googleadwords_int"}""",
            nested.get(HeaderNames.AD_PLATFORM_PARAM).asString,
        )
    }

    @Test
    fun `authorization keeps a single bearer prefix`() {
        assertEquals("Bearer abc", HeaderPayloadBuilder.authorizationValue("abc"))
        assertEquals("Bearer abc", HeaderPayloadBuilder.authorizationValue("Bearer abc"))
        assertEquals("", HeaderPayloadBuilder.authorizationValue("   "))
    }

    @Test
    fun `header values stay printable ascii`() {
        val escaped = HeaderPayloadBuilder.headerSafe("""{"k":"中文"}""")
        assertTrue(escaped.all { it.code in 0x20..0x7E })
        assertTrue(escaped.contains("\\u4e2d"))
        assertEquals("a b", HeaderPayloadBuilder.headerSafe("a\r\nb"))
    }

    @Test
    fun `af mock flag is empty when disabled`() {
        val group = json(
            HeaderPayloadBuilder.build(values.copy(afMock = false)).getValue(HeaderNames.GROUP_DEVICE),
        )
        assertEquals("", group.get(HeaderNames.AF_MOCK).asString)
    }

    private fun json(text: String): JsonObject = JsonParser.parseString(text).asJsonObject
}