package com.pocket.tune.ui.player

import android.content.res.Configuration
import android.graphics.Bitmap
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.pocket.tune.auth.LyricLine
import com.pocket.tune.player.PlayerState
import com.pocket.tune.player.QueueCover
import com.pocket.tune.ui.components.CoverBitmapCache
import com.pocket.tune.ui.components.edgeBlur
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

class LandscapePlayerViewportTest {
    @get:Rule val compose = createComposeRule()

    @Test fun portraitHostMeasuresALandscapeCanvasAndMapsTouches() = checkCanvas(rotate = true)
    @Test fun wideHostDoesNotRotateAgain() = checkCanvas(rotate = false)

    @Test fun coverFlowBlurSettlesIntoTheBackgroundAtBothClipEdges() {
        assumeTrue(Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
        compose.setContent {
            Box(Modifier.size(180.dp, 60.dp).background(Color.Black).testTag("blurRail")) {
                Box(
                    Modifier.fillMaxSize()
                        .edgeBlur(
                            horizontal = true, extent = 24.dp, leftInset = 0.dp,
                            useManagedLayer = true, edgeFeather = 9.dp
                        )
                        .background(Color.White)
                )
            }
        }
        val image = compose.onNodeWithTag("blurRail").captureToImage()
        val pixels = image.toPixelMap()
        val midY = image.height / 2
        assertTrue(pixels[image.width / 2, midY].red > 0.98f)
        assertTrue(pixels[0, midY].red < 0.06f)
        assertTrue(pixels[image.width - 1, midY].red < 0.06f)
    }

    @Test fun coverFlowLyricsStayReadOnlyAndAllowTheBackgroundTap() {
        var backgroundTaps = 0
        compose.setContent {
            Box(
                Modifier.size(280.dp, 120.dp).testTag("coverFlowContent")
                    .pointerInput(Unit) { detectTapGestures { backgroundTaps++ } }
            ) {
                CompositionLocalProvider(LocalStylePreviewLyrics provides listOf(
                    LyricLine(startTimeMs = 0, text = "Read-only lyric")
                )) {
                    CoverFlowLyrics(PlayerState())
                }
            }
        }
        compose.onNodeWithText("Read-only lyric").assertHasNoClickAction()
            .performTouchInput { click(center) }
        compose.runOnIdle { assertEquals(1, backgroundTaps) }
        compose.onNodeWithTag("coverFlowContent").performTouchInput {
            click(Offset(center.x, height - 5f))
        }
        compose.runOnIdle { assertEquals(2, backgroundTaps) }
    }

    @Test fun coverFlowReflectsOnlyTheBottomOfTheArtworkAndFadesItOut() {
        val red = Color.Red.toArgb()
        val green = Color.Green.toArgb()
        val blue = Color.Blue.toArgb()
        val cover = Bitmap.createBitmap(
            IntArray(100 * 100) { pixel ->
                when (pixel / 100) {
                    in 0..67 -> red
                    in 68..89 -> green
                    else -> blue
                }
            },
            100, 100, Bitmap.Config.ARGB_8888
        )
        val path = "cover-flow-reflection-test"
        CoverBitmapCache.put(path, cover.asImageBitmap())
        compose.setContent {
            val ripple = rememberCoverFlowRipple(120.dp, 36.dp)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                checkNotNull(ripple) { "The reflection shader must compile on Android 13 or newer" }
            }
            Box(Modifier.size(120.dp, 156.dp).background(Color.Black).testTag("coverFlowStage")) {
                CoverFlowArtwork(
                    cover = QueueCover(1L, "Test art", path),
                    modifier = Modifier.fillMaxSize(),
                    face = 120.dp,
                    reflection = 36.dp,
                    variant = 0,
                    clickable = false,
                    onClick = {},
                    ripple = ripple
                )
            }
        }
        val rendered = compose.onNodeWithTag("coverFlowStage").captureToImage()
        val pixels = rendered.toPixelMap()
        val x = rendered.width / 2
        val seam = rendered.width
        val depth = rendered.height - seam
        assertTrue(pixels[x, seam / 2].red > 0.9f)
        val reflectedBottom = pixels[x, seam + depth / 8]
        val reflectedNextBand = pixels[x, seam + depth / 2]
        val reflectionEnd = pixels[x, rendered.height - 2]
        assertTrue(reflectedBottom.blue > 0.15f && reflectedBottom.red < 0.03f)
        assertTrue(reflectedNextBand.green > 0.04f && reflectedNextBand.red < 0.03f)
        assertTrue(reflectionEnd.green < reflectedNextBand.green * 0.25f)
    }

    @Test fun bothLandscapeEdgesReturnAfterTheCanvasRotates() {
        var returns = 0
        compose.setContent {
            Box(Modifier.size(200.dp, 300.dp).testTag("viewport")) {
                LandscapePlayerViewport(onBack = { returns++ }) {
                    Box(Modifier.fillMaxSize())
                }
            }
        }
        // Logical landscape left/right are physical top/bottom in the portrait window.
        compose.onNodeWithTag("viewport").performTouchInput {
            down(Offset(center.x, 2f))
            moveBy(Offset(0f, height * 0.6f))
            up()
        }
        compose.onNodeWithTag("viewport").performTouchInput {
            down(Offset(center.x, height - 2f))
            moveBy(Offset(0f, -height * 0.6f))
            up()
        }
        compose.runOnIdle { assertEquals(2, returns) }
        compose.onNodeWithTag("viewport").performTouchInput {
            down(center)
            moveBy(Offset(0f, height * 0.3f))
            up()
        }
        compose.runOnIdle { assertEquals("Content swipes must not close the player", 2, returns) }
    }

    @Test fun landscapeWindowLeavesEdgeGesturesToAndroid() {
        var returns = 0
        compose.setContent {
            Box(Modifier.size(300.dp, 200.dp).testTag("wideViewport")) {
                LandscapePlayerViewport(onBack = { returns++ }) {
                    Box(Modifier.fillMaxSize())
                }
            }
        }
        // Injected pointer input does not go through Android's system gesture dispatcher.
        // A real landscape window must therefore leave both gestures unclaimed here.
        compose.onNodeWithTag("wideViewport").performTouchInput {
            down(Offset(2f, center.y))
            moveBy(Offset(width * 0.6f, 0f))
            up()
        }
        compose.onNodeWithTag("wideViewport").performTouchInput {
            down(Offset(width - 2f, center.y))
            moveBy(Offset(-width * 0.6f, 0f))
            up()
        }
        compose.runOnIdle { assertEquals(0, returns) }
    }

    private fun checkCanvas(rotate: Boolean) {
        var size = IntSize.Zero
        var orientation = 0
        var clicks = 0
        compose.setContent {
            Box(Modifier.size(if (rotate) 200.dp else 300.dp, if (rotate) 300.dp else 200.dp)) {
                LandscapePlayerViewport {
                    val config = LocalConfiguration.current
                    SideEffect { orientation = config.orientation }
                    Box(Modifier.onSizeChanged { size = it }.size(300.dp, 200.dp)) {
                        Box(Modifier.size(40.dp).testTag("corner").clickable { clicks++ })
                    }
                }
            }
        }
        compose.onNodeWithTag("corner").performTouchInput { click(center) }
        compose.runOnIdle {
            assertTrue(size.width > size.height)
            assertEquals(Configuration.ORIENTATION_LANDSCAPE, orientation)
            assertEquals(1, clicks)
        }
    }
}
