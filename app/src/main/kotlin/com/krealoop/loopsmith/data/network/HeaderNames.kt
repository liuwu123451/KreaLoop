package com.krealoop.loopsmith.data.network

/**
 * Obfuscated HTTP header name ("app_151 global header obfuscated name replacement" of KreaVideo.txt).
 *
 * The server no longer reads the original English name, but requires the original header to be put into three headers in JSON form:
 *
 * ```
 * otsiuvujyvc = {"suxqqmiyibi":"Bearer ...","hrqlqyklzov":"EN","zoqooqnrzvn":"1.0.0"}
 * cfgeeqzlpex = {"llznzxwnblg":"com.krealoop.loopsmith"}
 * nynbxlddgbm = {"slqroaenrwz":"2024-01-01 12:13:14","dpznaqpkniv":1,"ipjxxchyeet":"1",
 *                "kotegunzmkl":"{\"ujhpftjhuiw\":\"...\",\"nbetpxscncl\":\"...\",...}"}
 * ```
 *
 * Note that `kotegunzmkl` (nested group) itself is a JSON **string**, not an object.
 */
object HeaderNames {

    /** Group 1: Authentication token/language/version number */
    const val GROUP_SESSION = "otsiuvujyvc"

    /** Group 2: Package name */
    const val GROUP_PACKAGE = "cfgeeqzlpex"

    /** Group three: local time / advertising platform / analog switch / nested group */
    const val GROUP_DEVICE = "nynbxlddgbm"

    // ---- Group 1 ----
    const val AUTHORIZATION = "suxqqmiyibi"
    const val LANGUAGE = "hrqlqyklzov"
    const val VERSION = "zoqooqnrzvn"

    // ---- Group 2 ----
    const val PACKAGE_NAME = "llznzxwnblg"

    // ---- Group 3 ----
    const val LOCAL_TIME = "slqroaenrwz"
    const val AD_PLATFORM_ID = "dpznaqpkniv"
    const val AF_MOCK = "ipjxxchyeet"

    /** Nested groups (value is a JSON string) */
    const val NESTED_GROUP = "kotegunzmkl"

    // ---- Fields of nested groups ----
    const val AD_PLATFORM_PARAM = "ujhpftjhuiw"
    const val DEVICE_ID = "nbetpxscncl"
    const val LOCAL_TIMEZONE = "upgltwgxkhy"
    const val REAL_PACKAGE_NAME = "jfsicrggcho"

    // ----Original name in plain text (only used when ApiConfig.SEND_LEGACY_HEADERS = true)----
    const val LEGACY_AUTHORIZATION = "Authorization"
    const val LEGACY_LANGUAGE = "language"
    const val LEGACY_VERSION = "version"
    const val LEGACY_PACKAGE_NAME = "pkg-name"
    const val LEGACY_REAL_PACKAGE_NAME = "real-pkg-name"
    const val LEGACY_LOCAL_TIME = "local-time"
    const val LEGACY_LOCAL_TIMEZONE = "local-timezone"
    const val LEGACY_DEVICE_ID = "device-id"
    const val LEGACY_AD_PLATFORM_ID = "ad-platform-id"
    const val LEGACY_AD_PLATFORM_PARAM = "ad-platform-param"
    const val LEGACY_AF_MOCK = "X-Af-Mock"
}