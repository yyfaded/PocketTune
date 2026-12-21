package com.pocket.tune.ui.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 全局液态玻璃触控层级管理器（先按为主 / First-Touch Dominance + 回弹沉降保持）：
 *
 * 核心规则：
 * 1. 任何毛玻璃组件在被手指按下的那一瞬间，登记进入活动触控栈；
 * 2. 栈中第 1 个元素（即【最先按下的那只手】）享有全屏最高层级（zIndex = 100f）；
 * 3. 另一只手在后续同时按下的其他组件，依次排在栈后（zIndex = 80f, 70f...），
 *    严格保持在先按下的组件之下；
 * 4. 当手指松开时，组件不会立即掉落回原层级，而是进入【回弹沉降态 (settling)】保持 480ms，
 *    确保阻尼弹簧在半空中弹回原位的全过程中，层级始终在最上层，彻底杜绝松手瞬间穿模下陷；
 * 5. 沉降彻底静止后，组件才平滑回退到默认的基线层级。
 */
@Stable
class GlassTouchLayerManager(private val coroutineScope: CoroutineScope) {
    val activeStack = mutableStateListOf<String>()
    val settlingStack = mutableStateListOf<String>()
    private val settlingJobs = mutableMapOf<String, Job>()

    fun onTouchDown(layerKey: String) {
        settlingJobs[layerKey]?.cancel()
        settlingJobs.remove(layerKey)
        settlingStack.remove(layerKey)
        if (!activeStack.contains(layerKey)) {
            activeStack.add(layerKey)
        }
    }

    fun onTouchUp(layerKey: String) {
        if (activeStack.contains(layerKey)) {
            activeStack.remove(layerKey)
            if (!settlingStack.contains(layerKey)) {
                settlingStack.add(0, layerKey)
            }
            settlingJobs[layerKey]?.cancel()
            settlingJobs[layerKey] = coroutineScope.launch {
                // 等待毛玻璃 Spring 阻尼回弹彻底归位（Compose spring(0.5f, 300f) 衰减周期约 480ms）
                delay(480L)
                settlingStack.remove(layerKey)
                settlingJobs.remove(layerKey)
            }
        }
    }

    fun getZIndex(layerKey: String, defaultZ: Float): Float {
        val activeIndex = activeStack.indexOf(layerKey)
        if (activeIndex >= 0) {
            return if (activeIndex == 0) 100f else (90f - activeIndex * 10f).coerceAtLeast(20f)
        }
        val settlingIndex = settlingStack.indexOf(layerKey)
        if (settlingIndex >= 0) {
            return if (activeStack.isEmpty() && settlingIndex == 0) {
                100f
            } else {
                (80f - settlingIndex * 10f).coerceAtLeast(15f)
            }
        }
        return defaultZ
    }
}

@Composable
fun rememberGlassTouchLayerManager(): GlassTouchLayerManager {
    val scope = rememberCoroutineScope()
    return remember(scope) { GlassTouchLayerManager(scope) }
}

/**
 * 监听毛玻璃组件的触控按下与抬起/取消事件。
 * 使用 PointerEventPass.Initial 保证在子组件消费手势之前第一时间拦截 Down 事件，
 * 并在松手/取消时通过 finally 保证一定出栈。
 */
fun Modifier.trackGlassTouch(
    layerKey: String,
    manager: GlassTouchLayerManager
): Modifier = pointerInput(layerKey, manager) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        manager.onTouchDown(layerKey)
        try {
            do {
                val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                val anyPressed = event.changes.any { it.pressed }
            } while (anyPressed)
        } finally {
            manager.onTouchUp(layerKey)
        }
    }
}
