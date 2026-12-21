package com.pocket.tune

/** Original 600 ms hold doubles as real first-layout time. Bound all waits from scan end. */
internal class HomeLaunchWindow(private val scanEndedMs: Long, waitForQq: Boolean) {
    private val readyBudget = 600L + if (waitForQq) 3000L else 160L

    fun holdRemaining(nowMs: Long): Long = remaining(600L, nowMs)
    fun readyRemaining(nowMs: Long): Long = remaining(readyBudget, nowMs)

    private fun remaining(budgetMs: Long, nowMs: Long): Long =
        (budgetMs - (nowMs - scanEndedMs).coerceAtLeast(0L)).coerceAtLeast(0L)
}

/** Largest platform-supported power-of-two sample that still fills a Crop viewport. */
internal fun splashSampleSize(sourceWidth: Int, sourceHeight: Int, width: Int, height: Int): Int {
    if (width <= 0 || height <= 0) return 1
    val fit = minOf(sourceWidth / width, sourceHeight / height)
    return Integer.highestOneBit(fit.coerceAtLeast(1))
}
