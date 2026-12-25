package com.krealoop.loopsmith.data.network

import com.google.gson.JsonObject

/**
 * All raw values needed to assemble the three obfuscated headers.
 *
 * This is deliberately made into pure data and does not depend on Android, making it easier to assert the header structure in JVM unit tests.
 */
data class HeaderValues(
    val authorization: String = "",
    val language: String = "EN",
    val version: String = "1.0.0",
    val packageName: String = "",
    val realPackageName: String = "",
    val localTime: String = "",
    val localTimezone: String = "",
    val deviceId: String = "",
    val adPlatformId: Int = ApiConfig.AD_PLATFORM_ID,
    val adPlatformParam: String = "",
    val afMock: Boolean = false,
)

/**
 * Pack the business fields into three headers: `otsiuvujyvc` / `cfgeeqzlpex` / `nynbxlddgbm` according to the convention of KreaVideo.txt.
 */
object HeaderPayloadBuilder {

    fun build(values: HeaderValues): Map<String, String> {
        val nested = JsonObject().apply {
            addProperty(HeaderNames.AD_PLATFORM_PARAM, values.adPlatformParam)
            addProperty(HeaderNames.DEVICE_ID, values.deviceId)
            addProperty(HeaderNames.LOCAL_TIMEZONE, values.localTimezone)
            addProperty(HeaderNames.REAL_PACKAGE_NAME, values.realPackageName)
        }

        val sessionGroup = JsonObject().apply {
            addProperty(HeaderNames.AUTHORIZATION, authorizationValue(values.authorization))
            addProperty(HeaderNames.LANGUAGE, values.language)
            addProperty(HeaderNames.VERSION, values.version)
        }

        val packageGroup = JsonObject().apply {
            addProperty(HeaderNames.PACKAGE_NAME, values.packageName)
        }

        val deviceGroup = JsonObject().apply {
            addProperty(HeaderNames.LOCAL_TIME, values.localTime)
            // In the example, dpznaqpkniv is a number, not a string.
            addProperty(HeaderNames.AD_PLATFORM_ID, values.adPlatformId)
            addProperty(HeaderNames.AF_MOCK, if (values.afMock) "1" else "")
            addProperty(HeaderNames.NESTED_GROUP, nested.toString())
        }

        val headers = linkedMapOf(
            HeaderNames.GROUP_SESSION to headerSafe(sessionGroup.toString()),
            HeaderNames.GROUP_PACKAGE to headerSafe(packageGroup.toString()),
            HeaderNames.GROUP_DEVICE to headerSafe(deviceGroup.toString()),
        )
        if (ApiConfig.SEND_LEGACY_HEADERS) {
            headers += legacyHeaders(values)
        }
        return headers
    }

    /** The original name of the plain text header is only opened when the troubleshooting server cannot read the obfuscated header. */
    fun legacyHeaders(values: HeaderValues): Map<String, String> = linkedMapOf(
        HeaderNames.LEGACY_AUTHORIZATION to authorizationValue(values.authorization),
        HeaderNames.LEGACY_LANGUAGE to values.language,
        HeaderNames.LEGACY_VERSION to values.version,
        HeaderNames.LEGACY_PACKAGE_NAME to values.packageName,
        HeaderNames.LEGACY_REAL_PACKAGE_NAME to values.realPackageName,
        HeaderNames.LEGACY_LOCAL_TIME to values.localTime,
        HeaderNames.LEGACY_LOCAL_TIMEZONE to values.localTimezone,
        HeaderNames.LEGACY_DEVICE_ID to values.deviceId,
        HeaderNames.LEGACY_AD_PLATFORM_ID to values.adPlatformId.toString(),
        HeaderNames.LEGACY_AD_PLATFORM_PARAM to values.adPlatformParam,
        HeaderNames.LEGACY_AF_MOCK to if (values.afMock) "1" else "",
    )

    /** The tokens are unified into `Bearer xxx`; if the token is empty, an empty string will be sent. Do not create a Bearer out of thin air. */
    fun authorizationValue(token: String): String {
        val trimmed = token.trim()
        if (trimmed.isEmpty()) return ""
        return if (trimmed.startsWith("Bearer ", ignoreCase = true)) trimmed else "Bearer $trimmed"
    }

    /**
     * OkHttp only accepts printable ASCII. The attribution parameters may contain Chinese characters or line breaks, so here they are uniformly converted to `\uXXXX`.
     * Continuous line breaks are collapsed into a space (line breaks in the header will be discarded by the server/middle layer).
     */
    fun headerSafe(value: String): String {
        val out = StringBuilder(value.length)
        var afterLineBreak = false
        value.forEach { ch ->
            when {
                ch == '\r' || ch == '\n' -> {
                    if (!afterLineBreak) {
                        out.append(' ')
                        afterLineBreak = true
                    }
                }

                ch.code in 0x20..0x7E -> {
                    out.append(ch)
                    afterLineBreak = false
                }

                else -> {
                    out.append("\\u").append(ch.code.toString(16).padStart(4, '0'))
                    afterLineBreak = false
                }
            }
        }
        return out.toString()
    }
}