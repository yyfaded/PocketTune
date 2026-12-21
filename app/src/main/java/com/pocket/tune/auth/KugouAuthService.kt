package com.pocket.tune.auth

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.math.BigInteger
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import javax.crypto.spec.SecretKeySpec
import javax.crypto.spec.IvParameterSpec

/**
 * 酷狗音乐扫码登录服务实现
 *
 * 核心流程：
 * 1. fetchQrCode() -> 向官方接口申请唯一 qrcode 标识并生成二维码 Bitmap
 * 2. checkQrStatus(qrcode) -> 轮询扫码状态（1等待 / 2待确认 / 4成功 / 0或3过期）
 * 3. 登录成功后自动拉取用户昵称、头像与 VIP 特权信息
 */
class KugouAuthService {

    data class QrSession(
        val qrcodeKey: String,
        val qrUrl: String,
        val bitmap: Bitmap
    )

    sealed interface QrPollResult {
        data object Waiting : QrPollResult
        data object Scanned : QrPollResult
        data class Success(val account: MusicAccount) : QrPollResult
        data object Expired : QrPollResult
        data class Error(val message: String) : QrPollResult
    }

    companion object {
        private const val SECRET = "NVPh5oo715z5DIWAeQlhMDsWXXQV4hwt"
        private const val APPID = "3116"
        private const val CLIENTVER = "11440"
        private const val PLAT = "4"
        private const val SRC_APPID = "2919"
        private const val UA = "Android15-1070-11083-46-0-DiscoveryDRADProtocol-wifi"

        // ===== 用户 2026-10-31：手机号验证码登录（协议移植自 KugouMusic.NET，MIT License，
        // =====【✅ 能用】—— https://github.com/Linsxyx/KugouMusic.NET ）=====
        private const val LITE_SALT = "LnT6xpN3khm36zse0QzvmgTZ3waWdRSA"
        private const val LITE_T1_KEY = "5e4ef500e9597fe004bd09a46d8add98"
        private const val LITE_T1_IV = "04bd09a46d8add98"
        private const val LITE_T2_KEY = "fd14b35e3f81af3817a20ae7adae7020"
        private const val LITE_T2_IV = "17a20ae7adae7020"
        private const val T2_FIXED_HASH = "0f607264fc6318a92b9e13c65db7cd3c"
        // 概念版(Lite) RSA 公钥（无填充裸 RSA，用于 pk 字段）
        private const val LITE_RSA_KEY =
            ("MIGfMA0GCSqGSIb3DQEBAQUAA4GNADCBiQKBgQDECi0Np2UR87scwrvTr72L6oO01rBbbBPriSDFPxr3Z5syug0O24QyQO8bg27+0+4kBzTBTBOZ/WWU0WryL1JSXRTXLgFVxtzIY41Pe7lPOgsfTCn5kZcvKhYKJesKnnJDNr5/abvTGf+rHG3YRwsCHcQ08/q6ifSioBszvb3QiwIDAQAB")
        private const val LOGIN_ROUTER = "login.user.kugou.com"
        private const val LOGIN_RETRY_HOST = "https://loginserviceretry.kugou.com"
        private const val LOGIN_HOST = "http://login.user.kugou.com"

        private fun md5(input: String): String {
            val md = MessageDigest.getInstance("MD5")
            val bytes = md.digest(input.toByteArray(Charsets.UTF_8))
            return bytes.joinToString("") { "%02x".format(it) }
        }

        private fun generateMid(): String {
            val guid = "pocket_tune_" + (System.currentTimeMillis() / 1000)
            val hash = md5(guid)
            return BigInteger(hash, 16).toString()
        }
    }

    private var currentMid: String = generateMid()

    private fun signParams(params: Map<String, String>): String {
        val sortedStr = params.toSortedMap().entries.joinToString("") { "${it.key}=${it.value}" }
        return md5(SECRET + sortedStr + SECRET)
    }

    private fun buildUrlWithSignature(baseUrl: String, params: Map<String, String>): String {
        val signature = signParams(params)
        val fullParams = params.toMutableMap()
        fullParams["signature"] = signature
        val query = fullParams.entries.joinToString("&") { (k, v) ->
            "$k=${URLEncoder.encode(v, "UTF-8")}"
        }
        return "$baseUrl?$query"
    }

