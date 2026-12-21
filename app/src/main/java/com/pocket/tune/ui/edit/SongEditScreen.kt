package com.pocket.tune.ui.edit

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hakim.liquify.Backdrop
import com.hakim.liquify.highlight.Highlight
import com.hakim.liquify.interaction.rememberInteractiveHighlight
import com.hakim.liquify.liquify
import com.hakim.liquify.material.LocalGlassMaterial
import com.hakim.liquify.shadow.Shadow
import com.pocket.tune.ui.components.CoverImage
import com.pocket.tune.ui.components.formatTime
import com.pocket.tune.ui.theme.aospCjkFontFamily

@Composable
fun SongEditScreen(
    songId: Long,
    contentBackdrop: Backdrop? = null,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val vm: SongEditViewModel = viewModel(factory = SongEditViewModel.factory(songId), key = "edit$songId")
    val cs = MaterialTheme.colorScheme
    val isDark = cs.surface.luminance() < 0.5f
    val inkColor = if (isDark) Color.White else Color.Black
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = inkColor,
        unfocusedTextColor = inkColor,
        focusedLabelColor = inkColor,
        unfocusedLabelColor = inkColor,
        cursorColor = inkColor
    )
    val glassMaterial = LocalGlassMaterial.current
    val backInteraction = rememberInteractiveHighlight()

    val song by vm.song.collectAsStateWithLifecycle()
    val saving by vm.saving.collectAsStateWithLifecycle()

    var title by remember { mutableStateOf("") }
    var artist by remember { mutableStateOf("") }
    var seeded by remember { mutableStateOf(false) }

    // 首次加载时用数据库当前值填充表单，之后编辑不会被数据库刷新覆盖
    LaunchedEffect(song) {
        val s = song
        if (s != null && !seeded) {
            title = s.title
            artist = s.artist
            seeded = true
        }
    }

    var titleError by remember { mutableStateOf(false) }

    val artworkPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) vm.changeArtwork(uri) { }
    }

    // 透明背景透出底层的 HomeFlowBackground 流光，不再用半透明白/黑把屏幕盖住
    Box(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 40.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                // 照搬主题/UI材质二级页的 44dp 圆形液态玻璃返回控件
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .liquify(
                            shape = CircleShape,
                            material = glassMaterial,
                            backdrop = contentBackdrop,
                            highlight = Highlight.Default,
                            shadow = Shadow(
                                radius = 12.dp,
                                offset = DpOffset(0.dp, 4.dp),
                                color = Color.Black.copy(alpha = if (isDark) 0.20f else 0.08f)
                            ),
                            interaction = backInteraction,
                            dragging = true,
                            stretching = false,
                            interactiveHighlight = false,
                            layerBlock = {
                                val pressScale = 1f + 0.12f * backInteraction.pressProgress
                                scaleX = pressScale
                                scaleY = pressScale
                            }
                        )
                        .clickable(
                            interactionSource = null,
                            indication = null,
                            onClick = onBack
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(Modifier.size(22.dp)) {
                        val side = size.minDimension
                        val strokeWidth = side * 0.085f
                        val path = Path().apply {
                            moveTo(side * 0.62f, side * 0.22f)
                            lineTo(side * 0.35f, side * 0.5f)
                            lineTo(side * 0.62f, side * 0.78f)
                        }
                        drawPath(
                            path = path,
                            color = cs.onSurface,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }
                }

                Text(
                    "编辑歌曲",
                    style = TextStyle(
                        fontSize = 18.sp,
                        fontWeight = FontWeight(600),
                        fontFamily = aospCjkFontFamily(),
                        color = cs.onSurface
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 14.dp)
                )

                TextButton(
                    onClick = {
                        if (title.isBlank()) {
                            titleError = true
                        } else {
                            vm.save(title, artist, song?.note.orEmpty()) { ok -> if (ok) onBack() }
                        }
                    },
                    enabled = !saving
                ) {
                    Text(
                        "保存",
                        style = TextStyle(
                            fontSize = 16.sp,
                            fontWeight = FontWeight(600),
                            fontFamily = aospCjkFontFamily(),
                            color = cs.primary
                        )
                    )
                }
            }

            Box(
                contentAlignment = Alignment.BottomCenter,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(top = 20.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CoverImage(
                        path = song?.artworkPath,
                        modifier = Modifier.size(168.dp),
                        contentDescription = "封面",
                        corner = 28.dp
                    )
                    TextButton(onClick = {
                        artworkPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(
                            "更换封面",
                            style = TextStyle(
                                fontSize = 14.sp,
                                fontWeight = FontWeight(550),
                                fontFamily = aospCjkFontFamily()
                            ),
                            modifier = Modifier.padding(start = 6.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                song?.let {
                    Text(
                        "时长 ${formatTime(it.durationMs)} · 播放 ${it.playCount} 次",
                        style = TextStyle(
                            fontSize = 13.sp,
                            fontWeight = FontWeight(550),
                            fontFamily = aospCjkFontFamily(),
                            color = inkColor
                        ),
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; titleError = false },
                    label = {
                        Text(
                            "歌曲名称",
                            style = TextStyle(
                                fontFamily = aospCjkFontFamily(),
                                fontWeight = FontWeight(550),
                                color = inkColor
                            )
                        )
                    },
                    textStyle = TextStyle(
                        fontSize = 15.sp,
                        fontFamily = aospCjkFontFamily(),
                        fontWeight = FontWeight(550),
                        color = inkColor
                    ),
                    colors = fieldColors,
                    shape = RoundedCornerShape(22.dp),
                    isError = titleError,
                    supportingText = if (titleError) {
                        {
                            Text(
                                "名称不能为空",
                                style = TextStyle(
                                    fontFamily = aospCjkFontFamily(),
                                    fontWeight = FontWeight(550)
                                )
                            )
                        }
                    } else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = artist,
                    onValueChange = { artist = it },
                    label = {
                        Text(
                            "歌手 / 作者（可选）",
                            style = TextStyle(
                                fontFamily = aospCjkFontFamily(),
                                fontWeight = FontWeight(550),
                                color = inkColor
                            )
                        )
                    },
                    textStyle = TextStyle(
                        fontSize = 15.sp,
                        fontFamily = aospCjkFontFamily(),
                        fontWeight = FontWeight(550),
                        color = inkColor
                    ),
                    colors = fieldColors,
                    shape = RoundedCornerShape(22.dp),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                )
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
