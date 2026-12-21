package com.pocket.tune.ui.navigation

import android.content.Context
import com.pocket.tune.R
import com.pocket.tune.ui.components.PocketToast

/** Shares the hint allowance across every list behind the navigation bar. */
internal class ScrollTopHint(private val context: Context) {
    private val prefs = context.getSharedPreferences("pocket_tune_state", Context.MODE_PRIVATE)
    private var shown = prefs.getInt(ShownKey, 0)
    private var lastShownAt = 0L
    private var lastSampleAt = 0L
    private var windowStartedAt = 0L
    private var scrollDistance = 0f

    val hasRemainingHints: Boolean get() = shown < 3

    fun onScroll(deltaDp: Float, now: Long, canContinueTowardTop: Boolean) {
        if (!hasRemainingHints || (lastShownAt != 0L && now - lastShownAt < HintCooldownNanos)) return
        if (deltaDp >= 0f || !canContinueTowardTop) {
            reset()
            return
        }
        if (now - lastSampleAt > 160_000_000L || now - windowStartedAt > 300_000_000L) {
            reset()
        }
        if (windowStartedAt == 0L) windowStartedAt = now
        lastSampleAt = now
        scrollDistance -= deltaDp
        if (scrollDistance >= 120f) {
            lastShownAt = now
            prefs.edit().putInt(ShownKey, ++shown).apply()
            PocketToast.scrollTopHint(context.getString(R.string.dock_scroll_top_hint)).show()
            reset()
        }
    }

    fun reset() {
        lastSampleAt = 0L
        windowStartedAt = 0L
        scrollDistance = 0f
    }

    private companion object {
        const val ShownKey = "dock_scroll_top_hint_shown"
        const val HintCooldownNanos = 12_000_000_000L
    }
}
