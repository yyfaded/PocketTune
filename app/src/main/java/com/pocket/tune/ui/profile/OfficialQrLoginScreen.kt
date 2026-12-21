package com.pocket.tune.ui.profile

import android.annotation.SuppressLint
import android.view.View
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.pocket.tune.R
import com.pocket.tune.auth.*
import com.pocket.tune.ui.home.pressSpringScale
import com.pocket.tune.ui.theme.aospCjkFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * 抖音 / 快手官方安全登录页：
 * - 首页提供「官方登录」胶囊按钮，去除无意义的假二维码卡片
 * - 点击后进入官方安全通道（支持手机号验证码、密码登录及滑块验证）
 * - 快手采用官方标准 sid=kuaishou.web 与回调白名单，避免“跳转地址不合法”
 * - 多账号选择支持：在页面内完成账号选择后点击「完成并导入」
 * - 退出时立即隐藏原生视图（View.GONE），彻底解决返回时 WebView 闪烁的问题
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun OfficialQrLoginScreen(
    platform: MusicPlatform,
    systemBarsTop: Dp,
    systemBarsBottom: Dp,
    onClose: () -> Unit,
    onPreparingSuccess: () -> Unit = {},
    onImported: (MusicAccount) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val domain = if (platform == MusicPlatform.DOUYIN) "douyin.com" else "kuaishou.com"
    val home = "https://www.$domain/"
    // 快手标准官方 Web 登录入口（使用合规 sid 与回调，杜绝跳转地址不合法错误）
    val loginEntry = if (platform == MusicPlatform.KUAISHOU)
        "https://passport.kuaishou.com/pc/account/login?sid=kuaishou.web&callback=https%3A%2F%2Fwww.kuaishou.com%2F"
    else home
    val origins = remember(domain) { setOf("https://$domain", "https://*.$domain") }
    val script = remember {
        context.assets.open("collection-observer.js").bufferedReader().use { it.readText() } + "\n" +
            context.assets.open("short-video-login.js").bufferedReader().use { it.readText() }
    }
    val supported = remember {
        WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER) &&
            WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)
    }

    val brandColor = remember(platform) {
        if (platform == MusicPlatform.KUAISHOU) Color(0xFFFF6600) else Color(0xFF161823)
    }
    val brandIconRes = remember(platform) {
        if (platform == MusicPlatform.KUAISHOU) R.drawable.ic_source_kuaishou else R.drawable.ic_source_douyin
    }

    var isWebMode by remember { mutableStateOf(false) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var succeeded by remember { mutableStateOf<MusicAccount?>(null) }
    var profileId by remember { mutableStateOf("") }
    var profileName by remember { mutableStateOf("") }
    var detectedSession by remember { mutableStateOf(false) }
    var importing by remember { mutableStateOf(false) }

    // 多子域名 Cookie 聚合读取（覆盖 passport、id、www 及主域），杜绝漏查凭证
    fun getPlatformCookies(): Map<String, String> {
        val cm = CookieManager.getInstance()
        val s1 = cm.getCookie("https://www.$domain/").orEmpty()
        val s2 = cm.getCookie("https://passport.$domain/").orEmpty()
        val s3 = cm.getCookie("https://id.$domain/").orEmpty()
        val s4 = cm.getCookie("https://$domain/").orEmpty()
        val combined = "$s1;$s2;$s3;$s4"
        return combined.split(';').mapNotNull { entry ->
            entry.trim().split('=', limit = 2).takeIf { it.size == 2 }
        }.associate { it[0] to it[1] }
    }

    // 优雅退出，防止 WebView 硬件层残留导致单帧闪烁
    fun safeClose() {
        webView?.apply {
            stopLoading()
            visibility = View.GONE
            alpha = 0f
        }
        onClose()
    }

    fun safeExitWebMode() {
        webView?.apply {
            visibility = View.GONE
            alpha = 0f
        }
        isWebMode = false
    }

    BackHandler {
        safeClose()
    }

    // 完成登录并导入
    fun completeImport(uid: String, name: String) {
        if (importing) return
        importing = true
        val targetName = name.ifBlank { profileName }.ifBlank {
            if (platform == MusicPlatform.DOUYIN) "抖音账号 (${uid.takeLast(6)})" else "快手账号 (${uid.takeLast(6)})"
        }
        val account = MusicAccount(
            platform = platform,
            userId = uid,
            nickname = targetName,
            avatarUrl = "",
            token = "",
            extra = mapOf("auth_mode" to "official_webview")
        )
        CookieManager.getInstance().flush()
        succeeded = account
        onPreparingSuccess()

        // 导航到收藏/喜欢页，触发收藏接口以读取歌曲列表
        webView?.post {
            if (platform == MusicPlatform.DOUYIN) {
                webView?.loadUrl("https://www.douyin.com/user/self?showTab=favorite_collection")
            } else {
                webView?.loadUrl("https://www.kuaishou.com/profile/$uid")
            }
        }

        scope.launch {
            delay(1200)
            safeClose()
            onImported(account)
        }
    }

    // 持续监听 Cookie，用于检测是否已在网页端登录成功
    LaunchedEffect(isWebMode) {
        if (!isWebMode) return@LaunchedEffect
        while (succeeded == null && !importing) {
            val cookieMap = getPlatformCookies()
            val hasSession = if (platform == MusicPlatform.DOUYIN) {
                listOf("sessionid", "sessionid_ss").any { cookieMap[it].orEmpty().isNotBlank() }
            } else {
                listOf("kuaishou.server.web_st", "kuaishou.server.webday7_st", "kuaishou.web.st", "passToken").any {
                    cookieMap[it].orEmpty().isNotBlank()
                } || cookieMap["userId"].orEmpty().isNotBlank()
            }
            val uid = if (platform == MusicPlatform.DOUYIN) {
                cookieMap["uid_tt"].orEmpty().ifBlank { cookieMap["uid_tt_ss"].orEmpty() }.ifBlank { cookieMap["passport_user_id"].orEmpty() }
            } else {
                cookieMap["userId"].orEmpty().ifBlank { cookieMap["user_id"].orEmpty() }
            }
            val finalId = uid.ifBlank { profileId }
            detectedSession = hasSession && finalId.isNotBlank()
            if (detectedSession) {
                profileId = finalId
            }
            delay(1000)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webView?.apply {
                stopLoading()
                visibility = View.GONE
                destroy()
            }
            CookieManager.getInstance().flush()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surface)
    ) {
        // 第一层：官方 Web 登录视图（只有在 isWebMode 时才可见且交互）
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    top = if (isWebMode) systemBarsTop + 104.dp else 0.dp,
                    bottom = if (isWebMode) systemBarsBottom + 80.dp else 0.dp,
                    start = if (isWebMode) 12.dp else 0.dp,
                    end = if (isWebMode) 12.dp else 0.dp
                )
                .clip(if (isWebMode) RoundedCornerShape(16.dp) else RoundedCornerShape(0.dp))
                .zIndex(if (isWebMode) 2f else -1f)
        ) {
            if (supported) AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        webView = this
                        visibility = if (isWebMode) View.VISIBLE else View.GONE
                        setBackgroundColor(android.graphics.Color.WHITE)
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.databaseEnabled = true
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        settings.useWideViewPort = true
                        settings.loadWithOverviewMode = true
                        settings.setSupportZoom(true)
                        settings.builtInZoomControls = true
                        settings.displayZoomControls = false
                        // 标准 Windows Chrome 桌面 UA
                        settings.userAgentString = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                        WebViewCompat.addWebMessageListener(this, "PocketTuneCollections", origins) { view, message, origin, mainFrame, _ ->
                            if (origin.scheme != "https" || !(origin.host == domain || origin.host.orEmpty().endsWith(".$domain"))) return@addWebMessageListener
                            val raw = message.data ?: return@addWebMessageListener
                            val value = runCatching { JSONObject(raw) }.getOrNull() ?: return@addWebMessageListener
                            when (value.optString("type")) {
                                "profile" -> if (mainFrame) {
                                    val user = value.optJSONObject("user")
                                    val name = user?.optString("name").orEmpty()
                                    val id = user?.optString("id").orEmpty()
                                    if (name.isNotBlank()) profileName = name
                                    if (id.isNotBlank()) profileId = id
                                }
                                "collection" -> {
                                    val body = value.optString("body")
                                    val requestKind = WebCollectionKind.entries.firstOrNull { it.key == value.optString("kind") }
                                        ?: WebCollectionKind.OWN
                                    scope.launch(Dispatchers.IO) {
                                        val songs = ShortVideoCollectionParser.parse(platform, requestKind, body)
                                        if (songs.isNotEmpty()) {
                                            val currentAcct = succeeded ?: MusicAccount(
                                                platform = platform,
                                                userId = profileId.ifBlank { "user" },
                                                nickname = profileName.ifBlank { platform.displayName },
                                                avatarUrl = "",
                                                token = ""
                                            )
                                            ShortVideoCollectionStore(context).merge(currentAcct, mapOf(requestKind to songs))
                                        }
                                    }
                                }
                            }
                        }
                        WebViewCompat.addDocumentStartJavaScript(this, script, origins)
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                                val uri = request.url
                                val scheme = uri.scheme.orEmpty().lowercase()
                                // 拦截 Native App Deep Link（如 kwai:// 等），防止跳转第三方应用
                                if (scheme in setOf("kwai", "snssdk1128", "snssdk141")) {
                                    return true
                                }
                                val host = uri.host.orEmpty().lowercase()
                                val platformPage = host == domain || host.endsWith(".$domain")
                                val verificationFrame = !request.isForMainFrame &&
                                    host in setOf("rmc.bytedance.com", "verify.zijieapi.com", "captcha.kuaishou.com", "id.kuaishou.com")
                                if (scheme !in setOf("https", "http")) return true
                                return !(platformPage || verificationFrame)
                            }
                            override fun onPageFinished(view: WebView, url: String?) {
                                view.visibility = if (isWebMode) View.VISIBLE else View.GONE
                            }
                        }
                    }
                },
                update = { view ->
                    view.visibility = if (isWebMode) View.VISIBLE else View.GONE
                }
            )
        }

        // 第二层：Native 首页（去除二维码，居中展示「官方登录」胶囊按钮）
        if (!isWebMode) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = systemBarsTop, bottom = systemBarsBottom)
                    .zIndex(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // 顶栏
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = ::safeClose) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "返回",
                            tint = colors.onSurface
                        )
                    }
                    Text(
                        text = "${platform.displayName}登录",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface,
                        fontFamily = aospCjkFontFamily()
                    )
                    IconButton(onClick = ::safeClose) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "关闭",
                            tint = colors.onSurface
                        )
                    }
                }

                Spacer(Modifier.weight(0.7f))

                // 品牌徽标展示
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(brandColor.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(brandIconRes),
                        contentDescription = null,
                        modifier = Modifier.size(46.dp),
                        tint = brandColor
                    )
                }

                Spacer(Modifier.height(20.dp))

                Text(
                    text = "${platform.displayName}官方账号登录",
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                    fontFamily = aospCjkFontFamily()
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    text = "通过官方安全通道进行登录\n全面支持手机号验证码、密码登录及滑块验证",
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    fontFamily = aospCjkFontFamily(),
                    modifier = Modifier.padding(horizontal = 32.dp)
                )

                Spacer(Modifier.height(42.dp))

                // ★ 胶囊按钮："官方登录"
                Surface(
                    onClick = {
                        isWebMode = true
                        webView?.apply {
                            visibility = View.VISIBLE
                            loadUrl(loginEntry)
                        }
                    },
                    shape = RoundedCornerShape(28.dp),
                    color = brandColor,
                    contentColor = Color.White,
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .pressSpringScale()
                        .height(54.dp)
                        .widthIn(min = 220.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "官方登录",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            fontFamily = aospCjkFontFamily()
                        )
                    }
                }

                Spacer(Modifier.height(18.dp))

                Text(
                    text = "💡 点击按钮打开官方登录窗口，完成登录后将自动同步收藏",
                    fontSize = 12.sp,
                    color = colors.onSurfaceVariant.copy(alpha = 0.75f),
                    fontFamily = aospCjkFontFamily()
                )

                Spacer(Modifier.weight(1f))
            }
        }

        // 第三层：官方网页登录模式顶栏与底部确认栏
        if (isWebMode) {
            // 顶栏与说明
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(top = systemBarsTop)
                    .zIndex(3f)
                    .background(colors.surface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { safeClose() }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "返回",
                            tint = colors.onSurface
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "返回",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.onSurface,
                            fontFamily = aospCjkFontFamily()
                        )
                    }

                    Text(
                        text = "${platform.displayName}官方登录",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface,
                        fontFamily = aospCjkFontFamily()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(onClick = { webView?.loadUrl(loginEntry) }) {
                            Icon(Icons.Default.Refresh, contentDescription = "刷新", tint = colors.onSurfaceVariant)
                        }
                        IconButton(onClick = ::safeClose) {
                            Icon(Icons.Default.Close, contentDescription = "关闭", tint = colors.onSurfaceVariant)
                        }
                    }
                }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    colors = CardDefaults.cardColors(containerColor = colors.primaryContainer.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = if (platform == MusicPlatform.DOUYIN)
                            "💡 请输入手机号验证码登录；如有多个账号请在页面内点选目标账号。选择完毕后点击下方按钮导入。"
                        else
                            "💡 请输入手机号验证码登录；如弹出滑块请在窗口内滑动。登录成功后点击下方按钮完成导入。",
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = colors.onPrimaryContainer,
                        fontFamily = aospCjkFontFamily(),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            // 底部操作确认栏（支持多账号选择完成后从容点击确认）
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .zIndex(3f),
                color = colors.surface,
                shadowElevation = 8.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = 16.dp,
                            end = 16.dp,
                            top = 10.dp,
                            bottom = systemBarsBottom + 10.dp
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (detectedSession) "✅ 已识别到登录状态" else "等待登录中…",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (detectedSession) colors.primary else colors.onSurfaceVariant,
                            fontFamily = aospCjkFontFamily()
                        )
                        if (detectedSession && profileId.isNotBlank()) {
                            Text(
                                text = if (profileName.isNotBlank()) "账号: $profileName" else "ID: $profileId",
                                fontSize = 11.sp,
                                color = colors.onSurfaceVariant,
                                fontFamily = aospCjkFontFamily()
                            )
                        }
                    }

                    Button(
                        onClick = {
                            val cookies = getPlatformCookies()
                            val uid = if (platform == MusicPlatform.DOUYIN) {
                                cookies["uid_tt"].orEmpty().ifBlank { cookies["uid_tt_ss"].orEmpty() }.ifBlank { cookies["passport_user_id"].orEmpty() }
                            } else {
                                cookies["userId"].orEmpty().ifBlank { cookies["user_id"].orEmpty() }
                            }
                            val finalUid = uid.ifBlank { profileId }
                            if (finalUid.isNotBlank()) {
                                completeImport(finalUid, profileName)
                            } else {
                                com.pocket.tune.ui.components.PocketToast.makeText(
                                    context,
                                    "尚未检测到登录成功\n请先在上方输入验证码登录",
                                    com.pocket.tune.ui.components.PocketToast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (detectedSession) brandColor else colors.primary
                        ),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.pressSpringScale()
                    ) {
                        Text(
                            text = if (importing) "正在导入歌单…" else "完成并导入歌单",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = aospCjkFontFamily()
                        )
                    }
                }
            }
        }
    }
}
