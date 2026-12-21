package com.pocket.tune.island

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class MusicIslandAdaptivePositionTest {
    private fun camera(top: Float = 15.625f) =
        IslandFrontCamera(186f, top, 208f, top + 22f, 0f, 47f, 394f, 853f)

    private fun geometry(settings: MusicIslandSettings, camera: IslandFrontCamera, idle: Boolean) =
        IslandGeometry.resolve(
            settings, camera.screenWidth, camera.screenHeight, false,
            camera.centerX, camera.cutoutBottom, camera.width, camera.top, idle
        )

    @Test fun matchesPhysicalLensAndPreservesOtherConfiguration() {
        val camera = camera()
        for (anchored in listOf(false, true)) {
            val initial = MusicIslandSettings(
                numbers = mapOf(
                    IslandNumber.OFFSET_X to 8f, IslandNumber.OFFSET_Y to 70f,
                    IslandNumber.WIDTH to 108f, IslandNumber.HEIGHT to 31f,
                    IslandNumber.COMPACT_WIDTH to 115f, IslandNumber.COMPACT_HEIGHT to 34f,
                    IslandNumber.EXPANDED_OFFSET_Y to 9f
                ),
                toggles = mapOf(IslandToggle.STATUS_BAR_ANCHOR to anchored)
            )
            val adjusted = initial.fitVerticalPositionToCamera(camera)
            assertEquals(initial, adjusted.copy(numbers = initial.numbers, cameraFitReferenceOffsetY = null))
            assertEquals(initial[IslandNumber.OFFSET_Y], adjusted.cameraFitReferenceOffsetY!!, .0001f)
            assertEquals(adjusted, adjusted.fitVerticalPositionToCamera(camera))
            for (idle in listOf(false, true)) {
                val before = geometry(initial, camera, idle)
                val after = geometry(adjusted, camera, idle)
                assertEquals(camera.top - 3f, after.compact.y, .0001f)
                assertEquals(before.compact.copy(y = after.compact.y), after.compact)
                assertEquals(before.expanded.copy(y = after.expanded.y), after.expanded)
                assertEquals(before.expanded.y - before.compact.y, after.expanded.y - after.compact.y, .0001f)
                assertEquals(before.compactGap, after.compactGap, .0001f)
            }
        }
    }

    @Test fun anEdgeAttachedLensDoesNotPlaceTheIslandOffScreen() {
        val camera = camera(top = 1f)
        val adjusted = MusicIslandSettings().fitVerticalPositionToCamera(camera)
        assertEquals(0f, geometry(adjusted, camera, false).compact.y, .0001f)
    }

    @Test fun missingOrInvalidCameraDoesNotChangeSettings() {
        val initial = MusicIslandSettings()
        assertSame(initial, initial.fitVerticalPositionToCamera(null))
        assertSame(initial, initial.fitVerticalPositionToCamera(camera(top = Float.NaN)))
    }
}
