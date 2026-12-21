package com.pocket.tune

import android.app.ActivityOptions
import android.content.Intent
import android.os.Bundle
import android.content.res.Configuration
import androidx.activity.ComponentActivity
import android.graphics.BitmapFactory
import android.os.Build
import android.os.SystemClock
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.foundation.isSystemInDarkTheme
import com.pocket.tune.ui.theme.PocketTuneTheme
import com.pocket.tune.ui.theme.SourceHanSansFamily
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

internal const val EXTRA_HOME_LAUNCH = "com.pocket.tune.extra.HOME_LAUNCH"

internal const val EXTRA_SYSTEM_BAR_TOP_DP = "com.pocket.tune.extra.SYSTEM_BAR_TOP_DP"
internal const val EXTRA_SYSTEM_BAR_BOTTOM_DP = "com.pocket.tune.extra.SYSTEM_BAR_BOTTOM_DP"
internal const val EXTRA_SYSTEM_BAR_LEFT_DP = "com.pocket.tune.extra.SYSTEM_BAR_LEFT_DP"
internal const val EXTRA_SYSTEM_BAR_RIGHT_DP = "com.pocket.tune.extra.SYSTEM_BAR_RIGHT_DP"

internal data class SystemBarInsetsDp(
    val top: Dp,
    val bottom: Dp,
    val left: Dp,
    val right: Dp
)

/** Keep both launcher aliases intact. The scan and the live page now share one window. */
class SplashActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startActivity(
            Intent(this, MainActivity::class.java).putExtra(EXTRA_HOME_LAUNCH, true),
            ActivityOptions.makeCustomAnimation(this, 0, 0).toBundle()
        )
        finish()
    }
}

/**
 * Mount exactly one real homepage during the old static hold. The splash is a sibling,
 * never part of the glass backdrop's recording. Removing it does not replace MainContent,
 * its LazyLists, Media3 controller, image observers or per-node RuntimeShader caches.
 */
@Composable
internal fun HomeLaunchHost(
    showSplash: Boolean,
    suppliedBars: SystemBarInsetsDp?,
    onExit: () -> Unit,
    home: @Composable (SystemBarInsetsDp?) -> Unit
) {
    var covered by remember { mutableStateOf(showSplash) }
    var mounted by remember { mutableStateOf(!showSplash) }
    var bars by remember { mutableStateOf(suppliedBars) }

    if (mounted) {
        Box(if (covered) Modifier.clearAndSetSemantics { } else Modifier) {
            home(bars)
        }
    }
    if (covered) {
        BackHandler(onBack = onExit)
        PocketTuneTheme {
            SplashScreen(
                onMount = { stableBars ->
                    bars = stableBars
                    mounted = true
                },
                onFinished = { covered = false }
            )
        }
    }
}

