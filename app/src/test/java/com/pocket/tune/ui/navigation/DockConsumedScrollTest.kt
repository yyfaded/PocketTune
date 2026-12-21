package com.pocket.tune.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

class DockConsumedScrollTest {
    @Test fun emptyPageAndHorizontalNestedListDoNotMoveDock() {
        assertEquals(0f, dockConsumedScrollDp(0f, 0f, 3f), 0f)
        assertEquals(0f, dockConsumedScrollDp(30f, -5f, 3f), 0f)
    }

    @Test fun consumedVerticalScrollReportsEitherDirection() {
        assertEquals(18f, dockConsumedScrollDp(1f, -54f, 3f), 0f)
        assertEquals(-18f, dockConsumedScrollDp(1f, 54f, 3f), 0f)
    }
}
