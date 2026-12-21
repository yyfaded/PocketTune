package com.pocket.tune.island

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hakim.liquify.Backdrop
import com.hakim.liquify.highlight.Highlight
import com.hakim.liquify.interaction.rememberInteractiveHighlight
import com.hakim.liquify.liquify
import com.kyant.shapes.RoundedCornerStyle
import com.kyant.shapes.RoundedRectangle
import com.pocket.tune.PocketTuneApp
import com.pocket.tune.auth.AccountStorage
import com.pocket.tune.auth.MusicPlatform
import com.pocket.tune.data.repo.AppAppearanceSettings
import com.pocket.tune.data.repo.MusicRepository
import com.pocket.tune.ui.components.softVerticalEdges
import com.pocket.tune.ui.player.playerDialogTextStyle
import com.pocket.tune.ui.profile.GlassMaterialMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class IslandPlaylistOption(
    val key: String,
    val name: String,
    val localId: Long? = null,
    val cloudKey: String? = null
)

private data class CachedCloudPlaylistItem(
    val option: IslandPlaylistOption,
    val platform: MusicPlatform,
    val isFavorite: Boolean
)

@Volatile
private var cachedIslandPlaylistSnapshot: List<IslandPlaylistOption> = emptyList()

@Volatile
private var cachedCloudPlaylistSnapshot: Pair<Long, List<IslandPlaylistOption>>? = null

private fun loadCloudPlaylistEntries(
    context: Context,
    customizations: android.content.SharedPreferences,
    userIds: Map<MusicPlatform, String>
): List<CachedCloudPlaylistItem> {
    val dir = java.io.File(context.filesDir, "cloud_ui_cache")
    val files = dir.listFiles { _, name -> name.startsWith("playlists_") && name.endsWith(".json") }.orEmpty()
    return files.flatMap { file ->
        runCatching {
            val arr = org.json.JSONArray(file.readText())
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val playlistId = o.optString("id")
                val platform = MusicPlatform.entries.firstOrNull { it.id == o.optString("platform") }
                val userId = platform?.let { userIds[it] }
                if (playlistId.isBlank() || platform == null || userId.isNullOrBlank()) return@mapNotNull null
                val escUser = userId.replace("%", "%25").replace(":", "%3A")
                val escId = playlistId.replace("%", "%25").replace(":", "%3A")
                val key = "cloud:${platform.name}:$escUser:$escId"
                if (customizations.getBoolean("hidden:$key", false)) return@mapNotNull null
                val name = customizations.getString("name:$key", null) ?: o.optString("name")
                if (name.isBlank()) return@mapNotNull null
                CachedCloudPlaylistItem(
                    option = IslandPlaylistOption(key, name, cloudKey = key),
                    platform = platform,
                    isFavorite = o.optBoolean("fav", false)
                )
            }
        }.getOrDefault(emptyList())
    }.distinctBy { it.option.key }
}

private fun loadCloudPlaylistOptions(context: Context): List<IslandPlaylistOption> {
    val dir = java.io.File(context.filesDir, "cloud_ui_cache")
    val files = dir.listFiles { _, name -> name.startsWith("playlists_") && name.endsWith(".json") }.orEmpty()
    val customizations = context.getSharedPreferences("home_cloud_playlist_customizations", Context.MODE_PRIVATE)
    val userIds = runCatching {
        AccountStorage(context).getAllAccounts().values
            .groupBy { it.platform }.mapValues { it.value.first().userId }
    }.getOrDefault(emptyMap())
    val stamp = files.fold(0L) { acc, f -> acc xor f.lastModified() } xor
        customizations.all.hashCode().toLong() xor
        userIds.hashCode().toLong()
    cachedCloudPlaylistSnapshot?.let { (prevStamp, cached) ->
        if (prevStamp == stamp) return cached
    }
    return loadCloudPlaylistEntries(context, customizations, userIds)
        .map { it.option }
        .also { cachedCloudPlaylistSnapshot = stamp to it }
}

