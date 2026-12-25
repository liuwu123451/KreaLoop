package com.krealoop.loopsmith.ui.works

/**
 * Time-based progress for in-flight works, matching VividCut.
 *
 * The percentage is derived from the task start time, so leaving the page, backgrounding
 * the app, or signing in again shows the same value instead of starting a new climb.
 * In-progress work never displays 100; that is reserved for a completed task.
 */
object TaskProgressRules {
    private const val TICK_MS = 2_000L
    private const val STEP_PERCENT = 6
    const val MIN_PERCENT = 5
    const val MAX_IN_PROGRESS = 99
    const val BASE_PERCENT = 8

    /** Created-at values arrive in seconds sometimes; both shapes are normalised to milliseconds. */
    fun normalizeTimestampMs(raw: Long): Long {
        if (raw <= 0L) return 0L
        return if (raw < 100_000_000_000L) raw * 1_000L else raw
    }

    fun fromStartedAt(startedAtMs: Long, nowMs: Long = System.currentTimeMillis()): Int {
        if (startedAtMs <= 0L) return BASE_PERCENT
        val elapsed = (nowMs - startedAtMs).coerceAtLeast(0L)
        val steps = elapsed / TICK_MS
        return (BASE_PERCENT + steps * STEP_PERCENT).toInt().coerceIn(MIN_PERCENT, MAX_IN_PROGRESS)
    }

    /** Highest value wins, so a stored percentage is never replaced by a lower one. */
    fun display(startedAtMs: Long, rememberedPercent: Int = 0): Int {
        val timed = fromStartedAt(startedAtMs)
        return maxOf(timed, rememberedPercent.coerceAtLeast(0))
            .coerceIn(MIN_PERCENT, MAX_IN_PROGRESS)
    }
}
