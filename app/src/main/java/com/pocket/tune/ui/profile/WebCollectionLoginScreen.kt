package com.pocket.tune.ui.profile

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.util.Base64
import com.pocket.tune.ui.components.PocketToast as Toast
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.Alignment
import android.webkit.CookieManager
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.pocket.tune.auth.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** Official desktop login remains in the WebView; the app never exports its login credentials. */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebCollectionLoginScreen(
    platform: MusicPlatform,
    systemBarsTop: Dp,
    systemBarsBottom: Dp,
    onClose: () -> Unit,
    onImported: (MusicAccount) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val domain = if (platform == MusicPlatform.DOUYIN) "douyin.com" else "kuaishou.com"
    val home = "https://www.$domain/"
    val origins = remember(domain) { setOf("https://$domain", "https://*.$domain") }
    val observer = remember { context.assets.open("collection-observer.js").bufferedReader().use { it.readText() } }
    val batches = remember(platform) { mutableStateMapOf<WebCollectionKind, List<RemoteSong>>() }
    var selected by remember(platform) { mutableStateOf(WebCollectionKind.OWN) }
    var hint by remember(platform) { mutableStateOf("请先点击下方官网的“登录”；若官网显示二维码，本页会尝试提取并提供保存。登录后选择上方歌单并打开对应收藏栏目，向下滚动读取。") }
    var userId by remember(platform) { mutableStateOf("") }
    var nickname by remember(platform) { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    var reading by remember { mutableStateOf(false) }
    var desktopMode by remember(platform) { mutableStateOf(false) }
    var qrBitmap by remember(platform) { mutableStateOf<Bitmap?>(null) }
    var showQr by remember(platform) { mutableStateOf(false) }
    var allowQrPopup by remember(platform) { mutableStateOf(true) }
    var qrExpired by remember(platform) { mutableStateOf(false) }
    LaunchedEffect(qrBitmap) {
        if (qrBitmap != null) {
            qrExpired = false
            kotlinx.coroutines.delay(60_000)
            qrExpired = true
        }
    }
    var browser by remember { mutableStateOf<WebView?>(null) }
    var documentScript by remember { mutableStateOf<androidx.webkit.ScriptHandler?>(null) }
    val supported = remember {
        WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)
    }
    val documentStartSupported = remember { WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT) }

    fun setCapture(view: WebView?) {
        if (!documentStartSupported) view?.evaluateJavascript(observer, null)
        view?.evaluateJavascript("if(window.PocketTuneCollectionCapture){PocketTuneCollectionCapture.kind='${selected.key}';PocketTuneCollectionCapture.active=true;}", null)
    }
    fun cookieUserId(): String {
        val cookies = CookieManager.getInstance().getCookie(home).orEmpty().split(';')
            .mapNotNull { it.trim().split('=', limit = 2).takeIf { p -> p.size == 2 }?.let { p -> p[0] to p[1] } }.toMap()
        return if (platform == MusicPlatform.DOUYIN) cookies["uid_tt"].orEmpty().ifBlank { cookies["uid_tt_ss"].orEmpty() }
        else cookies["userId"].orEmpty().ifBlank { cookies["user_id"].orEmpty() }
    }

    BackHandler { if (!saving) onClose() }
    DisposableEffect(Unit) {
        onDispose {
            browser?.apply { stopLoading(); destroy() }
            CookieManager.getInstance().flush()
        }
    }
    LaunchedEffect(selected, browser) {
        setCapture(browser)
        browser?.takeIf { documentStartSupported }?.let { view ->
            documentScript?.remove()
            documentScript = WebViewCompat.addDocumentStartJavaScript(view,
                observer.replace("kind: 'own'", "kind: '${selected.key}'"), origins)
        }
    }

    if (showQr && qrBitmap != null) {
        AlertDialog(
            onDismissRequest = { showQr = false },
            title = { Text("${platform.displayName}扫码登录") },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(bitmap = qrBitmap!!.asImageBitmap(), contentDescription = "登录二维码", modifier = Modifier.size(220.dp))
                    Text(if (qrExpired) "二维码可能已过期，请返回官网获取新二维码。" else "保存二维码后使用${platform.displayName}扫码；请保持此页面打开。")
                    Text("如未自动进入收藏，请返回官网完成登录并打开收藏栏目。", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(enabled = !qrExpired, onClick = {
                    val ok = saveBitmapToGallery(context, qrBitmap!!, platform.id)
                    Toast.makeText(context, if (ok) "二维码已保存" else "保存失败", Toast.LENGTH_SHORT).show()
                }) { Text("保存二维码") }
            },
            dismissButton = { TextButton(onClick = { showQr = false }) { Text("返回官网") } }
        )
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)
        .padding(top = systemBarsTop, bottom = systemBarsBottom)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = onClose, enabled = !saving) { Text("返回") }
            TextButton(onClick = { browser?.loadUrl(home) }, enabled = !saving) { Text("${platform.displayName}官网") }
            if (qrBitmap != null) TextButton(onClick = { showQr = true }) { Text("二维码") }
            TextButton(onClick = { browser?.reload() }, enabled = !saving) { Text("刷新") }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WebCollectionKind.forPlatform(platform).forEach { kind ->
                FilterChip(selected = selected == kind, onClick = {
                    selected = kind
                    reading = false
                    browser?.evaluateJavascript("window.PocketTuneCollectionCapture?.openCategory('${kind.key}');", null)
                },
                    label = { Text("${kind.title(platform)} · ${batches[kind]?.size ?: 0}") })
            }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            TextButton(onClick = { allowQrPopup = true; browser?.evaluateJavascript("window.PocketTuneCollectionCapture?.openLogin('qr');", null) }) { Text("扫码登录") }
            TextButton(onClick = { allowQrPopup = false; showQr = false; browser?.evaluateJavascript("window.PocketTuneCollectionCapture?.openLogin('phone');", null) }) { Text("手机号登录") }
            TextButton(enabled = !saving, onClick = {
                reading = false
                showQr = false
                desktopMode = !desktopMode
                browser?.let { view ->
                    val ua = WebSettings.getDefaultUserAgent(context)
                    view.settings.userAgentString = if (desktopMode) desktopCollectionUserAgent(ua) else ua
                    view.reload()
                }
                hint = if (desktopMode) "已切换电脑网页；登录后可在个人主页查看收藏入口。" else "已切换手机网页；请使用官网的手机号或扫码登录。"
            }) { Text(if (desktopMode) "切换手机网页" else "切换电脑网页") }
            TextButton(enabled = !saving, onClick = {
                if (reading) {
                    browser?.evaluateJavascript("window.PocketTuneCollectionCapture?.stopReading();", null)
                    reading = false
                } else {
                    setCapture(browser)
                    browser?.evaluateJavascript("window.PocketTuneCollectionCapture?.startReading();", null)
                }
            }) { Text(if (reading) "停止读取" else "连续读取当前收藏") }
        }
        Text(if (supported) hint else "请更新 Android System WebView 后使用官网收藏导入。", Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            style = MaterialTheme.typography.bodySmall)
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (supported) AndroidView(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            factory = { ctx ->
                WebView(ctx).apply {
                    browser = this
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    settings.mediaPlaybackRequiresUserGesture = true
                    settings.useWideViewPort = true
                    settings.loadWithOverviewMode = true
                    settings.setSupportZoom(true)
                    settings.builtInZoomControls = true
                    settings.displayZoomControls = false
                    // Start login with the device's actual WebView identity. Desktop
                    // browsing remains available explicitly for collection-only PC tabs.
                    settings.userAgentString = WebSettings.getDefaultUserAgent(ctx)
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                    WebViewCompat.addWebMessageListener(this, "PocketTuneCollections", origins) { _, message, origin, mainFrame, _ ->
                        if (origin.scheme != "https" || !(origin.host == domain || origin.host.orEmpty().endsWith(".$domain"))) return@addWebMessageListener
                        val raw = message.data ?: return@addWebMessageListener
                        if (raw.length > 3_100_000) return@addWebMessageListener
                        val value = runCatching { JSONObject(raw) }.getOrNull() ?: return@addWebMessageListener
                        if (value.optString("type") in setOf("qr_state", "qr_callback")) {
                            if (value.optString("platform") != platform.id) return@addWebMessageListener
                            when (value.optString("state")) {
                                "scanned" -> hint = "已扫码，请在${platform.displayName}确认登录。"
                                "confirmed" -> { showQr = false; allowQrPopup = false; hint = "已确认登录，正在等待官网完成跳转。" }
                                "expired" -> { qrExpired = true; hint = "二维码已过期，请在官网刷新二维码。" }
                                "risk" -> {
                                    showQr = false
                                    allowQrPopup = false
                                    qrExpired = true
                                    hint = "${value.optString("msg").take(160).ifBlank { "官网需要验证" }}。请在下方官网完成验证，或改用手机号登录；重复扫码不能解除平台限制。"
                                }
                            }
                            if (value.optString("type") == "qr_callback") {
                                val id = cookieUserId().ifBlank { value.optString("id") }
                                if (id.isNotBlank()) {
                                    if (userId.isNotBlank() && userId != id) batches.clear()
                                    userId = id
                                    showQr = false
                                    CookieManager.getInstance().flush()
                                    hint = "登录成功，请打开收藏栏目，选择分类后连续读取。"
                                }
                            }
                            return@addWebMessageListener
                        }
                        if (value.optString("type") == "qr") {
                            if (value.optString("platform") != platform.id) return@addWebMessageListener
                            val encoded = value.optString("value")
                            if (encoded.length !in 1..100_000) return@addWebMessageListener
                            scope.launch {
                                val bitmap = withContext(Dispatchers.Default) {
                                    runCatching {
                                        if (platform == MusicPlatform.DOUYIN) {
                                            require(encoded.startsWith("https://"))
                                            QrCodeUtils.generateQrBitmap(encoded)
                                        } else {
                                            val bytes = Base64.decode(encoded.substringAfter("base64,", encoded), Base64.DEFAULT)
                                            require(bytes.size <= 75_000)
                                            QrCodeUtils.decodeImageBytesToBitmap(bytes)
                                        }
                                    }.getOrNull()
                                }
                                if (bitmap != null) { qrBitmap = bitmap; if (allowQrPopup) showQr = true }
                            }
                            return@addWebMessageListener
                        }
                        if (!mainFrame) return@addWebMessageListener
                        if (value.optString("type") == "login_navigation") {
                            hint = if (value.optBoolean("found")) "请在下方官网完成登录，验证码只在官网输入。"
                                else "已尝试打开官网登录；若没有出现入口，可切换网页模式后再试，或直接点击官网的登录按钮。"
                            return@addWebMessageListener
                        }
                        if (value.optString("type") == "navigation") {
                            hint = if (value.optBoolean("found")) "已打开分类；进入具体收藏夹后，可点击“连续读取当前收藏”。"
                                else "官网当前未显示这个入口，请先登录并进入个人主页的收藏栏目，再选择对应分类。"
                            return@addWebMessageListener
                        }
                        if (value.optString("type") == "reading") {
                            reading = value.optBoolean("active")
                            hint = if (reading) "正在连续读取当前收藏；可随时停止。" else when (value.optString("reason")) {
                                "verification" -> "官网未允许继续读取，请在下方完成登录或验证后重试。已读取内容仍可保存。"
                                "error" -> "继续读取失败，请检查网络或在官网翻页后重试。已读取内容仍可保存。"
                                "limit" -> "本轮已达到读取上限，可再次点击继续。已读取内容仍可保存。"
                                else -> "本轮读取已停止；可打开其他收藏夹继续读取。已读取数量不代表账号收藏总数。"
                            }
                            return@addWebMessageListener
                        }
                        if (value.optString("type") == "profile") {
                            nickname = value.optJSONObject("user")?.optString("name").orEmpty()
                            // Prefer the stable cookie identity so profile and collection responses use the same key.
                            val id = cookieUserId().ifBlank { value.optJSONObject("user")?.optString("id").orEmpty() }
                            if (id.isNotBlank()) {
                                if (userId.isNotBlank() && userId != id) batches.clear()
                                userId = id
                                showQr = false
                            }
                        } else if (value.optString("type") == "collection") {
                            val url = value.optString("url")
                            val operation = value.optString("operation")
                            if (!ShortVideoCollectionParser.isCollectionRead(platform, url, operation)) return@addWebMessageListener
                            val requestKind = WebCollectionKind.entries.firstOrNull { it.key == value.optString("kind") }
                                ?: return@addWebMessageListener
                            // Music and video collections must never be mixed by the target selector.
                            val isMusic = url.contains("/music/") || operation.contains("music", ignoreCase = true)
                            if (isMusic != (requestKind == WebCollectionKind.MUSIC)) return@addWebMessageListener
                            val id = value.optString("uid").ifBlank { cookieUserId() }.ifBlank { userId }
                            val currentCookieId = cookieUserId()
                            if (currentCookieId.isNotBlank() && id != currentCookieId) return@addWebMessageListener
                            if (id.isBlank()) { hint = "尚未识别到登录账号，请在官网完成登录后重新打开收藏。"; return@addWebMessageListener }
                            if (userId.isNotBlank() && userId != id) batches.clear()
                            userId = id
                            scope.launch {
                                val songs = withContext(Dispatchers.Default) {
                                    runCatching { ShortVideoCollectionParser.parse(platform, requestKind, value.optString("body")) }.getOrDefault(emptyList())
                                }
                                if (userId != id) return@launch
                                if (songs.isEmpty()) {
                                    val body = runCatching { JSONObject(value.optString("body")) }.getOrNull()
                                    hint = when {
                                        body?.has("status_code") == true && body.optInt("status_code") != 0 -> "官网返回状态 ${body.optInt("status_code")}，请确认登录或完成官网验证后重试。"
                                        body?.has("result") == true && body.optInt("result") != 1 -> "官网返回状态 ${body.optInt("result")}，请在官网检查登录或验证提示。"
                                        url.contains("/collects/list/") -> "已读到收藏夹目录，请打开其中的收藏夹以读取作品。"
                                        else -> "这次响应未读到可播放条目。请打开具体收藏夹；若官网没有该分类入口，暂无法从此页面读取。"
                                    }
                                } else {
                                    val merged = linkedMapOf<String, RemoteSong>()
                                    batches[requestKind].orEmpty().forEach { merged[it.songId] = it }
                                    songs.forEach { merged[it.songId] = it }
                                    batches[requestKind] = merged.values.toList()
                                    hint = "已读取${requestKind.title(platform)} ${merged.size} 项。可继续打开其他收藏夹、滚动翻页，或保存已读取内容。"
                                }
                            }
                        }
                    }
                    if (documentStartSupported) documentScript = WebViewCompat.addDocumentStartJavaScript(this,
                        observer.replace("kind: 'own'", "kind: '${selected.key}'"), origins)
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                            val uri = request.url
                            // Keep the bridge inside the official website; login subdomains remain usable.
                            return uri.scheme != "https" || !(uri.host == domain || uri.host.orEmpty().endsWith(".$domain"))
                        }
                        override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                            loading = true
                            reading = false
                            if (!documentStartSupported) setCapture(view)
                        }
                        override fun onPageCommitVisible(view: WebView, url: String?) { setCapture(view) }
                        override fun onPageFinished(view: WebView, url: String?) { loading = false; setCapture(view) }
                        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                            if (request.isForMainFrame) { loading = false; hint = "官网加载失败，请检查网络后刷新。" }
                        }
                    }
                    loadUrl(home)
                }
            }
        ) else Spacer(Modifier.weight(1f))
        Button(enabled = !saving && batches.values.any { it.isNotEmpty() } && userId.isNotBlank(),
            modifier = Modifier.fillMaxWidth().padding(12.dp), onClick = {
                saving = true
                reading = false
                browser?.evaluateJavascript("window.PocketTuneCollectionCapture?.stopReading();", null)
                val account = MusicAccount(platform, userId, nickname.ifBlank { "${platform.displayName}收藏" }, "", token = "",
                    extra = mapOf("auth_mode" to "official_webview"))
                val snapshot = batches.toMap()
                scope.launch {
                    val result = withContext(Dispatchers.IO) { runCatching { ShortVideoCollectionStore(context).merge(account, snapshot) } }
                    saving = false
                    result.onSuccess { CookieManager.getInstance().flush(); onImported(account) }
                        .onFailure { hint = "保存失败，请重试。" }
                }
            }) { Text(if (saving) "正在保存…" else "保存已读取的 ${batches.values.sumOf { it.size }} 项") }
    }
}

private fun desktopCollectionUserAgent(ua: String): String = ua
    .replace(Regex("\\([^)]*\\)"), "(X11; Linux x86_64)")
    .replace("; wv", "").replace("Version/4.0 ", "").replace(" Mobile", "")
