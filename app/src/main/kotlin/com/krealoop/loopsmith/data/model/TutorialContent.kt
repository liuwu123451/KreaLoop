package com.krealoop.loopsmith.data.model

/** One tutorial type returned by GET_TUTORIAL_CONFIG. */
data class TutorialContent(
    val type: Long,
    val images: List<String> = emptyList(),
    val videos: List<String> = emptyList(),
    val texts: List<String> = emptyList(),
)
