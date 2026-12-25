package com.krealoop.loopsmith.data.model

/** A photo/video template generation task tracked while the user is in the app. */
data class GenerationState(
    val taskId: String,
    val templateId: Long,
    val title: String,
    val progress: Float = 0.08f,
    val label: String = "Queued",
    val finished: Boolean = false,
    val failed: Boolean = false,
    val foreground: Boolean = true,
    val media: List<String> = emptyList(),
    val video: Boolean = false,
    /** Template cover used by the In Progress work card before a result exists. */
    val cover: String = "",
    val pollIntervalSec: Long = 5L,
    val startedAt: Long = System.currentTimeMillis(),
    val message: String = "",
)
