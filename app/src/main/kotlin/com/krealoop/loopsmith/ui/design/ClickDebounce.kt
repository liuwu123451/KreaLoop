package com.krealoop.loopsmith.ui.design

import android.os.SystemClock
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

/**
 * Bounds of the bottom tab bar in root coordinates. The tab bar is the only surface allowed
 * to receive two quick taps; every other button is debounced by [debounceClicks].
 */
object BottomTabBounds {
    @Volatile
    var bounds: Rect? = null
}

/**
 * Drops a second tap that lands on (almost) the same place within [windowMillis], so a double
 * click cannot submit an action twice. A parent pointerInput consumes the duplicate in the
 * Initial pass before any child clickable receives it.
 */
fun Modifier.debounceClicks(
    windowMillis: Long = 350L,
    excludedBounds: () -> Rect? = { BottomTabBounds.bounds },
): Modifier = pointerInput(windowMillis) {
    val maxDistance = 48.dp.toPx()
    var lastTapAt = 0L
    var lastTapPosition = Offset.Unspecified
    var downPosition = Offset.Zero
    var moved = false
    var blocking = false
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull() ?: continue
            when (event.type) {
                PointerEventType.Press -> {
                    downPosition = change.position
                    moved = false
                    val excluded = excludedBounds()?.contains(downPosition) == true
                    val now = SystemClock.uptimeMillis()
                    blocking = !excluded &&
                        now - lastTapAt <= windowMillis &&
                        lastTapPosition != Offset.Unspecified &&
                        (downPosition - lastTapPosition).getDistance() <= maxDistance
                    if (blocking) event.changes.forEach { it.consume() }
                }

                PointerEventType.Move -> {
                    if (change.pressed &&
                        (change.position - downPosition).getDistance() > viewConfiguration.touchSlop
                    ) {
                        moved = true
                    }
                    if (blocking) event.changes.forEach { it.consume() }
                }

                PointerEventType.Release -> {
                    if (blocking) {
                        event.changes.forEach { it.consume() }
                    } else if (!moved) {
                        val excluded = excludedBounds()?.contains(downPosition) == true
                        if (!excluded) {
                            lastTapAt = SystemClock.uptimeMillis()
                            lastTapPosition = downPosition
                        }
                    }
                    blocking = false
                }
            }
        }
    }
}
