package com.pocket.tune.ui.profile

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import com.pocket.tune.RadioSongTitle
import com.pocket.tune.island.IslandPowerLevel
import android.app.Activity
import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.os.Build
import android.os.PowerManager
import com.pocket.tune.ui.components.PocketToast as Toast
import com.pocket.tune.ui.home.RegisterProfileBackdropAnimation
import com.pocket.tune.ui.home.RegisterProfileScrollTarget
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material.icons.rounded.ZoomOutMap
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hakim.liquify.Backdrop
import com.hakim.liquify.backdrops.layerBackdrop
import com.hakim.liquify.backdrops.rememberCanvasBackdrop
import com.hakim.liquify.backdrops.rememberCombinedBackdrop
import com.hakim.liquify.backdrops.rememberLayerBackdrop
import com.pocket.tune.PocketTuneApp
import com.pocket.tune.R
import com.pocket.tune.data.repo.AppAppearanceSettings
import com.pocket.tune.island.IslandAction
import com.pocket.tune.island.IslandAddToPlaylistDialog
import com.pocket.tune.island.IslandAnimation
import com.pocket.tune.island.IslandBorderStyle
import com.pocket.tune.island.IslandColor
import com.pocket.tune.island.IslandDesign
import com.pocket.tune.island.IslandDevicePower
import com.pocket.tune.island.IslandEqPreset
import com.pocket.tune.island.IslandEqStatus
import com.pocket.tune.island.IslandGesture
import com.pocket.tune.island.IslandMaterial
import com.pocket.tune.island.IslandNumber
import com.pocket.tune.island.IslandOption
import com.pocket.tune.island.IslandPermission
import com.pocket.tune.island.IslandPlaylistOption
import com.pocket.tune.island.IslandPowerPolicy
import com.pocket.tune.island.IslandPowerTrigger
import com.pocket.tune.island.IslandPlayerStyle
import com.pocket.tune.island.IslandShape
import com.pocket.tune.island.IslandToggle
import com.pocket.tune.island.IslandTrack
import com.pocket.tune.island.MusicIslandCameraDetector
import com.pocket.tune.island.MusicIslandEqualizer
import com.pocket.tune.island.MusicIslandPlatform
import com.pocket.tune.island.MusicIslandStore
import com.pocket.tune.island.MusicIslandSettings
import com.pocket.tune.island.ensureIslandTrackSongInLibrary
import com.pocket.tune.island.islandEqBands
import com.pocket.tune.island.snapshotIslandPlaylistOptions
import com.pocket.tune.ui.components.edgeBlur
import com.pocket.tune.ui.theme.SourceHanSansFamily
import com.pocket.tune.ui.theme.SourceHanSansFamilyWithMedium
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.Collator
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

internal val musicIslandSettingsIcon = ImageVector.Builder(
    name = "MusicIsland", defaultWidth = 24.dp, defaultHeight = 24.dp,
    viewportWidth = 24f, viewportHeight = 24f
).apply {
    path(stroke = SolidColor(Color.Black), strokeLineWidth = 1.7f,
        strokeLineCap = androidx.compose.ui.graphics.StrokeCap.Round) {
        moveTo(7.5f, 6.25f)
        horizontalLineTo(16.5f)
        curveTo(19.65f, 6.25f, 22.25f, 8.8f, 22.25f, 12f)
        curveTo(22.25f, 15.2f, 19.65f, 17.75f, 16.5f, 17.75f)
        horizontalLineTo(7.5f)
        curveTo(4.35f, 17.75f, 1.75f, 15.2f, 1.75f, 12f)
        curveTo(1.75f, 8.8f, 4.35f, 6.25f, 7.5f, 6.25f)
        close()
        moveTo(8.5f, 11f)
        verticalLineTo(13f)
        moveTo(12f, 9.4f)
        verticalLineTo(14.6f)
        moveTo(15.5f, 10.5f)
        verticalLineTo(13.5f)
    }
}.build()

private fun PathBuilder.roundedRectPath(
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    radius: Float
) {
    val r = radius.coerceAtMost(minOf((right - left) / 2f, (bottom - top) / 2f))
    moveTo(left + r, top)
    lineTo(right - r, top)
    quadTo(right, top, right, top + r)
    lineTo(right, bottom - r)
    quadTo(right, bottom, right - r, bottom)
    lineTo(left + r, bottom)
    quadTo(left, bottom, left, bottom - r)
    lineTo(left, top + r)
    quadTo(left, top, left + r, top)
    close()
}

private val islandEqualizerIcon = ImageVector.Builder(
    name = "IslandEqualizer", defaultWidth = 24.dp, defaultHeight = 24.dp,
    viewportWidth = 24f, viewportHeight = 24f
).apply {
    path(fill = SolidColor(Color.Black)) {
        roundedRectPath(4f, 9f, 8f, 20f, 1.15f)
        roundedRectPath(10f, 4f, 14f, 20f, 1.15f)
        roundedRectPath(16f, 13f, 20f, 20f, 1.15f)
    }
}.build()

private val islandBatterySaverIcon = ImageVector.Builder(
    name = "IslandBatterySaver", defaultWidth = 24.dp, defaultHeight = 24.dp,
    viewportWidth = 24f, viewportHeight = 24f
).apply {
    path(fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd) {
        moveTo(10.6f, 2.2f)
        lineTo(13.4f, 2.2f)
        quadTo(14.1f, 2.2f, 14.1f, 2.9f)
        lineTo(14.1f, 4.2f)
        lineTo(15.65f, 4.2f)
        quadTo(17f, 4.2f, 17f, 5.55f)
        lineTo(17f, 20.15f)
        quadTo(17f, 21.5f, 15.65f, 21.5f)
        lineTo(8.35f, 21.5f)
        quadTo(7f, 21.5f, 7f, 20.15f)
        lineTo(7f, 5.55f)
        quadTo(7f, 4.2f, 8.35f, 4.2f)
        lineTo(9.9f, 4.2f)
        lineTo(9.9f, 2.9f)
        quadTo(9.9f, 2.2f, 10.6f, 2.2f)
        close()

        // Inner "+" cutout with subtle rounded tips.
        moveTo(11.45f, 9.9f)
        lineTo(12.55f, 9.9f)
        quadTo(13f, 9.9f, 13f, 10.35f)
        lineTo(13f, 11.9f)
        lineTo(14.55f, 11.9f)
        quadTo(15f, 11.9f, 15f, 12.35f)
        lineTo(15f, 13.45f)
        quadTo(15f, 13.9f, 14.55f, 13.9f)
        lineTo(13f, 13.9f)
        lineTo(13f, 15.45f)
        quadTo(13f, 15.9f, 12.55f, 15.9f)
        lineTo(11.45f, 15.9f)
        quadTo(11f, 15.9f, 11f, 15.45f)
        lineTo(11f, 13.9f)
        lineTo(9.45f, 13.9f)
        quadTo(9f, 13.9f, 9f, 13.45f)
        lineTo(9f, 12.35f)
        quadTo(9f, 11.9f, 9.45f, 11.9f)
        lineTo(11f, 11.9f)
        lineTo(11f, 10.35f)
        quadTo(11f, 9.9f, 11.45f, 9.9f)
        close()
    }
}.build()

private val islandTuneIcon = ImageVector.Builder(
    name = "IslandTune", defaultWidth = 24.dp, defaultHeight = 24.dp,
    viewportWidth = 24f, viewportHeight = 24f
).apply {
    path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 1.9f,
        strokeLineCap = StrokeCap.Round
    ) {
        moveTo(3.6f, 6f); lineTo(12.2f, 6f)
        moveTo(17.8f, 6f); lineTo(20.4f, 6f)
        moveTo(3.6f, 12f); lineTo(6.2f, 12f)
        moveTo(11.8f, 12f); lineTo(20.4f, 12f)
        moveTo(3.6f, 18f); lineTo(12.2f, 18f)
        moveTo(17.8f, 18f); lineTo(20.4f, 18f)
    }
    path(fill = SolidColor(Color.Black)) {
        roundedRectPath(13.9f, 3.6f, 16.1f, 8.4f, 0.9f)
        roundedRectPath(7.9f, 9.6f, 10.1f, 14.4f, 0.9f)
        roundedRectPath(13.9f, 15.6f, 16.1f, 20.4f, 0.9f)
    }
}.build()

private val islandStraightenIcon = ImageVector.Builder(
    name = "IslandStraighten", defaultWidth = 24.dp, defaultHeight = 24.dp,
    viewportWidth = 24f, viewportHeight = 24f
).apply {
    path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 1.9f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round
    ) {
        roundedRectPath(2.5f, 6.5f, 21.5f, 17.5f, 1.45f)
        moveTo(6.6f, 6.5f); lineTo(6.6f, 10.5f)
        moveTo(10.2f, 6.5f); lineTo(10.2f, 10.5f)
        moveTo(13.8f, 6.5f); lineTo(13.8f, 10.5f)
        moveTo(17.4f, 6.5f); lineTo(17.4f, 10.5f)
    }
}.build()

