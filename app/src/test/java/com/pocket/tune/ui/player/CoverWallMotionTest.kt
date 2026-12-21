package com.pocket.tune.ui.player

import androidx.compose.ui.unit.dp
import com.pocket.tune.player.QueueCover
import com.pocket.tune.player.PlaybackWindow
import com.pocket.tune.player.ShufflePlaybackState
import org.junit.Assert.*
import org.junit.Test

class CoverWallMotionTest {
    @Test fun landscapeFitsFiveFullSquaresWithGapsAtRest() {
        for ((width, height) in listOf(360 to 232, 560 to 265, 760 to 210, 1056 to 414, 1400 to 580)) {
            val (face, reflection, step, mirrorGap, railWidth, blurExtent) = coverFlowStageSize(width.dp, height.dp)
            assertTrue(face.value + reflection.value + mirrorGap.value <= height)
            assertTrue(blurExtent.value > 0f)

            val sharpHalfWidth = railWidth.value / 2f - blurExtent.value
            var previousRight = -sharpHalfWidth
            for (slot in -2..2) {
                val center = slot * step.value
                val radius = face.value * coverFlowScale(slot.toFloat()) / 2f
                assertTrue("Cover slots must leave space between them", center - radius > previousRight)
                assertTrue("The resting artwork must stay clear of the blur", center + radius < sharpHalfWidth)
                previousRight = center + radius
            }
        }
        assertEquals(1f, coverFlowScale(0f), 0f)
        assertEquals(coverFlowScale(-2f), coverFlowScale(2f), 0f)
        assertTrue(coverFlowScale(-2f) < coverFlowScale(-1f))
    }

    @Test fun landscapePreparesTheNextCoversBeforeMovingOneOrTwoSlots() {
        for (destination in listOf(-2, -1, 1, 2)) {
            val cursor = CoverFlowCursor(0)
            val initialSlots = cursor.mountedSlots
            cursor.moveTo(destination)
            val preparedSlots = cursor.mountedSlots
            assertEquals(initialSlots, preparedSlots)
            assertTrue((-3..3).all { it in preparedSlots })
            assertTrue((destination - 3..destination + 3).all { it in preparedSlots })

            var frames = 0
            while (!cursor.advance(1f / 120f)) {
                assertTrue("The wall must settle within one second", ++frames < 120)
                assertEquals(preparedSlots, cursor.mountedSlots)
            }
            assertEquals((initialSlots.first + destination)..(initialSlots.last + destination), cursor.mountedSlots)
        }
    }

    @Test fun landscapeWrapsToTheNearestSlotOnExternalPlaybackChanges() {
        assertEquals(5, nearestCoverFlowSlot(4, 0, 5))
        assertEquals(-1, nearestCoverFlowSlot(0, 4, 5))
        assertEquals(3, nearestCoverFlowSlot(2, 1, 2))
    }

    @Test fun landscapeRetargetsTheSameMotionWithoutResettingVelocity() {
        val motion = CoverWallMotion(10f, response = 18f)
        motion.moveTo(11)
        repeat(7) { motion.advance(1f / 60f) }
        val position = motion.position
        val velocity = motion.velocity
        motion.moveTo(12)
        assertEquals(position, motion.position, 0f)
        assertEquals(velocity, motion.velocity, 0f)
        repeat(60) { motion.advance(1f / 60f) }
        assertEquals(12f, motion.position, 0f)
    }

