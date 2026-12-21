package com.pocket.tune.ui.home

import androidx.compose.runtime.FloatState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue

/**
 * One live scroll source for the add/search buttons. Keep continuous reads in placement/layers:
 * only the visibility threshold affects composition, including on a return to the very top.
 */
@Stable
internal class HomeHeaderControls(
    private val exitPx: FloatState,
    private val collapse: FloatState,
    private val collapseShiftPx: Float,
    private val fadeStartPx: Float,
    private val fadeLengthPx: Float
) {
    val shiftPx: Float get() = exitPx.floatValue + collapse.floatValue * collapseShiftPx
    val alpha: Float get() = (1f - (shiftPx - fadeStartPx) / fadeLengthPx).coerceIn(0f, 1f)
    val hidden by derivedStateOf { shiftPx > fadeStartPx + fadeLengthPx * 0.94f }
}
