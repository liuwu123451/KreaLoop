package com.krealoop.loopsmith.data.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The server address must be prefixed with `/api/`: the path in the interface document is the root path, and directly spelling the domain name will result in nginx 404.
 */
class ApiConfigTest {

    @Test
    fun `base url carries the api prefix and trailing slash`() {
        assertTrue(ApiConfig.BASE_URL.endsWith("/api/"))
        assertTrue(ApiConfig.BASE_URL.startsWith("https://"))
    }

    @Test
    fun `endpoint url joins path without duplicate slash`() {
        assertEquals(
            "https://hlnhgrhkejz.kreavideo.com/api/tfookmpfmce",
            ApiConfig.endpointUrl("tfookmpfmce"),
        )
        assertEquals(
            "https://hlnhgrhkejz.kreavideo.com/api/tfookmpfmce",
            ApiConfig.endpointUrl("/tfookmpfmce"),
        )
        assertFalse(ApiConfig.endpointUrl("tfookmpfmce").contains("//api"))
    }

    @Test
    fun `http timeouts are connect 30s read 60s write 60s`() {
        assertEquals(30L, ApiConfig.CONNECT_TIMEOUT_SECONDS)
        assertEquals(60L, ApiConfig.READ_TIMEOUT_SECONDS)
        assertEquals(60L, ApiConfig.WRITE_TIMEOUT_SECONDS)
    }
}