    @Test fun repeatedShuffleSongsWaitForAnExactOccurrenceDuringControllerRace() {
        val ids = List(129) { if (it % 2 == 0) 10L else 11L }
        val window = PlaybackWindow(epoch = 8L, firstSlot = 100, ids = ids)
        val playback = ShufflePlaybackState(window, currentSlot = 164) // index 64 is song 10.

        // Song 11 appears on both sides of index 64. Guessing by ID could choose 63 (history)
        // even when the pending controller transition is actually moving to 65 (future).
        assertNull(resolveShuffleWallCenter(null, 0, window, playback, controllerSongId = 11L))
        assertEquals(64, resolveShuffleWallCenter(null, 0, window, playback, 10L) ?: -1)

        val oldIds = List(129) { if (it % 2 == 0) 11L else 10L }
        val oldWindow = PlaybackWindow(epoch = 8L, firstSlot = 99, ids = oldIds)
        assertEquals(64, resolveShuffleWallCenter(oldWindow, 65, window, playback, 11L) ?: -1)
        assertNull(resolveShuffleWallCenter(oldWindow.copy(epoch = 7L), 65, window, playback, 11L))

        // A carried slot near the slice endpoint lacks the nine physical covers; wait for a
        // recentered window instead of silently snapping its song to another index.
        assertNull(resolveShuffleWallCenter(window, 127, window, playback, 11L))
    }

    @Test fun compactShuffleWindowNeverWrapsToAnotherOccurrence() {
        val count = 129 // The service publishes current slot +/- 64.
        var center = 64
        repeat(100) {
            center += boundedShuffleWallStep(center, 2, count)
            assertTrue(center in 4..124)
        }
        assertEquals(124, center)
        assertEquals(0, boundedShuffleWallStep(center, 2, count))
        assertEquals(-2, boundedShuffleWallStep(center, -2, count))
        assertEquals(1, boundedShuffleWallStep(123, 2, count))
        assertEquals(0, boundedShuffleWallStep(4, -2, count))
        assertEquals(0, boundedShuffleWallStep(2, 1, 8))
    }

    @Test fun cachedQueueLookupKeepsNearestDuplicateAndRefreshesOnQueueReplacement() {
        val lookup = QueueCoverLookup()
        val covers = (0 until 20_000).map { QueueCover(it.toLong(), "$it", null) }
        lookup.update(covers)
        assertEquals(19_999, lookup.firstIndexById[19_999L] ?: -1)
        lookup.update(covers) // Identical instance: no rebuild on a player progress tick.
        val withDuplicate = listOf(
            QueueCover(7L, "first", null), QueueCover(2L, "middle", null),
            QueueCover(7L, "second", null), QueueCover(7L, "third", null)
        )
        lookup.update(withDuplicate)
        assertEquals(0, lookup.firstIndexById[7L] ?: -1)
        assertEquals(0, lookup.nearestIndex(7L, 1)) // Equal distance chooses earlier.
        assertEquals(3, lookup.nearestIndex(7L, 3))
    }

    @Test fun tapAfterInterruptedDragStillLandsOnAnExactSlot() {
        val motion = CoverWallMotion(0.3f)
        motion.retarget(1)
        repeat(120) { motion.advance(1f / 120f) }
        assertEquals(1f, motion.position, 0f)
    }

    @Test fun preparedWindowCoversEveryVisiblePositionDuringMovement() {
        // Nine physical cards must cover the five visible positions plus both fading edges,
        // in either direction, including the instant just before the integer rebase.
        for (sample in -100..100) {
            val offset = sample / 100f
            val visible = (-8..8).filter { CoverWallSpec.alphaAt(it + offset) > 0f }
            assertTrue(visible.all { it in -4..4 })
        }
    }
    @Test fun repeatedEdgeTapKeepsPositionAndVelocity() {
        val motion = CoverWallMotion()
        motion.retarget(2)
        repeat(8) { motion.advance(1f / 60f) }
        val p = motion.position
        val v = motion.velocity
        motion.retarget(2)
        assertEquals(p, motion.position, 0f)
        assertEquals(v, motion.velocity, 0f)
        assertTrue(motion.target > p)
        motion.advance(1f / 60f)
        assertTrue(motion.position > p)
    }

