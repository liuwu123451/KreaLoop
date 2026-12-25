package com.krealoop.loopsmith.data.network

import com.krealoop.loopsmith.BuildConfig

/**
 * Global network configuration. The server domain name, package name, and version number come from KreaVideo.txt/build.gradle.kts.
 */
object ApiConfig {

    /**
     * Test server domain name + interface prefix (the domain name of KreaVideo.txt).
     *
     * The path in the interface document is the root path (such as `kbyjotdyhuz`), and the actual request must be spelled
     * `https://hlnhgrhkejz.kreavideo.com/api/kbyjotdyhuz`:
     * Without `/api/` it will be directly 404 by nginx, so the prefix is placed in BASE_URL.
     */
    //const val BASE_URL = "https://hlnhgrhkejz.kreavideo.com/api/"
    const val BASE_URL = "https://psrvhtqynpo.kreavideo.com/api/"


    /** The application package name also serves as pkg-name / real-pkg-name in the header. */
    val PACKAGE_NAME: String = BuildConfig.APPLICATION_ID

    /** The real package name is usually the official package name corresponding to the channel package; here it is consistent with the package name. */
    val REAL_PACKAGE_NAME: String = BuildConfig.APPLICATION_ID

    val APP_VERSION: String = BuildConfig.VERSION_NAME

    /** Advertising platform: 1=AppsFlyer, 2=Hybrid attribution (interface document convention). */
    const val AD_PLATFORM_ID = 1

    /** Attribution SDK’s Dev Key (Afkey in KreaVideo.txt). */
    val AF_DEV_KEY: String = BuildConfig.AF_DEV_KEY


    /**
     * Debugging switch: In addition to the three obfuscated headers, another English original name header is sent.
     * Both writing methods appear in the global parameters exported by the interface document. By default, only the obfuscated header agreed in txt is sent.
     */
    const val SEND_LEGACY_HEADERS = false


    /** HTTP timeouts: 30s connect, 60s read/write. */
    const val CONNECT_TIMEOUT_SECONDS = 30L
    const val READ_TIMEOUT_SECONDS = 60L
    const val WRITE_TIMEOUT_SECONDS = 60L

    /** Attribution waiting upper limit: subsequent requests will continue after timeout, but the attribution parameters in the header will be empty. */
    const val ATTRIBUTION_TIMEOUT_MILLIS = 15_000L

    /** Absolute splash timeout (same value as VividCut): leave the splash even if boot hangs. */
    const val HARD_BOOT_TIMEOUT_MILLIS = 8_000L

    /** Business status code: 1 indicates success. */
    const val STATUS_OK = 1L

    const val USER_AGENT = "KreaLoop/1.0"

    /** Spell the complete address: `BASE_URL` already contains `/api/`, only the extra slashes before and after the path are processed here. */
    fun endpointUrl(path: String): String = BASE_URL + path.trim('/')
}