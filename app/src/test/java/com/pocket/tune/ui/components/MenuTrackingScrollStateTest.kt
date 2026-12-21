package com.pocket.tune.ui.components

import androidx.compose.foundation.gestures.ScrollableState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MenuTrackingScrollStateTest {
    @Test fun scrollUsesOriginalStateAndReportsOnlyTheDistanceActuallyConsumed() = runBlocking {
        var listPosition = 0f
        var followed = 0f
        val list = ScrollableState { delta ->
            val consumed = delta.coerceIn(-20f, 20f)
            listPosition += consumed
            consumed
        }
        val menu = MenuTrackingScrollState(list) { delta, scroll ->
            scroll(delta).also { followed += it }
        }
        menu.scroll {
            assertTrue(list.isScrollInProgress)
            assertEquals(20f, scrollBy(50f), 0.001f)
            assertEquals(-8f, scrollBy(-8f), 0.001f)
        }
        assertFalse(list.isScrollInProgress)
        assertEquals(12f, listPosition, 0.001f)
        assertEquals(listPosition, followed, 0.001f)
    }
}
