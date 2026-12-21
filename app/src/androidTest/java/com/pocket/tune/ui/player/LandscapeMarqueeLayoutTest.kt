package com.pocket.tune.ui.player

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.assertTrue

class LandscapeMarqueeLayoutTest {
    @get:Rule val compose = createComposeRule()

    @Test fun longTitleLeavesRoomForArtistAndLyricsInClassicSplit() {
        compose.setContent {
            Column(Modifier.width(220.dp).height(300.dp)) {
                Row(Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        FadeMarqueeText(
                            text = "一首非常非常长的音乐标题一定需要滚动才能完整显示",
                            color = Color.White, fontSize = 24.sp,
                            modifier = Modifier.fillMaxWidth().testTag("title")
                        )
                        FadeMarqueeText(
                            text = "歌手的名字", color = Color.White, fontSize = 13.sp,
                            modifier = Modifier.fillMaxWidth().testTag("artist")
                        )
                    }
                    Box(Modifier.size(36.dp))
                }
                Box(Modifier.fillMaxWidth().weight(1f).testTag("lyrics"))
            }
        }
        assertHeightAtMost("title", 40.dp)
        assertHeightAtMost("artist", 30.dp)
        compose.onNodeWithTag("lyrics").assertHeightIsAtLeast(200.dp)
    }

    @Test fun longMvTitleDoesNotExpandTheMiniPlayerRow() {
        compose.setContent {
            Row(Modifier.width(260.dp).testTag("miniPlayer")) {
                Box(Modifier.size(68.dp))
                Column(Modifier.width(192.dp)) {
                    FadeMarqueeText(
                        text = "这是一首特别特别长而且需要走马灯滚动的音乐标题",
                        color = Color.White, fontSize = 15.sp,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("歌手", fontSize = 12.sp)
                }
            }
        }
        compose.onNodeWithTag("miniPlayer").assertHeightIsEqualTo(68.dp)
    }

    private fun assertHeightAtMost(tag: String, maximum: Dp) {
        val height = compose.onNodeWithTag(tag).fetchSemanticsNode().size.height
        assertTrue("$tag occupied $height pixels", height <= with(compose.density) { maximum.roundToPx() })
    }
}