internal fun loadFavoriteCloudPlaylistKeys(
    context: Context,
    platformFilter: MusicPlatform? = null
): List<String> {
    val customizations = context.getSharedPreferences("home_cloud_playlist_customizations", Context.MODE_PRIVATE)
    val userIds = runCatching {
        AccountStorage(context).getAllAccounts().values
            .groupBy { it.platform }.mapValues { it.value.first().userId }
    }.getOrDefault(emptyMap())
    val favs = loadCloudPlaylistEntries(context, customizations, userIds).filter { it.isFavorite }
    if (platformFilter != null) {
        val matching = favs.filter { it.platform == platformFilter }.mapNotNull { it.option.cloudKey }
        if (matching.isNotEmpty()) return matching
    }
    return favs.mapNotNull { it.option.cloudKey }
}

/** Builds an immediate in-memory + disk snapshot of selectable playlists for Frame-1 rendering. */
internal fun snapshotIslandPlaylistOptions(
    context: Context,
    repository: MusicRepository?
): List<IslandPlaylistOption> {
    val localOptions = repository?.cachedPlaylists().orEmpty()
        .filter { it.playlist.name != MusicRepository.DEFAULT_PLAYLIST_NAME }
        .map { IslandPlaylistOption("local:${it.playlist.id}", it.playlist.name, localId = it.playlist.id) }
    val cloudOptions = loadCloudPlaylistOptions(context)
    val combined = (localOptions + cloudOptions).distinctBy { it.key }
    if (combined.isNotEmpty()) {
        cachedIslandPlaylistSnapshot = combined
        return combined
    }
    return cachedIslandPlaylistSnapshot
}

/**
 * The app's "加入歌单" sheet. It is composed inside the island's own full-screen
 * accessibility overlay (see MusicIslandAccessibilityService.render), so it floats
 * above whatever app is on screen instead of replacing the island content.
 */