private val islandAppleLogoIcon = ImageVector.Builder(
    name = "IslandAppleLogo", defaultWidth = 24.dp, defaultHeight = 24.dp,
    viewportWidth = 24f, viewportHeight = 24f
).apply {
    addPath(
        pathData = PathParser().parsePathString(
            "M18.71 19.5c-.83 1.24-1.71 2.45-3.05 2.47-1.34.03-1.77-.79-3.29-.79-1.53 0-2 .77-3.27.82-1.31.05-2.3-1.32-3.14-2.53C4.25 17 2.94 12.45 4.7 9.39c.87-1.52 2.43-2.48 4.12-2.51 1.28-.02 2.5.87 3.29.87.78 0 2.26-1.07 3.81-.91.65.03 2.47.26 3.64 1.98-.09.06-2.17 1.28-2.15 3.81.03 3.02 2.65 4.03 2.68 4.04-.03.07-.42 1.44-1.38 2.83M13 3.5c.73-.83 1.94-1.46 2.94-1.5.13 1.17-.34 2.35-1.04 3.19-.69.85-1.83 1.51-2.95 1.42-.15-1.15.41-2.35 1.05-3.11z"
        ).toNodes(),
        fill = SolidColor(Color.Black)
    )
}.build()

private fun animationPresetIcon(preset: IslandAnimation): ImageVector = when (preset) {
    IslandAnimation.FADED -> Icons.Rounded.AutoAwesome
    IslandAnimation.DEFAULT -> islandAppleLogoIcon
    IslandAnimation.BOUNCY -> Icons.Rounded.Waves
    IslandAnimation.SMOOTH -> Icons.Rounded.Gesture
    IslandAnimation.SNAPPY -> Icons.Rounded.Bolt
    IslandAnimation.ELASTIC -> Icons.Rounded.ZoomOutMap
    IslandAnimation.GENTLE -> Icons.Rounded.Air
}

private enum class IslandSection(val title: String, val icon: ImageVector, val hasPreview: Boolean = false) {
    BEHAVIOR("行为与外观", islandTuneIcon, hasPreview = true),
    SIZE("尺寸与几何形状", islandStraightenIcon, hasPreview = true),
    ANIMATION("动画调节", Icons.Rounded.Animation, hasPreview = true),
    PERSONAL("个性化定制", Icons.Rounded.Palette, hasPreview = true),
    POWER("省电设置", islandBatterySaverIcon),
    APP_FILTER("在指定应用中隐藏", islandTuneIcon),

    // Keep the enum name so drawers saved by an older version can restore.
    MATERIAL("个性化定制", Icons.Rounded.Palette, hasPreview = true)
}

private enum class IslandSettingsAction(val title: Int, val message: Int, val confirmLabel: Int) {
    RESTORE(
        R.string.music_island_restore_defaults,
        R.string.music_island_restore_defaults_message,
        R.string.action_restore
    ),
    DETECT_CAMERA(
        R.string.music_island_detect_camera,
        R.string.music_island_detect_camera_message,
        R.string.music_island_detect_camera_confirm
    )
}

@Composable
internal fun MusicIslandSettingsPage(
    top: Dp,
    bottom: Dp,
    materialMode: Int,
    onBack: () -> Unit,
    drawerBottom: Dp = bottom,
    onDrawerVisibilityChanged: (Boolean) -> Unit = {},
    onDrawerHostChanged: ((@Composable () -> Unit)?) -> Unit = {}
) {
    val typography = MaterialTheme.typography
    val islandTypography = remember(typography) {
        typography.copy(
            displayLarge = typography.displayLarge.withIslandMinimumWeight(),
            displayMedium = typography.displayMedium.withIslandMinimumWeight(),
            displaySmall = typography.displaySmall.withIslandMinimumWeight(),
            headlineLarge = typography.headlineLarge.withIslandMinimumWeight(),
            headlineMedium = typography.headlineMedium.withIslandMinimumWeight(),
            headlineSmall = typography.headlineSmall.withIslandMinimumWeight(),
            titleLarge = typography.titleLarge.withIslandMinimumWeight(),
            titleMedium = typography.titleMedium.withIslandMinimumWeight(),
            titleSmall = typography.titleSmall.withIslandMinimumWeight(),
            bodyLarge = typography.bodyLarge.withIslandMinimumWeight(),
            bodyMedium = typography.bodyMedium.withIslandMinimumWeight(),
            bodySmall = typography.bodySmall.withIslandMinimumWeight(),
            labelLarge = typography.labelLarge.withIslandMinimumWeight(),
            labelMedium = typography.labelMedium.withIslandMinimumWeight(),
            labelSmall = typography.labelSmall.withIslandMinimumWeight()
        )
    }
    MaterialTheme(typography = islandTypography) {
        MusicIslandSettingsContent(top, bottom, materialMode, onBack, drawerBottom, onDrawerVisibilityChanged, onDrawerHostChanged)
    }
}

private fun TextStyle.withIslandMinimumWeight(): TextStyle = copy(
    fontWeight = (fontWeight ?: FontWeight.Medium).coerceAtLeast(FontWeight.Medium),
    fontFamily = if (fontFamily == SourceHanSansFamily) SourceHanSansFamilyWithMedium else fontFamily
)