// Wait for an actual HWUI submission after the final data update where supported.
// On old/software renderers cross a traversal instead. The caller bounds both paths.
private suspend fun View.awaitHomeFrame() {
    withFrameNanos { }
    val tree = viewTreeObserver
    if (Build.VERSION.SDK_INT >= 29 && isHardwareAccelerated && tree.isAlive) {
        val committed = CompletableDeferred<Unit>()
        val callback = Runnable { committed.complete(Unit) }
        tree.registerFrameCommitCallback(callback)
        try {
            invalidate()
            committed.await()
        } finally {
            if (tree.isAlive) tree.unregisterFrameCommitCallback(callback)
        }
    } else {
        invalidate()
        withFrameNanos { }
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun SplashScreen(onMount: (SystemBarInsetsDp?) -> Unit, onFinished: () -> Unit) {
    val scanProgress = remember { Animatable(0f) }
    val opacity = remember { Animatable(1f) }
    var artwork by remember { mutableStateOf<ImageBitmap?>(null) }
    val context = LocalContext.current
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val systemBars = WindowInsets.systemBarsIgnoringVisibility
    val view = LocalView.current

    LaunchedEffect(Unit) {
        val app = context.applicationContext as? PocketTuneApp
        val readiness = launch { app?.awaitLaunchHome() }

        // The source is a 2560-square drawable, not an mdpi UI icon. Let Image crop to
        // the screen; never inflate the bitmap by the device density on the UI thread.
        val res = context.resources
        val metrics = res.displayMetrics
        artwork = withContext(Dispatchers.IO) {
            val options = BitmapFactory.Options().apply {
                inScaled = false
                inJustDecodeBounds = true
            }
            BitmapFactory.decodeResource(res, R.drawable.splash_bg, options)
            options.inJustDecodeBounds = false
            options.inSampleSize = splashSampleSize(
                options.outWidth, options.outHeight, metrics.widthPixels, metrics.heightPixels
            )
            BitmapFactory.decodeResource(res, R.drawable.splash_bg, options)?.asImageBitmap()
        }
        scanProgress.animateTo(1f, animationSpec = tween(800))
        val window = HomeLaunchWindow(SystemClock.uptimeMillis(), app?.activeWarmQQAccount() != null)
        val insets = SystemBarInsetsDp(
            top = with(density) { systemBars.getTop(density).toDp() },
            bottom = with(density) { systemBars.getBottom(density).toDp() },
            left = with(density) { systemBars.getLeft(density, layoutDirection).toDp() },
            right = with(density) { systemBars.getRight(density, layoutDirection).toDp() }
        )
        onMount(insets.takeIf { it.top > 0.dp })
        delay(window.holdRemaining(SystemClock.uptimeMillis()))
        // No serial network waits. Only the observer is cancelled on expiry; the
        // real controller, radio, and feed keep working normally if offline/slow.
        withTimeoutOrNull(window.readyRemaining(SystemClock.uptimeMillis())) { readiness.join() }
        readiness.cancel()
        withTimeoutOrNull(160L) { view.awaitHomeFrame() }
        opacity.animateTo(0f, tween(260, easing = FastOutLinearInEasing))
        onFinished()
    }

    // 亮/暗模式判断（背景色 + 名字颜色自动切换）
    val darkTheme = isSystemInDarkTheme()
    val textColor = if (darkTheme) Color.White else Color.Black
    val bgColor = if (darkTheme) Color(0xFF100F14) else Color.White  // 暗色 = 开屏图底色 #100F14

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = opacity.value }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                    }
                }
            }
            .background(bgColor)  // ① 底色：亮=白 / 暗=黑
            .drawWithContent {
                drawContent()  // ② 画出里面所有内容（图 + 文字）
                // ③ 扫描遮罩盖在上面：未扫过=盖背景色（图+文字都藏起来）
                val p = scanProgress.value
                if (p >= 1f) return@drawWithContent
                val brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,  // 已扫过（显示图+文字）
                        Color.Transparent,
                        bgColor,            // 未扫过（盖住，露出背景色）
                        bgColor
                    ),
                    start = Offset(size.width * (1f - p), size.height * p),  // 斜线：右上角→左下角
                    end = Offset(
                        size.width * (1f - p) - size.width * 0.35f,
                        size.height * p + size.height * 0.35f  // 沿斜线延伸的模糊过渡带
                    )
                )
                drawRect(brush = brush)  // 直接盖颜色，绝不会有黑色问题
            }
    ) {
        // 开屏背景图（无自己的遮罩，交给外层统一扫描）
        artwork?.let { image ->
            Image(
                bitmap = image,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }
        // 名字：按屏幕比例自适应（任何手机位置和大小都一样）
        val textSize = maxHeight * 0.025f  // 字号 = 屏幕高度 1.9%
        val textTop = maxHeight * 0.644f    // 位置 = 屏幕高度 64.4%
        Text(
            text = "随听·概念版",
            color = textColor,
            fontSize = textSize.value.sp,
            fontFamily = SourceHanSansFamily,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(top = textTop)
        )
    }
}

// ★ 亮色模式预览（静态完整版，不做动画，直接看最终效果）
@Preview(showBackground = true, widthDp = 430, heightDp = 932)
@Composable
fun SplashScreenPreview() {
    SplashScreenStatic(darkTheme = false)
}

// ★ 暗色模式预览
@Preview(showBackground = true, widthDp = 430, heightDp = 932, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun SplashScreenPreviewDark() {
    SplashScreenStatic(darkTheme = true)
}

// 静态版开屏画面（预览专用，不做动画）
@Composable
fun SplashScreenStatic(darkTheme: Boolean) {
    PocketTuneTheme {
        val textColor = if (darkTheme) Color.White else Color.Black
        val bgColor = if (darkTheme) Color(0xFF100F14) else Color.White  // 暗色 = 开屏图底色 #100F14
        BoxWithConstraints(modifier = Modifier.fillMaxSize().background(bgColor)) {
            // 大图：图片本身就是 45° 图标版，正常显示即可（不再旋转）
            Image(
                painter = painterResource(R.drawable.splash_bg),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            // 名字：按屏幕比例自适应（和动画版同一比例）
            val textSize = maxHeight * 0.025f  // 字号 = 屏幕高度 1.9%
            val textTop = maxHeight * 0.7f    // 位置 = 屏幕高度 64.4%
            Text(
                text = "随听·概念版",
                color = textColor,
                fontSize = textSize.value.sp,
                fontFamily = SourceHanSansFamily,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(top = textTop)
            )
        }
    }
}
