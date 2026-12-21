package com.pocket.tune.ui.components

import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pocket.tune.data.db.PlaylistWithCount
import com.pocket.tune.data.repo.MusicRepository
import com.pocket.tune.data.db.Song
import com.pocket.tune.ui.profile.profileCardColor
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongActionSheet(
    song: Song,
    onDismiss: () -> Unit,
    onEdit: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onToggleFavorite: ((Song) -> Unit)? = null,
    onShowInfo: (Song) -> Unit,
    onDelete: (Song) -> Unit,
    /**
     * 仅"用户歌单详情"传入：把这首歌从当前歌单移出，但保留在音乐库与其他歌单里。
     * 「全部音乐」不传（它是全库镜像，只应该有彻底删除）。
     */
    onRemoveFromPlaylist: (() -> Unit)? = null
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = profileCardColor(MaterialTheme.colorScheme),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(RoundedCornerShape(50.dp))
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f))
            )
        }
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = LocalConfiguration.current.screenHeightDp.dp * 0.85f)
                .navigationBarsPadding()
                .softVerticalEdges(),
            contentPadding = PaddingValues(top = 6.dp, bottom = 20.dp)
        ) {
            item {
                SheetRow(
                    icon = { Icon(Icons.Rounded.Edit, null, modifier = Modifier.size(22.dp)) },
                    text = "编辑歌曲",
                    onClick = { onDismiss(); onEdit(song) }
                )
            }
            item {
                SheetRow(
                    icon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, null, modifier = Modifier.size(22.dp)) },
                    text = "加入歌单",
                    onClick = { onDismiss(); onAddToPlaylist(song) }
                )
            }
            item {
                SheetRow(
                    icon = { Icon(Icons.Rounded.Info, null, modifier = Modifier.size(22.dp)) },
                    text = "查看歌曲信息",
                    onClick = { onDismiss(); onShowInfo(song) }
                )
            }
            if (onRemoveFromPlaylist != null) {
                item {
                    SheetRow(
                        icon = { Icon(Icons.Rounded.RemoveCircleOutline, null, modifier = Modifier.size(22.dp)) },
                        text = "移出当前歌单",
                        onClick = { onDismiss(); onRemoveFromPlaylist() }
                    )
                }
            }
            item {
                SheetRow(
                    icon = { Icon(Icons.Rounded.Delete, null, modifier = Modifier.size(22.dp), tint = MaterialTheme.colorScheme.error) },
                    text = "彻底删除歌曲",
                    tint = MaterialTheme.colorScheme.error,
                    onClick = { onDismiss(); onDelete(song) }
                )
            }
        }
    }
}

/** Callers own async completion: only dismiss this sheet after a successful repository write. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToPlaylistSheet(
    playlists: List<PlaylistWithCount>,
    onDismiss: () -> Unit,
    onPick: (PlaylistWithCount) -> Unit,
    onCreateAndAdd: (String, Uri?) -> Unit,
    loading: Boolean = false,
    error: String? = null
) {
    var showCreate by remember { mutableStateOf(false) }
    // 0.9.122：「加入歌单」不列「全部音乐」——它是全库自动镜像（新歌自动进、删歌级联退），
    // 手动加入是重复操作。首页「加入歌单」与播放页共用本组件，一处过滤两边生效。
    val selectablePlaylists = playlists.filter { it.playlist.name != MusicRepository.DEFAULT_PLAYLIST_NAME }
    val latestLoading by rememberUpdatedState(loading)
    val scope = rememberCoroutineScope()
    val dismissThresholdPx = with(LocalDensity.current) { 56.dp.toPx() }
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { it != SheetValue.Hidden || !latestLoading }
    )
    ModalBottomSheet(
        onDismissRequest = { if (!loading) onDismiss() },
        sheetState = sheetState,
        sheetGesturesEnabled = false,
        dragHandle = null
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .height(LocalConfiguration.current.screenHeightDp.dp * 0.75f)
                .navigationBarsPadding()
                .imePadding()
        ) {
            Box(
                Modifier.fillMaxWidth()
                    .height(40.dp)
                    .pointerInput(loading) {
                        var draggedDown = 0f
                        detectVerticalDragGestures(
                            onVerticalDrag = { change, amount ->
                                if (!loading && amount > 0f) draggedDown += amount
                                change.consume()
                            },
                            onDragEnd = {
                                if (!loading && draggedDown >= dismissThresholdPx) {
                                    scope.launch {
                                        sheetState.hide()
                                        onDismiss()
                                    }
                                }
                                draggedDown = 0f
                            },
                            onDragCancel = { draggedDown = 0f }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    Modifier.size(width = 36.dp, height = 4.dp)
                        .clip(RoundedCornerShape(50.dp))
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f))
                )
            }
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("加入歌单", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "一首歌，可以留在多个歌单里",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                IconButton(onClick = onDismiss, enabled = !loading) { Icon(Icons.Rounded.Close, "取消") }
            }
            if (loading) {
                LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 12.dp))
            }
            LazyColumn(
                modifier = Modifier.weight(1f, fill = true).softVerticalEdges(),
                contentPadding = PaddingValues(vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                item(key = "create") {
                    FilledTonalButton(
                        onClick = { showCreate = true },
                        enabled = !loading,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Rounded.Add, null, Modifier.size(20.dp))
                        Text("新建歌单并加入", modifier = Modifier.padding(start = 8.dp))
                    }
                }
                if (error != null) {
                    item(key = "error") {
                        Text(error, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
                    }
                }
                if (selectablePlaylists.isEmpty()) {
                    item(key = "empty") {
                        Text(
                            "还没有歌单。选一张喜欢的照片、取个名字，创建你的第一张歌单。也可以先使用默认封面。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 20.dp)
                        )
                    }
                }
                items(selectablePlaylists, key = { it.playlist.id }) { playlist ->
                    SheetRow(
                        icon = { CoverImage(playlist.playlist.coverPath, Modifier.size(44.dp), corner = 12.dp) },
                        text = playlist.playlist.name,
                        supportingText = "${playlist.songCount} 首",
                        enabled = !loading,
                        onClick = { onPick(playlist) }
                    )
                }
            }
            TextButton(
                onClick = onDismiss,
                enabled = !loading,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            ) { Text(if (loading) "正在保存…" else "取消") }
        }
    }
    if (showCreate) {
        CreatePlaylistDialog(
            onConfirm = onCreateAndAdd,
            onDismiss = { if (!loading) showCreate = false },
            title = "新建歌单并加入",
            loading = loading,
            error = error
        )
    }
}

@Composable
private fun SheetRow(
    icon: @Composable () -> Unit,
    text: String,
    tint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
    supportingText: String? = null,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        Box(Modifier.padding(end = 14.dp)) { icon() }
        Column(Modifier.weight(1f)) {
            Text(text, style = MaterialTheme.typography.bodyLarge, color = tint, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (supportingText != null) {
                Text(
                    supportingText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
    }
}
