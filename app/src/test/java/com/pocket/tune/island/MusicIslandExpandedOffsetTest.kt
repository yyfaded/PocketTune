package com.pocket.tune.island

import org.junit.Assert.assertEquals
import org.junit.Test

class MusicIslandExpandedOffsetTest {
    @Test fun exactOriginalFrameForBothStylesAndOrientations() {
        val original = MusicIslandSettings(numbers = mapOf(
            IslandNumber.OFFSET_Y to 20f, IslandNumber.OFFSET_X to 7f,
            IslandNumber.EXPANDED_OFFSET_Y to 4f, IslandNumber.EXPANDED_WIDTH to 250f,
            IslandNumber.EXPANDED_HEIGHT to 188f
        ))
        for (style in IslandPlayerStyle.entries) {
            val settings = original.copy(playerStyle = style)
            val portrait = IslandGeometry.resolve(settings, 400f, 800f, false)
            assertEquals(IslandBounds(139.5f, 20f, 135f, 35f), portrait.compact)
            assertEquals(IslandBounds(82f, 24f, 250f, 188f), portrait.expanded)
            val landscape = IslandGeometry.resolve(settings, 800f, 400f, true)
            assertEquals(IslandBounds(275f, 24f, 250f, 188f), landscape.expanded)
        }
    }

    @Test fun originalClampingAppliesBeforeViewportLayout() {
        val settings = MusicIslandSettings(numbers = mapOf(
            IslandNumber.OFFSET_Y to 140f, IslandNumber.EXPANDED_OFFSET_Y to 100f,
            IslandNumber.EXPANDED_HEIGHT to 188f
        ))
        val geo = IslandGeometry.resolve(settings, 400f, 240f, false)
        assertEquals(52f, geo.expanded.y, .001f)
        assertEquals(240f, geo.expanded.bottom, .001f)
        assertEquals(188f, geo.expanded.height, .001f)
        val shorter = IslandGeometry.resolve(settings, 400f, 128f, false)
        assertEquals(0f, shorter.expanded.y, .001f)
        assertEquals(128f, shorter.expanded.bottom, .001f)
        assertEquals(128f, shorter.expanded.height, .001f)
    }

    @Test fun measuredStockContentKeepsExact14DpWithoutChangingTheViewport() {
        assertEquals(0f, expandedIslandContentShift(0f), .001f)
        assertEquals(7f, expandedIslandContentShift(.5f), .001f)
        assertEquals(14f, expandedIslandContentShift(1f), .001f)
        assertEquals(14f, expandedIslandContentShift(1.1f), .001f)
        for (density in listOf(1f, 2f, 3.25f)) {
            val viewport = (188f * density).toInt()
            val move = (14f * density).toInt()
            val layout = expandedIslandContentMeasureHeight(viewport, viewport, viewport, move)
            assertEquals(viewport, layout)
            assertEquals(move, expandedIslandContentTop(layout, layout, move))
            val smaller = (100f * density).toInt()
            assertEquals(expandedIslandContentTop(layout, smaller, 0) + move,
                expandedIslandContentTop(layout, smaller, move))
        }
    }

    @Test fun onlyStyleOneTransportGetsTheAdditionalOnePointFiveDpRaise() {
        val cases = listOf(Triple(1f, 5, 2), Triple(1.1f, 6, 2), Triple(2f, 10, 3),
            Triple(3.25f, 16, 5), Triple(4f, 20, 6))
        for ((density, previousRaise, extraRaise) in cases) {
            val priorStyle1 = Math.round(-6f * density) - previousRaise
            val priorStyle2 = Math.round(-1.5f * density) - previousRaise
            assertEquals(priorStyle1 - extraRaise, expandedIslandTransportOffsetPx(IslandPlayerStyle.STANDARD, density))
            assertEquals(priorStyle2, expandedIslandTransportOffsetPx(IslandPlayerStyle.NOTIFICATION_CENTER, density))
            assertEquals(14f, expandedIslandContentShift(1f), .001f)
        }
    }

    @Test fun tightFramesReserveOnlyMissingRoomAndDoNotChangeThe14DpAnchor() {
        for ((referenceHeight, viewportHeight, expectedMeasureHeight) in
            listOf(Triple(188, 186, 184), Triple(188, 174, 160), Triple(188, 150, 136), Triple(188, 8, 0))) {
            val measured = expandedIslandContentMeasureHeight(viewportHeight, viewportHeight, referenceHeight, 14)
            assertEquals(expectedMeasureHeight, measured)
            assertEquals(14, expandedIslandContentTop(measured, measured, 14))
        }
    }
}
