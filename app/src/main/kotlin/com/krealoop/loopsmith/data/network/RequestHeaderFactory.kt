package com.krealoop.loopsmith.data.network

import android.content.Context
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Read the runtime status (token, device, attribution, time zone) into [HeaderValues], and then give it to [HeaderPayloadBuilder] for packaging.
 */
class RequestHeaderFactory(
    context: Context,
    private val session: ApiSession,
) {
    private val appContext = context.applicationContext

    fun create(): Map<String, String> = HeaderPayloadBuilder.build(currentValues())

    fun currentValues(): HeaderValues {
        val state = session.state.value
        return HeaderValues(
            authorization = state.activeToken,
            language = Locale.getDefault().language.uppercase(Locale.US),
            version = ApiConfig.APP_VERSION,
            packageName = ApiConfig.PACKAGE_NAME,
            realPackageName = ApiConfig.REAL_PACKAGE_NAME,
            localTime = LocalDateTime.now().format(TIME_FORMAT),
            localTimezone = timeZoneOffset(),
            deviceId = DeviceId.read(appContext),
            adPlatformId = ApiConfig.AD_PLATFORM_ID,
            adPlatformParam = state.attributionJson,
            afMock = AttributionSettings.useMock(appContext),
        )
    }

    private fun timeZoneOffset(): String {
        val hours = ZoneId.systemDefault().rules.getOffset(Instant.now()).totalSeconds / 3600.0
        return if (hours % 1.0 == 0.0) hours.toInt().toString() else hours.toString()
    }

    private companion object {
        val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
    }
}