    @Test fun settlesSoftlyWithoutOvershootInBothDirections() {
        for (step in listOf(-2, -1, 1, 2)) {
            val motion = CoverWallMotion()
            motion.retarget(step)
            var previous = 0f
            var frames = 0
            do {
                val done = motion.advance(1f / 60f)
                assertTrue(motion.position * step >= previous * step)
                assertTrue(kotlin.math.abs(motion.position) <= kotlin.math.abs(step.toFloat()))
                previous = motion.position
                frames++
                if (done) break
            } while (frames < 120)
            assertTrue("duration must be soft and bounded: $frames", frames in 18..40)
            assertEquals(step.toFloat(), motion.position, 0f)
            assertEquals(0f, motion.velocity, 0f)
        }
    }

    @Test fun rapidTapsHaveBoundedBacklogAndCanReverseWithoutJumping() {
        val motion = CoverWallMotion()
        repeat(100) { motion.retarget(2) }
        assertTrue(motion.target <= 4f)
        repeat(10) { motion.advance(1f / 120f) }
        val p = motion.position
        val v = motion.velocity
        repeat(4) { motion.retarget(-2) }
        assertEquals(p, motion.position, 0f)
        assertEquals(v, motion.velocity, 0f)
        repeat(120) { motion.advance(1f / 120f) }
        assertEquals(motion.target, motion.position, 0f)
    }

    @Test fun highRefreshRateFollowsTheSameTrajectory() {
        val a = CoverWallMotion().apply { retarget(2) }
        val b = CoverWallMotion().apply { retarget(2) }
        repeat(12) { a.advance(1f / 60f) }
        repeat(24) { b.advance(1f / 120f) }
        assertEquals(a.position, b.position, 0.00001f)
        assertEquals(a.velocity, b.velocity, 0.0001f)
    }

    @Test fun externalAdjacentTransitionsSlideButDistantJumpsRebuild() {
        // 0.9.109：播完自动下一首/上一首 = 相邻一格 → 墙滑一格（与手动切歌同款动画）；
        // 队列环绕边界和远距跳歌也要算对。
        assertEquals(1, externalShiftStep(0, 1, 5))
        assertEquals(-1, externalShiftStep(2, 1, 5))
        assertEquals(1, externalShiftStep(4, 0, 5))  // 队列尾环绕
        assertEquals(-1, externalShiftStep(0, 4, 5))
        assertEquals(0, externalShiftStep(1, 3, 5))  // 跳两格：瞬时重建
        assertEquals(0, externalShiftStep(1, 1, 5))  // 同一首：不动
        assertEquals(0, externalShiftStep(0, 0, 1))  // 单曲
        // 两首歌时两个方向指向同一首，forward 优先（自动切歌永远是 next）
        assertEquals(1, externalShiftStep(0, 1, 2))
        assertEquals(1, externalShiftStep(1, 0, 2))
    }

    @Test fun geometryKeepsTheOriginalRestingLayoutWithoutOvershoot() {
        for (cover in CoverWallSpec.covers) {
            assertEquals(cover.xFactor, CoverWallSpec.xAt(cover.off.toFloat()), 0.00001f)
            assertEquals(cover.scale, CoverWallSpec.scaleAt(cover.off.toFloat()), 0.00001f)
        }
        for (i in 0..300) {
            val p = i / 100f
            assertEquals(-CoverWallSpec.xAt(p), CoverWallSpec.xAt(-p), 0.00001f)
            assertEquals(CoverWallSpec.scaleAt(p), CoverWallSpec.scaleAt(-p), 0.00001f)
            assertTrue(CoverWallSpec.alphaAt(p) in 0f..1f)
        }
        val h = 0.001f
        for (slot in -2..2) {
            val leftSpeed = (CoverWallSpec.xAt(slot.toFloat()) - CoverWallSpec.xAt(slot - h)) / h
            val rightSpeed = (CoverWallSpec.xAt(slot + h) - CoverWallSpec.xAt(slot.toFloat())) / h
            assertEquals(leftSpeed, rightSpeed, 0.002f)
        }
    }
}
