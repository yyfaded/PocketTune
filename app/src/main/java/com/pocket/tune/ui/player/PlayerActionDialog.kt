package com.pocket.tune.ui.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hakim.liquify.Backdrop
import com.hakim.liquify.highlight.Highlight
import com.hakim.liquify.interaction.rememberInteractiveHighlight
import com.hakim.liquify.liquify
import com.hakim.liquify.material.GlassMaterial
import com.hakim.liquify.material.LocalGlassMaterial
import com.kyant.shapes.RoundedCornerStyle
import com.kyant.shapes.RoundedRectangle
import com.pocket.tune.auth.RemotePlaylist
import com.pocket.tune.data.db.PlaylistWithCount
import com.pocket.tune.data.repo.MusicRepository
import com.pocket.tune.ui.components.softVerticalEdges
import com.pocket.tune.ui.profile.GlassMaterialMode
import com.pocket.tune.R
import androidx.compose.ui.res.stringResource
import com.pocket.tune.ui.theme.LocalAppFontFamily
import com.pocket.tune.ui.theme.SourceHanSansFamily

internal typealias PlayerDialogProgress = Animatable<Float, AnimationVector1D>

// The app's legacy SourceHanSansFamily maps Medium to the 400 axis. Use a real
// 500 instance only in these dialogs, preserving the rest of the app's typography.
@OptIn(ExperimentalTextApi::class)
private val PlayerDialogSourceHanSans = FontFamily(
    Font(R.font.noto_sans_sc_variable, weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(500)))
)

@Composable
internal fun playerDialogTextStyle(style: TextStyle): TextStyle {
    val family = LocalAppFontFamily.current
    return style.copy(
        fontFamily = if (family == SourceHanSansFamily) PlayerDialogSourceHanSans else family,
        fontWeight = FontWeight.Medium
    )
}

/** Same material, opening spring, closing fade and bounded drag as the theme reset dialog. */
@Composable
internal fun PlayerActionDialog(
    title: String,
    uiMaterialMode: Int,
    backdrop: Backdrop?,
    onDismiss: () -> Unit,
    progress: PlayerDialogProgress,
    dismissEnabled: Boolean = true,
    content: @Composable ColumnScope.(dismiss: () -> Unit) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val isDark = colors.surface.luminance() < 0.5f
    var heldScale by remember { mutableStateOf<Float?>(null) }
    var closing by remember { mutableStateOf(false) }
    fun dismiss() {
        if (closing || !dismissEnabled) return
        closing = true
        heldScale = 1.2f - 0.2f * progress.value
    }
    LaunchedEffect(closing) {
        if (closing) {
            progress.animateTo(0f, tween(200, easing = FastOutSlowInEasing))
            onDismiss()
        } else {
            progress.animateTo(1f, spring(dampingRatio = 1f, stiffness = 522f))
        }
    }
    BackHandler { dismiss() }
    val shape: Shape = RoundedRectangle(34.dp, RoundedCornerStyle.Continuous)
    // 全应用弹窗统一固定为「模糊玻璃」（GlassMaterial.Regular），不随全局 UI 材质改变。
    val useGlass = backdrop != null
    val material = GlassMaterial.Regular
    val drag = rememberInteractiveHighlight()
    val tint = if (isDark) Color.White.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.45f)
    val solid = if (isDark) colors.surfaceContainerHigh else colors.surfaceBright
    Box(
        Modifier.fillMaxSize()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { dismiss() },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier.padding(horizontal = 40.dp).widthIn(max = 348.dp).fillMaxWidth()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }
                .then(if (useGlass) Modifier.liquify(
                    shape = shape, material = material, backdrop = backdrop, tint = tint,
                    highlight = Highlight.Default, shadow = null, dragging = true, stretching = false,
                    interactiveHighlight = false, scaleOnPress = false, interaction = drag,
                    layerBlock = {
                        val scale = heldScale ?: (1.2f - 0.2f * progress.value)
                        scaleX = scale; scaleY = scale; alpha = progress.value
                        compositingStrategy = CompositingStrategy.Offscreen
                    }
                ) else Modifier.graphicsLayer {
                    with(drag) { applyDragTransform() }
                    val scale = heldScale ?: (1.2f - 0.2f * progress.value)
                    scaleX = scale; scaleY = scale; alpha = progress.value
                    compositingStrategy = CompositingStrategy.Offscreen
                }.then(drag.gestureModifier).clip(shape).background(solid)
                    .border(1.dp, colors.onSurface.copy(alpha = 0.08f), shape))
        ) {
            Column(Modifier.fillMaxWidth()) {
                Text(title, Modifier.padding(start = 30.dp, top = 21.dp, end = 30.dp),
                    style = playerDialogTextStyle(MaterialTheme.typography.titleMedium).copy(fontSize = 17.sp, lineHeight = 22.sp),
                    color = colors.onSurface)
                content(::dismiss)
            }
        }
    }
}

