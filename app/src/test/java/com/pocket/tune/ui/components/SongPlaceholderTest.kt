package com.pocket.tune.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SongPlaceholderTest {
    @Test fun aSongKeepsItsVariantAcrossQueueReordering() {
        val ids = listOf(10L, 20L, 30L, -9321L)
        val expected = ids.associateWith(::songCoverPlaceholderVariant)
        ids.reversed().forEach { assertEquals(expected[it], songCoverPlaceholderVariant(it)) }
        assertTrue(expected.values.all { it in 0..2 })
        assertEquals(setOf(0, 1, 2), (1L..60L).map(::songCoverPlaceholderVariant).toSet())
    }
}
