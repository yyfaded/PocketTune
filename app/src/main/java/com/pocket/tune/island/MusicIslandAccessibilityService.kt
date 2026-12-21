package com.pocket.tune.island

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Region
import android.hardware.display.DisplayManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.util.DisplayMetrics
import android.util.Log
import android.view.Display
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.PixelCopy
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.FrameLayout
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import androidx.annotation.RequiresApi
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.doOnAttach
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.hakim.liquify.backdrops.layerBackdrop
import com.hakim.liquify.backdrops.rememberLayerBackdrop
import com.pocket.tune.MainActivity
import com.pocket.tune.PocketTuneApp
import com.pocket.tune.auth.MusicPlatform
import com.pocket.tune.data.db.Song
import com.pocket.tune.data.repo.AppAppearanceSettings
import com.pocket.tune.ui.components.PocketToast
import com.pocket.tune.ui.components.PocketToastCapsuleCard
import com.pocket.tune.ui.components.pocketToastFontFamily
import com.pocket.tune.ui.player.BackdropBlurCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

internal class MusicIslandAccessibilityService : AccessibilityService() {
    private val app get() = application as PocketTuneApp
    private val main = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val manager by lazy { getSystemService(WindowManager::class.java) }
    private val powerManager by lazy { getSystemService(PowerManager::class.java) }
    private val keyguard by lazy { getSystemService(KeyguardManager::class.java) }
    private val audioManager by lazy { getSystemService(AudioManager::class.java) }
    private var settings = MusicIslandSettings()
    private var device = IslandDevicePower()
    private var route: String? = null
    private var localTrack: IslandTrack? = null
    private var foregroundPackage: String? = null
    private var notificationShade = false
    private var settingsJob: Job? = null
    private var localJob: Job? = null
    private var observingDevice = false
    private var targetExpanded = false
    private var transitioning = false
    private var geometryTransitioning = false
    private var lastAppliedGeometry: IslandGeometry? = null
    private var lastDetachedWindowRecoveryMs = -5_000L
    private var previousAnimationWindow: IslandBounds? = null
    private var lastGeometry: IslandGeometry? = null
    private var overlay: MusicIslandWindow? = null
    private var scene by mutableStateOf<IslandScene?>(null)
    private var popupOpen = false
    private var playlistOpen by mutableStateOf(false)
    private var playlistSongId by mutableStateOf<Long?>(null)
    private var playlistOptionsSnapshot by mutableStateOf<List<IslandPlaylistOption>>(emptyList())
    private var dialogBackdropBitmap by mutableStateOf<ImageBitmap?>(null)
    private var dialogFallbackArtBitmap by mutableStateOf<ImageBitmap?>(null)
    private var overlayToastText by mutableStateOf<String?>(null)
    private var overlayToastVisible by mutableStateOf(false)
    private var overlayToastJob: Job? = null

