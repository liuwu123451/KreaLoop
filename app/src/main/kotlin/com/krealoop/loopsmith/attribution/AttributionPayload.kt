package com.krealoop.loopsmith.attribution

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.JsonPrimitive

/**
 * Utility functions for attributing payloads.
 *
 * Need to be compatible with two inputs at the same time:
 * - AppsFlyer SDK callback: `Map<String, Any>`, key is `media_source` / `campaign` / `af_status` and so on
 * - Simulate attribution interface: data is an object (or JSON string), and the key is determined by the test server configuration table
 */
object AttributionPayload {

    /** There are several common keys for the client's AppsFlyer ID, and the first non-empty value is taken according to priority. */
    private val APPSFLYER_ID_KEYS = listOf("appsflyer_id", "af_id", "uid", "gps_adid")

    /** Chinese aliases used by the test server, written as escapes to keep source ASCII-only. */
    private val APPSFLYER_ID_ALIASES = mapOf(
        "\u5e94\u7528id" to "appsflyer_id",
        "\u5e94\u7528ID" to "appsflyer_id",
        "\u8bbe\u5907id" to "appsflyer_id",
        "\u7528\u6237id" to "appsflyer_id",
    )

    private fun normalizedKey(key: String): String {
        val trimmed = key.trim()
        return APPSFLYER_ID_ALIASES[trimmed]
            ?: APPSFLYER_ID_ALIASES.entries.firstOrNull {
                it.key.equals(trimmed, ignoreCase = true)
            }?.value
            ?: trimmed
    }

    /** Attribution platform field, write back the payload to facilitate server identification. */
    private const val PLATFORM_KEY = "adPlatform_type"

    fun jsonElementToMap(element: JsonElement?): Map<String, Any?> {
        if (element == null || element.isJsonNull) return emptyMap()
        if (element.isJsonObject) return jsonObjectToMap(element.asJsonObject)
        if (element.isJsonPrimitive) {
            val primitive = element.asJsonPrimitive
            if (primitive.isString) return parseJsonObject(primitive.asString).orEmpty()
            return emptyMap()
        }
        return emptyMap()
    }

    /** Parses a string of the form `{"a":1}`; returns null if it is not an object. */
    fun parseJsonObject(text: String): Map<String, Any?>? {
        val trimmed = text.trim()
        if (!trimmed.startsWith("{")) return null
        val element = runCatching { JsonParser.parseString(trimmed) }.getOrNull() ?: return null
        if (!element.isJsonObject) return null
        return jsonObjectToMap(element.asJsonObject)
    }

    fun jsonObjectToMap(obj: JsonObject): Map<String, Any?> {
        val map = linkedMapOf<String, Any?>()
        obj.entrySet().forEach { (key, value) -> map[key] = value.toPlainValue() }
        return map
    }

    /** Find the first "Platform Identification" string from data, which is compatible with field name changes. */
    fun findPlatform(data: JsonObject): String {
        return data.entrySet()
            .firstOrNull { (_, value) ->
                value.isJsonPrimitive && value.asJsonPrimitive.isString &&
                    value.asString.length in 2..32 && !value.asString.startsWith("{")
            }
            ?.value?.asString.orEmpty()
    }

    /** Find the attribution parameter field (object or JSON string) from data. */
    fun findPayload(data: JsonObject): Map<String, Any?> {
        data.entrySet().forEach { (_, value) ->
            val map = jsonElementToMap(value)
            if (map.isNotEmpty()) return map
        }
        return emptyMap()
    }

    /**
     * Returns the payload exactly as it appears in the response: a JSON object is serialized
     * without changing its fields, and a JSON string is returned verbatim.
     */
    fun findRawPayload(data: JsonObject): String? {
        data.entrySet().forEach { (_, value) ->
            if (value.isJsonObject && value.asJsonObject.size() > 0) {
                return value.asJsonObject.toString()
            }
            if (value.isJsonPrimitive && value.asJsonPrimitive.isString) {
                val text = value.asString
                if (text.trim().startsWith("{")) return text
            }
        }
        return null
    }

    fun withPlatform(payload: Map<String, Any?>, platform: String): Map<String, Any?> {
        if (platform.isBlank()) return payload
        return payload + (PLATFORM_KEY to platform)
    }

    fun appsflyerIdOf(payload: Map<String, Any?>): String =
        APPSFLYER_ID_KEYS.firstNotNullOfOrNull { key ->
            payload[key]?.toString()?.takeIf { it.isNotBlank() }
                ?: payload.entries.firstOrNull { normalizedKey(it.key) == key }
                    ?.value?.toString()?.takeIf { it.isNotBlank() }
        }.orEmpty()

    private fun JsonElement.toPlainValue(): Any? = when {
        isJsonNull -> null
        isJsonObject -> asJsonObject.toString()
        isJsonArray -> asJsonArray.toString()
        isJsonPrimitive -> asJsonPrimitive.toPlainValue()
        else -> null
    }

    private fun JsonPrimitive.toPlainValue(): Any? = when {
        isBoolean -> asBoolean
        isNumber -> asNumber
        else -> asString
    }
}