@Composable
private fun MusicIslandSettingsContent(
    top: Dp,
    bottom: Dp,
    materialMode: Int,
    onBack: () -> Unit,
    drawerBottom: Dp = bottom,
    onDrawerVisibilityChanged: (Boolean) -> Unit = {},
    onDrawerHostChanged: ((@Composable () -> Unit)?) -> Unit = {}
) {
    val context = LocalContext.current
    val view = LocalView.current
    val store = (context.applicationContext as PocketTuneApp).musicIslandStore
    val settings by store.state.collectAsStateWithLifecycle()
    val owner = LocalLifecycleOwner.current
    var pendingAction by rememberSaveable { mutableStateOf<IslandSettingsAction?>(null) }
    var missingPermissionsDialog by remember { mutableStateOf<List<IslandPermission>?>(null) }
    var showCustomColorPicker by remember { mutableStateOf(false) }
    var permissions by remember { mutableStateOf(readIslandPermissions(context)) }
    var device by remember { mutableStateOf(MusicIslandPlatform.readPower(context)) }
    var section by rememberSaveable { mutableStateOf<IslandSection?>(null) }
    val listState = rememberLazyListState()
    // 抽屉覆盖期间保持底层设置页的滚动状态注册不变，绝不因切换滚动目标误判到顶而自动展开底部导航栏。
    RegisterProfileScrollTarget(listState, active = true)
    val accessibilityConnected by MusicIslandPlatform.accessibilityConnected.collectAsStateWithLifecycle()
    LaunchedEffect(accessibilityConnected) { permissions = readIslandPermissions(context) }
    val missingPermissions = remember(permissions) {
        IslandPermission.entries.filterNot { permissions[it] == true }
    }
    val accessibilityNeedsBinding =
        permissions[IslandPermission.ACCESSIBILITY] == true && !accessibilityConnected
    val allPermissionsGranted = missingPermissions.isEmpty()
    val allPermissionsReady = allPermissionsGranted && accessibilityConnected
    LaunchedEffect(permissions, accessibilityConnected) {
        store.syncWithPermissions(context, accessibilityConnected)
        if (allPermissionsGranted) missingPermissionsDialog = null
    }
    var requestedBluetooth by rememberSaveable { mutableStateOf(false) }
    val bluetoothRequest = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        permissions = readIslandPermissions(context)
    }
    DisposableEffect(owner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissions = readIslandPermissions(context)
                device = MusicIslandPlatform.readPower(context)
            }
        }
        owner.lifecycle.addObserver(observer)
        val accessibilityObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                permissions = readIslandPermissions(context)
            }
        }
        for (setting in listOf(Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, Settings.Secure.ACCESSIBILITY_ENABLED)) {
            runCatching {
                context.contentResolver.registerContentObserver(Settings.Secure.getUriFor(setting), false, accessibilityObserver)
            }
        }
        val powerEvents = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                device = MusicIslandPlatform.readPower(context)
            }
        }
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED).apply {
            addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        }
        val registered = runCatching {
            ContextCompat.registerReceiver(context, powerEvents, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        }.isSuccess
        onDispose {
            owner.lifecycle.removeObserver(observer)
            runCatching { context.contentResolver.unregisterContentObserver(accessibilityObserver) }
            if (registered) context.unregisterReceiver(powerEvents)
        }
    }

    val active = section
    var drawerVisitSeq by remember { mutableIntStateOf(0) }
    val backdrop = rememberLayerBackdrop()
    val dialogSceneBackdrop = rememberLayerBackdrop()
    val app = context.applicationContext as? PocketTuneApp
    val scope = rememberCoroutineScope()
    var addToPlaylistTrack by remember { mutableStateOf<IslandTrack?>(null) }
    var addToPlaylistSongId by remember { mutableStateOf<Long?>(null) }
    var addToPlaylistOptions by remember { mutableStateOf<List<IslandPlaylistOption>>(emptyList()) }
    RegisterProfileBackdropAnimation(
        active = pendingAction != null || missingPermissionsDialog != null || showCustomColorPicker || addToPlaylistTrack != null
    )
    fun openPreviewAddToPlaylist(track: IslandTrack) {
        if (app == null || addToPlaylistTrack != null) return
        addToPlaylistOptions = snapshotIslandPlaylistOptions(context, app.repository)
        val direct = (track.songId ?: app.musicPlayer.state.value.songId)?.takeIf { it > 0 }
        addToPlaylistSongId = direct
        addToPlaylistTrack = track
        if (direct == null) {
            scope.launch {
                val resolved = withContext(Dispatchers.IO) {
                    runCatching { ensureIslandTrackSongInLibrary(context, app, track)?.first?.id }.getOrNull()
                }
                if (addToPlaylistTrack?.key == track.key && resolved != null) {
                    addToPlaylistSongId = resolved
                }
            }
        }
    }
    val fadeDistance = with(LocalDensity.current) { (top + 150.dp).toPx() }
    val fade by remember(listState, fadeDistance) {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset / fadeDistance).coerceIn(0f, 1f)
        }
    }
    val isAppFilter = active == IslandSection.APP_FILTER
    var appQuery by remember(active) { mutableStateOf("") }
    val apps by produceState<List<IslandApp>?>(null, isAppFilter, context) {
        if (isAppFilter) value = withContext(Dispatchers.IO) { listIslandApps(context) }
    }
    val appRowsAlpha = animateFloatAsState(
        targetValue = if (apps == null) 0f else 1f,
        animationSpec = tween(220),
        label = "islandAppRows"
    )
    CompositionLocalProvider(LocalIslandPreviewAddToPlaylist provides ::openPreviewAddToPlaylist) {
    Box(Modifier.fillMaxSize().background(profileFlowPageColor(MaterialTheme.colorScheme))) {
        Box(Modifier.fillMaxSize().layerBackdrop(dialogSceneBackdrop, captureEnabled = { addToPlaylistTrack != null })) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().layerBackdrop(backdrop).edgeBlur(
                horizontal = false, extent = 96.dp, topExtent = top + 150.dp,
                topStrength = { fade }, bottomStrength = { if (listState.canScrollForward) 1f else 0f }
            ),
            contentPadding = PaddingValues(
                start = musicIslandSettingsHorizontalInset,
                end = musicIslandSettingsHorizontalInset,
                top = top + 74.dp,
                bottom = bottom + 22.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            val openPermissionSetting: (IslandPermission) -> Unit = { permission ->
                val canAskBluetooth = !requestedBluetooth || (context as? Activity)?.let {
                    ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.BLUETOOTH_CONNECT)
                } == true
                if (permission == IslandPermission.BLUETOOTH && Build.VERSION.SDK_INT >= 31 &&
                    permissions[permission] != true && canAskBluetooth) {
                    requestedBluetooth = true
                    bluetoothRequest.launch(Manifest.permission.BLUETOOTH_CONNECT)
                } else if (!MusicIslandPlatform.open(context, permission)) {
                    Toast.makeText(context, "无法打开系统设置", Toast.LENGTH_SHORT).show()
                }
            }
            item("musicPreview") { MusicIslandStylePreviews(settings, device) }
            islandCard("enabled") {
                SettingRow(
                    title = IslandToggle.ENABLED.title,
                    icon = null,
                    modifier = if (!allPermissionsGranted) {
                        Modifier.noRippleClickable { missingPermissionsDialog = missingPermissions }
                    } else Modifier,
                    trailing = {
                        SettingsLiquidToggle(
                            checked = allPermissionsGranted && settings[IslandToggle.ENABLED],
                            enabled = allPermissionsReady,
                            onDisabledClick = {
                                if (!allPermissionsGranted) missingPermissionsDialog = missingPermissions
                                else if (accessibilityNeedsBinding) {
                                    com.pocket.tune.ui.components.PocketToast.makeText(
                                        context, "系统已授权，正在等待无障碍服务连接",
                                        com.pocket.tune.ui.components.PocketToast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        ) { checked ->
                            store.setIslandEnabledByUser(checked)
                        }
                    },
                    titleContent = {
                        IslandMarqueeTitle(IslandToggle.ENABLED.title, Modifier.padding(end = 10.dp))
                    }
                )
                GroupDivider()
                IslandLink(stringResource(IslandSettingsAction.RESTORE.title), Icons.Default.Restore) {
                    pendingAction = IslandSettingsAction.RESTORE
                }
                GroupDivider()
                IslandLink(stringResource(IslandSettingsAction.DETECT_CAMERA.title), Icons.Rounded.CenterFocusStrong) {
                    pendingAction = IslandSettingsAction.DETECT_CAMERA
                }
            }
            item("permissionsTitle") { SectionCaption("权限与连接", balancedSpacing = true) }
            islandCard("permissions") {
                IslandPermission.entries.forEachIndexed { index, permission ->
                    if (index > 0) GroupDivider()
                    IslandPermissionRow(
                        permission, permissions[permission] == true,
                        accessibilityConnected = accessibilityConnected
                    ) {
                        openPermissionSetting(permission)
                    }
                }
            }
            item("sectionTitle") { SectionCaption("音乐灵动岛设置", balancedSpacing = true) }
            islandCard("sections") {
                IslandSection.entries.filterNot { it == IslandSection.MATERIAL }.forEachIndexed { index, item ->
                    if (index > 0) GroupDivider()
                    IslandLink(item.title, item.icon) {
                        drawerVisitSeq++
                        section = item
                    }
                }
            }
        }
        PageHeader(stringResource(R.string.music_island_title), top, onBack, contentBackdrop = backdrop)
        }

        val islandTypography = MaterialTheme.typography
        val inheritedFlowBackdrop = LocalProfileFlowBackdrop.current
        val latestDrawerOverlay = rememberUpdatedState<@Composable () -> Unit> {
            val currentActive = section ?: return@rememberUpdatedState
            MaterialTheme(typography = islandTypography) {
                CompositionLocalProvider(LocalIslandPreviewAddToPlaylist provides ::openPreviewAddToPlaylist) {
                    ProfileDrawerOverlayContainer(
                        materialMode = materialMode,
                        flowBackdrop = inheritedFlowBackdrop,
                        menuBottomClearance = drawerBottom + 16.dp,
                        extraBackdropActive = { addToPlaylistTrack != null }
                    ) { drawerSceneBackdrop ->
                        key(currentActive, drawerVisitSeq) {
                            val drawerListState = rememberLazyListState()
                            MusicIslandSettingsDrawer(
                                title = currentActive.title,
                                statusBar = top,
                                navigationBar = drawerBottom,
                                listState = drawerListState,
                                onDismiss = {
                                    section = null
                                },
                                onBackInside = null
                            ) {
                                if (currentActive.hasPreview && currentActive != IslandSection.BEHAVIOR) item("drawerPreview") {
                                    MusicIslandStylePreviews(settings, device)
                                }
                                when (currentActive) {
                    IslandSection.SIZE -> {
                        islandNumbers(settings, store, IslandNumber.EXPANDED_WIDTH, IslandNumber.EXPANDED_HEIGHT,
                            IslandNumber.COMPACT_WIDTH, IslandNumber.COMPACT_HEIGHT, IslandNumber.COMPACT_RADIUS)
                        islandNumbers(settings, store, IslandNumber.OFFSET_Y, IslandNumber.EXPANDED_OFFSET_Y,
                            IslandNumber.OFFSET_X, IslandNumber.EXPANDED_RADIUS)
                    }
                    IslandSection.BEHAVIOR -> {
                        islandCard("behaviorStyle") {
                            IslandPlayerStyleChoices(settings, device) { style ->
                                store.update { it.copy(playerStyle = style) }
                            }
                        }
                        islandCard("behaviorLighting") {
                            IslandSwitch(settings, store, IslandToggle.DYNAMIC_ACCENT)
                            GroupDivider()
                            IslandSwitch(settings, store, IslandToggle.LIGHT_WAVE)
                            GroupDivider()
                            IslandSwitch(settings, store, IslandToggle.LAYERED_WAVE)
                        }
                        islandCard("behaviorMotionBlur") {
                            IslandSwitch(settings, store, IslandToggle.MOTION_BLUR)
                        }
                        islandCard("behaviorArtwork") {
                            IslandSwitch(settings, store, IslandToggle.ART_FLIP, "切歌时播放三维卡片翻转动画")
                            GroupDivider()
                            IslandSwitch(settings, store, IslandToggle.REAL_SPECTRUM, "音频输入由所有可视化共用")
                            GroupDivider()
                            IslandSliderRows(settings, store, arrayOf(IslandNumber.COMPACT_ART_RADIUS, IslandNumber.EXPANDED_ART_RADIUS))
                        }
                    }
                    IslandSection.ANIMATION -> {
                        item("animationIntro") {
                            Column(Modifier.padding(horizontal = 4.dp)) {
                                Text("动画", style = MaterialTheme.typography.headlineMedium)
                                Text("自定义展开和收起的效果", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        islandNumbers(settings, store, IslandNumber.ANIM_SPEED)
                        islandDisclosure("预设方案") {
                            IslandAnimation.entries.forEachIndexed { index, preset ->
                                if (index > 0) GroupDivider()
                                key(preset) {
                                    val selected = preset == settings.animation
                                    val colors = MaterialTheme.colorScheme
                                    val presetSettings = remember(settings, preset) {
                                        settings.copy(
                                            animation = preset,
                                            numbers = settings.numbers + preset.values(),
                                            toggles = settings.toggles + (IslandToggle.CUSTOM_ANIMATION to true)
                                        )
                                    }
                                    Column(Modifier.fillMaxWidth()) {
                                        Row(
                                            Modifier
                                                .fillMaxWidth()
                                                .noRippleClickable { store.applyAnimationPreset(preset) }
                                                .padding(horizontal = 16.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Box(
                                                Modifier
                                                    .size(36.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(
                                                        if (selected) colors.primaryContainer
                                                        else colors.onSurface.copy(alpha = .07f)
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    animationPresetIcon(preset),
                                                    contentDescription = null,
                                                    tint = if (selected) colors.primary else colors.onSurfaceVariant,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                            Column(Modifier.weight(1f)) {
                                                Text(
                                                    preset.title,
                                                    style = MaterialTheme.typography.bodyLarge.copy(
                                                        fontSize = 17.sp,
                                                        lineHeight = 22.sp,
                                                        fontWeight = FontWeight.SemiBold
                                                    ),
                                                    color = colors.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    preset.description,
                                                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 15.sp),
                                                    color = colors.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            RadioButton(selected, onClick = null)
                                        }
                                        AnimatedVisibility(
                                            visible = selected,
                                            enter = expandVertically(tween(260), expandFrom = Alignment.Top) + fadeIn(tween(200)),
                                            exit = shrinkVertically(tween(220), shrinkTowards = Alignment.Top) + fadeOut(tween(160))
                                        ) {
                                            MusicIslandPreview(presetSettings, device)
                                        }
                                    }
                                }
                            }
                        }
                        animationControls("展开动画", settings, store, IslandNumber.EXPAND_STIFFNESS,
                            IslandNumber.EXPAND_DAMPING, IslandNumber.SQUASH_EXPAND)
                        animationControls("收起动画", settings, store, IslandNumber.COLLAPSE_STIFFNESS,
                            IslandNumber.COLLAPSE_DAMPING, IslandNumber.SQUASH_COLLAPSE)
                        animationControls("变形动画", settings, store, IslandNumber.CORNER_STIFFNESS)
                        animationControls("挤压与拉伸", settings, store, IslandNumber.SQUASH_DURATION)
                        animationControls("按压反馈", settings, store, IslandNumber.PRESS_SCALE)
                    }
                    IslandSection.PERSONAL, IslandSection.MATERIAL -> {
                        islandCard("color") {
                            IslandOriginalColors(
                                selected = settings.color,
                                customColorArgb = settings.customColorArgb,
                                onSelect = { color ->
                                    store.update { it.copy(color = color, customColorArgb = null) }
                                },
                                onOpenCustomPicker = { showCustomColorPicker = true }
                            )
                        }
                        islandNumbers(settings, store, IslandNumber.OPACITY)
                        islandNumbers(settings, store, IslandNumber.REFRACTION, IslandNumber.SURFACE_TENSION)
                        islandSwitches(settings, store, IslandToggle.LENS)
                        islandCard("borders") {
                            IslandSwitch(settings, store, IslandToggle.BORDER)
                            GroupDivider()
                            IslandSwitch(settings, store, IslandToggle.ACCENT_BORDER)
                            AnimatedVisibility(
                                visible = settings[IslandToggle.ACCENT_BORDER],
                                enter = expandVertically(tween(260), expandFrom = Alignment.Top) + fadeIn(tween(180, delayMillis = 30)),
                                exit = shrinkVertically(tween(220), shrinkTowards = Alignment.Top) + fadeOut(tween(140))
                            ) {
                                Column {
                                    GroupDivider()
                                    IslandChoice("边框样式", settings.borderStyle, IslandBorderStyle.entries, materialMode) { style ->
                                        store.update { it.copy(borderStyle = style) }
                                    }
                                }
                            }
                        }
                        islandSwitches(settings, store, IslandToggle.HIDE_LANDSCAPE, IslandToggle.LOCK_LANDSCAPE_ROTATION,
                             IslandToggle.HIDE_ON_SHADE)
                        islandCard("equalizerState") {
                            IslandSwitch(settings, store, IslandToggle.EQ_ENABLED)
                        }
                        if (settings[IslandToggle.EQ_ENABLED]) {
                            islandCard("equalizerPresets") {
                                IslandChoice("预设频谱", settings.equalizer, IslandEqPreset.entries, materialMode) { preset ->
                                    store.update { it.copy(equalizer = preset) }
                                }
                            }
                            islandEqBands.forEachIndexed { index, number ->
                                islandCard(number.name) {
                                    IslandSlider(
                                        option = number,
                                        value = settings.equalizer.band(settings, index).toFloat(),
                                        onChange = { gain ->
                                            store.update { current ->
                                                val bands = islandEqBands.mapIndexed { band, key ->
                                                    key to if (band == index) key.normalize(gain) else current.equalizer.band(current, band).toFloat()
                                                }
                                                current.copy(equalizer = IslandEqPreset.CUSTOM, numbers = current.numbers + bands)
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                    IslandSection.POWER -> {
                        val powerTriggers = IslandPowerTrigger.entries.filter { it != IslandPowerTrigger.OFF }
                        islandCard("powerStatus") {
                            val policy = IslandPowerPolicy.resolve(settings, device)
                            SettingRow(
                                title = policy.level.title,
                                icon = null,
                                titleContent = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            islandBatterySaverIcon,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(24.dp)
                                        )
                                        Spacer(Modifier.width(16.dp))
                                        AnimatedContent(
                                            targetState = policy.level.title,
                                            transitionSpec = {
                                                (fadeIn(tween(220)) togetherWith fadeOut(tween(160)))
                                                    .using(SizeTransform(clip = false))
                                            },
                                            label = "powerStatusTitle"
                                        ) { statusTitle ->
                                            Text(
                                                statusTitle,
                                                style = MaterialTheme.typography.bodyLarge.copy(
                                                    fontSize = 17.sp,
                                                    lineHeight = 22.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                ),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                },
                                trailing = {
                                    Text(if (device.percent in 0..100) device.percent.toString() + "%" else "电量未知",
                                        modifier = Modifier.padding(end = 10.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            )
                            IslandDescription("屏幕熄灭后暂停绘制。省电模式可进一步限制动效和频谱刷新。")
                        }
                        islandCard("powerPlan") {
                            IslandPowerTabs(settings.powerLevel) { level ->
                                store.update { it.copy(powerLevel = level) }
                            }
                        }
                        item("powerPlanBody") {
                            val bleedX = 16.dp
                            val bleedTop = 8.dp
                            val bleedBottom = 34.dp
                            Box(
                                Modifier.fillMaxWidth().layout { measurable, constraints ->
                                    val bx = bleedX.roundToPx()
                                    val bt = bleedTop.roundToPx()
                                    val bb = bleedBottom.roundToPx()
                                    val child = measurable.measure(
                                        constraints.copy(
                                            minWidth = (constraints.minWidth + bx * 2).coerceAtLeast(0),
                                            maxWidth = if (constraints.hasBoundedWidth) constraints.maxWidth + bx * 2 else Constraints.Infinity
                                        )
                                    )
                                    val reportedW = (child.width - bx * 2).coerceAtLeast(0)
                                    val reportedH = (child.height - bt - bb).coerceAtLeast(0)
                                    layout(reportedW, reportedH) {
                                        child.placeRelative(-bx, -bt)
                                    }
                                }
                            ) {
                                AnimatedContent(
                                    targetState = settings.powerLevel,
                                    transitionSpec = {
                                        (fadeIn(tween(240)) togetherWith fadeOut(tween(180)))
                                            .using(SizeTransform(clip = false))
                                    },
                                    label = "powerPlanContent"
                                ) { level ->
                                    Column(
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(start = bleedX, end = bleedX, top = bleedTop, bottom = bleedBottom),
                                        verticalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        when (level) {
                                            IslandPowerLevel.STANDARD -> GroupCard {
                                                IslandSliderRows(settings, store, arrayOf(IslandNumber.FPS))
                                            }
                                            IslandPowerLevel.ECO -> {
                                                GroupCard {
                                                    IslandChoice("节能触发方式", settings.ecoTrigger, powerTriggers, materialMode) { trigger ->
                                                        store.update { it.copy(ecoTrigger = trigger) }
                                                    }
                                                    AnimatedVisibility(
                                                        visible = settings.ecoTrigger in listOf(IslandPowerTrigger.EITHER, IslandPowerTrigger.BATTERY),
                                                        enter = expandVertically(tween(220)) + fadeIn(tween(180)),
                                                        exit = shrinkVertically(tween(180)) + fadeOut(tween(140))
                                                    ) {
                                                        Column {
                                                            GroupDivider()
                                                            IslandSliderRows(settings, store, arrayOf(IslandNumber.ECO_THRESHOLD))
                                                        }
                                                    }
                                                }
                                                GroupCard {
                                                    val keys = listOf(
                                                        IslandToggle.ECO_NO_BLUR, IslandToggle.ECO_NO_LIGHT,
                                                        IslandToggle.ECO_NO_MATERIAL, IslandToggle.ECO_NO_VISUALIZER, IslandToggle.ECO_NO_DIMMING
                                                    )
                                                    keys.forEachIndexed { index, key ->
                                                        if (index > 0) GroupDivider()
                                                        IslandSwitch(settings, store, key)
                                                    }
                                                }
                                            }
                                            IslandPowerLevel.ULTRA -> {
                                                GroupCard {
                                                    IslandChoice("极限省电触发方式", settings.ultraTrigger, powerTriggers, materialMode) { trigger ->
                                                        store.update { it.copy(ultraTrigger = trigger) }
                                                    }
                                                    AnimatedVisibility(
                                                        visible = settings.ultraTrigger in listOf(IslandPowerTrigger.EITHER, IslandPowerTrigger.BATTERY),
                                                        enter = expandVertically(tween(220)) + fadeIn(tween(180)),
                                                        exit = shrinkVertically(tween(180)) + fadeOut(tween(140))
                                                    ) {
                                                        Column {
                                                            GroupDivider()
                                                            IslandSliderRows(settings, store, arrayOf(IslandNumber.ULTRA_THRESHOLD))
                                                        }
                                                    }
                                                }
                                                GroupCard {
                                                    val keys = listOf(
                                                        IslandToggle.ULTRA_LIMIT_FPS, IslandToggle.ULTRA_OLED, IslandToggle.ULTRA_STATIC
                                                    )
                                                    keys.forEachIndexed { index, key ->
                                                        if (index > 0) GroupDivider()
                                                        IslandSwitch(settings, store, key)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    IslandSection.APP_FILTER -> {
                        val blocked = settings.hiddenForegroundApps
                        item("appSearch") {
                            OutlinedTextField(
                                value = appQuery,
                                onValueChange = { appQuery = it },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                shape = RoundedCornerShape(24.dp),
                                label = { Text("搜索应用") }
                            )
                        }
                        val installedApps = apps ?: return@MusicIslandSettingsDrawer
                        val query = appQuery.trim()
                        val matching = (installedApps + blocked.filterNot { pkg -> installedApps.any { it.packageName == pkg } }
                            .map { IslandApp(it, it) }).filter {
                                it.label.contains(query, true) || it.packageName.contains(query, true)
                            }
                        items(matching, key = { it.packageName }) { entry ->
                            Box(
                                Modifier
                                    .animateItem(
                                        fadeInSpec = tween(220),
                                        placementSpec = null,
                                        fadeOutSpec = tween(180)
                                    )
                                    .graphicsLayer {
                                        compositingStrategy = CompositingStrategy.ModulateAlpha
                                        alpha = appRowsAlpha.value
                                    }
                            ) {
                                GroupCard {
                                    SettingRow(entry.label, null, trailing = {
                                        SettingsLiquidToggle(entry.packageName in blocked) { checked ->
                                            store.update { current ->
                                                val next = if (checked) current.hiddenForegroundApps + entry.packageName
                                                else current.hiddenForegroundApps - entry.packageName
                                                current.copy(hiddenForegroundApps = next)
                                            }
                                        }
                                    })
                                }
                            }
                        }
                    }
                }
            }
                        }
                        if (showCustomColorPicker) {
                            ThemeColorPickerSheet(
                                initialColor = Color(settings.resolvedColorArgb),
                                statusBar = top,
                                navigationBar = drawerBottom,
                                onDismiss = { showCustomColorPicker = false },
                                onConfirm = { pickedArgb ->
                                    store.update { it.copy(customColorArgb = pickedArgb) }
                                },
                                zIndex = 200f
                            )
                        }
                        if (addToPlaylistTrack != null) {
                            val appearance = remember {
                                AppAppearanceSettings.load(context.getSharedPreferences("pocket_tune", Context.MODE_PRIVATE))
                            }
                            val dialogDark = when (appearance.themeMode) {
                                1 -> false
                                2 -> true
                                else -> MaterialTheme.colorScheme.surface.luminance() < 0.5f
                            }
                            Box(Modifier.fillMaxSize().zIndex(320f)) {
                                IslandAddToPlaylistDialog(
                                    songId = addToPlaylistSongId,
                                    onDismiss = {
                                        addToPlaylistTrack = null
                                        addToPlaylistSongId = null
                                    },
                                    onAdded = { count ->
                                        addToPlaylistTrack = null
                                        addToPlaylistSongId = null
                                        Toast.makeText(context, "已加入 $count 个歌单", Toast.LENGTH_SHORT).show()
                                    },
                                    onEnsureSongId = {
                                        val current = addToPlaylistTrack
                                        if (app != null && current != null) {
                                            ensureIslandTrackSongInLibrary(context, app, current)?.first?.id
                                        } else null
                                    },
                                    initialOptions = addToPlaylistOptions,
                                    backdrop = drawerSceneBackdrop,
                                    scrimAlpha = if (dialogDark) 0.34f else 0.14f
                                )
                            }
                        }
                    }
                }
            }
        }
        LaunchedEffect(active != null) {
            onDrawerVisibilityChanged(active != null)
            Unit
        }
        DisposableEffect(active != null) {
            if (active != null) {
                onDrawerHostChanged { latestDrawerOverlay.value() }
            } else {
                onDrawerHostChanged(null)
            }
            onDispose { onDrawerHostChanged(null) }
        }
        DisposableEffect(Unit) {
            onDispose {
                onDrawerVisibilityChanged(false)
                onDrawerHostChanged(null)
            }
        }
        pendingAction?.let { action ->
            val pageColor = profilePageColor(MaterialTheme.colorScheme)
            val baseBackdrop = LocalProfileFlowBackdrop.current ?: rememberCanvasBackdrop { drawRect(pageColor) }
            IslandSettingsActionDialog(
                action = action,
                materialMode = materialMode,
                backdrop = rememberCombinedBackdrop(baseBackdrop, backdrop),
                onConfirm = {
                    when (action) {
                        IslandSettingsAction.RESTORE -> {
                            val summary = store.restoreFadedPreset()
                            val message = context.getString(
                                R.string.music_island_restore_defaults_success,
                                summary.offsetY.roundToInt(),
                                summary.compactHeight.roundToInt(),
                                summary.compactWidth.roundToInt()
                            )
                            Toast.makeText(context, message, Toast.LENGTH_SHORT, extendForReading = true).show()
                        }
                        IslandSettingsAction.DETECT_CAMERA -> {
                            val detected = MusicIslandCameraDetector.detect(context, view, view.rootWindowInsets)
                            val message = context.getString(
                                if (store.fitToFrontCamera(detected)) R.string.music_island_detect_camera_success
                                else R.string.music_island_detect_camera_unavailable
                            )
                            Toast.makeText(context, message, Toast.LENGTH_SHORT, extendForReading = true).show()
                        }
                    }
                },
                onDismiss = { pendingAction = null }
            )
        }
        missingPermissionsDialog?.let { missing ->
            val pageColor = profilePageColor(MaterialTheme.colorScheme)
            val baseBackdrop = LocalProfileFlowBackdrop.current ?: rememberCanvasBackdrop { drawRect(pageColor) }
            IslandMissingPermissionsDialog(
                missing = missing,
                materialMode = materialMode,
                backdrop = rememberCombinedBackdrop(baseBackdrop, backdrop),
                onOpenSetting = { permission ->
                    val canAskBluetooth = !requestedBluetooth || (context as? Activity)?.let {
                        ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.BLUETOOTH_CONNECT)
                    } == true
                    if (permission == IslandPermission.BLUETOOTH && Build.VERSION.SDK_INT >= 31 &&
                        permissions[permission] != true && canAskBluetooth) {
                        requestedBluetooth = true
                        bluetoothRequest.launch(Manifest.permission.BLUETOOTH_CONNECT)
                    } else if (!MusicIslandPlatform.open(context, permission)) {
                        Toast.makeText(context, "无法打开系统设置", Toast.LENGTH_SHORT).show()
                    }
                },
                onDismiss = { missingPermissionsDialog = null }
            )
        }
        if (showCustomColorPicker && active == null) {
            ThemeColorPickerSheet(
                initialColor = Color(settings.resolvedColorArgb),
                statusBar = top,
                navigationBar = bottom,
                onDismiss = { showCustomColorPicker = false },
                onConfirm = { pickedArgb ->
                    store.update { it.copy(customColorArgb = pickedArgb) }
                },
                zIndex = 200f
            )
        }
        if (addToPlaylistTrack != null && active == null) {
            val appearance = remember {
                AppAppearanceSettings.load(context.getSharedPreferences("pocket_tune", Context.MODE_PRIVATE))
            }
            val dialogDark = when (appearance.themeMode) {
                1 -> false
                2 -> true
                else -> MaterialTheme.colorScheme.surface.luminance() < 0.5f
            }
            val pageColor = profilePageColor(MaterialTheme.colorScheme)
            val baseBackdrop = LocalProfileFlowBackdrop.current ?: rememberCanvasBackdrop { drawRect(pageColor) }
            val dialogBackdrop = rememberCombinedBackdrop(baseBackdrop, dialogSceneBackdrop)
            Box(Modifier.fillMaxSize().zIndex(320f)) {
                IslandAddToPlaylistDialog(
                    songId = addToPlaylistSongId,
                    onDismiss = {
                        addToPlaylistTrack = null
                        addToPlaylistSongId = null
                    },
                    onAdded = { count ->
                        addToPlaylistTrack = null
                        addToPlaylistSongId = null
                        Toast.makeText(context, "已加入 $count 个歌单", Toast.LENGTH_SHORT).show()
                    },
                    onEnsureSongId = {
                        val current = addToPlaylistTrack
                        if (app != null && current != null) {
                            ensureIslandTrackSongInLibrary(context, app, current)?.first?.id
                        } else null
                    },
                    initialOptions = addToPlaylistOptions,
                    backdrop = dialogBackdrop,
                    scrimAlpha = if (dialogDark) 0.34f else 0.14f
                )
            }
        }
    }
    }
}

@Composable
private fun IslandSettingsActionDialog(
    action: IslandSettingsAction,
    materialMode: Int,
    backdrop: Backdrop,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }

    fun dismiss(confirmed: Boolean = false) {
        if (closing) return
        closing = true
        if (confirmed) onConfirm()
        scope.launch {
            progress.animateTo(0f, spring(dampingRatio = 1f, stiffness = 620f))
            onDismiss()
        }
    }

    LaunchedEffect(Unit) {
        progress.animateTo(1f, spring(dampingRatio = 1f, stiffness = 522f))
        Unit
    }
    BackHandler { dismiss() }

    ProfilePickerSurface(
        materialMode, backdrop, progress,
        onDismiss = { dismiss() }, modifier = Modifier.zIndex(300f)
    ) { rowFill, titleColor, subColor ->
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                stringResource(action.title),
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
                color = titleColor,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                stringResource(action.message),
                style = MaterialTheme.typography.bodyMedium,
                color = subColor,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(16.dp))
            DialogActionButton(
                text = stringResource(action.confirmLabel),
                fill = rowFill,
                textColor = if (action == IslandSettingsAction.RESTORE) {
                    if (isDark) Color(0xFFFF4245) else Color(0xFFFF383C)
                } else MaterialTheme.colorScheme.primary,
                onClick = { dismiss(confirmed = true) }
            )
            Spacer(Modifier.height(8.dp))
            DialogActionButton(
                text = stringResource(R.string.action_cancel),
                fill = rowFill,
                textColor = titleColor,
                onClick = { dismiss() }
            )
        }
    }
}

private fun islandPermissionIcon(permission: IslandPermission): ImageVector = when (permission) {
    IslandPermission.ACCESSIBILITY -> Icons.Default.AccessibilityNew
    IslandPermission.NOTIFICATION -> Icons.Default.Notifications
    IslandPermission.BATTERY -> Icons.Default.BatterySaver
    IslandPermission.BLUETOOTH -> Icons.Default.Bluetooth
}

private fun islandPermissionDialogLabel(permission: IslandPermission): String = when (permission) {
    IslandPermission.ACCESSIBILITY -> "无障碍服务"
    IslandPermission.NOTIFICATION -> "通知读取权限"
    IslandPermission.BATTERY -> "电池无限制"
    IslandPermission.BLUETOOTH -> "蓝牙权限"
}

@Composable
private fun IslandMissingPermissionsDialog(
    missing: List<IslandPermission>,
    materialMode: Int,
    backdrop: Backdrop,
    onOpenSetting: (IslandPermission) -> Unit,
    onDismiss: () -> Unit
) {
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }

    fun dismiss(openPermission: IslandPermission? = null) {
        if (closing) return
        closing = true
        scope.launch {
            progress.animateTo(0f, spring(dampingRatio = 1f, stiffness = 620f))
            onDismiss()
            if (openPermission != null) onOpenSetting(openPermission)
        }
    }

    LaunchedEffect(Unit) {
        progress.animateTo(1f, spring(dampingRatio = 1f, stiffness = 522f))
        Unit
    }
    BackHandler { dismiss() }

    val subtitle = if (missing.size >= IslandPermission.entries.size) {
        "开启全部 4 项权限后将自动启用"
    } else {
        "还差 ${missing.size} 项权限，开启后将自动启用"
    }
    val primaryColor = MaterialTheme.colorScheme.primary

    ProfilePickerSurface(
        materialMode, backdrop, progress,
        onDismiss = { dismiss() }, modifier = Modifier.zIndex(300f)
    ) { rowFill, titleColor, subColor ->
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "请先开启以下权限",
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
                color = titleColor,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = subColor,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(14.dp))
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(rowFill)
            ) {
                missing.forEachIndexed { index, permission ->
                    if (index > 0) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp)
                                .height(0.6.dp)
                                .background(subColor.copy(alpha = 0.16f))
                        )
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .noRippleClickable { dismiss(openPermission = permission) }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            islandPermissionIcon(permission),
                            contentDescription = null,
                            tint = subColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            islandPermissionDialogLabel(permission),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = titleColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "去开启",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = primaryColor,
                            maxLines = 1
                        )
                        Icon(
                            Icons.Default.ChevronRight,
                            contentDescription = null,
                            tint = primaryColor.copy(alpha = 0.85f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            DialogActionButton(
                text = "知道了",
                fill = rowFill,
                textColor = titleColor,
                onClick = { dismiss() }
            )
        }
    }
}

private fun readIslandPermissions(context: Context): Map<IslandPermission, Boolean> =
    IslandPermission.entries.associateWith { MusicIslandPlatform.isGranted(context, it) }

@Composable
private fun IslandPermissionRow(
    permission: IslandPermission,
    granted: Boolean,
    accessibilityConnected: Boolean,
    onClick: () -> Unit
) {
    val icon = when (permission) {
        IslandPermission.ACCESSIBILITY -> Icons.Default.AccessibilityNew
        IslandPermission.NOTIFICATION -> Icons.Default.Notifications
        IslandPermission.BATTERY -> Icons.Default.BatterySaver
        IslandPermission.BLUETOOTH -> Icons.Default.Bluetooth
    }
    val colors = MaterialTheme.colorScheme
    val needsConnection = permission == IslandPermission.ACCESSIBILITY && granted && !accessibilityConnected
    Row(
        Modifier.fillMaxWidth().noRippleClickable(onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, null, tint = colors.onSurfaceVariant, modifier = Modifier.size(24.dp))
        Text(
            permission.title, modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold
        )
        Text(when {
                needsConnection -> "已授权 · 待连接"
                granted -> "已授权"
                else -> "去设置"
            },
            color = if (granted) colors.onSurfaceVariant else colors.primary,
            style = MaterialTheme.typography.labelMedium, maxLines = 1)
        Icon(Icons.Default.ChevronRight, null, tint = colors.onSurfaceVariant, modifier = Modifier.size(20.dp))
    }
}

private fun LazyListScope.islandCard(key: String, content: @Composable ColumnScope.() -> Unit) {
    item(key) { GroupCard(content) }
}

private fun LazyListScope.islandNumbers(settings: MusicIslandSettings, store: MusicIslandStore, vararg keys: IslandNumber) {
    islandCard(keys.first().name) { IslandSliderRows(settings, store, keys) }
}

@Composable
private fun IslandSliderRows(settings: MusicIslandSettings, store: MusicIslandStore, keys: Array<out IslandNumber>) {
    keys.forEachIndexed { index, key ->
        if (index > 0) GroupDivider()
        IslandSlider(
            option = key,
            value = settings[key],
            onChange = { store.set(key, it) },
            onExactChange = { store.setExact(key, it) }
        )
    }
}

private fun LazyListScope.animationControls(title: String, settings: MusicIslandSettings, store: MusicIslandStore,
    vararg keys: IslandNumber) {
    islandDisclosure(title) { IslandSliderRows(settings, store, keys) }
}

private fun LazyListScope.islandDisclosure(
    title: String, hint: String? = null, initiallyExpanded: Boolean = false, content: @Composable () -> Unit
) {
    islandCard(title) {
        var expanded by rememberSaveable { mutableStateOf(initiallyExpanded) }
        SettingRow(title, null, Modifier.noRippleClickable { expanded = !expanded },
            trailing = {
                if (hint != null) Text(hint, Modifier.padding(end = 6.dp), style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Icon(Icons.Default.ChevronRight, if (expanded) "收起" else "展开", Modifier.rotate(if (expanded) 90f else 0f))
            })
        AnimatedVisibility(expanded) { Column { content() } }
    }
}

@Composable
private fun IslandPowerTabs(selected: IslandPowerLevel, onSelect: (IslandPowerLevel) -> Unit) {
    Column(Modifier.padding(16.dp)) {
        Text("省电方案", style = MaterialTheme.typography.titleSmall)
        Row(Modifier.fillMaxWidth().padding(top = 10.dp).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            IslandPowerLevel.entries.forEach { level ->
                val (label, color) = when (level) {
                    IslandPowerLevel.STANDARD -> "标准" to Color(0xFF0A84FF)
                    IslandPowerLevel.ECO -> "节能" to Color(0xFF30D158)
                    IslandPowerLevel.ULTRA -> "极限" to Color(0xFFD32F2F)
                }
                val isSelected = selected == level
                val bgColor by animateColorAsState(
                    if (isSelected) color else MaterialTheme.colorScheme.surfaceVariant,
                    tween(220), label = "powerTabBg"
                )
                val textColor by animateColorAsState(
                    if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                    tween(220), label = "powerTabText"
                )
                Box(Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(12.dp))
                    .background(bgColor)
                    .selectable(
                        selected = isSelected,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Tab
                    ) { onSelect(level) }, contentAlignment = Alignment.Center) {
                    Text(label, color = textColor)
                }
            }
        }
    }
}

private fun LazyListScope.islandSwitches(settings: MusicIslandSettings, store: MusicIslandStore, vararg keys: IslandToggle) {
    islandCard(keys.first().name) {
        keys.forEachIndexed { index, key ->
            if (index > 0) GroupDivider()
            IslandSwitch(settings, store, key)
        }
    }
}

@Composable
private fun IslandPlayerStyleChoices(
    settings: MusicIslandSettings, device: IslandDevicePower, onSelect: (IslandPlayerStyle) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("展开式播放器外观", style = MaterialTheme.typography.titleSmall)
        Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            IslandPlayerStyle.entries.forEach { style -> key(style) {
                val isSelected = style == settings.playerStyle
                val shape = RoundedCornerShape(22.dp)
                Column(
                    Modifier.fillMaxWidth().clip(shape)
                        .background(colors.onSurface.copy(alpha = .05f))
                        .border(if (isSelected) 2.dp else 1.dp, if (isSelected) colors.primary else colors.onSurface.copy(alpha = .10f), shape)
                        .selectable(selected = isSelected, role = Role.RadioButton) { onSelect(style) }
                        .padding(12.dp)
                ) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(style.title, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                        RadioButton(isSelected, onClick = null, modifier = Modifier.size(24.dp))
                    }
                    // The preview is the real island of that style, opened: what you see is what plays.
                    MusicIslandPreview(settings.copy(playerStyle = style), device,
                        Modifier.padding(top = 10.dp), initiallyExpanded = true)
                }
            } }
        }
    }
}

@Composable
private fun IslandOriginalColors(
    selected: IslandColor,
    customColorArgb: Int?,
    onSelect: (IslandColor) -> Unit,
    onOpenCustomPicker: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val ink = colors.onSurface
    val shape = RoundedCornerShape(50)
    val customSelected = customColorArgb != null
    val customFill = if (customColorArgb != null) Color(customColorArgb) else colors.onSurface.copy(alpha = 0.08f)
    val plusTint = if (customColorArgb != null) {
        if (customFill.luminance() > 0.5f) Color.Black else Color.White
    } else {
        colors.onSurfaceVariant
    }
    Column(Modifier.fillMaxWidth().padding(16.dp)) {
        Text("灵动岛颜色", style = MaterialTheme.typography.bodyMedium)
        Row(
            Modifier.padding(top = 8.dp).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IslandColor.entries.forEach { color ->
                val active = !customSelected && color == selected
                Box(Modifier.size(40.dp).clip(shape).background(Color(color.argb))
                    .border(if (active) 3.dp else 1.dp,
                        if (active) ink else ink.copy(alpha = .20f), shape)
                    .semantics { contentDescription = color.title }
                    .selectable(selected = active, role = Role.RadioButton) { onSelect(color) })
            }
            Box(
                Modifier.size(40.dp).clip(shape).background(customFill)
                    .border(if (customSelected) 3.dp else 1.dp,
                        if (customSelected) ink else ink.copy(alpha = .20f), shape)
                    .semantics { contentDescription = "自定义颜色" }
                    .noRippleClickable(onOpenCustomPicker),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Add, contentDescription = null, tint = plusTint, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun IslandMarqueeTitle(title: String, modifier: Modifier = Modifier) {
    RadioSongTitle(
        text = title,
        style = MaterialTheme.typography.bodyLarge.copy(
            fontSize = 17.sp,
            lineHeight = 22.sp,
            fontWeight = FontWeight.SemiBold
        ),
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier.fillMaxWidth(),
        holdMs = 2_000L,
        marqueeGutter = 12.dp,
        softVerticalEdges = false
    )
}

@Composable
private fun IslandSwitch(
    settings: MusicIslandSettings, store: MusicIslandStore, option: IslandToggle,
    subtitle: String? = null, title: String = option.title
) {
    SettingRow(title, null, trailing = {
        SettingsLiquidToggle(settings[option]) { store.set(option, it) }
    }, titleContent = {
        if (subtitle == null) IslandMarqueeTitle(title, Modifier.padding(end = 10.dp))
        else IslandRowText(title, subtitle)
    })
}

// Title plus the reference caption line, inside the 56dp setting row.
@Composable
private fun IslandRowText(title: String, subtitle: String? = null) {
    Column(Modifier.fillMaxWidth()) {
        IslandMarqueeTitle(title, Modifier.padding(end = 10.dp))
        if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall.copy(lineHeight = 15.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private fun formatIslandNumberCore(option: IslandNumber, value: Float): String {
    val isWhole = abs(value - value.roundToInt()) < 0.0005f
    return when {
        option == IslandNumber.OPACITY -> if (isWhole) value.roundToInt().toString() else String.format(Locale.ROOT, "%.1f", value)
        option.step < 1f -> if (isWhole) value.roundToInt().toString() else String.format(Locale.ROOT, "%.2f", value)
        isWhole -> value.roundToInt().toString()
        abs(value * 10f - (value * 10f).roundToInt()) < 0.005f -> String.format(Locale.ROOT, "%.1f", value)
        else -> String.format(Locale.ROOT, "%.2f", value)
    }
}

private fun formatIslandNumberDisplay(option: IslandNumber, value: Float): String {
    val auto = value == 0f && option in listOf(
        IslandNumber.COMPACT_WIDTH, IslandNumber.EXPANDED_WIDTH
    )
    if (auto) return "自动"
    return formatIslandNumberCore(option, value) + option.unit
}

private fun filterIslandNumberInput(raw: String, allowNegative: Boolean, maxDecimals: Int): String {
    val out = StringBuilder(raw.length)
    var hasDot = false
    var decimals = 0
    var intDigits = 0
    for (ch in raw) {
        when {
            ch == '-' && allowNegative && out.isEmpty() -> out.append(ch)
            ch == '.' && maxDecimals > 0 && !hasDot -> {
                if (out.isEmpty() || out.toString() == "-") out.append('0')
                out.append('.')
                hasDot = true
            }
            ch in '0'..'9' -> {
                if (hasDot) {
                    if (decimals < maxDecimals) {
                        out.append(ch)
                        decimals++
                    }
                } else if (intDigits < 5) {
                    out.append(ch)
                    intDigits++
                }
            }
        }
    }
    return out.toString()
}

private data class AnimatedCharToken(
    val id: Long,
    val char: Char,
    val xPx: Float,
    val alive: Boolean,
    val fresh: Boolean
)

@Composable
private fun AnimatedInputChar(
    token: AnimatedCharToken,
    style: TextStyle,
    color: Color,
    onExitDone: (Long) -> Unit
) {
    val alpha = remember(token.id) { Animatable(if (token.fresh) 0f else 1f) }
    val scale = remember(token.id) { Animatable(if (token.fresh) 0.82f else 1f) }
    val animX = remember(token.id) { Animatable(token.xPx) }
    LaunchedEffect(token.id, token.alive) {
        if (token.alive) {
            coroutineScope {
                launch { alpha.animateTo(1f, tween(170)) }
                launch { scale.animateTo(1f, tween(170)) }
            }
        } else {
            coroutineScope {
                launch { alpha.animateTo(0f, tween(150)) }
                launch { scale.animateTo(0.82f, tween(150)) }
            }
            onExitDone(token.id)
        }
    }
    LaunchedEffect(token.id, token.xPx) {
        if (token.alive && abs(animX.value - token.xPx) > 0.5f) {
            animX.animateTo(token.xPx, tween(140))
        }
    }
    Text(
        text = token.char.toString(),
        style = style,
        color = color,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier
            .offset { IntOffset(animX.value.roundToInt(), 0) }
            .graphicsLayer {
                this.alpha = alpha.value
                scaleX = scale.value
                scaleY = scale.value
            }
    )
}

@Composable
private fun AnimatedNumberInputPill(
    initialText: String,
    unit: String,
    allowNegative: Boolean,
    maxDecimals: Int,
    onCommit: (String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val measurer = rememberTextMeasurer()
    val inputStyle = MaterialTheme.typography.bodyMedium.copy(
        fontWeight = FontWeight.Medium,
        color = colors.onSurface
    )

    var fieldValue by remember(initialText) {
        mutableStateOf(TextFieldValue(initialText, TextRange(initialText.length)))
    }
    var nextTokenId by remember { mutableStateOf(1L) }

    fun measurePositions(str: String): FloatArray {
        if (str.isEmpty()) return FloatArray(0)
        val layout = measurer.measure(AnnotatedString(str), style = inputStyle, maxLines = 1, softWrap = false)
        return FloatArray(str.length) { idx -> layout.getHorizontalPosition(idx, usePrimaryDirection = true) }
    }

    var tokens by remember(initialText) {
        val xs = measurePositions(initialText)
        mutableStateOf(initialText.mapIndexed { idx, ch ->
            AnimatedCharToken(id = -(idx + 1L), char = ch, xPx = xs[idx], alive = true, fresh = false)
        })
    }
    var hadFocus by remember { mutableStateOf(false) }
    var committed by remember { mutableStateOf(false) }

    fun updateText(nextField: TextFieldValue) {
        val filtered = filterIslandNumberInput(nextField.text, allowNegative, maxDecimals)
        val clampedCursor = nextField.selection.end.coerceIn(0, filtered.length)
        val updatedField = if (filtered == nextField.text) nextField else TextFieldValue(filtered, TextRange(clampedCursor))
        val prevText = fieldValue.text
        fieldValue = updatedField
        if (filtered == prevText) return

        val newXs = measurePositions(filtered)
        val alivePrev = tokens.filter { it.alive }
        val dyingPrev = tokens.filter { !it.alive }
        var prefix = 0
        while (prefix < alivePrev.size && prefix < filtered.length && alivePrev[prefix].char == filtered[prefix]) {
            prefix++
        }
        var suffix = 0
        while (suffix < alivePrev.size - prefix && suffix < filtered.length - prefix &&
            alivePrev[alivePrev.size - 1 - suffix].char == filtered[filtered.length - 1 - suffix]
        ) {
            suffix++
        }

        val nextList = ArrayList<AnimatedCharToken>(dyingPrev.size + filtered.length + 4)
        nextList.addAll(dyingPrev)
        for (i in 0 until prefix) {
            nextList.add(alivePrev[i].copy(xPx = newXs[i], alive = true))
        }
        for (i in prefix until alivePrev.size - suffix) {
            nextList.add(alivePrev[i].copy(alive = false))
        }
        for (i in prefix until filtered.length - suffix) {
            val id = nextTokenId++
            nextList.add(AnimatedCharToken(id = id, char = filtered[i], xPx = newXs[i], alive = true, fresh = true))
        }
        val tailStartOld = alivePrev.size - suffix
        val tailStartNew = filtered.length - suffix
        for (k in 0 until suffix) {
            nextList.add(alivePrev[tailStartOld + k].copy(xPx = newXs[tailStartNew + k], alive = true))
        }
        tokens = nextList
    }

    fun finishCommit() {
        if (committed) return
        committed = true
        keyboardController?.hide()
        focusManager.clearFocus(force = true)
        onCommit(fieldValue.text)
    }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboardController?.show()
    }
    BackHandler { finishCommit() }

    val textWidthPx = remember(fieldValue.text, inputStyle) {
        if (fieldValue.text.isEmpty()) 0f
        else measurer.measure(AnnotatedString(fieldValue.text), style = inputStyle, maxLines = 1, softWrap = false).size.width.toFloat()
    }
    val boxWidth by animateDpAsState(
        targetValue = (with(density) { textWidthPx.toDp() } + 22.dp).coerceIn(48.dp, 112.dp),
        animationSpec = tween(160),
        label = "islandNumberInputWidth"
    )

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (allowNegative) {
            val isNeg = fieldValue.text.startsWith("-")
            Box(
                Modifier
                    .height(26.dp)
                    .widthIn(min = 26.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isNeg) colors.primaryContainer else colors.surfaceVariant)
                    .noRippleClickable {
                        val cur = fieldValue.text
                        val toggled = if (cur.startsWith("-")) cur.removePrefix("-") else "-$cur"
                        updateText(TextFieldValue(toggled, TextRange(toggled.length)))
                    }
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "±",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isNeg) colors.primary else colors.onSurfaceVariant
                )
            }
        }
        Row(
            Modifier
                .height(28.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(colors.surfaceVariant.copy(alpha = 0.65f))
                .border(1.dp, colors.primary.copy(alpha = 0.65f), RoundedCornerShape(9.dp))
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicTextField(
                value = fieldValue,
                onValueChange = ::updateText,
                singleLine = true,
                textStyle = inputStyle.copy(color = Color.Transparent),
                cursorBrush = SolidColor(colors.primary),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { finishCommit() }),
                modifier = Modifier
                    .width(boxWidth)
                    .focusRequester(focusRequester)
                    .onFocusChanged { state ->
                        if (state.isFocused) hadFocus = true
                        else if (hadFocus) finishCommit()
                    },
                decorationBox = { innerTextField ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        Box(Modifier.fillMaxWidth()) {
                            tokens.forEach { token ->
                                key(token.id) {
                                    AnimatedInputChar(
                                        token = token,
                                        style = inputStyle,
                                        color = colors.onSurface,
                                        onExitDone = { deadId ->
                                            tokens = tokens.filterNot { it.id == deadId }
                                        }
                                    )
                                }
                            }
                        }
                        innerTextField()
                    }
                }
            )
            if (unit.isNotEmpty()) {
                Text(
                    unit.trimStart(),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant.copy(alpha = 0.78f),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun IslandSlider(
    option: IslandNumber,
    value: Float,
    onChange: (Float) -> Unit,
    onExactChange: (Float) -> Unit = onChange
) {
    val display = formatIslandNumberDisplay(option, value)
    val range = when (option) {
        IslandNumber.EXPANDED_WIDTH -> 100f..400f
        IslandNumber.COMPACT_WIDTH -> 80f..350f
        IslandNumber.COMPACT_HEIGHT -> 15f..50f
        else -> option.range
    }
    var editing by remember(option) { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    Column(Modifier.fillMaxWidth().padding(start = 17.dp, end = 17.dp, top = 13.dp, bottom = 6.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                option.title,
                Modifier.weight(1f).padding(end = 8.dp),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            AnimatedContent(
                targetState = editing,
                transitionSpec = {
                    (fadeIn(tween(180)) togetherWith fadeOut(tween(140)))
                        .using(SizeTransform(clip = false))
                },
                label = "islandSliderValueEdit"
            ) { isEditing ->
                if (isEditing) {
                    val initStr = remember(value, option) { formatIslandNumberCore(option, value) }
                    AnimatedNumberInputPill(
                        initialText = initStr,
                        unit = option.unit,
                        allowNegative = option.range.start < 0f,
                        maxDecimals = option.keyboardDecimals,
                        onCommit = { raw ->
                            val parsed = raw.toFloatOrNull()
                            if (parsed != null && parsed.isFinite()) {
                                onExactChange(option.quantizeKeyboard(parsed))
                            }
                            editing = false
                        }
                    )
                } else {
                    Text(
                        display,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .noRippleClickable { editing = true }
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }
            }
        }
        val sliderValue = value.coerceIn(range)
        SettingsLiquidSlider(
            value = sliderValue,
            range = range,
            onValueChange = { next ->
                if (editing) {
                    editing = false
                    keyboardController?.hide()
                    focusManager.clearFocus(force = true)
                }
                onChange(option.normalize(next))
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun <T> IslandChoice(title: String, selected: T, options: List<T>, mode: Int, onSelect: (T) -> Unit)
        where T : Enum<T>, T : IslandOption {
    SourceOptionsRow(
        title = title,
        selectedValue = selected.name,
        selectedLabel = selected.title,
        options = remember(options) { options.map { it.name to it.title } },
        titleContent = { IslandMarqueeTitle(title, Modifier.padding(end = 8.dp)) },
        maxSelectedWidth = 152.dp,
        marqueeSelectedLabel = true,
        menuMaterialMode = mode,
        onSelect = { name -> options.firstOrNull { it.name == name }?.let(onSelect) }
    )
}

@Composable
private fun IslandLink(title: String, icon: ImageVector, onClick: () -> Unit) {
    SettingRow(title, icon, Modifier.noRippleClickable(onClick), trailing = {
        Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    })
}

@Composable
private fun IslandDescription(text: String) {
    Text(text, modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

private data class IslandApp(val packageName: String, val label: String)

private fun listIslandApps(context: Context): List<IslandApp> {
    val pm = context.packageManager
    val collator = Collator.getInstance(Locale.SIMPLIFIED_CHINESE)
    return pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
        .asSequence().map { IslandApp(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
        .distinctBy { it.packageName }.sortedWith { a, b -> collator.compare(a.label, b.label) }.toList()
}

