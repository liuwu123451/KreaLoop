package com.krealoop.loopsmith.data.model

/** Text run inside a notice body; copyable runs came from [brackets] in a type-15 notice. */
data class NoticeSegment(
    val text: String,
    val copyable: Boolean = false,
)

/** A user push message or a global message rendered as a dialog. */
data class AppNotice(
    val id: Long,
    val title: String,
    val body: String,
    val jumpType: Long,
    val jumpParam: String,
    val push: Boolean,
    val imageUrl: String = "",
    val url: String = "",
    val button: String = "",
    val createdAt: Long = 0L,
    val categoryType: Long = 0L,
    val fundId: Long = 0L,
    val segments: List<NoticeSegment> = emptyList(),
    /** Global message *type* (not the jump type). The migration notice may set either to 15. */
    val messageType: Long = 0L,
) {
    /** Migration notice (type/jump type 15): new-package deep link, shown once per app launch. */
    val isMigration: Boolean
        get() = !push && (jumpType == MIGRATION_TYPE || messageType == MIGRATION_TYPE)

    private companion object {
        const val MIGRATION_TYPE = 15L
    }
}
