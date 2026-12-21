package com.pocket.tune.auth

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.util.Base64
import java.io.IOException
import java.math.BigInteger
import java.net.URI
import java.net.URLEncoder
import java.security.SecureRandom
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.time.TimeSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Call
import okhttp3.Callback
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONObject

/**
 * QQ 音乐扫码登录服务：
 * - [LoginChannel.QQ]：QQ 互联纯 HTTP 扫码（ptlogin2 → OAuth2 authorize → QQLogin），
 *   切去手机 QQ 扫相册二维码时后台不丢事件、无长连接断链风险（移植自 yakult-green-tea/qq-music-api MIT 与 HeHang0/musiche Apache-2.0）。
 * - [LoginChannel.WECHAT]：微信开放平台纯 HTTP 长轮询扫码（qrconnect → l/qrconnect → LoginServer.Login），
 *   移植自 yakult-green-tea/qq-music-api MIT。
 * - [LoginChannel.QQ_MUSIC]：QQ 音乐 App 官方 MQTT 扫码（含 502 重试与凭证回退）。
 */
class QQMusicAuthService {

    enum class LoginChannel { QQ, WECHAT, QQ_MUSIC }

    private val client = OkHttpClient.Builder()
        .followRedirects(false)
        .followSslRedirects(false)
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
    private val qrEvents = QQMusicQrEvents(client)

    sealed interface LoginResult {
        data class Success(val account: MusicAccount) : LoginResult
        data object Expired : LoginResult
        data class Error(val message: String) : LoginResult
    }

    suspend fun login(
        channel: LoginChannel = LoginChannel.QQ,
        onReady: (Bitmap, Int) -> Unit,
        onScanned: () -> Unit
    ): LoginResult = when (channel) {
        LoginChannel.QQ -> loginWithPtlogin(onReady, onScanned)
        LoginChannel.WECHAT -> loginWithWechat(onReady, onScanned)
        LoginChannel.QQ_MUSIC -> loginWithMqtt(onReady, onScanned)
    }

    // ─────────────────────────── 1. 手机 QQ 扫码（ptlogin2 纯 HTTP） ───────────────────────────

    private suspend fun loginWithPtlogin(
        onReady: (Bitmap, Int) -> Unit,
        onScanned: () -> Unit
    ): LoginResult {
        return try {
            val qr = createPtloginQr()
            onReady(qr.bitmap, PTLOGIN_QR_TTL_SECONDS)
            val deadline = System.currentTimeMillis() + PTLOGIN_QR_TTL_SECONDS * 1_000L
            var reportedScanned = false
            while (System.currentTimeMillis() < deadline) {
                delay(1_800L)
                when (val poll = pollPtloginQr(qr.qrsig)) {
                    PtloginPoll.Waiting -> Unit
                    PtloginPoll.Scanned -> if (!reportedScanned) {
                        reportedScanned = true
                        onScanned()
                    }
                    PtloginPoll.Expired -> return LoginResult.Expired
                    PtloginPoll.TransientError -> Unit // 后台切 App 期间短暂断网继续轮询，绝不中断
                    is PtloginPoll.Confirmed -> {
                        val account = exchangePtloginCredential(poll.checkSigUrl)
                        return LoginResult.Success(account)
                    }
                    is PtloginPoll.Error -> return LoginResult.Error(poll.message)
                }
            }
            LoginResult.Expired
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: QQMusicLoginException) {
            LoginResult.Error(error.message.orEmpty())
        } catch (_: Exception) {
            LoginResult.Error("QQ 扫码连接失败，请检查网络后重试")
        }
    }

    private data class PtloginQr(val qrsig: String, val bitmap: Bitmap)

    private sealed interface PtloginPoll {
        data object Waiting : PtloginPoll
        data object Scanned : PtloginPoll
        data object Expired : PtloginPoll
        data object TransientError : PtloginPoll
        data class Confirmed(val checkSigUrl: String) : PtloginPoll
        data class Error(val message: String) : PtloginPoll
    }

