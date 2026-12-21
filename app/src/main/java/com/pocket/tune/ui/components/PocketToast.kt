package com.pocket.tune.ui.components

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.pocket.tune.ui.theme.GeourceSansFamily
import com.pocket.tune.ui.theme.LocalAppFontFamily
import com.pocket.tune.ui.theme.MiSansBoldFamily
import com.pocket.tune.ui.theme.SourceHanSansFamily
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch

private val ToastCardCorner = 24.dp
private val ToastCardBackground = Color.White
private val ToastPrimaryInk = Color(0xFF1B1B1F)
private val ToastSecondaryInk = Color(0xFF5F626B)
private const val ToastFadeInMs = 280
private const val ToastFadeOutMs = 320

internal fun pocketToastFontFamily(fontFamilyMode: Int): FontFamily = when (fontFamilyMode) {
    1 -> GeourceSansFamily
    2 -> MiSansBoldFamily
    else -> SourceHanSansFamily
}

@Composable
internal fun PocketToastCapsuleCard(
    message: String,
    fontFamily: FontFamily,
    modifier: Modifier = Modifier
) {
    val lines = remember(message) {
        message.trim().split('\n').map { it.trim() }.filter { it.isNotEmpty() }
    }
    if (lines.isEmpty()) return
    val isMultiLine = lines.size > 1
    Surface(
        modifier = modifier
            .padding(horizontal = 24.dp)
            .widthIn(min = 128.dp, max = 340.dp)
            .flClashCardShadow(corner = ToastCardCorner, dark = false),
        shape = RoundedCornerShape(ToastCardCorner),
        color = ToastCardBackground,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = 22.dp,
                vertical = if (isMultiLine) 14.dp else 13.dp
            ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!isMultiLine) {
                Text(
                    text = lines[0],
                    color = ToastPrimaryInk,
                    fontSize = 14.5.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight(550),
                    fontFamily = fontFamily,
                    textAlign = TextAlign.Center
                )
            } else {
                Text(
                    text = lines[0],
                    color = ToastPrimaryInk,
                    fontSize = 14.5.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = fontFamily,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                lines.drop(1).forEachIndexed { index, line ->
                    if (index > 0) Spacer(Modifier.height(2.dp))
                    Text(
                        text = line,
                        color = ToastSecondaryInk,
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight(550),
                        fontFamily = fontFamily,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

class PocketToast private constructor(
    private val message: String,
    private val durationMs: Long
) {
    private val id = java.util.UUID.randomUUID().toString()
    fun show() { events.tryEmit(Event(id, message, durationMs)) }
    fun cancel() { events.tryEmit(Event(id, null, durationMs)) }

    private data class Event(val id: String, val message: String?, val durationMs: Long)

    companion object {
        const val LENGTH_SHORT = 0
        const val LENGTH_LONG = 1
        private val events = MutableSharedFlow<Event>(extraBufferCapacity = 32)

        fun makeText(
            context: Context,
            text: CharSequence,
            duration: Int,
            extendForReading: Boolean = false
        ): PocketToast = PocketToast(text.toString(), displayDuration(duration, extendForReading))

        internal fun scrollTopHint(text: String): PocketToast =
            PocketToast(text, 3_000L)

        internal fun playbackFailure(text: String, extendForReading: Boolean): PocketToast =
            PocketToast(text, displayDuration(LENGTH_LONG, extendForReading))

        private fun displayDuration(duration: Int, extendForReading: Boolean): Long =
            (if (duration == LENGTH_LONG) 3_600L else 2_200L) + (if (extendForReading) 1_500L else 0L)

        @OptIn(ExperimentalLayoutApi::class)
        @Composable
        fun Host() {
            var event by remember { mutableStateOf<Event?>(null) }
            var visible by remember { mutableStateOf(false) }
            val fontFamily = LocalAppFontFamily.current

            LaunchedEffect(Unit) {
                var displayJob: Job? = null
                events.collect { next ->
                    if (next.message == null) {
                        if (event?.id == next.id) {
                            displayJob?.cancel()
                            visible = false
                        }
                    } else {
                        displayJob?.cancel()
                        displayJob = launch {
                            if (visible && event != null) {
                                visible = false
                                delay(220)
                            }
                            event = next
                            visible = true
                            delay(next.durationMs)
                            visible = false
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(1000f)
                    .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility)
                    .padding(bottom = 110.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                AnimatedVisibility(
                    visible = visible,
                    enter = fadeIn(tween(ToastFadeInMs, easing = FastOutSlowInEasing)),
                    exit = fadeOut(tween(ToastFadeOutMs, easing = FastOutSlowInEasing))
                ) {
                    val text = event?.message.orEmpty()
                    if (text.isNotBlank()) {
                        PocketToastCapsuleCard(message = text, fontFamily = fontFamily)
                    }
                }
            }
        }
    }
}
