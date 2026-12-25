package com.krealoop.loopsmith.data.network

/**
 * Turns the obfuscated API payload into a readable, plain-text log line.
 *
 * - `\uXXXX` escapes are decoded back to real characters.
 * - Object keys known from GeneratedApiModels.kt become `readable_name [original_key]`.
 * - Values and unknown keys are left exactly as received, so the log is still useful for
 *   matching the API document.
 */
internal object ApiLogPretty {

    private val unicodeEscape = Regex("""\\u([0-9a-fA-F]{4})""")

    private val keyPattern: Regex by lazy {
        val alternatives = LOG_FIELD_LABELS.keys
            .sortedByDescending { it.length }
            .joinToString("|") { Regex.escape(it) }
        Regex("\"($alternatives)\"(\\s*):")
    }

    fun format(body: String): String {
        if (body.isBlank()) return body
        return keyPattern.replace(decodeUnicode(body)) { match ->
            val key = match.groupValues[1]
            val label = LOG_FIELD_LABELS[key] ?: key
            "\"$label\"${match.groupValues[2]}:"
        }
    }

    private fun decodeUnicode(value: String): String {
        if (!value.contains("\\u")) return value
        return unicodeEscape.replace(value) { match ->
            match.groupValues[1].toInt(16).toChar().toString()
        }
    }
}
