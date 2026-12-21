package com.pocket.tune

import android.app.Application
import android.app.Activity
import android.os.Bundle
import com.pocket.tune.data.AppIconManager
import com.pocket.tune.data.db.MusicDatabase
import com.pocket.tune.data.repo.AppAppearanceSettings
import com.pocket.tune.data.repo.FileStore
import com.pocket.tune.data.repo.MusicRepository
import com.pocket.tune.data.repo.QueueStore
import com.pocket.tune.data.repo.SettingsStore
import com.pocket.tune.extract.LinkImporter
import com.pocket.tune.auth.AuthManager
import com.pocket.tune.auth.MusicAccount
import com.pocket.tune.auth.MusicAccountKey
import com.pocket.tune.auth.MusicPlatform
import com.pocket.tune.auth.isQqScanInProgress
import com.pocket.tune.ui.home.QQForYouState
import com.pocket.tune.ui.home.createRadioPreviews
import com.pocket.tune.ui.home.forgetRadioPreview
import com.pocket.tune.ui.home.sameHomeLogin
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.combine
import com.pocket.tune.player.MusicPlayer
import java.util.concurrent.ConcurrentHashMap
import com.pocket.tune.island.IslandToggle
import com.pocket.tune.island.MusicIslandKeepAliveService
import com.pocket.tune.island.MusicIslandStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Application-scoped music state shared by the player screen and Media3 service. */
class PocketTuneApp : Application() {
    // Audio remains in the service when every activity is stopped. UI-only work can
    // use this flag without changing the playback queue or the service lifecycle.
    @Volatile var hasVisibleActivity: Boolean = false
        private set
    @Volatile private var visibleActivityRef: java.lang.ref.WeakReference<Activity>? = null
    private var startedActivityCount = 0
    private val foreground = MutableStateFlow(false)

    fun currentVisibleActivity(): Activity? =
        visibleActivityRef?.get()?.takeIf { !it.isFinishing && !it.isDestroyed }
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val database: MusicDatabase by lazy { MusicDatabase.build(this) }
    val repository: MusicRepository by lazy { MusicRepository(this, database, FileStore(this)) }
    val queueStore: QueueStore by lazy { QueueStore(this) }
    val settingsStore: SettingsStore by lazy { SettingsStore(this) }
    internal val musicIslandStore by lazy { MusicIslandStore(this) }
    val musicPlayer: MusicPlayer by lazy {
        MusicPlayer(this, appScope, queueStore, settingsStore)
    }
    /** 链接导入（本机解析抖音/快手/B站/YouTube 等，落地到「全部音乐」）。 */
    val linkImporter: LinkImporter by lazy {
        LinkImporter(repository, appScope, this)
    }
    /** 音乐平台账号扫码登录中控管理器（酷狗/QQ音乐/网易云）。 */
    val authManager: AuthManager by lazy {
        AuthManager(this, appScope)
    }
    /** 云端音乐平台（酷狗/QQ音乐/网易云）歌单、日推、榜单同步仓 */
    val cloudSyncRepository: com.pocket.tune.auth.CloudSyncRepository by lazy {
        com.pocket.tune.auth.CloudSyncRepository(this, database, repository)
    }

    private val qqForYouStates = ConcurrentHashMap<MusicAccountKey, QQForYouState>()

    fun getOrCreateQQForYouState(account: MusicAccount): QQForYouState =
        qqForYouStates.getOrPut(account.key) {
            QQForYouState(this, appScope, account)
        }

    // ── 开屏预热「为你推荐」整页 ────────────────────────────────────────────────
    // 上半区 5 张大卡由 QQForYouState 预热；下半区「方形歌单轨 + 三行歌曲轨 + 专属乐流瀑布流」
    // 属于 CloudHomeState 的推荐 feed。以前它要等首页组合起来才发起请求，于是进页面先空一片、
    // 约 1 秒后才自己刷新一下（用户 2026-12-10 反馈）。这里在开屏期就把实例建好并开拉，
    // 首页首帧直接接管同一实例，数据已就位。
    private val warmCloudHomes = ConcurrentHashMap<MusicAccountKey, com.pocket.tune.ui.home.CloudHomeState>()
    private val homeWarmScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    internal val radioPreviews by lazy { createRadioPreviews(homeWarmScope) }