    private suspend fun createPtloginQr(): PtloginQr = withContext(Dispatchers.IO) {
        val url = "$PTLOGIN_HOST/ssl/ptqrshow?appid=$PTLOGIN_APP_ID&e=2&l=M&s=3&d=72&v=4" +
            "&t=${Math.random()}&daid=383&pt_3rd_aid=$CONNECT_CLIENT_ID&u1=${enc(LOGIN_JUMP)}"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", WEB_UA)
            .header("Referer", "$PTLOGIN_HOST/")
            .build()
        val resp = executeCall(req)
        resp.use {
            if (it.code != 200) throw QQMusicLoginException("获取 QQ 登录二维码失败（HTTP ${it.code}）")
            val qrsig = cookieFromHeaders(it.headers("Set-Cookie"), "qrsig", "ptlogin2.qq.com")
                ?: cookieFromHeaders(it.headers("Set-Cookie"), "qrsig", null)
                ?: throw QQMusicLoginException("QQ 登录二维码缺少凭据")
            val rawBytes = it.body.bytes()
            val bitmap = decodeQrWithQuietZone(rawBytes)
                ?: throw QQMusicLoginException("QQ 二维码图片解码失败")
            PtloginQr(qrsig, bitmap)
        }
    }

    private suspend fun pollPtloginQr(qrsig: String): PtloginPoll = withContext(Dispatchers.IO) {
        try {
            val token = hash33(qrsig, 0)
            val url = "$PTLOGIN_HOST/ssl/ptqrlogin?u1=${enc(LOGIN_JUMP)}&from_ui=1" +
                "&aid=$PTLOGIN_APP_ID&daid=383&pt_3rd_aid=$CONNECT_CLIENT_ID&ptqrtoken=$token"
            val req = Request.Builder()
                .url(url)
                .header("Cookie", "qrsig=$qrsig")
                .header("Referer", "$PTLOGIN_HOST/")
                .header("User-Agent", WEB_UA)
                .build()
            val body = executeCall(req).use { resp ->
                if (resp.code >= 500) return@withContext PtloginPoll.TransientError
                if (resp.code !in 200..299) return@withContext PtloginPoll.Error("QQ 扫码状态查询失败（HTTP ${resp.code}）")
                resp.body.string()
            }
            val args = parsePtuiArgs(body) ?: return@withContext PtloginPoll.TransientError
            when (args.getOrNull(0)?.toIntOrNull()) {
                66 -> PtloginPoll.Waiting
                67 -> PtloginPoll.Scanned
                65 -> PtloginPoll.Expired
                68 -> PtloginPoll.Error("你在手机 QQ 中拒绝了登录授权")
                0 -> {
                    val checkSigUrl = args.getOrNull(2).orEmpty()
                    if (isTrustedUrl(checkSigUrl, "ssl.ptlogin2.graph.qq.com", "/check_sig")) {
                        PtloginPoll.Confirmed(checkSigUrl)
                    } else {
                        PtloginPoll.Error("QQ 授权跳转地址无效")
                    }
                }
                else -> PtloginPoll.Error(args.getOrNull(4)?.takeIf { it.isNotBlank() } ?: "QQ 扫码登录异常")
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: IOException) {
            PtloginPoll.TransientError
        }
    }

    private suspend fun exchangePtloginCredential(checkSigUrl: String): MusicAccount = withContext(Dispatchers.IO) {
        // Step 1: check_sig (no auto-redirect) -> grab p_uin, p_skey, pt_oauth_token for graph.qq.com
        val checkResp = executeCall(
            Request.Builder().url(checkSigUrl).header("User-Agent", WEB_UA).header("Referer", "$PTLOGIN_HOST/").build()
        )
        val jumpUrl: String
        val graphCookie: String
        val pSkey: String
        checkResp.use { resp ->
            if (resp.code != 302) throw QQMusicLoginException("QQ 授权校验失败（HTTP ${resp.code}）")
            jumpUrl = resp.header("Location").orEmpty()
            if (!isTrustedUrl(jumpUrl, "graph.qq.com", "/oauth2.0/login_jump")) {
                throw QQMusicLoginException("QQ 授权校验跳转异常")
            }
            val setCookies = resp.headers("Set-Cookie")
            val pUin = cookieFromHeaders(setCookies, "p_uin", "graph.qq.com")
                ?: cookieFromHeaders(setCookies, "p_uin", null)
                ?: throw QQMusicLoginException("QQ 授权缺少 p_uin")
            pSkey = cookieFromHeaders(setCookies, "p_skey", "graph.qq.com")
                ?: cookieFromHeaders(setCookies, "p_skey", null)
                ?: throw QQMusicLoginException("QQ 授权缺少 p_skey")
            val oauthToken = cookieFromHeaders(setCookies, "pt_oauth_token", "graph.qq.com")
                ?: cookieFromHeaders(setCookies, "pt_oauth_token", null)
                ?: throw QQMusicLoginException("QQ 授权缺少 pt_oauth_token")
            graphCookie = "p_uin=$pUin; p_skey=$pSkey; pt_oauth_token=$oauthToken"
        }

        // Step 2: login_jump
        executeCall(
            Request.Builder().url(jumpUrl).header("Cookie", graphCookie).header("User-Agent", WEB_UA).build()
        ).use { resp ->
            if (resp.code !in 200..302) throw QQMusicLoginException("QQ 登录跳转失败")
        }

        // Step 3: POST oauth2.0/authorize -> 302 to y.qq.com/portal/wx_redirect.html?code=...&state=...
        val state = randomHex(16)
        val redirectUri = "$REDIRECT_URI?login_type=1&surl=${enc("https://y.qq.com/")}"
        val formBody = FormBody.Builder()
            .add("response_type", "code")
            .add("client_id", CONNECT_CLIENT_ID)
            .add("redirect_uri", redirectUri)
            .add("scope", PTLOGIN_SCOPE)
            .add("state", state)
            .add("switch", "")
            .add("from_ptlogin", "1")
            .add("src", "1")
            .add("update_auth", "1")
            .add("openapi", "1010_1030")
            .add("g_tk", hash33(pSkey, 5381).toString())
            .add("auth_time", System.currentTimeMillis().toString())
            .add("ui", UUID.randomUUID().toString())
            .build()
        val authCode: String
        executeCall(
            Request.Builder()
                .url(AUTHORIZE_URL)
                .post(formBody)
                .header("Cookie", graphCookie)
                .header("Referer", LOGIN_JUMP)
                .header("User-Agent", WEB_UA)
                .build()
        ).use { resp ->
            if (resp.code != 302) throw QQMusicLoginException("QQ 互联授权确认失败（HTTP ${resp.code}）")
            val location = resp.header("Location").orEmpty()
            if (!isTrustedUrl(location, "y.qq.com", "/portal/wx_redirect.html")) {
                throw QQMusicLoginException("QQ 互联回跳地址无效")
            }
            val query = parseQueryParams(location)
            val returnedState = query["state"].orEmpty()
            if (returnedState != state) throw QQMusicLoginException("QQ 互联授权校验失败")
            authCode = query["code"]?.takeIf { it.matches(Regex("[A-Za-z0-9_-]{8,128}")) }
                ?: throw QQMusicLoginException("QQ 互联未返回授权码")
        }

        // Step 4: musicu QQConnectLogin.LoginServer.QQLogin
        val payload = JSONObject()
            .put("comm", JSONObject().put("g_tk", 5381).put("platform", "yqq").put("ct", 24).put("cv", 0))
            .put(
                "req",
                JSONObject()
                    .put("module", "QQConnectLogin.LoginServer")
                    .put("method", "QQLogin")
                    .put("param", JSONObject().put("code", authCode))
            )
        val loginResp = executeCall(
            Request.Builder()
                .url(MUSICU_URL)
                .post(payload.toString().toRequestBody("application/x-www-form-urlencoded".toMediaType()))
                .header("Referer", "https://y.qq.com/")
                .header("User-Agent", WEB_UA)
                .build()
        )
        val accountData: JSONObject
        val responseCookies: Map<String, String>
        loginResp.use { resp ->
            if (!resp.isSuccessful) throw QQMusicLoginException("QQ 音乐换取登录凭证失败（HTTP ${resp.code}）")
            responseCookies = extractSimpleCookies(resp.headers("Set-Cookie"))
            val root = JSONObject(resp.body.string())
            val reqObj = root.optJSONObject("req")
            val outerCode = root.optInt("code", -1)
            val innerCode = reqObj?.optInt("code", -1) ?: -1
            if (outerCode != 0 || innerCode != 0) {
                throw QQMusicLoginException("QQ 音乐未接受本次授权（${if (innerCode != 0) innerCode else outerCode}）")
            }
            accountData = reqObj?.optJSONObject("data")
                ?: throw QQMusicLoginException("QQ 音乐未返回账号凭据")
        }
        enrichProfileIfNeeded(parseQQMusicAccount(accountData, loginType = 2, extraCookies = responseCookies))
    }

    // ─────────────────────────── 2. 微信扫码（open.weixin.qq.com 纯 HTTP） ───────────────────────────

    private suspend fun loginWithWechat(
        onReady: (Bitmap, Int) -> Unit,
        onScanned: () -> Unit
    ): LoginResult {
        return try {
            val qr = createWechatQr()
            onReady(qr.bitmap, 180)
            val deadline = System.currentTimeMillis() + 180_000L
            var lastCode: Int? = null
            var reportedScanned = false
            while (System.currentTimeMillis() < deadline) {
                when (val poll = pollWechatQr(qr.uuid, lastCode)) {
                    WechatPoll.Waiting -> delay(600L)
                    WechatPoll.Scanned -> {
                        lastCode = 404
                        if (!reportedScanned) {
                            reportedScanned = true
                            onScanned()
                        }
                        delay(600L)
                    }
                    WechatPoll.Expired -> return LoginResult.Expired
                    WechatPoll.Canceled -> return LoginResult.Error("你在微信中取消了授权")
                    WechatPoll.TransientError -> delay(1_500L)
                    is WechatPoll.Confirmed -> {
                        val account = exchangeWechatCredential(poll.code)
                        return LoginResult.Success(account)
                    }
                    is WechatPoll.Error -> return LoginResult.Error(poll.message)
                }
            }
            LoginResult.Expired
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: QQMusicLoginException) {
            LoginResult.Error(error.message.orEmpty())
        } catch (_: Exception) {
            LoginResult.Error("微信扫码连接失败，请检查网络后重试")
        }
    }

    private data class WechatQr(val uuid: String, val bitmap: Bitmap)

    private sealed interface WechatPoll {
        data object Waiting : WechatPoll
        data object Scanned : WechatPoll
        data object Expired : WechatPoll
        data object Canceled : WechatPoll
        data object TransientError : WechatPoll
        data class Confirmed(val code: String) : WechatPoll
        data class Error(val message: String) : WechatPoll
    }

    private suspend fun createWechatQr(): WechatQr = withContext(Dispatchers.IO) {
        val redirect = "$REDIRECT_URI?login_type=2&surl=${enc("https://y.qq.com/")}"
        val connectUrl = "https://open.weixin.qq.com/connect/qrconnect?appid=$WECHAT_APP_ID" +
            "&redirect_uri=${enc(redirect)}&response_type=code&scope=snsapi_login&state=STATE" +
            "&href=${enc("https://y.qq.com/mediastyle/music_v17/src/css/popup_wechat.css")}"
        val pageHtml = executeCall(
            Request.Builder().url(connectUrl).header("User-Agent", WEB_UA).build()
        ).use { resp ->
            if (!resp.isSuccessful) throw QQMusicLoginException("获取微信二维码失败（HTTP ${resp.code}）")
            resp.body.string()
        }
        val uuid = Regex("""/connect/qrcode/([A-Za-z0-9_-]+)""").find(pageHtml)?.groupValues?.get(1)
            ?: throw QQMusicLoginException("微信登录页未返回二维码标识")
        val imgBytes = executeCall(
            Request.Builder()
                .url("https://open.weixin.qq.com/connect/qrcode/$uuid")
                .header("Referer", "https://open.weixin.qq.com/connect/qrconnect")
                .header("User-Agent", WEB_UA)
                .build()
        ).use { resp ->
            if (!resp.isSuccessful) throw QQMusicLoginException("下载微信二维码失败（HTTP ${resp.code}）")
            resp.body.bytes()
        }
        val bitmap = decodeQrWithQuietZone(imgBytes)
            ?: throw QQMusicLoginException("微信二维码解码失败")
        WechatQr(uuid, bitmap)
    }

    private suspend fun pollWechatQr(uuid: String, last: Int?): WechatPoll = withContext(Dispatchers.IO) {
        try {
            val url = buildString {
                append("https://lp.open.weixin.qq.com/connect/l/qrconnect?uuid=").append(enc(uuid))
                if (last != null) append("&last=").append(last)
                append("&_=").append(System.currentTimeMillis())
            }
            val body = executeCall(
                Request.Builder()
                    .url(url)
                    .header("Referer", "https://open.weixin.qq.com/")
                    .header("User-Agent", WEB_UA)
                    .build(),
                timeoutSec = 18
            ).use { resp ->
                if (resp.code >= 500) return@withContext WechatPoll.TransientError
                if (!resp.isSuccessful) return@withContext WechatPoll.Error("微信扫码查询失败（HTTP ${resp.code}）")
                resp.body.string()
            }
            val match = Regex("""wx_errcode=(\d+);\s*window\.wx_code='([^']*)'""").find(body)
                ?: return@withContext WechatPoll.TransientError
            val errCode = match.groupValues[1].toIntOrNull() ?: return@withContext WechatPoll.TransientError
            val code = match.groupValues[2]
            when (errCode) {
                408 -> WechatPoll.Waiting
                404 -> WechatPoll.Scanned
                405 -> if (code.isNotBlank()) WechatPoll.Confirmed(code) else WechatPoll.Error("微信未返回授权码")
                402 -> WechatPoll.Expired
                403 -> WechatPoll.Canceled
                else -> WechatPoll.Error("微信扫码返回异常状态（$errCode）")
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: IOException) {
            WechatPoll.TransientError
        }
    }

    private suspend fun exchangeWechatCredential(code: String): MusicAccount = withContext(Dispatchers.IO) {
        val data = request(
            method = "Login",
            comm = JSONObject().put("g_tk", 5381).put("platform", "yqq").put("ct", 24).put("cv", 0).put("tmeLoginType", 1),
            parameters = JSONObject().put("code", code).put("strAppid", WECHAT_APP_ID)
        )
        enrichProfileIfNeeded(parseQQMusicAccount(data, loginType = 1))
    }

    // ─────────────────────────── 3. QQ 音乐 App 扫码（MQTT） ───────────────────────────

    private suspend fun loginWithMqtt(onReady: (Bitmap, Int) -> Unit, onScanned: () -> Unit): LoginResult {
        return try {
            val requestedAt = TimeSource.Monotonic.markNow()
            val qr = createQr()
            qrEvents.subscribe(qr.id) { nextEvent ->
                val remainingMs = minOf(180_000L, qr.serverTimeoutMs - requestedAt.elapsedNow().inWholeMilliseconds)
                if (remainingMs <= 0) return@subscribe LoginResult.Expired
                // The subscription must be active before showing a QR whose events have no replay.
                onReady(qr.bitmap, ((remainingMs + 999) / 1_000).toInt())
                withTimeoutOrNull(remainingMs) {
                    awaitConfirmation(qr.id, nextEvent, onScanned)
                } ?: LoginResult.Expired
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: QQMusicLoginException) {
            LoginResult.Error(error.message.orEmpty())
        } catch (_: Exception) {
            LoginResult.Error("QQ 音乐扫码连接失败，请切换「QQ 扫码」或检查网络后重试")
        }
    }

    private data class Qr(val id: String, val bitmap: Bitmap, val serverTimeoutMs: Long)

    private suspend fun createQr(): Qr {
        val data = request(
            method = "CreateQRCode",
            comm = JSONObject().put("ct", 23).put("cv", 0),
            parameters = JSONObject().put("tmeAppID", "qqmusic")
        )
        val id = data.optString("qrcodeID").takeIf { it.matches(Regex("[A-Za-z0-9_=-]{1,256}")) }
            ?: throw QQMusicLoginException("QQ 音乐未返回有效的扫码编号")
        val encoded = data.optString("qrcode").substringAfter(',')
        val bitmap = withContext(Dispatchers.Default) {
            decodeQrWithQuietZone(Base64.decode(encoded, Base64.DEFAULT))
                ?: throw QQMusicLoginException("QQ 音乐未返回有效的二维码")
        }
        val serverSeconds = data.optLong("expiresIn", 180).takeIf { it > 0 } ?: 180
        return Qr(id, bitmap, minOf(serverSeconds, 900) * 1_000)
    }

    private suspend fun awaitConfirmation(
        id: String,
        nextEvent: suspend () -> QQMusicQrEvents.Event,
        onScanned: () -> Unit
    ): LoginResult {
        while (true) {
            val event = nextEvent()
            when (event.type) {
                "scanned" -> onScanned()
                "timeout" -> return LoginResult.Expired
                "canceled" -> return LoginResult.Error("你在 QQ 音乐中取消了授权")
                "loginFailed" -> return LoginResult.Error("QQ 音乐未接受本次扫码授权")
                "cookies" -> return LoginResult.Success(exchange(id, parseQQMusicScanAuthorization(event.payload)))
            }
        }
    }

    private suspend fun exchange(id: String, authorization: QQMusicScanAuthorization): MusicAccount {
        val account = runCatching {
            val data = request(
                method = "Login",
                comm = JSONObject().put("ct", 24).put("cv", 0).put("tmeLoginType", 6),
                parameters = JSONObject()
                    .put("musicid", BigInteger(authorization.musicId))
                    .put("qrCodeID", id)
                    .put("token", authorization.token)
            )
            parseQQMusicAccount(data, authorization.loginType)
        }.getOrElse {
            // 若 Login 交换被上游拒绝，尝试直接使用回调凭证并通过主页接口校验其有效性
            val direct = MusicAccount(
                platform = MusicPlatform.QQ_MUSIC,
                userId = authorization.musicId,
                nickname = "QQ音乐用户",
                avatarUrl = if (authorization.loginType != 1) "https://q1.qlogo.cn/g?b=qq&nk=${authorization.musicId}&s=640" else "",
                token = authorization.token,
                extra = qqAccountExtra(authorization.musicId, authorization.token, authorization.loginType)
            )
            val enriched = enrichProfileIfNeeded(direct)
            if (enriched.nickname == "QQ音乐用户" && enriched.avatarUrl.isBlank()) throw it
            enriched
        }
        return enrichProfileIfNeeded(account)
    }

    private suspend fun enrichProfileIfNeeded(account: MusicAccount): MusicAccount = withContext(Dispatchers.IO) {
        if (account.nickname != "QQ音乐用户" && account.avatarUrl.startsWith("https://")) return@withContext account
        runCatching {
            val cookieHeader = account.extra.entries.joinToString("; ") { "${it.key}=${it.value}" }
            val resp = HttpHelper.get(
                "https://c.y.qq.com/rsc/fcgi-bin/fcg_get_profile_homepage.fcg?cid=205360838&reqfrom=1",
                mapOf("Referer" to "https://y.qq.com/", "Cookie" to cookieHeader),
                timeoutMs = 8000
            )
            val creator = JSONObject(resp.body).optJSONObject("data")?.optJSONObject("creator")
                ?: return@runCatching account
            val nick = creator.optString("nick").takeIf { it.isNotBlank() && it != "null" }
            val head = creator.optString("headpic").replace("http://", "https://").takeIf { it.startsWith("https://") }
            account.copy(
                nickname = nick ?: account.nickname,
                avatarUrl = head ?: account.avatarUrl
            )
        }.getOrDefault(account)
    }

    private suspend fun request(method: String, comm: JSONObject, parameters: JSONObject): JSONObject {
        val rpc = JSONObject().put("module", "music.login.LoginServer")
            .put("method", method).put("param", parameters)
        val form = JSONObject().put("comm", comm).put("req_0", rpc)
        val request = Request.Builder().url(MUSICU_URL)
            .post(form.toString().toRequestBody("application/json".toMediaType()))
            .header("Referer", "https://y.qq.com/")
            .header("User-Agent", WEB_UA)
            .build()
        return executeCall(request).use { response ->
            if (!response.isSuccessful) {
                throw QQMusicLoginException("QQ 音乐登录请求失败（HTTP ${response.code}）")
            }
            val root = JSONObject(response.body.string())
            val item = root.optJSONObject("req_0")
            val outerCode = root.optInt("code", -1)
            val innerCode = item?.optInt("code", -1) ?: -1
            if (outerCode != 0 || innerCode != 0) {
                val code = if (innerCode > 0) innerCode else outerCode
                throw QQMusicLoginException("QQ 音乐未接受本次登录请求（$code）")
            }
            item?.optJSONObject("data")
                ?: throw QQMusicLoginException("QQ 音乐未返回授权数据")
        }
    }

    private suspend fun executeCall(request: Request, timeoutSec: Long = 12): Response =
        suspendCancellableCoroutine { continuation ->
            val call = client.newCall(request)
            call.timeout().timeout(timeoutSec, TimeUnit.SECONDS)
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    continuation.resumeWith(Result.failure(e))
                }

                override fun onResponse(call: Call, response: Response) {
                    continuation.resumeWith(Result.success(response))
                }
            })
        }

