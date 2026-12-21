package com.pocket.tune.auth

import android.content.Context
import com.pocket.tune.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * 音乐账号授权与扫码登录中控调度器
 *
 * 负责统一管理酷狗、QQ 音乐、网易云音乐等平台的扫码全流程状态，提供给 UI 层响应式流（StateFlow）
 */
class AuthManager(
    context: Context,
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.Main)
) {
    private val appContext = context.applicationContext
    private val storage = AccountStorage(context.applicationContext)
    private val kugouService = KugouAuthService()
    private val qqMusicService = QQMusicAuthService()
    private val neteaseService = NeteaseAuthService()
    private val qishuiService = QishuiAuthService()

    private val _authStatus = MutableStateFlow<AuthStatus>(AuthStatus.Idle)
    val authStatus: StateFlow<AuthStatus> = _authStatus.asStateFlow()

    private val _loggedInAccounts = MutableStateFlow<Map<MusicAccountKey, MusicAccount>>(storage.getAllAccounts())
    val loggedInAccounts: StateFlow<Map<MusicAccountKey, MusicAccount>> = _loggedInAccounts.asStateFlow()

    private val _activeAccountKey = MutableStateFlow<MusicAccountKey?>(resolveInitialActiveAccountKey(_loggedInAccounts.value))
    val activeAccountKey: StateFlow<MusicAccountKey?> = _activeAccountKey.asStateFlow()

    fun setActiveAccount(key: MusicAccountKey) {
        if (key !in _loggedInAccounts.value) return
        _activeAccountKey.value = key
        heroPrefs().edit()
            .putString("active_home_account_key", serializeAccountKey(key))
            .apply()
    }

    private var pollJob: Job? = null
    /**
     * 用户 2026-10-31：酷狗拆了「酷狗音乐 / 酷狗音乐概念版」两个 UI 入口，账号是同一个
     * （同步的），但要把用户选的入口口味记进账号 extra，首页「我的歌单」标题下的连接
     * 图标才知道画哪枚 App 图标。
     */
    private var pendingKugouFlavor: String? = null

    /**
     * 发起指定平台的扫码登录流程
     */
    fun startLogin(
        platform: MusicPlatform,
        kugouAppFlavor: String? = null,
        qqChannel: QQMusicAuthService.LoginChannel = QQMusicAuthService.LoginChannel.QQ
    ) {
        cancelLogin()
        pendingKugouFlavor = kugouAppFlavor
        _authStatus.value = AuthStatus.GeneratingQr(platform)
        if (platform == MusicPlatform.QQ_MUSIC) QqScanForegroundService.start(appContext)

        pollJob = scope.launch(Dispatchers.Main.immediate) {
            when (platform) {
                MusicPlatform.KUGOU -> executeKugouLogin()
                MusicPlatform.QQ_MUSIC -> executeQQMusicLogin(qqChannel)
                MusicPlatform.NETEASE -> executeNeteaseLogin()
                MusicPlatform.QISHUI -> executeQishuiLogin()
                MusicPlatform.DOUYIN, MusicPlatform.KUAISHOU -> {
                    _authStatus.value = AuthStatus.Failed(platform, "请通过官网扫码登录并读取收藏")
                }
            }
        }
    }

    // ===== 用户 2026-10-31：手机号验证码登录（酷狗 SMS / 网易云验证码） =====

    /** 酷狗设备三元组：首次生成后落 prefs，之后保持稳定（协议侧会话一致性）。 */
    private fun kgDevice(): KugouAuthService.KgDevice {
        val prefs = appContext.getSharedPreferences("pocket_tune_kg_device", Context.MODE_PRIVATE)
        fun ensure(key: String, make: () -> String): String = prefs.getString(key, null) ?: make().also { prefs.edit().putString(key, it).apply() }
        return KugouAuthService.KgDevice(
            guid = ensure("guid") { java.util.UUID.randomUUID().toString().replace("-", "") },
            mac = ensure("mac") { java.util.UUID.randomUUID().toString().replace("-", "") },
            dev = ensure("dev") { "PT" + java.util.UUID.randomUUID().toString().replace("-", "").take(14) }
        )
    }

    fun requestKugouSms(mobile: String, onResult: (Result<Unit>) -> Unit) {
        scope.launch(Dispatchers.IO) {
            val result = kugouService.sendSmsCode(mobile, kgDevice())
            scope.launch(Dispatchers.Main) { onResult(result) }
        }
    }

    fun loginKugouBySms(mobile: String, code: String, kugouAppFlavor: String?) {
        cancelLogin()
        pendingKugouFlavor = kugouAppFlavor
        _authStatus.value = AuthStatus.GeneratingQr(MusicPlatform.KUGOU)
        pollJob = scope.launch(Dispatchers.Main.immediate) {
            kugouService.loginBySmsCode(mobile, code, kgDevice())
                .onSuccess(::handleLoginSuccess)
                .onFailure { error ->
                    _authStatus.value = AuthStatus.Failed(MusicPlatform.KUGOU, error.message ?: "登录失败")
                }
        }
    }

    fun requestNeteaseCaptcha(mobile: String, onResult: (Result<Unit>) -> Unit) {
        scope.launch(Dispatchers.IO) {
            val result = neteaseService.sendCaptcha(mobile)
            scope.launch(Dispatchers.Main) { onResult(result) }
        }
    }

    fun loginNeteaseByCaptcha(mobile: String, captcha: String) {
        cancelLogin()
        _authStatus.value = AuthStatus.GeneratingQr(MusicPlatform.NETEASE)
        pollJob = scope.launch(Dispatchers.Main.immediate) {
            neteaseService.loginByCaptcha(mobile, captcha)
                .onSuccess(::handleLoginSuccess)
                .onFailure { error ->
                    _authStatus.value = AuthStatus.Failed(MusicPlatform.NETEASE, error.message ?: "登录失败")
                }
        }
    }

    /**
     * 取消当前的登录轮询并重置状态
     */
    fun cancelLogin() {
        pollJob?.cancel()
        pollJob = null
        pendingKugouFlavor = null
        _authStatus.value = AuthStatus.Idle
    }

    /**
     * 退出指定平台的登录并清除持久化凭证
     */
    fun logout(key: MusicAccountKey) {
        if (key !in _loggedInAccounts.value) return
        storage.removeAccount(key)
        val platform = key.platform
        if (platform == MusicPlatform.KUGOU) KugouRelayClient.clearSession(key)
        if (platform.isShortVideo) {
            runCatching {
                val domain = if (platform == MusicPlatform.DOUYIN) "douyin.com" else "kuaishou.com"
                val cm = android.webkit.CookieManager.getInstance()
                val cookieStr = cm.getCookie("https://www.$domain/").orEmpty()
                cookieStr.split(';').forEach { c ->
                    val name = c.substringBefore('=').trim()
                    if (name.isNotEmpty()) {
                        cm.setCookie("https://www.$domain/", "$name=; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Path=/")
                        cm.setCookie("https://.$domain/", "$name=; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Path=/; Domain=.$domain")
                    }
                }
                cm.flush()
            }
        }
        _loggedInAccounts.value = storage.getAllAccounts()
        syncHeroPlatformOnAccountsChanged()
        syncActiveAccountOnAccountsChanged()
        if (_authStatus.value is AuthStatus.Success && (_authStatus.value as AuthStatus.Success).account.key == key) {
            _authStatus.value = AuthStatus.Idle
        }
        // 用户 2026-12-03：退出后只保留「下载到手」的歌 —— 宿主（PocketTuneApp）接线做歌单转存/清理。
        onAccountLoggedOut?.invoke(key, _loggedInAccounts.value.keys.toList())
        // 用户 2026-10-31：登出了首页就不能再挂着歌 —— 最后一个账号也退出时回调宿主
        // （PocketTuneApp 接的是 musicPlayer.clearQueue()），队列清零、封面回落默认款。
        if (_loggedInAccounts.value.isEmpty()) {
            onAllAccountsLoggedOut?.invoke()
        }
    }

    /** 所有账号都已退出时触发（由 PocketTuneApp 接线，用于清空播放队列）。 */
    var onAllAccountsLoggedOut: (() -> Unit)? = null

    /** 任一账号退出后触发（参数：退出的账号、仍在登录的账号），由 PocketTuneApp 接线。 */
    var onAccountLoggedOut: ((MusicAccountKey, List<MusicAccountKey>) -> Unit)? = null

    /**
     * 获取当前某平台的已登录账号（若未登录则返回 null）
     */
    fun getAccount(platform: MusicPlatform): MusicAccount? {
        return _loggedInAccounts.value.values.firstOrNull { it.platform == platform }
    }

    private suspend fun executeKugouLogin() {
        val sessionResult = kugouService.fetchQrCode()
        val session = sessionResult.getOrElse {
            _authStatus.value = AuthStatus.Failed(MusicPlatform.KUGOU, it.message ?: "获取酷狗二维码失败")
            return
        }

        _authStatus.value = AuthStatus.WaitingScan(
            platform = MusicPlatform.KUGOU,
            qrBitmap = session.bitmap,
            qrUrl = session.qrUrl
        )

        // 持续轮询，最长等待 180 秒
        val startTime = System.currentTimeMillis()
        while (System.currentTimeMillis() - startTime < 180_000L) {
            delay(2000L)

            when (val pollResult = kugouService.checkQrStatus(session.qrcodeKey)) {
                is KugouAuthService.QrPollResult.Waiting -> {}
                is KugouAuthService.QrPollResult.Scanned -> {
                    _authStatus.value = AuthStatus.ScannedWaitingConfirm(MusicPlatform.KUGOU)
                }
                is KugouAuthService.QrPollResult.Success -> {
                    handleLoginSuccess(pollResult.account)
                    return
                }
                is KugouAuthService.QrPollResult.Expired -> {
                    _authStatus.value = AuthStatus.Expired(MusicPlatform.KUGOU)
                    return
                }
                is KugouAuthService.QrPollResult.Error -> {
                    _authStatus.value = AuthStatus.Failed(MusicPlatform.KUGOU, pollResult.message)
                    return
                }
            }
        }

        _authStatus.value = AuthStatus.Expired(MusicPlatform.KUGOU)
    }

    private suspend fun executeQQMusicLogin(
        qqChannel: QQMusicAuthService.LoginChannel = QQMusicAuthService.LoginChannel.QQ
    ) {
        when (val result = qqMusicService.login(
            channel = qqChannel,
            onReady = { bitmap, expireSeconds ->
                _authStatus.value = AuthStatus.WaitingScan(
                    platform = MusicPlatform.QQ_MUSIC,
                    qrBitmap = bitmap,
                    qrUrl = "",
                    expireTimeSeconds = expireSeconds
                )
            },
            onScanned = { _authStatus.value = AuthStatus.ScannedWaitingConfirm(MusicPlatform.QQ_MUSIC) }
        )) {
            is QQMusicAuthService.LoginResult.Success -> storeConfirmedQqAccount(result.account)
            QQMusicAuthService.LoginResult.Expired -> _authStatus.value = AuthStatus.Expired(MusicPlatform.QQ_MUSIC)
            is QQMusicAuthService.LoginResult.Error -> {
                _authStatus.value = AuthStatus.Failed(MusicPlatform.QQ_MUSIC, result.message)
            }
        }
    }

    private suspend fun storeConfirmedQqAccount(account: MusicAccount) {
        val previous = _loggedInAccounts.value[account.key]
        val updated = account.copy(loginTimeMs = previous?.loginTimeMs ?: account.loginTimeMs)
        val attempt = currentCoroutineContext().job
        val saved = commitVerifiedQqLogin(
            persist = { storage.commitConfirmedAccount(updated) },
            publish = { active -> publishSavedAccount(updated, previous, publishSuccess = active) }
        )
        if (!saved && attempt.isActive && _authStatus.value.isQqScanInProgress()) {
            _authStatus.value = AuthStatus.Failed(MusicPlatform.QQ_MUSIC, appContext.getString(R.string.qq_scan_save_failed))
        }
    }

    private suspend fun executeNeteaseLogin() {
        val sessionResult = neteaseService.generateQrCode()
        val session = sessionResult.getOrElse {
            _authStatus.value = AuthStatus.Failed(MusicPlatform.NETEASE, it.message ?: "获取网易云二维码失败")
            return
        }

        _authStatus.value = AuthStatus.WaitingScan(
            platform = MusicPlatform.NETEASE,
            qrBitmap = session.qrBitmap,
            qrUrl = session.qrUrl,
            expireTimeSeconds = session.expireTimeSeconds
        )

        var scannedNickname = ""
        var scannedAvatarUrl = ""
        val startTime = System.currentTimeMillis()
        while (System.currentTimeMillis() - startTime < 180_000L) {
            delay(2000L)

            when (val pollResult = neteaseService.checkQrStatus(session.unikey, scannedNickname, scannedAvatarUrl)) {
                is NeteaseAuthService.QrPollResult.Waiting -> {}
                is NeteaseAuthService.QrPollResult.TransientError -> {}
                is NeteaseAuthService.QrPollResult.Scanned -> {
                    if (pollResult.nickname.isNotBlank()) scannedNickname = pollResult.nickname
                    if (pollResult.avatarUrl.isNotBlank()) scannedAvatarUrl = pollResult.avatarUrl
                    _authStatus.value = AuthStatus.ScannedWaitingConfirm(MusicPlatform.NETEASE)
                }
                is NeteaseAuthService.QrPollResult.Success -> {
                    handleLoginSuccess(pollResult.account)
                    return
                }
                is NeteaseAuthService.QrPollResult.Expired -> {
                    _authStatus.value = AuthStatus.Expired(MusicPlatform.NETEASE)
                    return
                }
                is NeteaseAuthService.QrPollResult.Error -> {
                    _authStatus.value = AuthStatus.Failed(MusicPlatform.NETEASE, pollResult.message)
                    return
                }
            }
        }

        _authStatus.value = AuthStatus.Expired(MusicPlatform.NETEASE)
    }

    /** 汽水设备号：19 位数字，首次生成后落 prefs 保持稳定。 */
    private fun qishuiDevice(): QishuiAuthService.QishuiDevice {
        val prefs = appContext.getSharedPreferences("pocket_tune_qishui_device", Context.MODE_PRIVATE)
        val existing = prefs.getString("device_id", null)
        val deviceId = existing ?: run {
            var candidate: String
            do {
                candidate = java.math.BigInteger(63, java.util.Random()).toString()
            } while (candidate.length != 19)
            prefs.edit().putString("device_id", candidate).apply()
            candidate
        }
        return QishuiAuthService.QishuiDevice(deviceId)
    }

    private suspend fun executeQishuiLogin() {
        val sessionResult = qishuiService.getQrCode()
        val session = sessionResult.getOrElse {
            _authStatus.value = AuthStatus.Failed(MusicPlatform.QISHUI, it.message ?: "获取汽水授权码失败")
            return
        }

        _authStatus.value = AuthStatus.WaitingScan(
            platform = MusicPlatform.QISHUI,
            qrBitmap = session.bitmap,
            qrUrl = ""
        )

        val startTime = System.currentTimeMillis()
        while (System.currentTimeMillis() - startTime < 180_000L) {
            delay(2000L)
            when (val pollResult = qishuiService.checkQrStatus(session.token, qishuiDevice())) {
                is QishuiAuthService.QrPollResult.Waiting -> {}
                is QishuiAuthService.QrPollResult.TransientError -> {}
                is QishuiAuthService.QrPollResult.Scanned -> {
                    _authStatus.value = AuthStatus.ScannedWaitingConfirm(MusicPlatform.QISHUI)
                }
                is QishuiAuthService.QrPollResult.Success -> {
                    handleLoginSuccess(pollResult.account)
                    return
                }
                is QishuiAuthService.QrPollResult.Expired -> {
                    _authStatus.value = AuthStatus.Expired(MusicPlatform.QISHUI)
                    return
                }
                is QishuiAuthService.QrPollResult.Error -> {
                    _authStatus.value = AuthStatus.Failed(MusicPlatform.QISHUI, pollResult.message)
                    return
                }
            }
        }

        _authStatus.value = AuthStatus.Expired(MusicPlatform.QISHUI)
    }

    fun acceptWebCollectionAccount(account: MusicAccount) {
        require(account.platform.isShortVideo && account.userId.isNotBlank())
        handleLoginSuccess(account)
    }

    private fun handleLoginSuccess(account: MusicAccount) {
        // 酷狗双入口：把本次登录选择的 App 口味（music/concept）写进账号 extra，
        // AccountStorage 原样序列化，重启后图标口味不丢。
        val flavored = if (account.platform == MusicPlatform.KUGOU && pendingKugouFlavor != null) {
            account.copy(extra = account.extra + ("kugou_app_flavor" to pendingKugouFlavor!!))
        } else {
            account
        }
        pendingKugouFlavor = null
        val previous = _loggedInAccounts.value[flavored.key]
        val updated = flavored.copy(loginTimeMs = previous?.loginTimeMs ?: flavored.loginTimeMs)
        // The web collection flow uses one shared WebView session per site.
        if (updated.platform.isShortVideo) {
            _loggedInAccounts.value.keys.filter { it.platform == updated.platform && it != updated.key }
                .forEach(storage::removeAccount)
        }
        if (updated.platform == MusicPlatform.KUGOU) KugouRelayClient.clearSession(updated.key)
        storage.saveAccount(updated)
        publishSavedAccount(updated, previous)
    }

    private fun publishSavedAccount(
        updated: MusicAccount,
        previous: MusicAccount?,
        publishSuccess: Boolean = true
    ) {
        _loggedInAccounts.value = storage.getAllAccounts()
        recordFirstHeroPlatformIfNeeded(updated.platform)
        syncActiveAccountOnAccountsChanged(preferredNewKey = updated.key.takeIf { previous == null })
        if (publishSuccess) _authStatus.value = AuthStatus.Success(updated)
    }

    private fun heroPrefs() =
        appContext.getSharedPreferences("pocket_tune_state", Context.MODE_PRIVATE)

    private fun serializeAccountKey(key: MusicAccountKey): String = "${key.platform.id}:${key.userId}"

    private fun resolveInitialActiveAccountKey(accounts: Map<MusicAccountKey, MusicAccount>): MusicAccountKey? {
        if (accounts.isEmpty()) return null
        val prefs = heroPrefs()
        val saved = prefs.getString("active_home_account_key", null)
        if (!saved.isNullOrBlank()) {
            accounts.keys.firstOrNull { serializeAccountKey(it) == saved }?.let { return it }
        }
        val legacyFirstHero = prefs.getString("first_hero_platform", null)
        if (!legacyFirstHero.isNullOrBlank()) {
            accounts.values
                .filter { it.platform.id == legacyFirstHero }
                .minByOrNull { it.loginTimeMs }
                ?.let { return it.key }
        }
        return accounts.values.minByOrNull { it.loginTimeMs }?.key
    }

    private fun syncActiveAccountOnAccountsChanged(preferredNewKey: MusicAccountKey? = null) {
        val accounts = _loggedInAccounts.value
        val current = _activeAccountKey.value
        val next = when {
            accounts.isEmpty() -> null
            preferredNewKey != null && preferredNewKey in accounts -> preferredNewKey
            current != null && current in accounts -> current
            else -> resolveInitialActiveAccountKey(accounts)
        }
        _activeAccountKey.value = next
        heroPrefs().edit().apply {
            if (next == null) remove("active_home_account_key")
            else putString("active_home_account_key", serializeAccountKey(next))
        }.apply()
    }

    private fun recordFirstHeroPlatformIfNeeded(platform: MusicPlatform) {
        if (platform != MusicPlatform.KUGOU && platform != MusicPlatform.QQ_MUSIC) return
        val prefs = heroPrefs()
        val current = prefs.getString("first_hero_platform", null)
        val hasCurrent = when (current) {
            MusicPlatform.KUGOU.id -> _loggedInAccounts.value.values.any { it.platform == MusicPlatform.KUGOU }
            MusicPlatform.QQ_MUSIC.id -> _loggedInAccounts.value.values.any { it.platform == MusicPlatform.QQ_MUSIC }
            else -> false
        }
        if (!hasCurrent) {
            prefs.edit().putString("first_hero_platform", platform.id).apply()
        }
    }

    private fun syncHeroPlatformOnAccountsChanged() {
        val prefs = heroPrefs()
        val accounts = _loggedInAccounts.value.values
        val hasKugou = accounts.any { it.platform == MusicPlatform.KUGOU }
        val hasQQ = accounts.any { it.platform == MusicPlatform.QQ_MUSIC }
        val current = prefs.getString("first_hero_platform", null)
        val next = when {
            !hasKugou && !hasQQ -> null
            hasKugou && !hasQQ -> MusicPlatform.KUGOU.id
            !hasKugou && hasQQ -> MusicPlatform.QQ_MUSIC.id
            current == MusicPlatform.KUGOU.id || current == MusicPlatform.QQ_MUSIC.id -> current
            else -> {
                val kgTime = accounts.filter { it.platform == MusicPlatform.KUGOU }.minOf { it.loginTimeMs }
                val qqTime = accounts.filter { it.platform == MusicPlatform.QQ_MUSIC }.minOf { it.loginTimeMs }
                if (qqTime < kgTime) MusicPlatform.QQ_MUSIC.id else MusicPlatform.KUGOU.id
            }
        }
        prefs.edit().apply {
            if (next == null) remove("first_hero_platform") else putString("first_hero_platform", next)
            if (next == null) remove("manual_hero_platform")
            else if (prefs.getString("manual_hero_platform", null) == MusicPlatform.QQ_MUSIC.id && !hasQQ) {
                remove("manual_hero_platform")
            } else if (prefs.getString("manual_hero_platform", null) == MusicPlatform.KUGOU.id && !hasKugou) {
                remove("manual_hero_platform")
            }
        }.apply()
    }
}