@Composable
internal fun IslandAddToPlaylistDialog(
    songId: Long?,
    onDismiss: () -> Unit,
    onAdded: (Int) -> Unit,
    onEnsureSongId: (suspend () -> Long?)? = null,
    initialOptions: List<IslandPlaylistOption>? = null,
    backdrop: Backdrop? = null,
    scrimAlpha: Float = 0f
) {
    val context = LocalContext.current
    val appearance = remember {
        AppAppearanceSettings.load(context.getSharedPreferences("pocket_tune", Context.MODE_PRIVATE))
    }
    val dark = when (appearance.themeMode) {
        1 -> false
        2 -> true
        else -> isSystemInDarkTheme()
    }
    val materialMode = remember(appearance.glassMaterialMode) {
        GlassMaterialMode.fromValue(appearance.glassMaterialMode)
    }
    val primaryText = if (dark) Color.White else Color(0xFF1B1B1F)
    val secondaryText = if (dark) Color.White.copy(alpha = .55f) else Color(0xFF7B7B82)
    val cancelFill = Color(0xFF767680).copy(alpha = if (dark) 0.32f else 0.28f)
    val app = context.applicationContext as? PocketTuneApp
    val repository = app?.repository
    val scope = rememberCoroutineScope()
    val seedOptions = remember(repository, initialOptions) {
        initialOptions?.takeIf { it.isNotEmpty() } ?: snapshotIslandPlaylistOptions(context, repository)
    }
    var options by remember(seedOptions) { mutableStateOf(seedOptions) }
    var resolvedFromDb by remember { mutableStateOf(seedOptions.isNotEmpty()) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val progress = remember { Animatable(0f) }
    var heldScale by remember { mutableStateOf<Float?>(null) }
    var closing by remember { mutableStateOf(false) }
    var pendingAddedCount by remember { mutableStateOf<Int?>(null) }

    fun dismissSmoothly() {
        if (closing || busy) return
        closing = true
        heldScale = 1.2f - 0.2f * progress.value
    }

    if (LocalOnBackPressedDispatcherOwner.current != null) {
        BackHandler { dismissSmoothly() }
    }

    LaunchedEffect(closing) {
        if (closing) {
            progress.animateTo(0f, tween(180, easing = FastOutSlowInEasing))
            val added = pendingAddedCount
            if (added != null) onAdded(added) else onDismiss()
        } else {
            progress.animateTo(1f, spring(dampingRatio = 1f, stiffness = 522f))
        }
    }

    LaunchedEffect(repository) {
        if (repository == null) {
            resolvedFromDb = true
            error = "没有正在播放的歌曲"
            return@LaunchedEffect
        }
        val cloudOptions = withContext(Dispatchers.IO) { loadCloudPlaylistOptions(context) }
        repository.observeAllPlaylists().collect { all ->
            val localOptions = all.filter { it.playlist.name != MusicRepository.DEFAULT_PLAYLIST_NAME }.map {
                IslandPlaylistOption("local:${it.playlist.id}", it.playlist.name, localId = it.playlist.id)
            }
            val next = (localOptions + cloudOptions).distinctBy { it.key }
            cachedIslandPlaylistSnapshot = next
            options = next
            resolvedFromDb = true
        }
    }

    fun addSelected() {
        val chosen = options.filter { it.key in selected }
        if (repository == null || chosen.isEmpty()) return
        val localIds = chosen.mapNotNull { it.localId }
        val cloudKeys = chosen.mapNotNull { it.cloudKey }
        busy = true
        error = null
        scope.launch {
            runCatching {
                val id = songId?.takeIf { it > 0 }
                    ?: withContext(Dispatchers.IO) { onEnsureSongId?.invoke() }?.takeIf { it > 0 }
                    ?: throw IllegalStateException("Song unavailable")
                withContext(Dispatchers.IO) {
                    if (localIds.isNotEmpty()) repository.addSongToPlaylists(localIds, id)
                    if (cloudKeys.isNotEmpty()) {
                        // Same local-reference behavior as the player page's dialog.
                        val prefs = context.getSharedPreferences("cloud_playlist_local_songs", Context.MODE_PRIVATE)
                        val edit = prefs.edit()
                        cloudKeys.forEach { key ->
                            edit.putStringSet(key, prefs.getStringSet(key, emptySet()).orEmpty() + id.toString())
                        }
                        edit.apply()
                    }
                }
            }.onSuccess {
                busy = false
                pendingAddedCount = localIds.size + cloudKeys.size
                closing = true
                heldScale = 1.2f - 0.2f * progress.value
            }.onFailure {
                busy = false
                error = "加入歌单失败，请重试"
            }
        }
    }

    val shape: Shape = RoundedRectangle(34.dp, RoundedCornerStyle.Continuous)
    // 全应用弹窗统一固定为「模糊玻璃」（GlassMaterial.Regular），不随全局 UI 材质改变。
    val useGlass = backdrop != null
    val drag = rememberInteractiveHighlight()
    val glassTint = if (dark) Color.White.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.45f)
    val solidSurface = if (dark) Color(0xFF1C1C1E) else Color.White
    val cardModifier = Modifier
        .padding(horizontal = 40.dp)
        .widthIn(max = 348.dp)
        .fillMaxWidth()
        .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null
        ) { }
        .then(
            if (useGlass) {
                Modifier.liquify(
                    shape = shape,
                    material = com.hakim.liquify.material.GlassMaterial.Regular,
                    backdrop = backdrop,
                    tint = glassTint,
                    highlight = Highlight.Default,
                    shadow = null,
                    dragging = true,
                    stretching = false,
                    interactiveHighlight = false,
                    scaleOnPress = false,
                    interaction = drag,
                    layerBlock = {
                        val scale = heldScale ?: (1.2f - 0.2f * progress.value)
                        scaleX = scale
                        scaleY = scale
                        alpha = progress.value
                        compositingStrategy = CompositingStrategy.Offscreen
                    }
                )
            } else {
                Modifier
                    .graphicsLayer {
                        with(drag) { applyDragTransform() }
                        val scale = heldScale ?: (1.2f - 0.2f * progress.value)
                        scaleX = scale
                        scaleY = scale
                        alpha = progress.value
                        compositingStrategy = CompositingStrategy.Offscreen
                    }
                    .then(drag.gestureModifier)
                    .clip(shape)
                    .background(solidSurface)
                    .border(
                        1.dp,
                        (if (dark) Color.White else Color.Black).copy(alpha = 0.08f),
                        shape
                    )
            }
        )

    Box(
        Modifier
            .fillMaxSize()
            .then(
                if (scrimAlpha > 0f) Modifier.drawBehind {
                    drawRect(Color.Black.copy(alpha = scrimAlpha * progress.value.coerceIn(0f, 1f)))
                } else Modifier
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { dismissSmoothly() },
        contentAlignment = Alignment.Center
    ) {
        Box(cardModifier) {
            Column(Modifier.fillMaxWidth().padding(top = 21.dp, bottom = 16.dp)) {
                Text(
                    "加入歌单",
                    Modifier.padding(horizontal = 30.dp),
                    color = primaryText,
                    style = playerDialogTextStyle(androidx.compose.material3.MaterialTheme.typography.titleMedium)
                        .copy(fontSize = 17.sp, lineHeight = 22.sp),
                    maxLines = 1
                )
                Spacer(Modifier.height(6.dp))
                if (options.isEmpty()) {
                    if (resolvedFromDb) {
                        Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                            Text("还没有可加入的歌单", color = secondaryText, fontSize = 13.sp)
                        }
                    } else {
                        Spacer(Modifier.height(120.dp))
                    }
                } else {
                    LazyColumn(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                        .softVerticalEdges(edgeHeight = 16.dp, blurRadius = 4.dp),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 4.dp)
                ) {
                    items(options, key = { it.key }) { item ->
                        val checked = item.key in selected
                        Row(
                            Modifier.fillMaxWidth()
                                .clickable(
                                    enabled = !busy,
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    selected = if (checked) selected - item.key else selected + item.key
                                }.padding(horizontal = 30.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                item.name,
                                Modifier.weight(1f),
                                color = primaryText,
                                style = playerDialogTextStyle(androidx.compose.material3.MaterialTheme.typography.bodyMedium)
                                    .copy(fontSize = 15.sp, lineHeight = 20.sp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Icon(
                                Icons.Rounded.Check,
                                null,
                                Modifier.size(20.dp).graphicsLayer {
                                    alpha = if (checked) 1f else 0f
                                    val checkScale = if (checked) 1f else .65f
                                    scaleX = checkScale
                                    scaleY = checkScale
                                },
                                tint = Color(0xFF007AFF)
                            )
                        }
                    }
                }
                }
                if (error != null) {
                    Text(
                        error.orEmpty(),
                        Modifier.padding(horizontal = 30.dp, vertical = 4.dp),
                        color = Color(0xFFFF6B6B),
                        fontSize = 12.sp
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DialogAction("取消", cancelFill, primaryText, enabled = !busy) {
                        dismissSmoothly()
                    }
                    val canAdd = !busy && selected.isNotEmpty() && ((songId != null && songId > 0) || onEnsureSongId != null)
                    DialogAction(
                        if (selected.isEmpty()) "添加" else "添加 ${selected.size}",
                        Color(0xFF007AFF).copy(alpha = if (dark) 0.30f else 0.24f),
                        Color(0xFF007AFF).copy(alpha = if (canAdd) 1f else .5f),
                        enabled = canAdd
                    ) { addSelected() }
                }
            }
        }
    }
}

@Composable
private fun RowScope.DialogAction(
    text: String,
    background: Color,
    contentColor: Color,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val actionShape = RoundedRectangle(1000.dp, RoundedCornerStyle.Continuous)
    Box(
        Modifier
            .weight(1f)
            .height(48.dp)
            .clip(actionShape)
            .background(background)
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = contentColor, fontSize = 17.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}