    private fun decodeQrWithQuietZone(rawBytes: ByteArray): Bitmap? {
        val raw = runCatching { QrCodeUtils.decodeImageBytesToBitmap(rawBytes) }.getOrNull() ?: return null
        // Tencent's PNG often carries little or no quiet zone; add a crisp white border for reliable gallery scanning.
        val margin = (raw.width + 5) / 6
        val bordered = Bitmap.createBitmap(raw.width + margin * 2, raw.height + margin * 2, Bitmap.Config.ARGB_8888)
        bordered.density = raw.density
        Canvas(bordered).apply {
            drawColor(Color.WHITE)
            drawBitmap(raw, margin.toFloat(), margin.toFloat(), null)
        }
        raw.recycle()
        return bordered
    }

    companion object {
        private const val PTLOGIN_QR_TTL_SECONDS = 120
        private const val PTLOGIN_HOST = "https://xui.ptlogin2.qq.com"
        private const val LOGIN_JUMP = "https://graph.qq.com/oauth2.0/login_jump"
        private const val AUTHORIZE_URL = "https://graph.qq.com/oauth2.0/authorize"
        private const val REDIRECT_URI = "https://y.qq.com/portal/wx_redirect.html"
        private const val MUSICU_URL = "https://u.y.qq.com/cgi-bin/musicu.fcg"
        private const val PTLOGIN_APP_ID = "716027609"
        private const val CONNECT_CLIENT_ID = "100497308"
        private const val PTLOGIN_SCOPE = "get_user_info,get_app_friends"
        private const val WECHAT_APP_ID = "wx48db31d50e334801"
        private const val WEB_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"

        private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")

        internal fun hash33(value: String, initial: Int): Int {
            var result = initial
            for (ch in value) {
                result += (result shl 5) + ch.code
            }
            return result and 0x7fffffff
        }

        private fun randomHex(byteCount: Int): String {
            val bytes = ByteArray(byteCount)
            SecureRandom().nextBytes(bytes)
            return bytes.joinToString("") { "%02x".format(it) }
        }

        private fun isTrustedUrl(raw: String, host: String, pathname: String): Boolean {
            val uri = runCatching { URI(raw) }.getOrNull() ?: return false
            return uri.scheme == "https" &&
                uri.host.equals(host, ignoreCase = true) &&
                uri.port == -1 &&
                uri.userInfo == null &&
                uri.path == pathname
        }

        private fun parseQueryParams(rawUrl: String): Map<String, String> {
            val query = runCatching { URI(rawUrl).rawQuery }.getOrNull().orEmpty()
            return buildMap {
                query.split('&').forEach { part ->
                    val idx = part.indexOf('=')
                    if (idx > 0) {
                        val k = java.net.URLDecoder.decode(part.substring(0, idx), "UTF-8")
                        val v = java.net.URLDecoder.decode(part.substring(idx + 1), "UTF-8")
                        put(k, v)
                    }
                }
            }
        }

        private fun cookieFromHeaders(headers: List<String>, name: String, domain: String?): String? {
            var found: String? = null
            for (entry in headers) {
                val parts = entry.split(';').map { it.trim() }
                val first = parts.firstOrNull() ?: continue
                val sep = first.indexOf('=')
                if (sep <= 0 || first.substring(0, sep) != name) continue
                val attrs = parts.drop(1)
                if (domain != null) {
                    val declared = attrs.firstOrNull { it.startsWith("domain=", ignoreCase = true) }
                        ?.substring(7)?.lowercase()?.removePrefix(".")
                    if (declared != domain) continue
                }
                val value = first.substring(sep + 1)
                found = if (attrs.any { it.equals("max-age=0", ignoreCase = true) } || value.isBlank()) null else value
            }
            return found
        }

        private fun extractSimpleCookies(headers: List<String>): Map<String, String> = buildMap {
            for (entry in headers) {
                val first = entry.substringBefore(';').trim()
                val sep = first.indexOf('=')
                if (sep > 0) {
                    val k = first.substring(0, sep).trim()
                    val v = first.substring(sep + 1).trim()
                    if (k.isNotEmpty() && v.isNotEmpty() && v.isCookieValue()) put(k, v)
                }
            }
        }

        internal fun parsePtuiArgs(body: String): List<String>? {
            val inner = Regex("""^\s*ptuiCB\((.*)\);?\s*$""", RegexOption.DOT_MATCHES_ALL)
                .find(body)?.groupValues?.get(1)?.trim() ?: return null
            val result = mutableListOf<String>()
            val tokenRegex = Regex("""'((?:[^'\\\r\n]|\\.)*)'""")
            var pos = 0
            while (pos < inner.length) {
                while (pos < inner.length && (inner[pos].isWhitespace() || inner[pos] == ',')) pos++
                if (pos >= inner.length) break
                val match = tokenRegex.matchAt(inner, pos) ?: return null
                result.add(match.groupValues[1].replace("\\'", "'").replace("\\\\", "\\"))
                pos = match.range.last + 1
            }
            return result.takeIf { it.size >= 5 }
        }
    }
}

