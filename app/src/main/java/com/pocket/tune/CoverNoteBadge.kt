package com.pocket.tune

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import com.pocket.tune.ui.components.brandCoverGradient
import com.pocket.tune.ui.components.brandCoverNoteTint
import com.pocket.tune.ui.components.defaultCoverTintBrush

/**
 * 圆形默认封面：「品牌渐变 + 音符」占位，亮/暗两套。
 *
 * 渐变方向：linearGradient 默认从左上到右下 → 左上角是第一个颜色。
 * - 亮色（跟随系统浅色）：左上 #E5DEFF（略微粉）→ 右下 #9CF1F1（浅蓝），整体偏浅蓝
 * - 暗色（跟随系统深色）：#433587（深紫蓝）→ #004F51（深青）
 * 颜色与播放器封面墙、空队列背景统一读 [brandCoverGradient]，一处改各处一致。
 *
 * [variant]：没有真封面时按当前歌曲取默认花色（0..5）。用户 2026-10-23 反馈
 * 「在电台卡上切歌，底下的封面不变」——旧版这个圆盘永远画同一张品牌渐变，
 * 云端歌又没有 artworkPath，于是看起来像卡住了；现在花色跟着 songId 走。
 */
@Composable
fun CoverNoteBadge(modifier: Modifier = Modifier, variant: Int = 0) {
    val tintBrush = defaultCoverTintBrush(variant)
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(
                Brush.linearGradient(brandCoverGradient())
            ),
        contentAlignment = Alignment.Center
    ) {
        // 用户 2026-10-29：花色也要是渐变，不能是一块纯色（见 defaultCoverTintBrush）。
        if (tintBrush != null) {
            Box(Modifier.fillMaxSize().background(tintBrush))
        }
        Icon(
            imageVector = MusicNoteIcon,
            contentDescription = null,
            tint = brandCoverNoteTint().copy(alpha = 0.7f),
            modifier = Modifier.size(20.dp)
        )
    }
}
