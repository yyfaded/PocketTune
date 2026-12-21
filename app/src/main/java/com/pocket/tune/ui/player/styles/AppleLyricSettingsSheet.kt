package com.pocket.tune.ui.player.styles

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocket.tune.ui.components.edgeBlur
import com.pocket.tune.ui.profile.SettingsLiquidSlider
import kotlin.math.roundToInt

/**
 * Apple Music 播放器歌词显示与样式偏好设置（照搬 Halcyon PlayerLyricControls）。
 */
internal class AppleLyricOptions(private val prefs: android.content.SharedPreferences) {
    var showTranslation by mutableStateOf(prefs.getBoolean("translation", true))
        private set
    var showPronunciation by mutableStateOf(prefs.getBoolean("pronunciation", false))
        private set
    var wordLift by mutableStateOf(prefs.getBoolean("word_lift", true))
        private set
    var sustainMotion by mutableStateOf(prefs.getBoolean("sustain_motion", true))
        private set
    var sustainThresholdMs by mutableFloatStateOf(prefs.getFloat("sustain_threshold_ms", 3000f))
        private set
    var keepScreenOn by mutableStateOf(prefs.getBoolean("keep_screen_on", false))
        private set
    var primarySize by mutableFloatStateOf(prefs.getFloat("primary_size", 32f))
        private set
    var fontScale by mutableFloatStateOf(prefs.getFloat("font_scale", 100f))
        private set
    var translationSize by mutableFloatStateOf(prefs.getFloat("translation_size", 16f))
        private set
    var nonCurrentBlur by mutableFloatStateOf(prefs.getFloat("non_current_blur", 0f))
        private set

    fun translation(value: Boolean) { showTranslation = value; prefs.edit().putBoolean("translation", value).apply() }
    fun pronunciation(value: Boolean) { showPronunciation = value; prefs.edit().putBoolean("pronunciation", value).apply() }
    fun lift(value: Boolean) { wordLift = value; prefs.edit().putBoolean("word_lift", value).apply() }
    fun sustain(value: Boolean) { sustainMotion = value; prefs.edit().putBoolean("sustain_motion", value).apply() }
    fun sustainThreshold(value: Float) { sustainThresholdMs = value; prefs.edit().putFloat("sustain_threshold_ms", value).apply() }
    fun screenOn(value: Boolean) { keepScreenOn = value; prefs.edit().putBoolean("keep_screen_on", value).apply() }
    fun primary(value: Float) { primarySize = value; prefs.edit().putFloat("primary_size", value).apply() }
    fun scale(value: Float) { fontScale = value; prefs.edit().putFloat("font_scale", value).apply() }
    fun secondary(value: Float) { translationSize = value; prefs.edit().putFloat("translation_size", value).apply() }
    fun blur(value: Float) { nonCurrentBlur = value; prefs.edit().putFloat("non_current_blur", value).apply() }
}

@Composable
internal fun rememberAppleLyricOptions(): AppleLyricOptions {
    val context = LocalContext.current.applicationContext
    return remember(context) { AppleLyricOptions(context.getSharedPreferences("apple_lyric_display", 0)) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppleLyricSettingsSheet(options: AppleLyricOptions, onDismiss: () -> Unit) {
    var stylePage by remember { mutableStateOf(false) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 580.dp)
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (stylePage) {
                    IconButton(
                        onClick = { stylePage = false },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            Icons.Rounded.ArrowBack,
                            contentDescription = "返回",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = if (stylePage) "歌词样式" else "歌词显示",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = com.pocket.tune.ui.theme.LocalAppFontFamily.current
                )
            }

            AnimatedContent(
                targetState = stylePage,
                transitionSpec = {
                    if (targetState) {
                        (slideInHorizontally(tween(240)) { it } + fadeIn(tween(240))) togetherWith
                            (slideOutHorizontally(tween(200)) { -it / 3 } + fadeOut(tween(200)))
                    } else {
                        (slideInHorizontally(tween(240)) { -it / 3 } + fadeIn(tween(240))) togetherWith
                            (slideOutHorizontally(tween(200)) { it } + fadeOut(tween(200)))
                    }
                },
                label = "lyricSettingsContent"
            ) { isStyle ->
                val scroll = rememberScrollState()
                Column(
                    Modifier
                        .fillMaxWidth()
                        .edgeBlur(
                            horizontal = false,
                            extent = 36.dp,
                            topStrength = { if (scroll.value > 0) 1f else 0f },
                            bottomStrength = { if (scroll.canScrollForward) 1f else 0f }
                        )
                        .verticalScroll(scroll)
                        .navigationBarsPadding()
                        .padding(horizontal = 22.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (!isStyle) {
                        LyricSwitchItem("显示翻译", options.showTranslation, options::translation)
                        LyricSwitchItem("显示注音", options.showPronunciation, options::pronunciation)
                        LyricSwitchItem("逐字抬升", options.wordLift, options::lift)
                        LyricSwitchItem("拉长音动效", options.sustainMotion, options::sustain)
                        LyricSliderItem(
                            title = "拉长音触发阈值",
                            value = options.sustainThresholdMs,
                            range = 1000f..5000f,
                            unit = "ms",
                            onChange = options::sustainThreshold
                        )
                        LyricSwitchItem("保持屏幕常亮", options.keepScreenOn, options::screenOn)

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { stylePage = true }
                                .padding(vertical = 14.dp, horizontal = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "歌词样式",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Medium,
                                    fontFamily = com.pocket.tune.ui.theme.LocalAppFontFamily.current
                                )
                                Text("›", fontSize = 22.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                            }
                        }
                    } else {
                        LyricSliderItem(
                            title = "歌词字号",
                            value = options.primarySize,
                            range = 18f..36f,
                            unit = "sp",
                            onChange = options::primary
                        )
                        LyricSliderItem(
                            title = "歌词缩放",
                            value = options.fontScale,
                            range = 80f..140f,
                            unit = "%",
                            onChange = options::scale
                        )
                        LyricSliderItem(
                            title = "翻译字号",
                            value = options.translationSize,
                            range = 10f..24f,
                            unit = "sp",
                            onChange = options::secondary
                        )
                        LyricSliderItem(
                            title = "未唱行模糊",
                            value = options.nonCurrentBlur,
                            range = 0f..100f,
                            unit = "%",
                            onChange = options::blur
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                }
            }
        }
    }
}

@Composable
private fun LyricSwitchItem(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onChange(!checked) }
            .padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            title,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            fontFamily = com.pocket.tune.ui.theme.LocalAppFontFamily.current
        )
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun LyricSliderItem(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    unit: String,
    onChange: (Float) -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp, horizontal = 4.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                title,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = com.pocket.tune.ui.theme.LocalAppFontFamily.current
            )
            Text(
                "${value.roundToInt()} $unit",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )
        }
        Spacer(Modifier.height(6.dp))
        SettingsLiquidSlider(
            value = value,
            range = range,
            onValueChange = onChange,
            compactThumb = true
        )
    }
}
