package com.pocket.tune.auth

import android.graphics.Bitmap
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okio.ByteString.Companion.toByteString
import org.json.JSONObject
import java.io.IOException
import java.math.BigInteger
import java.net.URLEncoder
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * 网易云音乐官方扫码与验证码认证服务
 *
 * 扫码协议参考 NeteaseCloudMusicApiEnhanced/api-enhanced（MIT）与 HeHang0/musiche（Apache-2.0）：
 * - 使用 weapi（AES-128-CBC + RSA）访问 /weapi/login/qrcode/unikey（type=3）与 /weapi/login/qrcode/client/login
 * - 轮询阶段区分网络抖动（TransientError，后台切 App 扫码时不中断轮询）与终态错误
 * - 803 确认后严格解析 Set-Cookie（剥离 Path/Domain/Expires 等属性）并通过 /weapi/w/nuser/account/get 拉取账号资料
 */
class NeteaseAuthService {

    data class QrSession(
        val unikey: String,
        val qrUrl: String,
        val qrBitmap: Bitmap,
        val expireTimeSeconds: Int = 180
    )

    sealed interface QrPollResult {
        data object Waiting : QrPollResult
        data class Scanned(val nickname: String = "", val avatarUrl: String = "") : QrPollResult
        data class Success(val account: MusicAccount) : QrPollResult
        data object Expired : QrPollResult
        data object TransientError : QrPollResult
        data class Error(val message: String) : QrPollResult
    }

    /**
     * 第一步：向网易云官方请求专属 unikey，并生成二维码
     */
    suspend fun generateQrCode(): Result<QrSession> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject()
                .put("type", 3)
                .put("noCheckToken", true)
                .put("csrf_token", "")
            val response = postWeapi("/weapi/login/qrcode/unikey?csrf_token=", payload)
            val json = runCatching { JSONObject(response.body) }.getOrNull()
            val unikey = (json?.opt("unikey") as? String)?.takeIf { it.isNotBlank() && it != "null" }
                ?: run {
                    // 兜底：若 weapi 偶发异常，再试一次标准 /api/ 路径
                    val fallbackUrl = "https://music.163.com/api/login/qrcode/unikey?type=3&timestamp=${System.currentTimeMillis()}"
                    val fallbackResp = HttpHelper.post(fallbackUrl, headers = baseHeaders())
                    val fallbackJson = runCatching { JSONObject(fallbackResp.body) }.getOrNull()
                    (fallbackJson?.opt("unikey") as? String)?.takeIf { it.isNotBlank() && it != "null" }
                }
            if (unikey == null) {
                throw IllegalStateException("网易云音乐未返回可用的登录二维码，请重试")
            }

            val qrContent = "https://music.163.com/login?codekey=${Uri.encode(unikey)}"
            val bitmap = QrCodeUtils.generateQrBitmap(qrContent, 512)