/** The theme dialog's translucent cancel and blue confirm capsules. */
@Composable
internal fun PlayerDialogActions(
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    confirmText: String = "添加",
    enabled: Boolean = true,
    confirmEnabled: Boolean = true
) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.surface.luminance() < 0.5f
    val shape = RoundedRectangle(1000.dp, RoundedCornerStyle.Continuous)
    val textStyle = playerDialogTextStyle(MaterialTheme.typography.bodyLarge).copy(fontSize = 17.sp, lineHeight = 22.sp)
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        @Composable fun Action(text: String, fill: Color, tint: Color, click: () -> Unit, modifier: Modifier, actionEnabled: Boolean) {
            Box(modifier.height(48.dp).clip(shape).background(fill)
                .clickable(enabled = actionEnabled, interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = click),
                contentAlignment = Alignment.Center) {
                Text(text, style = textStyle, color = tint.copy(alpha = if (actionEnabled) 1f else 0.5f), maxLines = 1)
            }
        }
        Action("取消", Color(0xFF767680).copy(alpha = if (dark) 0.32f else 0.28f), colors.onSurface, onCancel, Modifier.weight(1f), enabled)
        Action(confirmText, Color(0xFF007AFF).copy(alpha = if (dark) 0.30f else 0.24f), Color(0xFF007AFF), onConfirm, Modifier.weight(1f), enabled && confirmEnabled)
    }
}

internal data class PlaylistOption(
    val key: String,
    val name: String,
    val isDefault: Boolean = false,
    val localId: Long? = null,
    val cloudKey: String? = null
)