    private fun warmUpCloudHomeOnLaunch(includeKugou: Boolean = false) {
        val accounts = authManager.loggedInAccounts.value
        val active = authManager.activeAccountKey.value?.let { accounts[it] }
            ?: accounts.values.minByOrNull { it.loginTimeMs }
            ?: return
        // Only a foreground launch should start Kugou discovery, never a service-only restart.
        if (active.platform != MusicPlatform.QQ_MUSIC &&
            !(includeKugou && active.platform == MusicPlatform.KUGOU)) return
        val existing = warmCloudHomes[active.key]
        if (existing?.skipAutoRefreshOnce == true && existing.account.sameHomeLogin(active)) return
        val state = com.pocket.tune.ui.home.CloudHomeState(this, homeWarmScope, active, accounts)
        state.skipAutoRefreshOnce = true
        state.qqRecommendLaunchSettled = false
        warmCloudHomes[active.key] = state
        homeWarmScope.launch {
            try {
                state.refreshRecommendations(refreshLibrary = false, launchWarmUp = true)
            } catch (_: Throwable) {
                androidx.compose.runtime.snapshots.Snapshot.withMutableSnapshot {
                    state.qqRecommendLaunchSettled = true
                }
            }
        }
    }

    /** 首页接管预热实例（取走即从预热表移除，不会长期留着第二份）。 */
    fun takeWarmCloudHome(account: MusicAccount): com.pocket.tune.ui.home.CloudHomeState? =
        warmCloudHomes.remove(account.key)?.takeIf { it.account.sameHomeLogin(account) }

    /**
     * Launch only, on Main: connect the normal asynchronous controller, never prepare/play
     * an item. Snapshot the warm instances BEFORE MainHome removes the cloud state from
     * the hand-off map. Cancelling this observer must not cancel any real feed or artwork.
     */
    internal suspend fun awaitLaunchHome() = coroutineScope {
        val player = musicPlayer
        launch { player.state.first { it.isPlaybackSessionConnected } }
        warmUpCloudHomeOnLaunch(includeKugou = true)
        val accounts = authManager.loggedInAccounts.value
        val active = authManager.activeAccountKey.value?.let { accounts[it] }
            ?: accounts.values.minByOrNull { it.loginTimeMs }
            ?: return@coroutineScope
        val feed = warmCloudHomes[active.key]
        when (active.platform) {
            MusicPlatform.QQ_MUSIC -> {
                val hero = getOrCreateQQForYouState(active)
                hero.ensureInitialWarmLoaded()
                snapshotFlow {
                    hero.isLaunchHeroReady() && feed?.qqRecommendLaunchSettled != false
                }.first { it }
            }
            MusicPlatform.KUGOU -> {
                // A swiped-away task can be recreated while Media3 still owns this process.
                // Reuse an in-flight red-heart request, without replacing its playback queue.
                radioPreviews.beginVisit(active)
                launch { radioPreviews.awaitLaunchArtwork() }
                // First populated rail, not the whole collection of secondary requests.
                if (feed != null) {
                    snapshotFlow { feed.hasDiscoveryContent || feed.discoverSettled }.first { it }
                }
            }
            else -> Unit
        }
        Unit
    }

    fun activeWarmQQAccount(): MusicAccount? {
        val accounts = authManager.loggedInAccounts.value
        val active = authManager.activeAccountKey.value?.let { accounts[it] }
            ?: accounts.values.minByOrNull { it.loginTimeMs }
        return active?.takeIf { it.platform == MusicPlatform.QQ_MUSIC }
    }

