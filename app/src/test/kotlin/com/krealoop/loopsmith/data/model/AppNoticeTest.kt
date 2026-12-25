package com.krealoop.loopsmith.data.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A notice counts as the type-15 migration notice when either its jump type or message type is 15. */
class AppNoticeTest {

    private fun notice(jumpType: Long, messageType: Long = 0L, push: Boolean = false) = AppNotice(
        id = 1L,
        title = "Notice",
        body = "Body",
        jumpType = jumpType,
        jumpParam = "",
        push = push,
        messageType = messageType,
    )

    @Test
    fun `jump type 15 is the migration notice`() {
        assertTrue(notice(jumpType = 15L).isMigration)
    }

    @Test
    fun `message type 15 is the migration notice even when the jump type differs`() {
        assertTrue(notice(jumpType = 0L, messageType = 15L).isMigration)
    }

    @Test
    fun `other globals are not migration notices`() {
        assertFalse(notice(jumpType = 0L).isMigration)
        assertFalse(notice(jumpType = 1L, messageType = 1L).isMigration)
    }

    @Test
    fun `a push message is never the migration notice`() {
        assertFalse(notice(jumpType = 15L, push = true).isMigration)
    }
}