private class QQMusicLoginException(message: String) : Exception(message)

internal class QQMusicScanAuthorization(val musicId: String, val token: String, val loginType: Int)

internal fun parseQQMusicScanAuthorization(payload: String): QQMusicScanAuthorization {
    val cookies = JSONObject(payload).optJSONObject("cookies")
        ?: throw QQMusicLoginException("QQ 音乐未返回扫码授权")
    val id = cookies.optJSONObject("qqmusic_uin")?.optString("value").orEmpty().trimStart('0')
    val token = cookies.optJSONObject("qqmusic_key")?.optString("value").orEmpty()
    if (!id.isMusicId() || !token.isCookieValue()) {
        throw QQMusicLoginException("QQ 音乐返回的扫码授权不完整")
    }
    val loginType = if (cookies.optJSONObject("tmeLoginType")?.optInt("value") == 1) 1 else 6
    return QQMusicScanAuthorization(id, token, loginType)
}

internal fun parseQQMusicAccount(
    data: JSONObject,
    loginType: Int,
    extraCookies: Map<String, String> = emptyMap()
): MusicAccount {
    val id = sequenceOf("str_musicid", "musicid", "music_id")
        .map { data.optString(it).trimStart('0') }.firstOrNull { it.isMusicId() }
        ?: throw QQMusicLoginException("QQ 音乐未返回有效的账号编号")
    val token = sequenceOf("musickey", "music_key", "qqmusic_key")
        .map { data.optString(it) }.firstOrNull { it.isCookieValue() }
        ?: throw QQMusicLoginException("QQ 音乐未返回可用的登录凭证")
    val actualType = data.optInt("loginType", data.optInt("tmeLoginType", loginType)).takeIf { it > 0 }
        ?: loginType
    val nickname = sequenceOf("nick", "nickname", "name")
        .map { data.optString(it) }
        .firstOrNull { it.isNotBlank() && it != "null" }
        ?: "QQ音乐用户"
    val avatarUrl = sequenceOf("logo", "face", "headpic", "avatarUrl")
        .map { data.optString(it).replace("http://", "https://") }
        .firstOrNull { it.startsWith("https://") }
        ?: if (actualType != 1) "https://q1.qlogo.cn/g?b=qq&nk=$id&s=640" else ""
    val extra = buildMap {
        putAll(extraCookies)
        putAll(qqAccountExtra(id, token, actualType))
        data.optString("openid").takeIf { it.isCookieValue() }?.let {
            put(if (actualType == 1) "wxopenid" else "psrf_qqopenid", it)
        }
        data.optString("refresh_token").takeIf { it.isCookieValue() }?.let {
            put(if (actualType == 1) "wxrefresh_token" else "psrf_qqrefresh_token", it)
        }
        data.optString("unionid").takeIf { it.isCookieValue() }?.let {
            put(if (actualType == 1) "wxunionid" else "psrf_qqunionid", it)
        }
    }
    return MusicAccount(
        platform = MusicPlatform.QQ_MUSIC,
        userId = id,
        nickname = nickname,
        avatarUrl = avatarUrl,
        token = token,
        extra = extra
    )
}

private fun qqAccountExtra(id: String, token: String, actualType: Int): Map<String, String> = mapOf(
    "uin" to if (actualType == 1) id else "o$id",
    "loginUin" to id,
    "qqmusic_uin" to id,
    "qm_keyst" to token,
    "qqmusic_key" to token,
    "musickey" to token,
    "tmeLoginType" to actualType.toString()
)

private fun String.isMusicId(): Boolean = isNotEmpty() && length <= 20 && all { it in '0'..'9' }

private fun String.isCookieValue(): Boolean =
    isNotBlank() && this != "null" && all { it in '!'..'~' && it != ';' && it != ',' }
