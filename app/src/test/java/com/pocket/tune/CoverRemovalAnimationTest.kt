package com.pocket.tune

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CoverRemovalAnimationTest {
    @Test fun recognizesOnlyOneRemovedLocalSongInTheSameQueue() {
        assertEquals(1, removedLocalCoverIndex(listOf(1, 2, 3), listOf(1, 3)))
        assertEquals(0, removedLocalCoverIndex(listOf(1), emptyList()))
        assertNull(removedLocalCoverIndex(listOf(1, 2, 3), listOf(3, 1)))
        assertNull(removedLocalCoverIndex(listOf(-4, 2), listOf(2)))
        assertNull(removedLocalCoverIndex(listOf(1, 2, 3), listOf(1)))
    }
}
