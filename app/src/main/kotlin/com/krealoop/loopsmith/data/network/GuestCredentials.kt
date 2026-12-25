package com.krealoop.loopsmith.data.network

import android.content.Context
import java.security.MessageDigest

/**
 * Guest sign-in credential derived from the app-wide [DeviceId] and package name. DeviceId is
 * the single source of device identity; this object never reads Android IDs by itself.
 */
object GuestCredentials {

    fun thirdPartyToken(context: Context): String =
        md5(DeviceId.read(context.applicationContext) + ApiConfig.PACKAGE_NAME)

    private fun md5(value: String): String {
        val digest = MessageDigest.getInstance("MD5").digest(value.toByteArray())
        return digest.joinToString("") { byte -> "%02x".format(byte) }
    }
}