    fun warmUpQQHeroOnLaunch() {
        // A linked but inactive QQ account must not compete with the visible Kugou radio.
        // On a later switch rememberQQForYouState starts the same idempotent load.
        val qqAccount = activeWarmQQAccount() ?: return
        getOrCreateQQForYouState(qqAccount).ensureInitialWarmLoaded()
    }

    override fun onCreate() {
        super.onCreate()
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityStarted(activity: Activity) {
                startedActivityCount++
                hasVisibleActivity = true
                foreground.value = true
                visibleActivityRef = java.lang.ref.WeakReference(activity)
            }
            override fun onActivityStopped(activity: Activity) {
                startedActivityCount = (startedActivityCount - 1).coerceAtLeast(0)
                hasVisibleActivity = startedActivityCount > 0
                foreground.value = hasVisibleActivity
                if (visibleActivityRef?.get() === activity && !hasVisibleActivity) {
                    visibleActivityRef = null
                }
            }
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
            override fun onActivityResumed(activity: Activity) {
                visibleActivityRef = java.lang.ref.WeakReference(activity)
                com.pocket.tune.island.MusicIslandPlatform.onAppVisible()
                musicIslandStore.syncWithPermissions(
                    this@PocketTuneApp,
                    com.pocket.tune.island.MusicIslandPlatform.accessibilityConnected.value
                )
                if (musicIslandStore.state.value[IslandToggle.ENABLED]) {
                    MusicIslandKeepAliveService.start(this@PocketTuneApp)
                }
            }
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
        // 闪退现场：写 files/last_crash.txt，下次启动由首页弹卡片显示（见 CrashReport.kt）。
        installCrashLogger(this)
        // 桌面启动图标主题同步（照搬 Halcyon 的 activity-alias 方案）：启动即把
        // 设置的图标主题落到 alias 上，保证重启后桌面图标仍是用户选中的那个。
        runCatching {
            val prefs = getSharedPreferences("pocket_tune", MODE_PRIVATE)
            AppIconManager.apply(this, AppAppearanceSettings.load(prefs).appIconStyle)
        }
        // 安全网：上一次进程在「视频播放器样式」里被系统杀掉（正常离开会清掉这个标记），
        // 说明这套样式在这台机器上跑不起来 —— 自动退回经典播放页，
        // 免得用户被锁死在"一进播放页就闪退、想换样式也进不去"的死循环里。
        val uiPrefs = getSharedPreferences("pocket_tune_state", MODE_PRIVATE)
        val pendingVideoRecovery = uiPrefs.getBoolean("video_style_pending", false)
        val pendingPortraitRecovery = uiPrefs.getBoolean("halcyon_styles_pending", false)
        val pendingCoverFlowRecovery = uiPrefs.getBoolean("cover_flow_style_pending", false)
        if (pendingVideoRecovery || pendingPortraitRecovery || pendingCoverFlowRecovery) {
            uiPrefs.edit().putBoolean("video_style_pending", false)
                .putBoolean("halcyon_styles_pending", false)
                .putBoolean("cover_flow_style_pending", false).apply()
            val affectedStyles = buildSet {
                if (pendingVideoRecovery) { add(1); add(6) }
                if (pendingPortraitRecovery) { add(9); add(10); add(11) }
                if (pendingCoverFlowRecovery) { add(5) }
            }
            appScope.launch { settingsStore.resetPlayerStyleIfMatches(affectedStyles) }
        }
        // 用户 2026-10-31：最后一个账号退出登录 → 清空播放队列（暂停 + 清条目），
        // 首页毛玻璃卡/封面轨自动回落默认封面空态，重启后也不会再冒出歌来。
        com.pocket.tune.auth.KugouRelayClient.init(this)
        authManager.onAllAccountsLoggedOut = {
            musicPlayer.fadeOutAndClearQueue { authManager.loggedInAccounts.value.isEmpty() }
        }
        authManager.onAccountLoggedOut = { key, remaining ->
            homeWarmScope.launch {
                warmCloudHomes.remove(key)
                forgetRadioPreview(key)
            }
            appScope.launch {
                runCatching {
                    com.pocket.tune.data.repo.LogoutPlaylistKeeper.onLogout(this@PocketTuneApp, repository, key, remaining)
                }
            }
        }
        // Start during the splash and directly on account switches. Do not block splash dismissal,
        // instantiate a second CloudHomeState, or touch the real Media3 queue.
        homeWarmScope.launch {
            combine(authManager.loggedInAccounts, authManager.activeAccountKey) { accounts, active ->
                (active?.let { accounts[it] } ?: accounts.values.minByOrNull { it.loginTimeMs })
                    ?.takeIf { it.platform == MusicPlatform.KUGOU }
            }.distinctUntilChanged { old, new ->
                if (old == null) new == null else old.sameHomeLogin(new)
            }.collect { session ->
                radioPreviews.beginVisit(session)
            }
        }
        // 闪屏有 1.4 秒，这段时间把默认歌单建好、并把歌单表的第一份数据预热进仓库快照，
        // 首页首帧就能直接画出「全部音乐」，不用等 Room 的第一份数据（用户 2026-10-23）。
        appScope.launch {
            com.hakim.liquify.warmUpLiquifyShaders()
        }
        appScope.launch {
            runCatching {
                repository.ensureDefaultPlaylist()
                repository.observeAllPlaylists().first()
                com.pocket.tune.island.snapshotIslandPlaylistOptions(this@PocketTuneApp, repository)
            }
        }
        // 开屏期间同步预热 QQ 首页大卡（猜你喜欢 / 每日30首 / 百万收藏 / 歌手漫游 / 新歌推荐）与首屏视觉封面，
        // 避免切进首页后第一帧还在等接口加载。
        appScope.launch(Dispatchers.Main.immediate) {
            runCatching { warmUpQQHeroOnLaunch() }
        }
        // 同一条开屏窗口里把下半区整页（方形歌单轨 / 三行歌曲轨 / 专属乐流）也拉起来，
        // 进首页时这两块不再是"先空着再自己刷一下"。
        appScope.launch(Dispatchers.Main.immediate) {
            runCatching { warmUpCloudHomeOnLaunch() }
        }
        // MediaMetadataRetriever scans the library and updates Room. A hard-coded 2.5 s
        // delay put this directly on top of the first play/scroll. Run at most once to
        // completion, only while hidden; collectLatest cancels the scan on return.
        appScope.launch {
            var repaired = false
            val qqScan = authManager.authStatus.map { it.isQqScanInProgress() }.distinctUntilChanged()
            // Defer a memory-heavy artwork pass while the user is in the QQ scanner.
            combine(foreground, qqScan) { visible, scanning -> visible || scanning }
                .dropWhile { !it }.collectLatest { blocked ->
                if (!blocked && !repaired) {
                    delay(1000L) // Ignore activity transitions and quick task switches.
                    repository.healMissingArtworks()
                    ensureActive()
                    repaired = true
                }
            }
        }
        appScope.launch(Dispatchers.Main.immediate) {
            repository.liveQueueAppends.collect { musicPlayer.appendToQueue(it) }
        }
        appScope.launch(Dispatchers.Main.immediate) {
            musicIslandStore.state
                .map { it[IslandToggle.ENABLED] }
                .distinctUntilChanged()
                .collect { enabled ->
                    if (enabled) MusicIslandKeepAliveService.start(this@PocketTuneApp)
                    else MusicIslandKeepAliveService.stop(this@PocketTuneApp)
                }
        }
        // 歌曲被彻底删除 → 立刻从实时队列里剔除（否则已打开的文件句柄还能继续出声）。
        appScope.launch(Dispatchers.Main.immediate) {
            repository.liveQueueRemovals.collect { musicPlayer.removeFromQueue(it) }
        }
    }
}