    private val changes = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            device = MusicIslandPlatform.readPower(context)
            if (intent.action == Intent.ACTION_SCREEN_OFF || intent.action == Intent.ACTION_USER_PRESENT) {
                notificationShade = false
            }
            render()
        }
    }

    private val audioChanges = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) = refreshAudioRoute()
        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) = refreshAudioRoute()
    }
    private var watchingAudio = false

    override fun onServiceConnected() {
        super.onServiceConnected()
        // A cold launch can reach Activity.onResume before the framework calls this method.
        foregroundPackage = packageName.takeIf { app.hasVisibleActivity }
        notificationShade = false
        lastGeometry = null
        MusicIslandPlatform.connected(this)
        app.musicIslandStore.syncWithPermissions(this, accessibilityConnected = true)
        settingsJob?.cancel()
        observeSettings()
    }

    private fun observeSettings() {
        settingsJob = main.launch {
            app.musicIslandStore.state.collect { updated ->
                settings = updated
                lastGeometry = null
                if (settings[IslandToggle.ENABLED]) {
                    ensureMusicObservers()
                    refreshAudioRoute()
                } else {
                    stopObservingMusic()
                    removeOverlay()
                }
            }
        }
    }

    fun refreshOnAppReturn() {
        foregroundPackage = packageName
        notificationShade = false
        lastGeometry = null
        // WindowManager can detach the overlay while retaining the accessibility binding.
        if (overlay?.root?.isAttachedToWindow == false) removeOverlay()
        if (settingsJob?.isActive != true) {
            observeSettings()
            return
        }
        if (!settings[IslandToggle.ENABLED]) return
        ensureMusicObservers()
        refreshAudioRoute()
    }

    private fun ensureMusicObservers() {
        if (localJob?.isActive == true) return
        stopObservingMusic()
        startObservingMusic()
    }

    private fun startObservingMusic() {
        if (!observingDevice) {
            device = MusicIslandPlatform.readPower(this)
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_BATTERY_CHANGED)
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_USER_PRESENT)
                addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
            }
            observingDevice = runCatching {
                ContextCompat.registerReceiver(this, changes, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            }.isSuccess
        }
        if (!watchingAudio) {
            audioManager?.let { audio ->
                watchingAudio = runCatching { audio.registerAudioDeviceCallback(audioChanges, Handler(Looper.getMainLooper())) }.isSuccess
            }
        }
        localJob = main.launch {
            app.musicPlayer.state.collect {
                localTrack = IslandTrack.local(it, packageName, SystemClock.elapsedRealtime())
                render()
            }
        }
    }

    private fun stopObservingMusic() {
        localJob?.cancel()
        localJob = null
        localTrack = null
        if (observingDevice) {
            runCatching { unregisterReceiver(changes) }
            observingDevice = false
        }
        if (watchingAudio) {
            runCatching { audioManager?.unregisterAudioDeviceCallback(audioChanges) }
            watchingAudio = false
        }
    }

    private fun refreshAudioRoute() {
        route = if (settings[IslandToggle.SHOW_ROUTE]) MusicIslandPlatform.connectedAudioName(this) else null
        render()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        // Only the window identity is used to apply the hide settings. No window content is requested.
        val pkg = event.packageName?.toString() ?: return
        val type = event.className?.toString().orEmpty()
        if (pkg == packageName && type != MainActivity::class.java.name && !type.endsWith("SplashActivity")) return
        if (pkg == "com.android.systemui") {
            val shade = type.contains("NotificationShade", true) || type.contains("QuickSettings", true) ||
                type.contains("ControlCenter", true) || type.contains("StatusBarWindow", true)
            if (shade) notificationShade = true
        } else {
            foregroundPackage = pkg
            notificationShade = false
        }
        if (settings[IslandToggle.ENABLED]) refreshAudioRoute()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        lastGeometry = null
        render()
    }

    // The system interrupts accessibility feedback independently of the service binding.
    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        MusicIslandPlatform.disconnected(this)
        settingsJob?.cancel()
        settingsJob = null
        stopObservingMusic()
        removeOverlay()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        MusicIslandPlatform.disconnected(this)
        stopObservingMusic()
        removeOverlay()
        main.cancel()
        super.onDestroy()
    }

    private fun render() {
        if (!settings[IslandToggle.ENABLED] || !MusicIslandPlatform.accessibilityConnected.value) return
        val track = localTrack?.takeUnless { it.packageName in settings.hiddenMusicApps }
        if (track == null) {
            removeOverlay()
            return
        }
        val physicalLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val landscape = musicIslandLandscapeLayout(settings, physicalLandscape)
        val hidden = powerManager?.isInteractive != true ||
            (physicalLandscape && settings[IslandToggle.HIDE_LANDSCAPE]) ||
            (settings[IslandToggle.HIDE_ON_LOCK] && keyguard?.isKeyguardLocked == true) ||
            (settings[IslandToggle.HIDE_ON_SHADE] && notificationShade) ||
            foregroundPackage in settings.hiddenForegroundApps
        if (hidden) {
            removeOverlay()
            return
        }
        if (landscape && settings[IslandToggle.DISABLE_EXPAND_LANDSCAPE]) {
            targetExpanded = false
            transitioning = false
        }
        val geometry = lastGeometry ?: geometry(landscape)?.also { lastGeometry = it } ?: return
        val prevGeo = lastAppliedGeometry
        if (overlay != null && prevGeo != null && prevGeo.display == geometry.display &&
            (prevGeo.compact != geometry.compact || prevGeo.expanded != geometry.expanded)) {
            previousAnimationWindow = (previousAnimationWindow ?: prevGeo.animationWindow).unionWith(geometry.animationWindow)
            geometryTransitioning = true
        } else if (prevGeo == null || prevGeo.display != geometry.display) {
            previousAnimationWindow = null
            geometryTransitioning = false
        }
        lastAppliedGeometry = geometry
        val resting = geometry.window(targetExpanded, transitioning = false)
        val popupVisible = playlistOpen
        val toastShowing = overlayToastVisible || overlayToastText != null
        val captureOutside = targetExpanded || popupVisible
        val density = resources.displayMetrics.density
        val stableWindow = Build.VERSION.SDK_INT >= 33
        val mergedAnimWindow = previousAnimationWindow?.unionWith(geometry.animationWindow)?.clampWithin(geometry.display)
            ?: geometry.animationWindow
        // While the in-window playlist dialog is up the host must cover the whole
        // display (the dialog draws its own scrim); otherwise it keeps the stage size.
        val stage = (if (stableWindow || transitioning || geometryTransitioning || popupVisible) mergedAnimWindow else resting)
            .pixelAligned(density)
        val bounds = if (stableWindow || captureOutside || toastShowing) geometry.display.pixelAligned(density) else stage
        val policy = IslandPowerPolicy.resolve(settings, device)
        val next = IslandScene(track, settings, policy, geometry, stage, bounds, targetExpanded, transitioning, route)
        scene = next
        val windows = manager ?: return
        var current = overlay
        if (current == null) {
            if (playlistOptionsSnapshot.isEmpty()) {
                main.launch(Dispatchers.IO) {
                    val preloaded = snapshotIslandPlaylistOptions(this@MusicIslandAccessibilityService, app.repository)
                    withContext(Dispatchers.Main) { playlistOptionsSnapshot = preloaded }
                }
            }
            current = MusicIslandWindow(
                this,
                onOutsideTap = ::onOutsideTap,
                onSwipeUp = { setExpanded(false) },
                onSystemBack = ::onSystemBack,
                onWindowDetached = ::onWindowDetached
            ) {
                val state = scene ?: return@MusicIslandWindow
                val dialogAppearance = remember(playlistOpen, overlayToastVisible) {
                    AppAppearanceSettings.load(getSharedPreferences("pocket_tune", Context.MODE_PRIVATE))
                }
                val toastFontFamily = remember(dialogAppearance.fontFamily) {
                    pocketToastFontFamily(dialogAppearance.fontFamily)
                }
                val dialogDark = when (dialogAppearance.themeMode) {
                    1 -> false
                    2 -> true
                    else -> (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
                }
                val overlayBackdrop = rememberLayerBackdrop(
                    onDraw = {
                        drawRect(if (dialogDark) Color(0xFF16161C) else Color(0xFFF3F4F8))
                        val windowBmp = dialogBackdropBitmap
                        val artBmp = dialogFallbackArtBitmap
                        val targetSize = IntSize(size.width.roundToInt().coerceAtLeast(1), size.height.roundToInt().coerceAtLeast(1))
                        if (windowBmp != null) {
                            drawImage(image = windowBmp, dstSize = targetSize)
                        } else if (artBmp != null) {
                            drawImage(image = artBmp, dstSize = targetSize, alpha = if (dialogDark) 0.58f else 0.36f)
                        }
                        drawContent()
                    }
                )
                val dialogScrimAlpha = remember { Animatable(0f) }
                LaunchedEffect(playlistOpen, dialogDark, state.power.dimming) {
                    val target = when {
                        !playlistOpen -> 0f
                        state.power.dimming -> if (dialogDark) 0.02f else 0f
                        dialogDark -> 0.14f
                        else -> 0.06f
                    }
                    dialogScrimAlpha.animateTo(target, tween(180))
                }
                val animatedGeo by rememberAnimatedIslandGeometry(state.geometry, state.settings) {
                    if (geometryTransitioning) {
                        geometryTransitioning = false
                        previousAnimationWindow = null
                        render()
                    }
                }
                val activeGeometry = animatedGeo.geometry
                val renderStage = remember(state.stage, state.bounds, activeGeometry.animationWindow) {
                    state.stage.unionWith(activeGeometry.animationWindow).clampWithin(state.bounds)
                }
                MaterialTheme(colorScheme = darkColorScheme()) {
                    Box(Modifier.fillMaxSize()) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .layerBackdrop(overlayBackdrop, captureEnabled = { playlistOpen })
                                .drawBehind {
                                    // Subscribe the backdrop capture node to async PixelCopy/cover updates.
                                    if (playlistOpen) {
                                        dialogBackdropBitmap
                                        dialogFallbackArtBitmap
                                    }
                                }
                        ) {
                            if (dialogScrimAlpha.value > 0f) {
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = dialogScrimAlpha.value))
                                )
                            }
                            MusicIslandCard(
                                modifier = Modifier.absoluteOffset((renderStage.x - state.bounds.x).dp, (renderStage.y - state.bounds.y).dp)
                                    .size(renderStage.width.dp, renderStage.height.dp),
                                track = state.track,
                                settings = state.settings,
                                power = state.power,
                                geometry = activeGeometry,
                                window = renderStage,
                                expanded = state.expanded,
                                animate = state.transitioning,
                                routeName = state.route,
                                onGesture = { gesture -> action(musicIslandGestureAction(settings, gesture, targetExpanded, state.track.idle)) },
                                onAction = ::action,
                                onSeek = ::seek,
                                onAddToPlaylist = ::showAddToPlaylistDialog,
                                onHitAreaChanged = { drawn ->
                                    if (scene?.geometry == state.geometry) overlay?.setTouchableArea(drawn)
                                },
                                onSettled = {
                                    if (transitioning && targetExpanded == state.expanded) {
                                        transitioning = false
                                        render()
                                    }
                                },
                                compactCornerOverride = animatedGeo.compactCorner,
                                expandedCornerOverride = animatedGeo.expandedCorner
                            )
                        }
                        // The add-to-playlist sheet lives in this same overlay. A second
                        // TYPE_ACCESSIBILITY_OVERLAY window was being pre-empted by the
                        // system's own chooser on some ROMs; drawing it here is reliable
                        // and gives the same frosted sheet the player shows.
                        val dialogSong = playlistSongId
                        if (playlistOpen) {
                            IslandAddToPlaylistDialog(
                                songId = dialogSong,
                                onDismiss = { closePlaylistDialog() },
                                onAdded = { count ->
                                    closePlaylistDialog()
                                    showToastMessage("已加入 $count 个歌单")
                                },
                                onEnsureSongId = {
                                    (currentTrack() ?: scene?.track?.takeIf { it.packageName == packageName })
                                        ?.let { ensureTrackSongInLibrary(it)?.first?.id }
                                },
                                initialOptions = playlistOptionsSnapshot,
                                backdrop = overlayBackdrop
                            )
                        }
                        Box(
                            Modifier
                                .fillMaxSize()
                                .navigationBarsPadding()
                                .padding(bottom = 110.dp),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            AnimatedVisibility(
                                visible = overlayToastVisible,
                                enter = fadeIn(tween(280, easing = FastOutSlowInEasing)),
                                exit = fadeOut(tween(320, easing = FastOutSlowInEasing))
                            ) {
                                overlayToastText?.takeIf { it.isNotBlank() }?.let { msg ->
                                    PocketToastCapsuleCard(message = msg, fontFamily = toastFontFamily)
                                }
                            }
                        }
                    }
                }
            }
            val startingRadius = minOf(resting.width, resting.height) / 2f
            current.configureTouch(bounds, captureOutside, targetExpanded)
            current.setTouchableArea(IslandHitArea(resting, startingRadius, startingRadius))
            if (current.attach(windows, windowParams(next))) {
                overlay = current
                current.setCaptureAll(popupVisible)
                current.setSwipeUpEnabled(!popupOpen)
                current.root.doOnAttach { current.applyTouchableRegion() }
                if (Build.VERSION.SDK_INT in 28..29) current.root.doOnAttach {
                    it.post {
                        if (overlay === current) {
                            lastGeometry = null
                            render()
                        }
                    }
                }
            } else current.close(windows)
        } else {
            if (current.update(windows, windowParams(next))) {
                current.setCaptureAll(popupVisible)
                current.setSwipeUpEnabled(!popupOpen)
                current.configureTouch(bounds, captureOutside, targetExpanded)
            } else removeOverlay()
        }
        MusicIslandMedia.needsSpectrum = overlay != null && track.speed > 0f &&
            settings[IslandToggle.REAL_SPECTRUM] && policy.visualizer &&
            !(policy.frozenCompact && !targetExpanded) &&
            settings[IslandToggle.SHOW_SPECTRUM] && settings.design != IslandDesign.MINIMAL
    }

    private fun geometry(landscape: Boolean): IslandGeometry? {
        val windows = manager ?: return null
        val density = resources.displayMetrics.density
        val detectedCamera = MusicIslandCameraDetector.detect(this, overlay?.root, null)
        if (detectedCamera != null && detectedCamera != settings.frontCamera) {
            main.launch { app.musicIslandStore.applyDetectedCamera(detectedCamera) }
        }
        val camera = detectedCamera ?: settings.frontCamera
        if (Build.VERSION.SDK_INT >= 30) {
            val metrics = windows.currentWindowMetrics
            val display = metrics.bounds
            val cutout = metrics.windowInsets.displayCutout?.boundingRectTop?.takeIf { !it.isEmpty }
            return IslandGeometry.resolve(
                settings,
                display.width() / density,
                display.height() / density,
                landscape,
                cutoutCenter = camera?.centerX ?: cutout?.exactCenterX()?.div(density),
                cutoutBottom = camera?.cutoutBottom ?: ((cutout?.bottom ?: 0) / density),
                cutoutWidth = camera?.width ?: ((cutout?.width() ?: 0) / density),
                cutoutTop = camera?.top ?: ((cutout?.top ?: 0) / density)
            )
        }
        @Suppress("DEPRECATION")
        val metrics = DisplayMetrics().also { windows.defaultDisplay.getRealMetrics(it) }
        val cutout = overlay?.root?.let(MusicIslandPlatform::frontCutout)
        return IslandGeometry.resolve(
            settings,
            metrics.widthPixels / density,
            metrics.heightPixels / density,
            landscape,
            cutoutCenter = camera?.centerX ?: cutout?.exactCenterX()?.div(density),
            cutoutBottom = camera?.cutoutBottom ?: ((cutout?.bottom ?: 0) / density),
            cutoutWidth = camera?.width ?: ((cutout?.width() ?: 0) / density),
            cutoutTop = camera?.top ?: ((cutout?.top ?: 0) / density)
        )
    }

    private fun windowParams(state: IslandScene): WindowManager.LayoutParams {
        val density = resources.displayMetrics.density
        val b = state.bounds
        return WindowManager.LayoutParams(
            (b.width * density).roundToInt().coerceAtLeast(1),
            (b.height * density).roundToInt().coerceAtLeast(1),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            // Only the open island/dialog is modal. Keep the compact island out of the
            // app's focus and Back chain; do not make the island an IME input target.
            flags = flags or if (state.expanded || playlistOpen) WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM
                else WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            gravity = Gravity.TOP or Gravity.LEFT
            x = (b.x * density).roundToInt()
            y = (b.y * density).roundToInt()
            val targetFps = state.power.fps
            val display = getSystemService(DisplayManager::class.java)?.getDisplay(Display.DEFAULT_DISPLAY)
            if (display != null && targetFps > 0) {
                preferredDisplayModeId = display.supportedModes.minByOrNull { abs(it.refreshRate - targetFps) }?.modeId ?: 0
                preferredRefreshRate = targetFps.toFloat()
            }
            setTitle(getString(com.pocket.tune.R.string.music_island_title))
            if (Build.VERSION.SDK_INT >= 30) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                fitInsetsTypes = 0
            } else if (Build.VERSION.SDK_INT >= 28) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            if ((state.expanded || state.transitioning) && state.power.dimming) {
                flags = flags or WindowManager.LayoutParams.FLAG_DIM_BEHIND
                dimAmount = settings[IslandNumber.DIMMING] / 100f
            }
        }
    }

    private fun removeOverlay() {
        MusicIslandMedia.needsSpectrum = false
        popupOpen = false
        overlayToastJob?.cancel()
        overlayToastJob = null
        overlayToastVisible = false
        overlayToastText = null
        closePlaylistDialog(restage = false)
        val current = overlay
        overlay = null
        scene = null
        current?.close(manager)
        targetExpanded = false
        transitioning = false
        geometryTransitioning = false
        lastAppliedGeometry = null
        previousAnimationWindow = null
    }

    private fun showToastMessage(message: String) {
        if (app.hasVisibleActivity) {
            PocketToast.makeText(this, message, PocketToast.LENGTH_SHORT).show()
            return
        }
        overlayToastJob?.cancel()
        overlayToastJob = main.launch {
            if (overlayToastVisible) {
                overlayToastVisible = false
                delay(220)
            }
            overlayToastText = message
            overlayToastVisible = true
            render()
            delay(2200)
            overlayToastVisible = false
            delay(360)
            overlayToastText = null
            render()
        }
    }

    private fun onSystemBack() {
        when {
            playlistOpen -> closePlaylistDialog()
            targetExpanded -> setExpanded(false)
        }
    }

    private fun onWindowDetached(window: MusicIslandWindow) {
        // An OEM may drop the surface without unbinding the authorized service.
        // Retry only after a real detach, once for that window; never change system grants.
        main.launch {
            // View clears its attachment after onDetachedFromWindow returns.
            delay(100L)
            val now = SystemClock.elapsedRealtime()
            if (overlay === window && !window.root.isAttachedToWindow &&
                now - lastDetachedWindowRecoveryMs >= 5_000L &&
                MusicIslandPlatform.isGranted(this@MusicIslandAccessibilityService, IslandPermission.ACCESSIBILITY)) {
                lastDetachedWindowRecoveryMs = now
                removeOverlay()
                lastGeometry = null
                render()
            }
        }
    }

    private fun onOutsideTap() {
        if (targetExpanded) setExpanded(false)
    }

    private fun setExpanded(wantExpanded: Boolean) {
        if (targetExpanded == wantExpanded) return
        if (wantExpanded && musicIslandLandscapeLayout(settings,
                resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) &&
            settings[IslandToggle.DISABLE_EXPAND_LANDSCAPE]) return
        targetExpanded = wantExpanded
        transitioning = true
        if (!wantExpanded) {
            popupOpen = false
            closePlaylistDialog(restage = false)
        }
        render()
    }

    private fun currentTrack(): IslandTrack? {
        val songId = app.musicPlayer.state.value.islandSongId ?: return null
        return scene?.track?.takeIf { it.songId == songId }
    }

    private fun action(action: IslandAction) {
        val track = currentTrack() ?: return
        if (action == IslandAction.NONE) return
        when (action) {
            IslandAction.EXPANSION -> setExpanded(!targetExpanded)
            IslandAction.EXPAND -> setExpanded(true)
            IslandAction.COLLAPSE -> setExpanded(false)
            IslandAction.PLAY_PAUSE -> app.musicPlayer.togglePlayPause()
            IslandAction.NEXT -> app.musicPlayer.next()
            IslandAction.PREVIOUS -> app.musicPlayer.previousTrack()
            IslandAction.OPEN_PLAYER -> openPlayer()
            IslandAction.VOLUME_DOWN, IslandAction.VOLUME_UP -> runCatching {
                audioManager?.adjustStreamVolume(AudioManager.STREAM_MUSIC,
                    if (action == IslandAction.VOLUME_UP) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER, 0)
            }
            IslandAction.NOTIFICATIONS -> performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
            IslandAction.FAVORITE -> toggleFavorite(track)
            // A music-only island has no notification card to dismiss.
            IslandAction.DISMISS_NOTIFICATION -> Unit
            IslandAction.NONE -> Unit
        }
    }

    private suspend fun ensureTrackSongInLibrary(track: IslandTrack): Pair<Song, MusicPlatform?>? =
        ensureIslandTrackSongInLibrary(this, app, track)

    private fun toggleFavorite(track: IslandTrack) =
        toggleIslandTrackFavorite(this, app, main, track)

    private fun seek(position: Long) {
        if (currentTrack() != null) {
            app.musicPlayer.seekTo(position)
        }
    }

    private fun captureDialogBackdrop(track: IslandTrack) {
        val artPath = track.path ?: app.musicPlayer.state.value.artworkPath
        dialogFallbackArtBitmap = artPath?.let { BackdropBlurCache.get(it) } ?: track.bitmap?.asImageBitmap()
        if (dialogFallbackArtBitmap == null && !artPath.isNullOrBlank()) {
            main.launch {
                val loaded = runCatching { BackdropBlurCache.loadBlurred(this@MusicIslandAccessibilityService, artPath) }.getOrNull()
                if (playlistOpen && dialogFallbackArtBitmap == null) {
                    dialogFallbackArtBitmap = loaded
                }
            }
        }
        if (Build.VERSION.SDK_INT >= 26) {
            val window = app.currentVisibleActivity()?.window
            val decor = window?.decorView
            if (window != null && decor != null && decor.isAttachedToWindow && decor.width > 0 && decor.height > 0) {
                val w = (decor.width / 2).coerceAtLeast(1)
                val h = (decor.height / 2).coerceAtLeast(1)
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                runCatching {
                    PixelCopy.request(window, bmp, { result ->
                        if (result == PixelCopy.SUCCESS && playlistOpen) {
                            dialogBackdropBitmap = bmp.asImageBitmap()
                        } else {
                            bmp.recycle()
                        }
                    }, Handler(Looper.getMainLooper()))
                }.onFailure { bmp.recycle() }
            }
        }
    }

    private fun showAddToPlaylistDialog() {
        if (playlistOpen) return
        val track = currentTrack() ?: scene?.track?.takeIf { it.packageName == packageName } ?: return
        playlistOptionsSnapshot = snapshotIslandPlaylistOptions(this, app.repository)
        captureDialogBackdrop(track)
        val direct = (track.songId ?: app.musicPlayer.state.value.songId)?.takeIf { it > 0 }
        openPlaylistDialog(direct)
        if (direct != null) return
        main.launch {
            val resolved = withContext(Dispatchers.IO) {
                runCatching { ensureTrackSongInLibrary(track)?.first }.getOrNull()
            }
            if (playlistOpen && resolved != null) {
                playlistSongId = resolved.id
            }
        }
    }

    private fun openPlaylistDialog(songId: Long?) {
        if (playlistOpen) return
        playlistSongId = songId
        playlistOpen = true
        popupOpen = true
        overlay?.setCaptureAll(true)
        overlay?.setSwipeUpEnabled(false)
        // The dialog is composed inside the island window; make sure the host is
        // display-sized (and the scene carries the new bounds) before it shows.
        render()
    }

    private fun closePlaylistDialog(restage: Boolean = true) {
        if (!playlistOpen && !popupOpen) return
        playlistOpen = false
        overlay?.setCaptureAll(false)
        playlistSongId = null
        popupOpen = false
        dialogBackdropBitmap = null
        dialogFallbackArtBitmap = null
        overlay?.setSwipeUpEnabled(true)
        if (restage) render()
    }

    private fun openPlayer() {
        val intent = Intent(this, MainActivity::class.java)
        if (runCatching {
            startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        }.isSuccess) setExpanded(false)
    }
}

