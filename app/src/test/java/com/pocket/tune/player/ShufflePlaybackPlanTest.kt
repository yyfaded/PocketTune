package com.pocket.tune.player

import com.pocket.tune.ui.player.externalShiftStep
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class ShufflePlaybackPlanTest {
    @Test fun remoteLookaheadBecomesTheRealNextItemAcrossRoundBoundaries() {
        for (count in 2..12) {
            for (slot in 0 until count * 2) {
                val plan = ShufflePlaybackPlan(count, 0)
                plan.moveTo(slot)
                val current = plan.mediaIndex
                val wanted = (current + 1) % count
                plan.prioritizeNext(wanted)
                assertEquals("count=$count slot=$slot", current, plan.mediaIndex)
                assertEquals("count=$count slot=$slot", wanted, plan.mediaAt(slot + 1))
                val ids = (0 until count).map { it.toLong() }
                assertEquals(wanted.toLong(), plan.snapshot(ids, 1).window.songAt(slot + 1))
                plan.moveTo(slot + 1)
                assertEquals(wanted, plan.mediaIndex)
                assertEquals(count, plan.order.toSet().size)
            }
        }
    }

    @Test fun inverseIndexMatchesLegacySearchAcrossRoundsAndNegativeSlots() {
        // Compare the O(1) lookup with the original ±count scan, including the synthetic
        // left-hand history before round zero and crossings into newly planned rounds.
        for (count in 1..12) {
            val plan = ShufflePlaybackPlan(count, 0)
            for (slot in -2 * count..4 * count) {
                for (target in 0 until count) {
                    for (automatic in listOf(false, true)) {
                        plan.moveTo(slot)
                        val expected = if (plan.mediaAt(slot) == target) slot else {
                            val forward = (slot + 1..slot + count)
                                .firstOrNull { plan.mediaAt(it) == target }
                            if (automatic) forward ?: slot else {
                                val backward = (slot - 1 downTo slot - count)
                                    .firstOrNull { plan.mediaAt(it) == target }
                                when {
                                    forward != null && (backward == null ||
                                        forward - slot <= slot - backward) -> forward
                                    backward != null -> backward
                                    else -> Math.floorDiv(slot, count) * count +
                                        plan.order.indexOf(target)
                                }
                            }
                        }
                        plan.followMedia(target, automatic)
                        assertEquals("count=$count slot=$slot target=$target auto=$automatic",
                            expected, plan.currentSlot)
                    }
                }
            }
        }
    }

    @Test fun fiftyThousandSongQueuePublishesOnlyNearbyCovers() {
        val count = 50_000
        val ids = (1L..count.toLong()).toList()
        val plan = ShufflePlaybackPlan(count, 23_456)
        val first = plan.snapshot(ids, 42)
        assertEquals(ShufflePlaybackPlan.PREVIEW_RADIUS * 2 + 1, first.window.ids.size)
        assertEquals(-ShufflePlaybackPlan.PREVIEW_RADIUS, first.window.firstSlot)
        assertEquals(ids[plan.mediaIndex], first.songId)
        assertEquals(first.window.songAt(-1), ids[plan.plannedMediaAt(-1)!!])
        for (offset in -3..3) {
            val slot = plan.currentSlot + offset
            assertEquals(ids[plan.mediaAt(slot)], first.window.songAt(slot))
        }

        plan.moveTo(50)
        val later = plan.snapshot(ids, 42)
        assertEquals(ShufflePlaybackPlan.PREVIEW_RADIUS * 2 + 1, later.window.ids.size)
        assertEquals(first.window.songAt(50), later.songId)
        assertEquals(first.window.songAt(47), later.window.songAt(47))
    }

    @Test fun previouslyPreviewedSlotCanBeValidatedAfterBusWindowMoves() {
        val ids = (10L..15L).toList()
        val plan = ShufflePlaybackPlan(ids.size, 0)
        val earlier = plan.snapshot(ids, 7)
        val previouslyShownSlot = 60
        val promised = earlier.window.songAt(previouslyShownSlot)

        plan.moveTo(130)
        val newer = plan.snapshot(ids, 7)
        assertNull(newer.window.songAt(previouslyShownSlot))
        assertEquals(promised, ids[plan.plannedMediaAt(previouslyShownSlot)!!])

        plan.moveTo(1_000)
        plan.snapshot(ids, 7)
        assertNull(plan.plannedMediaAt(previouslyShownSlot))
    }

    @Test fun controllerTransitionsAdvanceOnceEvenWhenAcknowledgementIsRepeated() {
        val ids = (1L..6L).toList()
        val plan = ShufflePlaybackPlan(6, 0)
        repeat(120) { slot ->
            val before = plan.snapshot(ids, 1)
            val nextMedia = plan.mediaAt(slot + 1)
            plan.followMedia(nextMedia)
            plan.followMedia(nextMedia)
            val after = plan.snapshot(ids, 1)
            assertEquals(slot + 1, after.currentSlot)
            assertEquals(before.window.songAt(slot + 1), after.songId)
        }
    }

    @Test fun previewIsTheActualNextSongAcrossOneHundredSixSongRounds() {
        val ids = (100L..105L).toList()
        val plan = ShufflePlaybackPlan(6, 2)
        repeat(600) {
            val before = plan.snapshot(ids, 1)
            val promised = before.window.songAt(before.currentSlot + 1)
            plan.moveTo(plan.currentSlot + 1)
            val after = plan.snapshot(ids, 1)
            assertEquals(promised, after.songId)
            // Both possible UI orderings (song first or window first) must move right -> center.
            val oldIndex = before.currentSlot - before.window.firstSlot
            assertEquals(1, externalShiftStep(oldIndex, before.window.playingIndex(after, after.songId), before.window.ids.size))
            val rebased = before.currentSlot - after.window.firstSlot
            assertEquals(1, externalShiftStep(rebased, after.window.playingIndex(after, after.songId), after.window.ids.size))
            for (slot in (before.currentSlot - 4)..(before.currentSlot + 4)) {
                assertEquals("Visible cover changed at $slot", before.window.songAt(slot), after.window.songAt(slot))
            }
        }
    }

    @Test fun roundsContainEverySongAndNeitherFirstNorLastIsPinned() {
        for (count in listOf(1, 2, 3, 6, 30)) {
            val plan = ShufflePlaybackPlan(count, 0)
            val ids = (0 until count).map { it.toLong() }
            var last = -1
            val endings = mutableSetOf<Int>()
            repeat(100) { round ->
                plan.moveTo(round * count)
                plan.snapshot(ids, 1)
                val order = plan.order
                assertEquals((0 until count).toSet(), order.toSet())
                assertEquals(count, order.size)
                if (count > 1) assertNotEquals(last, order.first())
                last = order.last()
                endings += last
            }
            if (count > 2) assertTrue(endings.size > 1)
        }
    }

    @Test fun selectingPreviewedOccurrenceConsumesItsRoundAndKeepsHistory() {
        val plan = ShufflePlaybackPlan(6, 0)
        val ids = (10L..15L).toList()
        val initial = plan.snapshot(ids, 7)
        val chosen = initial.window.songAt(7)
        plan.moveTo(7)
        plan.followMedia(plan.mediaIndex) // Controller acknowledgement must not advance twice.
        val selected = plan.snapshot(ids, 7)
        assertEquals(7, selected.currentSlot)
        assertEquals(chosen, selected.songId)
        plan.moveTo(5)
        assertEquals(initial.window.songAt(5), plan.snapshot(ids, 7).songId)
        plan.moveTo(6)
        assertEquals(initial.window.songAt(6), plan.snapshot(ids, 7).songId)
    }

    @Test fun streamFollowsAdjacentSlotsForEveryQueueSize() {
        // 0.9.119 回归：1~8 首歌（含单首、两首、三首）跨轮时——
        // ①对齐换算（carriedIndex）必须始终落在新窗口范围内（出界会退化成历史场次）；
        // ②窗口平移前后"同一绝对槽位"的歌必须一致（流连续，封面墙无缝）；
        // ③外部跟随解析出的步进恒为 1（滑一格，不瞬移）。
        for (count in 1..8) {
            val ids = (100L until 100L + count).toList()
            val plan = ShufflePlaybackPlan(count, 0)
            repeat(count * 2 + 1) {
                val before = plan.snapshot(ids, 1)
                plan.moveTo(plan.currentSlot + 1)
                val after = plan.snapshot(ids, 1)
                val oldIndex = before.currentSlot - before.window.firstSlot
                val newIndex = after.currentSlot - after.window.firstSlot
                val carried = before.window.firstSlot + oldIndex - after.window.firstSlot
                // 外部跟随的比较必须在【同一个窗口坐标系】里做（与播放页一致：
                // 墙先重定位到新窗口，再和播放索引比步进）。旧中心换算到新窗口
                // （= carried）后，播放索引恒进一格——任何歌单规模都是滑一格。
                assertEquals("count=$count", 1, externalShiftStep(carried, newIndex, after.window.ids.size))
                assertTrue("count=$count carried=$carried", carried in after.window.ids.indices)
                assertEquals(
                    "count=$count slot=${before.currentSlot}",
                    before.window.songAt(before.currentSlot),
                    after.window.songAt(before.currentSlot)
                )
            }
        }
    }

    @Test fun explicitSeekResolvesToTheNearestOccurrenceNotADistantRound() {
        // 0.9.117：显式 seek / 确认回调解析"属于哪一场"取离游标最近的那一场。
        // 旧版按当前轮顺序 indexOf 会把游标拽回上一轮；0.9.116 的向前优先又会
        // 跳到下一轮远场 —— 点屏幕上可见的那张卡，游标就该去它最近的那一场。
        val ids = (10L..15L).toList()
        val plan = ShufflePlaybackPlan(6, 0)
        plan.moveTo(8)                       // 第 1 轮的位置 2
        val visibleBehind = plan.mediaAt(6)  // 屏幕上靠后的歌（距离 2）
        plan.followMedia(visibleBehind, automatic = false)
        assertEquals(6, plan.currentSlot)
        // 下一场（距离 1）优先于任何远场
        plan.moveTo(3)
        val next = plan.mediaAt(4)
        plan.followMedia(next, automatic = false)
        assertEquals(4, plan.currentSlot)
    }

    @Test fun mismatchedControllerAndQueueEventsWaitInsteadOfPickingAnotherOccurrence() {
        val ids = (10L..15L).toList()
        val plan = ShufflePlaybackPlan(6, 0)
        plan.moveTo(5)
        val old = plan.snapshot(ids, 10)
        plan.moveTo(6)
        val next = plan.snapshot(ids, 10)
        assertEquals(-1, old.window.playingIndex(next, old.songId))
        assertEquals(-1, next.window.playingIndex(old, next.songId))
        assertEquals(-1, old.window.copy(epoch = 11).playingIndex(next, next.songId))
        assertEquals(next.currentSlot - old.window.firstSlot, old.window.playingIndex(next, next.songId))
    }

    @Test fun nearestOccurrenceFollowsTheStreamInsteadOfTeleportingIntoHistory() {
        // 0.9.116 根因回归：窗口里同一首歌出现多次（预演历史区 + 预排轮次），
        // indexOfFirst 会拿到最早的历史场次 —— 自动切歌/外部跟随必须解析出
        // 离当前中心最近的那一场（正在播的这场、下一场、上一场）。
        val window = listOf(6L, 1L, 3L, 6L, 1L, 3L, 6L, 1L, 3L) // 每首都出现三次
        assertEquals(0, nearestOccurrenceIndexOf(window, 6L, near = 1))
        assertEquals(3, nearestOccurrenceIndexOf(window, 6L, near = 2))
        assertEquals(3, nearestOccurrenceIndexOf(window, 6L, near = 3))
        assertEquals(6, nearestOccurrenceIndexOf(window, 6L, near = 5))
        // 自动切歌：中心在 3（song=6），下一场是 index 4 的 1L —— 不是历史区的 1L
        assertEquals(4, nearestOccurrenceIndexOf(window, 1L, near = 3))
        assertEquals(5, nearestOccurrenceIndexOf(window, 3L, near = 4))
        assertEquals(-1, nearestOccurrenceIndexOf(window, 99L, near = 0))
        assertEquals(-1, nearestOccurrenceIndexOf(window, null, near = 0))
        assertEquals(-1, nearestOccurrenceIndexOf(emptyList(), 1L, near = 0))
    }

    @Test fun windowPlayingSlotResolvedByNearestOccurrenceStaysAdjacentDuringBusLag() {
        // 总线状态滞后、控制器 songId 先到的过渡帧：兜底查找以当前中心为参考，
        // 解析出的播放场次必须与中心相邻（滑一格可达），绝不瞬移到历史场次。
        val ids = (10L..15L).toList()
        val plan = ShufflePlaybackPlan(6, 0)
        plan.moveTo(5)
        val wall = plan.snapshot(ids, 3).window.ids // 30 场的窗口列表
        val centerIdx = 5 - plan.snapshot(ids, 3).window.firstSlot
        // 模拟"songId 已更新、游标还没跟上"：拿下一首的歌 id 兜底查找
        val nextSong = plan.snapshot(ids, 3).window.songAt(6)!!
        val resolved = nearestOccurrenceIndexOf(wall, nextSong, near = centerIdx)
        assertEquals(1, abs(resolved - centerIdx))
        assertEquals(plan.snapshot(ids, 3).window.songAt(6), wall[resolved])
    }
}