            QrSession(
                unikey = unikey,
                qrUrl = qrContent,
                qrBitmap = bitmap,
                expireTimeSeconds = 180
            )
        }
    }

    /**
     * 第二步：轮询检查网易云二维码扫描与授权状态
     */
    suspend fun checkQrStatus(
        unikey: String,
        scannedNickname: String = "",
        scannedAvatarUrl: String = ""
    ): QrPollResult = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject()
                .put("key", unikey)
                .put("type", 3)
                .put("noCheckToken", true)
                .put("csrf_token", "")
            val response = postWeapi("/weapi/login/qrcode/client/login?csrf_token=", payload)
            if (response.code >= 500) return@withContext QrPollResult.TransientError
            val json = runCatching { JSONObject(response.body) }.getOrNull()
                ?: return@withContext QrPollResult.TransientError
            val code = json.optInt("code", -1)

            when (code) {
                801 -> QrPollResult.Waiting
                802 -> QrPollResult.Scanned(
                    nickname = json.optString("nickname").takeIf { it.isNotBlank() && it != "null" }.orEmpty(),
                    avatarUrl = json.optString("avatarUrl").replace("http://", "https://")
                        .takeIf { it.startsWith("https://") }.orEmpty()
                )
                800 -> QrPollResult.Expired
                803 -> {
                    val cookiesMap = parseCookies(response.cookies, json.optString("cookie"))
                    val musicU = cookiesMap["MUSIC_U"].orEmpty()
                    val account = fetchUserProfile(
                        cookiesMap = cookiesMap,
                        musicU = musicU,
                        fallbackNickname = scannedNickname,
                        fallbackAvatarUrl = scannedAvatarUrl
                    )
                    QrPollResult.Success(account)
                }
                -462 -> QrPollResult.Error("网易云风控拦截，请稍后重试或改用手机号登录")
                else -> QrPollResult.Error(json.optString("message").ifBlank { "未知状态码: $code" })
            }
        } catch (_: IOException) {
            // 手机切去网易云 App 扫码时，系统可能短暂冻结后台网络，返回 TransientError 继续轮询。
            QrPollResult.TransientError
        } catch (e: Exception) {
            QrPollResult.Error(e.message ?: "网易云登录失败，请重试")
        }
    }

    /**
     * 手机号验证码登录（协议参考 PonyMusic，Apache-2.0）：
     * 发验证码 /api/login/sent?cellphone=... → 登录 /api/login/cellphone?phone=&captcha=
     */
    suspend fun sendCaptcha(phone: String, countryCode: String = "86"): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = "https://music.163.com/api/login/sent?cellphone=$phone&ctcode=$countryCode&timestamp=${System.currentTimeMillis()}"
                val resp = HttpHelper.get(urlStr = url, headers = baseHeaders())
                val json = JSONObject(resp.body)
                if (json.optInt("code", -1) != 200) {
                    throw IllegalStateException(
                        json.optString("message").takeIf { it.isNotBlank() } ?: "验证码发送失败"
                    )
                }
            }
        }

    suspend fun loginByCaptcha(phone: String, captcha: String, countryCode: String = "86"): Result<MusicAccount> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = "https://music.163.com/api/login/cellphone?phone=$phone&captcha=$captcha&countrycode=$countryCode&timestamp=${System.currentTimeMillis()}"
                val resp = HttpHelper.get(urlStr = url, headers = baseHeaders())
                val json = JSONObject(resp.body)
                if (json.optInt("code", -1) != 200) {
                    throw IllegalStateException(
                        json.optString("message").takeIf { it.isNotBlank() } ?: "验证码登录失败"
                    )
                }
                val cookiesMap = parseCookies(resp.cookies, json.optString("cookie"))
                val musicU = cookiesMap["MUSIC_U"] ?: throw IllegalStateException("登录响应缺少 MUSIC_U")
                fetchUserProfile(cookiesMap, musicU)
            }
        }

    private fun fetchUserProfile(
        cookiesMap: MutableMap<String, String>,
        musicU: String,
        fallbackNickname: String = "",
        fallbackAvatarUrl: String = ""
    ): MusicAccount {
        require(musicU.isNotBlank() && musicU != "null") { "网易云音乐未返回登录凭据，请重新登录" }
        cookiesMap.putIfAbsent("os", "pc")
        cookiesMap.putIfAbsent("appver", APP_VER)

        val csrf = cookiesMap["__csrf"].orEmpty()
        val cookieHeader = cookiesMap.entries.joinToString("; ") { "${it.key}=${it.value}" }

        var nickname = fallbackNickname.ifBlank { "网易云用户" }
        var avatarUrl = fallbackAvatarUrl
        var userId = ""
        var vipType = 0
        var vipDesc = "普通用户"
        var listenSongsCount = 0
        var level = 0

        val accountJson = fetchAccountJson(cookieHeader, csrf)
        if (accountJson != null) {
            val profile = accountJson.optJSONObject("profile")
            val accountObj = accountJson.optJSONObject("account")
            val profileId = profile?.optLong("userId", 0L)?.takeIf { it > 0L }
            val accountId = accountObj?.optLong("id", 0L)?.takeIf { it > 0L }
            userId = (profileId ?: accountId)?.toString().orEmpty()
            if (profile != null) {
                profile.optString("nickname").takeIf { it.isNotBlank() && it != "null" }?.let { nickname = it }
                profile.optString("avatarUrl").replace("http://", "https://")
                    .takeIf { it.startsWith("https://") }?.let { avatarUrl = it }
                val vip = profile.optInt("vipType", accountObj?.optInt("vipType", 0) ?: 0)
                vipType = if (vip > 0) 1 else 0
                vipDesc = if (vip > 0) "黑胶VIP" else "普通用户"
            } else if (accountObj != null) {
                val vip = accountObj.optInt("vipType", 0)
                vipType = if (vip > 0) 1 else 0
                vipDesc = if (vip > 0) "黑胶VIP" else "普通用户"
            }
        }

        if (userId.isNotBlank()) {
            runCatching {
                val detailResp = HttpHelper.get(
                    urlStr = "https://music.163.com/api/v1/user/detail/$userId",
                    headers = baseHeaders(cookieHeader)
                )
                val detailJson = JSONObject(detailResp.body)
                level = detailJson.optInt("level", 0)
                listenSongsCount = detailJson.optInt("listenSongs", 0)
                val detailProfile = detailJson.optJSONObject("profile")
                if (nickname == "网易云用户") {
                    detailProfile?.optString("nickname")?.takeIf { it.isNotBlank() && it != "null" }?.let { nickname = it }
                }
                if (avatarUrl.isBlank()) {
                    detailProfile?.optString("avatarUrl")?.replace("http://", "https://")
                        ?.takeIf { it.startsWith("https://") }?.let { avatarUrl = it }
                }
            }
        }

        require(userId.isNotBlank()) { "网易云音乐未返回账号 ID，请重试" }
        return MusicAccount(
            platform = MusicPlatform.NETEASE,
            userId = userId,
            nickname = nickname,
            avatarUrl = avatarUrl,
            vipType = vipType,
            vipDesc = vipDesc,
            listenSongsCount = listenSongsCount,
            listenDurationHours = listenSongsCount / 15,
            level = level,
            token = musicU,
            extra = cookiesMap.toMap()
        )
    }

    private fun fetchAccountJson(cookieHeader: String, csrf: String): JSONObject? {
        val payload = JSONObject().put("csrf_token", csrf)
        val candidates = listOf(
            { postWeapi("/weapi/w/nuser/account/get?csrf_token=${URLEncoder.encode(csrf, "UTF-8")}", payload, cookieHeader) },
            { postWeapi("/weapi/nuser/account/get?csrf_token=${URLEncoder.encode(csrf, "UTF-8")}", payload, cookieHeader) },
            { HttpHelper.post("https://music.163.com/api/nuser/account/get", headers = baseHeaders(cookieHeader)) },
            { HttpHelper.get("https://music.163.com/api/nuser/account/get", headers = baseHeaders(cookieHeader)) }
        )
        for (attempt in candidates) {
            val json = runCatching { JSONObject(attempt().body) }.getOrNull() ?: continue
            val hasUser = (json.optJSONObject("profile")?.optLong("userId", 0L) ?: 0L) > 0L ||
                (json.optJSONObject("account")?.optLong("id", 0L) ?: 0L) > 0L
            if (hasUser) return json
        }
        return null
    }

    private fun postWeapi(
        path: String,
        data: JSONObject,
        cookieHeader: String = "os=pc; appver=$APP_VER"
    ): HttpHelper.Response {
        val body = encryptWeapiForm(data.toString())
        return HttpHelper.post(
            urlStr = "https://music.163.com$path",
            bodyStr = body,
            contentType = "application/x-www-form-urlencoded",
            headers = baseHeaders(cookieHeader)
        )
    }

    private fun baseHeaders(cookieHeader: String = "os=pc; appver=$APP_VER"): Map<String, String> = mapOf(
        "Referer" to "https://music.163.com/",
        "User-Agent" to DESKTOP_UA,
        "Cookie" to cookieHeader
    )

    companion object {
        private const val APP_VER = "3.1.17.204416"
        private const val DESKTOP_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
        private const val WEAPI_PRESET_KEY = "0CoJUm6Qyw8W8jud"
        private const val WEAPI_IV = "0102030405060708"
        private const val WEAPI_BASE62 = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
        private val WEAPI_RSA_MODULUS = BigInteger(
            "00e0b509f6259df8642dbc35662901477df22677ec152b5ff68ace615bb7b725152b3ab17a876aea8a5aa76d2e417629ec4ee341f56135fccf695280104e0312ecbda92557c93870114af6c9d05c4f7f0c3685b7a46bee255932575cce10b424d813cfe4875d3e82047b97ddef52741d546b8e289dc6935b3ece0462db0a22b8e7",
            16
        )
        private val WEAPI_RSA_EXPONENT = BigInteger("010001", 16)
        private val COOKIE_ATTRIBUTES = setOf(
            "path", "domain", "expires", "max-age", "samesite", "secure", "httponly", "priority", "version"
        )

        internal fun encryptWeapiForm(plainJson: String): String {
            val random = SecureRandom()
            val secretKey = CharArray(16) { WEAPI_BASE62[random.nextInt(WEAPI_BASE62.length)] }.concatToString()
            val firstPass = aesCbcBase64(plainJson, WEAPI_PRESET_KEY)
            val params = aesCbcBase64(firstPass, secretKey)
            val reversed = secretKey.reversed().toByteArray(Charsets.UTF_8)
            val rsaResult = BigInteger(1, reversed).modPow(WEAPI_RSA_EXPONENT, WEAPI_RSA_MODULUS)
            val encSecKey = rsaResult.toString(16).padStart(256, '0')
            return "params=${URLEncoder.encode(params, "UTF-8")}&encSecKey=$encSecKey"
        }

        private fun aesCbcBase64(text: String, key: String): String {
            val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
            cipher.init(
                Cipher.ENCRYPT_MODE,
                SecretKeySpec(key.toByteArray(Charsets.UTF_8), "AES"),
                IvParameterSpec(WEAPI_IV.toByteArray(Charsets.UTF_8))
            )
            return cipher.doFinal(text.toByteArray(Charsets.UTF_8)).toByteString().base64()
        }

        internal fun parseCookies(headerCookies: List<String>, bodyCookieStr: String): MutableMap<String, String> {
            val map = linkedMapOf<String, String>()
            fun ingestEntry(rawEntry: String) {
                val firstPair = rawEntry.substringBefore(';').trim()
                val eq = firstPair.indexOf('=')
                if (eq <= 0) return
                val name = firstPair.substring(0, eq).trim()
                val value = firstPair.substring(eq + 1).trim()
                if (name.isEmpty() || name.lowercase() in COOKIE_ATTRIBUTES) return
                if (value.isNotEmpty() && value != "null") {
                    map[name] = value
                }
            }
            for (header in headerCookies) {
                ingestEntry(header)
            }
            if (bodyCookieStr.isNotBlank()) {
                // body cookie 字符串可能同时包含分号分隔的属性和逗号拼接的多条 Set-Cookie
                val tokens = bodyCookieStr.split(';')
                for (token in tokens) {
                    val trimmed = token.trim()
                    if (trimmed.isEmpty()) continue
                    val eq = trimmed.indexOf('=')
                    if (eq <= 0) continue
                    val name = trimmed.substring(0, eq).trim()
                    val value = trimmed.substring(eq + 1).trim()
                    // 处理如 "Expires=Thu, 01 Jan 2027 00:00:00 GMT, MUSIC_U=xxx" 被逗号粘连的情况
                    if (name.lowercase() in COOKIE_ATTRIBUTES) {
                        val commaIdx = value.lastIndexOf(',')
                        if (commaIdx >= 0) {
                            val trailing = value.substring(commaIdx + 1).trim()
                            val tEq = trailing.indexOf('=')
                            if (tEq > 0) {
                                val tName = trailing.substring(0, tEq).trim()
                                val tVal = trailing.substring(tEq + 1).trim()
                                if (tName.isNotEmpty() && tName.lowercase() !in COOKIE_ATTRIBUTES && tVal.isNotEmpty()) {
                                    map[tName] = tVal
                                }
                            }
                        }
                        continue
                    }
                    if (name.isNotEmpty() && !name.contains(' ') && value.isNotEmpty() && value != "null") {
                        map[name] = value
                    }
                }
            }
            return map
        }
    }
}