    /** 手机号登录用的设备三元组（与扫码链路相互独立，落 prefs 保持稳定）。 */
    data class KgDevice(val guid: String, val mac: String, val dev: String)

    /**
     * 发送短信验证码：POST /v7/send_mobile_code（businessid=5, plat=3）。
     * 成功 = 响应 status == 1。
     */
    suspend fun sendSmsCode(mobile: String, device: KgDevice): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val body = "{\"businessid\":5,\"mobile\":\"$mobile\",\"plat\":3}"
            val response = defaultSignedPost(
                baseUrl = LOGIN_HOST,
                path = "/v7/send_mobile_code",
                router = LOGIN_ROUTER,
                bodyJson = body,
                device = device
            )
            val json = JSONObject(response)
            if (json.optInt("status", 0) != 1) {
                throw IllegalStateException(
                    json.optString("error").takeIf { it.isNotBlank() }
                        ?: json.optString("message").takeIf { it.isNotBlank() }
                        ?: "验证码发送失败(${json.optInt("status", -1)})"
                )
            }
        }
    }

    /**
     * 手机号 + 验证码登录：POST /v7/login_by_verifycode。
     * 响应 data.secu_params 为 AES(tempKey) 密文，解出 userid/token 等凭据。
     */
    suspend fun loginBySmsCode(mobile: String, code: String, device: KgDevice): Result<MusicAccount> =
        withContext(Dispatchers.IO) {
            runCatching {
                val nowMs = System.currentTimeMillis()

                val t1Raw = "|$nowMs"
                val t1 = aesCbcHex(t1Raw, LITE_T1_KEY, LITE_T1_IV)
                val t2Raw = "${device.guid}|$T2_FIXED_HASH|${device.mac}|${device.dev}|$nowMs"
                val t2 = aesCbcHex(t2Raw, LITE_T2_KEY, LITE_T2_IV)

                val payload = "{\"mobile\":\"$mobile\",\"code\":\"$code\"}"
                val (paramsEnc, tempKey) = aesCbcHexWithTempKey(payload)
                val pk = rsaNoPaddingHex("{\"clienttime_ms\":$nowMs,\"key\":\"$tempKey\"}")
                val loginKey = md5("$APPID$LITE_SALT$CLIENTVER$nowMs")

                // 用户 2026-11-01（修"未返回音源"）：登录请求用的会话身份（mid/uuid 由
                // dfid="-" 派生）必须**原样**写进账号 extra，后续音源/歌单请求带同一套
                // 身份 —— 否则 /v7 签发的 token 与请求身份对不上，音源网关拒绝返回。
                val loginMid = BigInteger(md5("-"), 16).toString()
                val loginUuid = md5("-" + loginMid)

                val maskedMobile = if (mobile.length > 10) {
                    mobile.take(2) + "*****" + mobile.substring(10, 11)
                } else mobile

                val body = buildString {
                    append("{")
                    append("\"plat\":1,")
                    append("\"support_multi\":1,")
                    append("\"t1\":\"$t1\",")
                    append("\"t2\":\"$t2\",")
                    append("\"clienttime_ms\":$nowMs,")
                    append("\"mobile\":\"$maskedMobile\",")
                    append("\"key\":\"$loginKey\",")
                    append("\"pk\":\"$pk\",")
                    append("\"params\":\"$paramsEnc\",")
                    append("\"dfid\":\"-\",")
                    append("\"dev\":\"${device.dev}\",")
                    append("\"gitversion\":\"5f0b7c4\"")
                    append("}")
                }

                val response = defaultSignedPost(
                    baseUrl = LOGIN_RETRY_HOST,
                    path = "/v7/login_by_verifycode",
                    router = LOGIN_ROUTER,
                    bodyJson = body,
                    device = device,
                    midOverride = loginMid,
                    uuidOverride = loginUuid,
                    extraHeaders = mapOf("support-calm" to "1")
                )
                val json = JSONObject(response)
                if (json.optInt("status", 0) != 1) {
                    throw IllegalStateException(
                        json.optString("error").takeIf { it.isNotBlank() }
                            ?: json.optString("message").takeIf { it.isNotBlank() }
                            ?: "登录失败(${json.optInt("status", -1)})"
                    )
                }
                val data = json.optJSONObject("data")
                    ?: throw IllegalStateException("登录响应缺少 data")
                val secu = data.optString("secu_params")
                val merged = if (secu.isNotBlank()) {
                    val decrypted = JSONObject(aesCbcDecryptHex(secu, tempKey))
                    val mergedObj = JSONObject(data.toString())
                    decrypted.keys().forEach { key -> mergedObj.put(key, decrypted.get(key)) }
                    mergedObj
                } else data

                val userId = merged.optString("userid").takeIf { it.isNotBlank() && it != "0" }
                    ?: merged.optLong("userid").takeIf { it > 0 }?.toString()
                    ?: throw IllegalStateException("登录响应缺少 userid")
                val token = merged.optString("token").takeIf { it.isNotBlank() }
                    ?: throw IllegalStateException("登录响应缺少 token")
                val base = fetchUserInfo(token, userId, merged)
                // 用登录会话的身份覆盖 extra，并保留设备三元组（刷新 token 时要用）。
                base.copy(extra = base.extra +
                    mapOf("mid" to loginMid, "uuid" to loginUuid, "dfid" to "-",
                        "kg_guid" to device.guid, "kg_mac" to device.mac, "kg_dev" to device.dev))
            }
        }

    /** kg 默认签名 POST（SignatureType.Default：md5(salt + 排序k=v + body + salt)）。 */
    private fun defaultSignedPost(
        baseUrl: String,
        path: String,
        router: String,
        bodyJson: String,
        device: KgDevice,
        midOverride: String? = null,
        uuidOverride: String? = null,
        extraHeaders: Map<String, String> = emptyMap()
    ): String {
        val dfid = "-"
        val mid = midOverride ?: BigInteger(md5(dfid), 16).toString()
        val uuid = uuidOverride ?: md5(dfid + mid)
        val params = sortedMapOf(
            "appid" to APPID,
            "clienttime" to (System.currentTimeMillis() / 1000).toString(),
            "clientver" to CLIENTVER,
            "dfid" to dfid,
            "mid" to mid,
            "userid" to "",
            "uuid" to uuid
        )
        val signature = md5(LITE_SALT + params.entries.joinToString("") { "${it.key}=${it.value}" } + bodyJson + LITE_SALT)
        val query = (params + ("signature" to signature)).entries.joinToString("&") { (k, v) ->
            "$k=${URLEncoder.encode(v, "UTF-8")}"
        }
        val conn = URL("$baseUrl$path?$query").openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 10_000
            conn.readTimeout = 10_000
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("User-Agent", UA)
            conn.setRequestProperty("x-router", router)
            conn.setRequestProperty("dfid", dfid)
            conn.setRequestProperty("mid", mid)
            conn.setRequestProperty("clienttime", params["clienttime"])
            conn.setRequestProperty("kg-rc", "1")
            conn.setRequestProperty("kg-thash", "5d816a0")
            conn.setRequestProperty("kg-rec", "1")
            conn.setRequestProperty("kg-rf", "B9EDA08A64250DEFFBCADDEE00F8F25F")
            extraHeaders.forEach { (k, v) -> conn.setRequestProperty(k, v) }
            conn.outputStream.use { it.write(bodyJson.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            return BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    /** AES-256-CBC/PKCS7，key/iv 都以 UTF-8 字符串直接作字节（照搬 KGCrypto.AesEncrypt 显式 key 分支）。 */
    private fun aesCbcHex(plain: String, keyStr: String, ivStr: String): String =
        aesCbc(plain, keyStr.toByteArray(Charsets.UTF_8), ivStr.toByteArray(Charsets.UTF_8))

    /** 随机 tempKey 分支：key = md5(tempKey)，iv 取其末 16 字符；返回 (密文hex, tempKey)。 */
    private fun aesCbcHexWithTempKey(plain: String): Pair<String, String> {
        val chars = "1234567890ABCDEFGHIJKLMNOPQRSTUVWXYZ"
        val tempKey = (1..16).map { chars[java.util.Random().nextInt(chars.length)] }.joinToString("").lowercase()
        val keyStr = md5(tempKey)
        val cipherText = aesCbc(plain, keyStr.toByteArray(Charsets.UTF_8), keyStr.substring(16).toByteArray(Charsets.UTF_8))
        return cipherText to tempKey
    }

    private fun aesCbc(plain: String, keyBytes: ByteArray, ivBytes: ByteArray): String {
        val cipher = javax.crypto.Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(
            javax.crypto.Cipher.ENCRYPT_MODE,
            SecretKeySpec(keyBytes, "AES"),
            IvParameterSpec(ivBytes)
        )
        return cipher.doFinal(plain.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    }

    /** 响应解密：key = md5(tempKey)，iv = 其末 16 字符（照搬 KGCrypto.AesDecrypt）。 */
    private fun aesCbcDecryptHex(hex: String, tempKey: String): String {
        val keyStr = md5(tempKey)
        val data = hex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        val cipher = javax.crypto.Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(
            javax.crypto.Cipher.DECRYPT_MODE,
            SecretKeySpec(keyStr.toByteArray(Charsets.UTF_8), "AES"),
            IvParameterSpec(keyStr.substring(16).toByteArray(Charsets.UTF_8))
        )
        return String(cipher.doFinal(data), Charsets.UTF_8)
    }

    /** 无填充裸 RSA（照搬 KGCrypto.RsaEncryptNoPadding：数据左对齐进 128 字节，模幂后取 128 字节 hex）。 */
    private fun rsaNoPaddingHex(plain: String): String {
        val der = android.util.Base64.decode(LITE_RSA_KEY, android.util.Base64.DEFAULT)
        val pub = java.security.KeyFactory.getInstance("RSA")
            .generatePublic(java.security.spec.X509EncodedKeySpec(der)) as java.security.interfaces.RSAPublicKey
        val dataBytes = plain.toByteArray(Charsets.UTF_8)
        require(dataBytes.size <= 128) { "pk payload too long" }
        val padded = ByteArray(128)
        dataBytes.copyInto(padded)
        val c = BigInteger(1, padded).modPow(pub.publicExponent, pub.modulus)
        var sig = c.toByteArray()
        if (sig.size > 128) sig = sig.copyOfRange(sig.size - 128, sig.size)
        val out = ByteArray(128)
        sig.copyInto(out, 128 - sig.size)
        return out.joinToString("") { "%02x".format(it) }
    }

    /**
     * 第一步：向酷狗官方接口申请二维码
     */
    suspend fun fetchQrCode(): Result<QrSession> = withContext(Dispatchers.IO) {
        runCatching {
            val clienttime = (System.currentTimeMillis() / 1000).toString()
            if (currentMid.isBlank()) currentMid = generateMid()
            val mid = currentMid

            val params = sortedMapOf(
                "appid" to APPID,
                "clienttime" to clienttime,
                "clientver" to CLIENTVER,
                "dfid" to "-",
                "mid" to mid,
                "plat" to PLAT,
                "qrcode_txt" to "https://h5.kugou.com/apps/loginQRCode/html/index.html?appid=$APPID&",
                "srcappid" to SRC_APPID,
                "type" to "1",
                "uuid" to "-"
            )
            val fullUrl = buildUrlWithSignature("https://login-user.kugou.com/v2/qrcode", params)
            val jsonStr = httpGet(fullUrl, mid, clienttime)
            val json = JSONObject(jsonStr)
            val data = json.optJSONObject("data")
                ?: throw IllegalStateException("酷狗接口返回异常: $jsonStr")

            val qrcode = data.getString("qrcode")
            val targetUrl = data.optString("url").takeIf { it.isNotBlank() }
                ?: "https://h5.kugou.com/apps/loginQRCode/html/index.html?appid=$APPID&qrcode=$qrcode"

            val imgBase64 = data.optString("qrcode_img")
            val bitmap = if (imgBase64.isNotBlank()) {
                runCatching {
                    val cleanBase64 = if (imgBase64.contains(",")) imgBase64.substringAfter(",") else imgBase64
                    val bytes = Base64.decode(cleanBase64, Base64.DEFAULT)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                }.getOrNull() ?: QrCodeUtils.generateQrBitmap(targetUrl, sizePx = 512)
            } else {
                QrCodeUtils.generateQrBitmap(targetUrl, sizePx = 512)
            }

            QrSession(qrcodeKey = qrcode, qrUrl = targetUrl, bitmap = bitmap)
        }
    }

    /**
     * 第二步：轮询检查二维码状态
     */
    suspend fun checkQrStatus(qrcodeKey: String): QrPollResult = withContext(Dispatchers.IO) {
        runCatching {
            val clienttime = (System.currentTimeMillis() / 1000).toString()
            val mid = currentMid

            val params = sortedMapOf(
                "appid" to APPID,
                "clienttime" to clienttime,
                "clientver" to CLIENTVER,
                "dfid" to "-",
                "mid" to mid,
                "plat" to PLAT,
                "qrcode" to qrcodeKey,
                "srcappid" to SRC_APPID,
                "type" to "1",
                "uuid" to "-"
            )
            val fullUrl = buildUrlWithSignature("https://login-user.kugou.com/v2/get_userinfo_qrcode", params)
            val jsonStr = httpGet(fullUrl, mid, clienttime)
            val json = JSONObject(jsonStr)
            val data = json.optJSONObject("data")

            val status = data?.optInt("status", -1) ?: json.optInt("status", -1)

            when (status) {
                1 -> QrPollResult.Waiting
                2 -> QrPollResult.Scanned
                4 -> {
                    val token = data?.optString("token") ?: ""
                    val userid = data?.optString("userid") ?: data?.optLong("userid")?.toString() ?: ""
                    if (token.isBlank() || token == "null" || (userid.toLongOrNull() ?: 0L) <= 0L) {
                        return@runCatching QrPollResult.Error("酷狗返回凭据缺失")
                    }

                    // 提取用户信息
                    val account = fetchUserInfo(token, userid, data)
                    QrPollResult.Success(account)
                }
                0, 3 -> QrPollResult.Expired
                else -> QrPollResult.Waiting
            }
        }.getOrElse {
            QrPollResult.Error(it.message ?: "网络请求失败")
        }
    }

    /**
     * 第三步：获取酷狗用户详细资料与 VIP 资产
     */
    private fun fetchUserInfo(token: String, userId: String, loginData: JSONObject?): MusicAccount {
        var nickname = loginData?.optString("nickname")?.takeIf { it.isNotBlank() } ?: "酷狗音乐用户"
        var avatarUrl = loginData?.optString("pic")?.takeIf { it.isNotBlank() } ?: ""
        var vipType = loginData?.optInt("vip_type", 0) ?: 0
        var vipDesc = if (vipType > 0) "豪华VIP" else "普通用户"
        var expireTimeMs = 0L

        // 尝试进一步拉取详细资料
        runCatching {
            val profileUrl = "https://gateway.kugou.com/v3/user/get_user_info?token=$token&userid=$userId"
            val resp = httpGet(profileUrl, currentMid, (System.currentTimeMillis() / 1000).toString())
            val root = JSONObject(resp)
            val data = root.optJSONObject("data")
            if (data != null) {
                data.optString("nickname").takeIf { it.isNotBlank() }?.let { nickname = it }
                data.optString("pic").takeIf { it.isNotBlank() }?.let { avatarUrl = it }
                val vType = data.optInt("vip_type", vipType)
                if (vType > 0) {
                    vipType = vType
                    vipDesc = data.optString("vip_desc").takeIf { it.isNotBlank() } ?: "VIP会员"
                }
                val exp = data.optLong("vip_end_time", 0L)
                if (exp > 0) expireTimeMs = exp * 1000L
            }
        }

        return MusicAccount(
            platform = MusicPlatform.KUGOU,
            userId = userId,
            nickname = nickname,
            avatarUrl = avatarUrl,
            vipType = vipType,
            vipDesc = vipDesc,
            vipExpireTimeMs = expireTimeMs,
            token = token,
            extra = mapOf(
                "token" to token,
                "userid" to userId,
                "mid" to currentMid,
                "dfid" to (loginData?.optString("dfid")?.takeIf { it.isNotBlank() } ?: "-"),
                "uuid" to "-"
            )
        )
    }

    private fun httpGet(urlStr: String, mid: String = currentMid, clienttime: String = (System.currentTimeMillis() / 1000).toString(), timeoutMs: Int = 10_000): String {
        val conn = URL(urlStr).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "GET"
            conn.connectTimeout = timeoutMs
            conn.readTimeout = timeoutMs
            conn.setRequestProperty("User-Agent", UA)
            conn.setRequestProperty("mid", mid)
            conn.setRequestProperty("clienttime", clienttime)
            conn.setRequestProperty("kg-rc", "1")
            conn.setRequestProperty("kg-thash", "5d816a0")
            conn.setRequestProperty("kg-rec", "1")
            conn.setRequestProperty("kg-rf", "B9EDA08A64250DEFFBCADDEE00F8F25F")
            conn.setRequestProperty("Accept", "application/json, text/plain, */*")

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            return BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}

// probe 1793415845