@Composable
internal fun PlayerAddToPlaylistsDialog(
    playlists: List<PlaylistWithCount>,
    cloudPlaylists: List<RemotePlaylist> = emptyList(),
    cloudUserId: String? = null,
    defaultPlaylistId: Long?,
    uiMaterialMode: Int,
    backdrop: Backdrop?,
    progress: PlayerDialogProgress,
    busy: Boolean,
    canAdd: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onAdd: (localIds: List<Long>, cloudKeys: List<String>, onDone: () -> Unit) -> Unit,
    allowDefaultOnly: Boolean = false
) {
    val context = LocalContext.current
    val cloudPlaylistPrefs = remember {
        context.getSharedPreferences("home_cloud_playlist_customizations", android.content.Context.MODE_PRIVATE)
    }

    val options = remember(playlists, cloudPlaylists, cloudUserId, defaultPlaylistId) {
        val list = mutableListOf<PlaylistOption>()

        // 1. 默认「全部音乐」
        val defaultPl = playlists.firstOrNull { it.playlist.id == defaultPlaylistId }
        val defaultName = defaultPl?.playlist?.name ?: MusicRepository.DEFAULT_PLAYLIST_NAME
        list.add(PlaylistOption(key = "default", name = defaultName, isDefault = true, localId = defaultPlaylistId))

        // 2. 本地用户自建歌单
        playlists.filter { it.playlist.id != defaultPlaylistId }.forEach {
            list.add(PlaylistOption(key = "local:${it.playlist.id}", name = it.playlist.name, localId = it.playlist.id))
        }

        // 3. 云端歌单（过滤隐藏歌单，保留自定义改名）
        cloudPlaylists.forEach { cp ->
            val escUser = (cp.accountKey?.userId ?: cloudUserId.orEmpty()).replace("%", "%25").replace(":", "%3A")
            val escId = cp.playlistId.replace("%", "%25").replace(":", "%3A")
            val key = "cloud:${cp.platform.name}:$escUser:$escId"
            val isHidden = cloudPlaylistPrefs.getBoolean("hidden:$key", false)
            if (!isHidden) {
                val name = cloudPlaylistPrefs.getString("name:$key", null) ?: cp.name
                list.add(PlaylistOption(key = key, name = name, cloudKey = key))
            }
        }

        list
    }

    var selectedKeys by remember { mutableStateOf(setOf<String>()) }

    PlayerActionDialog(stringResource(R.string.search_song_add), uiMaterialMode, backdrop, onDismiss, progress, dismissEnabled = !busy) { dismiss ->
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 220.dp)
                .softVerticalEdges(edgeHeight = 16.dp, blurRadius = 4.dp),
            contentPadding = PaddingValues(top = 4.dp, bottom = 4.dp)
        ) {
            items(options, key = { it.key }) { opt ->
                if (opt.isDefault) {
                    PlaylistCheckRow(
                        name = opt.name,
                        checked = true,
                        locked = true,
                        enabled = false,
                        onClick = {}
                    )
                } else {
                    val isChecked = opt.key in selectedKeys
                    PlaylistCheckRow(
                        name = opt.name,
                        checked = isChecked,
                        locked = false,
                        enabled = !busy,
                        onClick = {
                            selectedKeys = if (isChecked) selectedKeys - opt.key else selectedKeys + opt.key
                        }
                    )
                }
            }
        }
        if (error != null) {
            Text(
                error,
                Modifier.padding(start = 30.dp, end = 30.dp, bottom = 12.dp),
                color = MaterialTheme.colorScheme.error,
                style = playerDialogTextStyle(MaterialTheme.typography.bodySmall)
            )
        }
        val hasSelection = selectedKeys.isNotEmpty() || (allowDefaultOnly && defaultPlaylistId != null)
        PlayerDialogActions(
            onCancel = dismiss,
            onConfirm = {
                val chosen = options.filter { it.key in selectedKeys }
                val localIds = chosen.mapNotNull { it.localId }
                val cloudKeys = chosen.mapNotNull { it.cloudKey }
                onAdd(localIds, cloudKeys, dismiss)
            },
            enabled = !busy,
            confirmEnabled = canAdd && hasSelection
        )
    }
}

@Composable
private fun PlaylistCheckRow(name: String, checked: Boolean, locked: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val checkProgress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 500f),
        label = "playlistCheck"
    )
    Row(Modifier.fillMaxWidth().clickable(enabled = enabled, interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
        .padding(horizontal = 30.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = playerDialogTextStyle(MaterialTheme.typography.bodyMedium).copy(fontSize = 15.sp, lineHeight = 20.sp),
            color = if (locked) colors.onSurfaceVariant else colors.onSurface)
        // Keep the slot allocated during both directions, so long playlist names never jump.
        Icon(Icons.Rounded.Check, null, Modifier.size(20.dp).graphicsLayer {
            alpha = checkProgress.coerceIn(0f, 1f)
            val scale = 0.65f + 0.35f * checkProgress
            scaleX = scale
            scaleY = scale
        }, tint = if (locked) colors.onSurfaceVariant.copy(alpha = 0.5f) else Color(0xFF007AFF))
    }
}
