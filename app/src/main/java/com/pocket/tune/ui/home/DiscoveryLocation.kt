package com.pocket.tune.ui.home

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import com.pocket.tune.auth.MusicAccount
import com.pocket.tune.auth.MusicAccountKey
import com.pocket.tune.auth.MusicPlatform
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

internal fun MusicAccount.sameHomeLogin(live: MusicAccount?): Boolean =
    live != null && key == live.key && loginTimeMs == live.loginTimeMs

/** Identity is the home that supplied the queue, not the currently selected app or a display name. */
internal fun discoveryReturnKey(
    owner: MusicAccountKey,
    songId: Long?,
    localPlaylistId: Long?,
    collectionKind: String?,
    title: String?,
    search: Boolean,
    containsSong: Boolean
): MusicAccountKey? = owner.takeIf {
    songId != null && songId < 0 && localPlaylistId == null && containsSong && !search &&
        (collectionKind == "discovery" || collectionKind == "radio") && title != "全部音乐" &&
        (owner.platform == MusicPlatform.QQ_MUSIC || owner.platform == MusicPlatform.KUGOU)
}

internal fun CloudHomeState.discoverySourceFor(songId: Long?, localPlaylistId: Long?): CloudHomeState? {
    val source = playingHome ?: return null
    if (songId == null || songId >= 0L || localPlaylistId != null) return null
    val key = discoveryReturnKey(
        source.account.key, songId, localPlaylistId, source.playingCollectionKind,
        source.playingCollectionTitle, source.playingOrigin is SearchPlayingSource,
        source.playingCollectionSongs.any { it.transientId() == songId }
    )
    return source.takeIf { key != null }
}

internal fun SongLocation.tapCorrectionPx(itemTop: Int, childOffset: Int): Int =
    tapTopPx?.let { itemTop + childOffset - it } ?: 0

internal fun SongLocation.atTapPosition(list: LazyListState, navigation: HomeScrollNavigation): Boolean {
    if (tapTopPx != null) {
        val item = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == itemKey } ?: return false
        if (kotlin.math.abs(tapCorrectionPx(item.offset, dynamicRowBounds?.invoke()?.first ?: rowOffset)) > 1) return false
    }
    val column = horizontalIndex ?: return true
    val rail = (itemKey as? String)?.let { navigation.railStates[it] } ?: return false
    return rail.firstVisibleItemIndex == column &&
        kotlin.math.abs(rail.firstVisibleItemScrollOffset - horizontalOffset) <= 1
}

/**
 * Wait for the new account's actual composition (not a matching index in the outgoing list).
 * A saved viewport restores the collapsing header, then a measured child corrects a changed
 * layout. Never let a late load take over scrolling once the fade has ended.
 */
internal suspend fun HomeScrollNavigation.positionDiscovery(
    source: CloudHomeState,
    songId: Long,
    destination: LazyListState,
    stillCurrent: () -> Boolean
): SongLocation? = withTimeoutOrNull(1500L) {
    snapshotFlow { mountedHome === source && !mountedSearch }.first { it }
    if (!stillCurrent()) return@withTimeoutOrNull null
    // Never resolve against a skeleton. An empty rail while loading is not a removed song.
    val needsFeed = source.playingOrigin is PlayingSourceOrigin.QQWaterfall ||
        source.playingOrigin is PlayingSourceOrigin.HomeRail ||
        source.playingTap?.let { it.itemKey != "discover:detail" } == true
    if (needsFeed) {
        snapshotFlow {
            when (source.account.platform) {
                MusicPlatform.QQ_MUSIC -> !source.qqRecommendLoading
                MusicPlatform.KUGOU -> source.discoverSettled || source.hasDiscoveryContent
                else -> true
            }
        }.first { it }
        if (!stillCurrent() || mountedHome !== source) return@withTimeoutOrNull null
    }
    val target = resolveLocation(songId)?.takeIf { it.page == 0 && !it.isSearchResult }
        ?: return@withTimeoutOrNull null
    target.restoreSource()
    withFrameNanos { }
    withFrameNanos { }
    if (!stillCurrent() || mountedHome !== source) return@withTimeoutOrNull null
    snapshotFlow { destination.layoutInfo.totalItemsCount }.first { count ->
        count > 0 && (target.headerAnchorPx > 0 || count > target.itemIndex ||
            destination.layoutInfo.visibleItemsInfo.any { it.key == target.itemKey })
    }
    if (!stillCurrent() || mountedHome !== source) return@withTimeoutOrNull null
    val last = (destination.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
    destination.scrollToItem(target.scrollIndex.coerceIn(0, last), target.scrollOffset)
    withFrameNanos { }
    if (target.headerAnchorPx > 0) {
        parseQQHeroCard(target.itemKey)?.let { card ->
            val originalX = source.playingHeroScroll
            if (originalX != null) qqHeroScrollState?.scrollTo(originalX)
            if (originalX == null || isQQHeroCardVisible?.invoke(card) != true) {
                scrollQQHeroToCard?.invoke(card)
            }
        }
    } else {
        fun item() = destination.layoutInfo.visibleItemsInfo.firstOrNull { it.key == target.itemKey }
        // The same feed is normally available immediately. An in-flight load can insert a rail.
        if (item() == null) {
            destination.scrollToItem(target.itemIndex.coerceIn(0, last))
            withFrameNanos { }
        }
        if (item() == null) {
            destination.scrollToItem(0)
            return@withTimeoutOrNull null
        }
        val column = target.horizontalIndex
        if (column != null && target.itemKey is String) {
            val rail = snapshotFlow {
                railStates[target.itemKey]?.takeIf { it.layoutInfo.totalItemsCount > column }
            }.first { it != null } ?: return@withTimeoutOrNull null
            if (!stillCurrent()) return@withTimeoutOrNull null
            rail.scrollToItem(column, target.horizontalOffset)
        }
        if (target.tapTopPx != null) {
            // A waterfall's estimated heights settle during subcomposition; recheck on the next frame.
            repeat(2) {
                withFrameNanos { }
                if (!stillCurrent()) return@withTimeoutOrNull null
                val row = item() ?: return@withTimeoutOrNull null
                val correction = target.tapCorrectionPx(row.offset, target.dynamicRowBounds?.invoke()?.first ?: target.rowOffset)
                if (kotlin.math.abs(correction) > 1) destination.dispatchRawDelta(correction.toFloat())
            }
        }
    }
    target.takeIf { stillCurrent() && mountedHome === source }
}
