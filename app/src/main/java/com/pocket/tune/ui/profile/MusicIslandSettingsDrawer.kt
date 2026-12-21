package com.pocket.tune.ui.profile

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.Brush
import com.pocket.tune.ui.components.edgeBlur
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.pocket.tune.ui.navigation.SuppressDockScrollWhileMounted
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val islandDrawerCloseIcon = ImageVector.Builder(
    name = "IslandDrawerClose", defaultWidth = 24.dp, defaultHeight = 24.dp,
    viewportWidth = 24f, viewportHeight = 24f
).apply {
    path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2.35f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round
    ) {
        moveTo(6.5f, 6.5f)
        lineTo(17.5f, 17.5f)
        moveTo(17.5f, 6.5f)
        lineTo(6.5f, 17.5f)
    }
}.build()

@Composable
internal fun MusicIslandSettingsDrawer(
    title: String,
    statusBar: Dp,
    navigationBar: Dp,
    listState: LazyListState,
    onDismiss: () -> Unit,
    onBackInside: (() -> Unit)? = null,
    headerConfirmation: Pair<String, () -> Unit>? = null,
    zIndex: Float = 110f,
    requestClose: Int = 0,
    content: LazyListScope.() -> Unit
) {
    SuppressDockScrollWhileMounted(active = true)
    val colors = MaterialTheme.colorScheme
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val latestDismiss by rememberUpdatedState(onDismiss)
    val entrance = remember { Animatable(0f) }
    var closing by remember { mutableStateOf(false) }
    var expansion by rememberSaveable { mutableFloatStateOf(0f) }
    fun close(onClosed: (() -> Unit)? = null) {
        if (closing) return
        closing = true
        focusManager.clearFocus()
        scope.launch {
            entrance.animateTo(0f, tween(220, easing = FastOutLinearInEasing))
            latestDismiss()
            onClosed?.invoke()
        }
    }

    LaunchedEffect(Unit) {
        entrance.animateTo(1f, spring(dampingRatio = .62f, stiffness = 300f, visibilityThreshold = .0001f))
        Unit
    }
    LaunchedEffect(requestClose) {
        if (requestClose > 0) close()
        Unit
    }
    BackHandler { if (!closing) onBackInside?.invoke() ?: close() }

    BoxWithConstraints(Modifier.fillMaxSize().zIndex(zIndex)) {
        val initialHeight = maxHeight * .62f
        val growthPx = constraints.maxHeight * .38f
        fun resize(delta: Float): Float {
            if (closing || growthPx <= 0f) return 0f
            val before = expansion
            expansion = (before - delta / growthPx).coerceIn(0f, 1f)
            return (before - expansion) * growthPx
        }
        val scroll = remember(listState, growthPx) {
            object : NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset =
                    if (available.y < 0f) Offset(0f, resize(available.y)) else Offset.Zero

                override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
                    if (available.y > 0f && !listState.canScrollBackward) Offset(0f, resize(available.y)) else Offset.Zero
            }
        }
        val handle = rememberDraggableState { resize(it) }
        val height = initialHeight + (maxHeight - initialHeight) * expansion
        val topPadding = (statusBar - (maxHeight - height)).coerceAtLeast(0.dp)
        val corner = 28.dp * (1f - expansion)
        // Same split as the player sheets: the scrim fades in 200ms on its own, the panel
        // itself stays opaque and only slides / bounces.
        val scrim by animateFloatAsState(if (closing) 0f else 1f, tween(200), label = "islandDrawerScrim")
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer { alpha = scrim }
                .background(Color.Black.copy(alpha = .30f))
                .clickable(remember { MutableInteractionSource() }, indication = null) { close() }
        )
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height((height * entrance.value.coerceAtLeast(1f)).coerceAtMost(maxHeight))
                .offset { IntOffset(0, ((1f - entrance.value.coerceAtMost(1f)) * height.toPx()).roundToInt()) }
                .clip(RoundedCornerShape(topStart = corner, topEnd = corner))
                .background(colors.surfaceContainerLow)
                .semantics { paneTitle = title }
                .pointerInput(Unit) { detectTapGestures(onTap = { focusManager.clearFocus() }) }
        ) {
            val headerHeight = topPadding + 61.dp
            val imeBottom = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
            LazyColumn(
                modifier = Modifier.fillMaxSize().nestedScroll(scroll)
                    .edgeBlur(horizontal = false, extent = 26.dp, topExtent = headerHeight + 12.dp),
                state = listState,
                contentPadding = PaddingValues(
                    start = musicIslandSettingsHorizontalInset,
                    end = musicIslandSettingsHorizontalInset,
                    top = headerHeight + 6.dp,
                    bottom = maxOf(navigationBar, imeBottom) + 16.dp
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                content = content
            )
            Box(Modifier.fillMaxWidth().height(headerHeight + 12.dp).background(
                Brush.verticalGradient(0f to colors.surfaceContainerLow.copy(alpha = .96f),
                    .72f to colors.surfaceContainerLow.copy(alpha = .55f), 1f to Color.Transparent)
            ))
            val handleAlpha by animateFloatAsState(
                targetValue = if (expansion >= 0.99f) 0f else 1f,
                animationSpec = tween(220),
                label = "islandDrawerHandleAlpha"
            )
            Column(
                Modifier.fillMaxWidth().padding(top = topPadding)
                    .draggable(handle, Orientation.Vertical),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(Modifier.padding(top = 9.dp).size(34.dp, 4.dp)
                    .graphicsLayer { alpha = handleAlpha }
                    .background(colors.onSurfaceVariant.copy(alpha = .34f), RoundedCornerShape(50)))
                Box(Modifier.fillMaxWidth().height(48.dp)) {
                    Text(title, Modifier.align(Alignment.Center).padding(horizontal = 52.dp),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight(550)),
                        textAlign = TextAlign.Center,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    headerConfirmation?.let { (label, confirm) ->
                        IconButton(
                            onClick = { close(confirm) },
                            modifier = Modifier.align(Alignment.CenterStart).padding(start = 4.dp)
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = label, tint = colors.primary)
                        }
                    }
                    IconButton(onClick = { close() }, modifier = Modifier.align(Alignment.CenterEnd).padding(end = 4.dp)) {
                        Icon(islandDrawerCloseIcon, contentDescription = "关闭抽屉")
                    }
                }
            }

        }
    }
}
