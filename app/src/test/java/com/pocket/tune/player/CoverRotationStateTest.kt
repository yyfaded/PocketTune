package com.pocket.tune.player

import org.junit.Assert.*
import org.junit.Test

class CoverRotationStateTest {
    @Test fun newSongStartsUprightAndDepartingDiscNeverResets() {
        val clock = CoverRotationState()
        clock.start(1)
        repeat(80) { clock.advance(0.025f) }
        val old = clock.current
        val angle = old.degrees
        val arriving = clock.discFor(2)
        assertEquals(0f, arriving.degrees, 0f)
        clock.start(2)
        assertSame(arriving, clock.current)
        assertEquals(angle, old.degrees, 0f)
        assertEquals(0f, clock.current.degrees, 0f)
        clock.advance(0.025f)
        assertEquals(angle, old.degrees, 0f)
        assertTrue(clock.current.degrees in 0f..0.1f)
    }

    @Test fun previousSongGetsANewUprightDiscAndBothViewsShareIt() {
        val clock = CoverRotationState()
        clock.start(1)
        repeat(40) { clock.advance(0.025f) }
        val departed = clock.current
        clock.start(2)
        clock.start(1)
        assertNotSame(departed, clock.current)
        assertEquals(0f, clock.current.degrees, 0f)
        assertSame(clock.discFor(1), clock.current)
        repeat(16) { clock.advance(0.025f) }
        val before = clock.current.degrees
        clock.start(1) // Player acknowledgement must not restart the home-triggered phase.
        clock.advance(0.025f)
        // Established speed is one turn per 15 seconds: 24 degrees/s * 25ms.
        assertEquals(0.6f, clock.current.degrees - before, 0.0001f)
    }

    @Test fun rapidTapsWrappingBackToTheSameSongRestartUpright() {
        // 0.9.109：快速连点 2 号封面绕队列一整圈回到原歌，途中没有 start() 切走 current，
        // 盘的角度一直在涨；restart(同一首) 必须强制归 0 正面起转（音乐从头播 = 旋转从头转）。
        val clock = CoverRotationState()
        clock.start(1)
        repeat(400) { clock.advance(0.025f) } // 转了好几圈
        assertTrue(clock.current.degrees > 0f)
        clock.restart(1)
        assertEquals(0f, clock.current.degrees, 0f)
        clock.advance(0.025f)
        assertTrue(clock.current.degrees in 0f..0.1f)
    }

    @Test fun restartSwitchingSongsReusesFreshDiscAndNeverMovesTheDepartingOne() {
        val clock = CoverRotationState()
        clock.start(1)
        repeat(40) { clock.advance(0.025f) }
        val departed = clock.current
        val angle = departed.degrees
        clock.restart(2)
        assertEquals(angle, departed.degrees, 0f)
        assertNotSame(departed, clock.current)
        assertEquals(0f, clock.current.degrees, 0f)
        assertSame(clock.discFor(2), clock.current)
        repeat(16) { clock.advance(0.025f) }
        // 播放确认期间 start(2) 不复位（首页/底栏同角度继续转）——
        // restart 只属于"落位重新播放"这一次，start 的确认语义保持不变。
        val before = clock.current.degrees
        clock.start(2)
        clock.advance(0.025f)
        assertEquals(0.6f, clock.current.degrees - before, 0.0001f)
    }
    @Test fun restartingSameSongForBadgePreservesOutgoingDisc() {
        val clock = CoverRotationState()
        clock.start(1)
        repeat(80) { clock.advance(0.025f) }
        val outgoing = clock.current
        val angle = outgoing.degrees
        clock.restartWithNewDisc(1)
        assertNotSame(outgoing, clock.current)
        assertEquals(angle, outgoing.degrees, 0f)
        assertEquals(0f, clock.current.degrees, 0f)
        clock.advance(0.025f)
        assertEquals(angle, outgoing.degrees, 0f)
        assertSame(clock.current, clock.discFor(1))
    }
}