private data class IslandScene(
    val track: IslandTrack,
    val settings: MusicIslandSettings,
    val power: IslandPowerPolicy,
    val geometry: IslandGeometry,
    val stage: IslandBounds,
    val bounds: IslandBounds,
    val expanded: Boolean,
    val transitioning: Boolean,
    val route: String?
)

internal class MusicIslandWindow(
    context: Context,
    onOutsideTap: () -> Unit,
    onSwipeUp: () -> Unit = {},
    private val onSystemBack: () -> Unit,
    private val onWindowDetached: (MusicIslandWindow) -> Unit,
    content: @androidx.compose.runtime.Composable () -> Unit
) : SavedStateRegistryOwner, LifecycleOwner {
    private val registry = LifecycleRegistry(this)
    private val state = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = state.savedStateRegistry

    private var window: IslandBounds? = null
    private var touchArea: IslandHitArea? = null
    private var appliedRegion: Region? = null
    private var captureOutside = false
    /** Full-surface hit region while an in-window dialog owns every gesture. */
    private var captureAll = false
    private var expanded = false
    private var touchStartedOutside = false
    private var touchStartedInside = false
    private var consumeAfterSwipe = false
    private var swipeUpEnabled = true
    private var moved = false
    private var downX = 0f
    private var downY = 0f
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var acceptsBack = false
    private var trackingBackKey = false
    private var clearBackRegistration: (() -> Unit)? = null
    /** A scrollable island popup (the playlist picker) owns vertical drags. */
    fun setSwipeUpEnabled(enabled: Boolean) {
        swipeUpEnabled = enabled
    }

    fun setCaptureAll(enabled: Boolean) {
        if (captureAll == enabled) return
        captureAll = enabled
        appliedRegion = null
        applyTouchableRegion()
    }
    val root = object : FrameLayout(context) {
        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            synchronizeBack()
        }

        override fun onDetachedFromWindow() {
            clearBackCallback()
            super.onDetachedFromWindow()
            onWindowDetached(this@MusicIslandWindow)
        }

        override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
            super.onWindowFocusChanged(hasWindowFocus)
            if (hasWindowFocus) synchronizeBack() else trackingBackKey = false
        }

        // Covers button Back on pre-33 and legacy dispatch on vendor builds.
        override fun dispatchKeyEvent(event: KeyEvent): Boolean {
            if (!acceptsBack || event.keyCode != KeyEvent.KEYCODE_BACK) return super.dispatchKeyEvent(event)
            return when (event.action) {
                KeyEvent.ACTION_DOWN -> {
                    if (event.repeatCount == 0) trackingBackKey = true
                    true
                }
                KeyEvent.ACTION_UP -> {
                    val shouldDismiss = trackingBackKey && !event.isCanceled
                    trackingBackKey = false
                    if (shouldDismiss) onSystemBack()
                    true
                }
                else -> super.dispatchKeyEvent(event)
            }
        }

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            appliedRegion = null
            applyTouchableRegion()
        }

        override fun dispatchTouchEvent(event: MotionEvent): Boolean {
            // The playlist sheet covers the window with its own scrim; let Compose
            // resolve every gesture while it is up (no outside-tap dismissal races).
            if (captureAll) return super.dispatchTouchEvent(event)
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    consumeAfterSwipe = false
                    moved = false
                    downX = event.x
                    downY = event.y
                    val host = window
                    val density = resources.displayMetrics.density
                    touchStartedInside = host != null &&
                        touchArea?.contains(event.x / density + host.x, event.y / density + host.y) == true
                    touchStartedOutside = !touchStartedInside && captureOutside
                    if (!touchStartedInside) return touchStartedOutside
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = abs(event.x - downX)
                    val up = downY - event.y
                    if (dx > touchSlop || abs(up) > touchSlop) moved = true
                    val swipeDistance = maxOf(touchSlop * 2f, 16f * resources.displayMetrics.density)
                    if (touchStartedInside && expanded && swipeUpEnabled && up >= swipeDistance && up > dx * 1.25f) {
                        val cancel = MotionEvent.obtain(event).apply { action = MotionEvent.ACTION_CANCEL }
                        try { super.dispatchTouchEvent(cancel) } finally { cancel.recycle() }
                        touchStartedInside = false
                        consumeAfterSwipe = true
                        onSwipeUp()
                    }
                }
                MotionEvent.ACTION_POINTER_DOWN -> {
                    moved = true
                    touchStartedInside = false
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (touchStartedOutside || consumeAfterSwipe) {
                        val dismiss = touchStartedOutside && !moved && captureOutside &&
                            event.actionMasked == MotionEvent.ACTION_UP
                        touchStartedOutside = false
                        consumeAfterSwipe = false
                        if (dismiss) onOutsideTap()
                        return true
                    }
                }
            }
            if (touchStartedOutside || consumeAfterSwipe) return true
            val handled = super.dispatchTouchEvent(event)
            val startedInside = touchStartedInside
            if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL) {
                touchStartedInside = false
            }
            return handled || startedInside
        }
    }
    private val compose = ComposeView(context)
    private var applied: WindowManager.LayoutParams? = null

    init {
        state.performAttach()
        state.performRestore(null)
        registry.currentState = Lifecycle.State.RESUMED
        root.setViewTreeLifecycleOwner(this)
        root.setViewTreeSavedStateRegistryOwner(this)
        root.addView(compose, FrameLayout.LayoutParams(-1, -1))
        compose.setContent(content)
    }

    private fun clearBackCallback() {
        trackingBackKey = false
        clearBackRegistration?.invoke()
        clearBackRegistration = null
    }

    private fun synchronizeBack() {
        if (!acceptsBack) {
            clearBackCallback()
        } else if (Build.VERSION.SDK_INT >= 33 && clearBackRegistration == null) {
            clearBackRegistration = registerBackCallback()
        }
    }

    @RequiresApi(33)
    private fun registerBackCallback(): (() -> Unit)? {
        val dispatcher = root.findOnBackInvokedDispatcher() ?: return null
        val callback = OnBackInvokedCallback { if (acceptsBack) onSystemBack() }
        dispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, callback)
        return { dispatcher.unregisterOnBackInvokedCallback(callback) }
    }

    private fun updateBackFocus(params: WindowManager.LayoutParams) {
        val focusable = (params.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE) == 0
        if (acceptsBack == focusable) return
        acceptsBack = focusable
        synchronizeBack()
    }

    fun attach(manager: WindowManager, params: WindowManager.LayoutParams): Boolean = runCatching {
        updateBackFocus(params)
        manager.addView(root, params)
        applied = params
    }.onFailure { Log.w("MusicIsland", "Could not add music overlay", it) }.isSuccess

    fun update(manager: WindowManager, params: WindowManager.LayoutParams): Boolean {
        val old = applied ?: return false
        if (old.width == params.width && old.height == params.height && old.x == params.x && old.y == params.y &&
            old.flags == params.flags && old.dimAmount == params.dimAmount &&
            old.preferredDisplayModeId == params.preferredDisplayModeId &&
            old.preferredRefreshRate == params.preferredRefreshRate) return true
        return runCatching {
            manager.updateViewLayout(root, params)
            applied = params
            updateBackFocus(params)
        }.onFailure { Log.w("MusicIsland", "Could not update music overlay", it) }.isSuccess
    }

    fun configureTouch(window: IslandBounds, captureOutside: Boolean, expanded: Boolean = captureOutside) {
        if (this.window != window) appliedRegion = null
        this.window = window
        this.captureOutside = captureOutside
        this.expanded = expanded
        applyTouchableRegion()
    }

    fun setTouchableArea(area: IslandHitArea) {
        touchArea = area
        if (!captureOutside && !captureAll) applyTouchableRegion()
    }

    fun applyTouchableRegion() {
        if (Build.VERSION.SDK_INT < 33) return
        val host = window ?: return
        val surface = root.rootSurfaceControl ?: return
        val density = root.resources.displayMetrics.density
        val region = if (captureOutside || captureAll) {
            // An explicit full region replaces the capsule's insets on the same Android window.
            Region(0, 0, (host.width * density).roundToInt(), (host.height * density).roundToInt())
        } else {
            val area = touchArea ?: return
            val b = area.bounds
            val local = RectF((b.x - host.x) * density, (b.y - host.y) * density,
                (b.right - host.x) * density, (b.bottom - host.y) * density)
            val upper = area.upperRadius * density
            val lower = area.lowerRadius * density
            val path = Path().apply {
                addRoundRect(local, floatArrayOf(upper, upper, upper, upper, lower, lower, lower, lower), Path.Direction.CW)
            }
            val clip = Rect().also(local::roundOut)
            Region().apply { setPath(path, Region(clip)) }
        }
        if (region == appliedRegion) return
        runCatching { surface.setTouchableRegion(region) }.onSuccess { appliedRegion = region }
    }

    fun close(manager: WindowManager? = null) {
        acceptsBack = false
        clearBackCallback()
        if (root.isAttachedToWindow || applied != null) runCatching { manager?.removeViewImmediate(root) }
        applied = null
        compose.disposeComposition()
        registry.currentState = Lifecycle.State.DESTROYED
    }
}
