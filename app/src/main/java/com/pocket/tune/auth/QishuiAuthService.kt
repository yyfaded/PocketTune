package com.pocket.tune.auth

import android.graphics.Bitmap
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.math.BigInteger
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.spec.PKCS8EncodedKeySpec
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.ECGenParameterSpec

/**
 * 汽水音乐（抖音扫码授权）登录服务
 *
 * 用户 2026-10-31：协议移植自 GSQZ/qishui-music-api（MIT License，【✅ 能用】，
 * https://github.com/GSQZ/qishui-music-api ），从 TypeScript/Node 移植为 Kotlin：
 *
 * 1. getQrCode()   → GET open.douyin.com/oauth/get_qrcode/（aid=1128 车机授权）
 * 2. checkQrStatus → GET open.douyin.com/oauth/check_qrcode/（new/scanned/confirmed/expired/refused）
 *    confirmed 后：access/code/get → get_access_ticket（bd-ticket-guard：P-256 CSR）→ /me/info/
 * 3. 登录成功拿到 ticket + guard 凭据与账号资料（昵称/头像/会员）
 *
 */
class QishuiAuthService {

    data class QishuiDevice(val deviceId: String)

    data class QrSession(
        val token: String,
        val bitmap: Bitmap
    )

    sealed interface QrPollResult {
        data object Waiting : QrPollResult
        data object Scanned : QrPollResult
        data class Success(val account: MusicAccount) : QrPollResult
        data object Expired : QrPollResult
        data object TransientError : QrPollResult
        data class Error(val message: String) : QrPollResult
    }

    companion object {
        private const val UA = "LunaOpenSDK/1.0.10"
        private const val CLIENT_KEY = "aw4bbxfujo741d09"
        internal const val PREFIX = "/api/luna/v1/platform"
        private const val QR_SIGNATURE = "cf9024ea72d9c71813238b13ea107a3d"
        private val APP_IDENTITY = md5("com.luna.music.car")

        private const val SCOPE = ("user_info,luna.openapi.platform.interaction," +
            "luna.openapi.platform.me_tab,luna.commerce.openapi_platform.vip_info")
        private const val CUSTOMIZE = "{\"source\":\"pc_auth\",\"not_skip_confirm\":\"true\"}"

        private fun md5(input: String): String {
            val md = MessageDigest.getInstance("MD5")
            return md.digest(input.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
        }

        /**
         * 汽水 / 抖音开放平台接口的头像与封面字段（medium_avatar_url / url_cover / cover_url 等）
         * 可能是嵌套 JSONObject（含 urls / uri / template_prefix / need_complete_url）、JSONArray、
         * 已被序列化为 JSON 文本的字符串，或直接的 https URL。统一在此解包出真实图片地址。
         */
        internal fun extractQishuiImageUrl(value: Any?): String? {
            when (value) {
                null, JSONObject.NULL -> return null
                is String -> {
                    val trimmed = value.trim()
                    if (trimmed.isEmpty() || trimmed == "null") return null
                    if (trimmed.startsWith("{")) {
                        return runCatching { extractQishuiImageUrl(JSONObject(trimmed)) }.getOrNull()
                    }
                    if (trimmed.startsWith("[")) {
                        return runCatching { extractQishuiImageUrl(JSONArray(trimmed)) }.getOrNull()
                    }
                    return normalizeHttpsUrl(trimmed)
                }
                is JSONArray -> {
                    for (i in 0 until value.length()) {
                        extractQishuiImageUrl(value.opt(i))?.let { return it }
                    }
                    return null
                }
                is JSONObject -> {
                    for (directKey in listOf("url", "main_url", "thumb_url")) {
                        val direct = value.optString(directKey, "").trim()
                        normalizeHttpsUrl(direct)?.let { return it }
                    }
                    val urlsArray = value.optJSONArray("urls") ?: value.optJSONArray("url_list")
                    var candidate: String? = null
                    if (urlsArray != null) {
                        for (i in 0 until urlsArray.length()) {
                            val raw = urlsArray.optString(i, "").trim()
                            val normalized = normalizeHttpsUrl(raw)
                            if (normalized != null) {
                                candidate = normalized
                                break
                            }
                        }
                    }
                    if (candidate == null) return null
                    val uri = value.optString("uri", "").trim().takeIf { it.isNotEmpty() && it != "null" }
                        ?: return candidate
                    val parsed = runCatching { URI(candidate) }.getOrNull() ?: return candidate
                    val path = parsed.path.orEmpty().trimEnd('/')
                    if (path.isNotEmpty() && path != "/img") return candidate
                    val templatePrefix = value.optString("template_prefix", "").trim()
                        .takeIf { it.isNotEmpty() && it != "null" }
                    val suffix = when {
                        templatePrefix != null -> "~$templatePrefix-resize:400:400.image"
                        uri.contains('.') -> ""
                        else -> "~c5_400x400.jpeg"
                    }
                    val trimmedBase = candidate.trimEnd('/')
                    return if (path == "/img") "$trimmedBase/$uri$suffix" else "$trimmedBase/img/$uri$suffix"
                }
                else -> return null
            }
        }

        private fun normalizeHttpsUrl(raw: String): String? {
            if (raw.startsWith("https://")) return raw
            if (raw.startsWith("http://")) return "https://" + raw.removePrefix("http://")
            return null
        }
    }

    /** 授权页公共参数（顺序照搬参考实现，保证与官方请求逐字段一致）。 */
    private fun qrParams(): String = listOf(
        "aid" to "1128",
        "client_key" to CLIENT_KEY,
        "scope" to SCOPE,
        "state" to "",
        "next" to "",
        "jump_type" to "native",
        "optional_scope_check" to "",
        "optional_scope_uncheck" to "",
        "customize_params" to CUSTOMIZE,
        "source_from" to "native",
        "device_platform" to "android",
        "app_identity" to APP_IDENTITY,
        "signature" to QR_SIGNATURE
    ).joinToString("&") { (k, v) -> "$k=${URLEncoder.encode(v, "UTF-8")}" }

    /** 车机平台公共参数（open.qishui.com / open.douyin.com 的 luna 接口用）。 */
    internal fun lunaParams(deviceId: String): String {
        val common = linkedMapOf(
            "aid" to "765213",
            "app_id" to "765213",
            "app_name" to "byte_autoservice_lite",
            "version_code" to "100010",
            "version_name" to "1.0.10",
            "channel" to "bydSong",
            "sdk_aid" to "753999",
            "caller_name" to "luna_open_sdk",
            "sdk_version_code" to "100000100",
            "sdk_version_name" to "0.0.1",
            "sdk_channel" to "Test",
            "vehicle_type" to "BYD",
            "device_brand" to "BYD",
            "device_type" to "BYD",
            "device_platform" to "android",
            "resolution" to "1920x1080",
            "os_version" to "13",
            "ac" to "wifi"
        )
        common["device_id"] = deviceId
        common["did"] = deviceId
        common["iid"] = deviceId
        common["vehicle_id"] = "qishui-$deviceId"
        common["_timestamp"] = (System.currentTimeMillis() / 1000).toString()
        common["_nonce"] = (0..65535).random().toString()
        return common.entries.joinToString("&") { (k, v) -> "$k=${URLEncoder.encode(v, "UTF-8")}" }
    }

    /** 第一步：申请抖音授权二维码（返回 token + base64 PNG）。 */
    suspend fun getQrCode(): Result<QrSession> = withContext(Dispatchers.IO) {
        runCatching {
            val jsonStr = httpGet("https://open.douyin.com/oauth/get_qrcode/?${qrParams()}")
            val data = qishuiResponseData(JSONObject(jsonStr))
            val token = data.optString("token").takeIf { it.isNotBlank() }
                ?: throw IllegalStateException("授权二维码缺失")
            val qrBase64 = data.optString("qrcode").takeIf { it.isNotBlank() }
                ?: throw IllegalStateException("授权二维码缺失")
            val bytes = Base64.decode(qrBase64.substringAfter(','), Base64.DEFAULT)
            val bitmap = QrCodeUtils.decodeImageBytesToBitmap(bytes) ?: error("二维码图片解码失败")
            QrSession(token = token, bitmap = bitmap)
        }
    }

    /** 第二步：轮询授权状态；confirmed 时完成 access-code → ticket → 账号资料 三步交换。 */
    suspend fun checkQrStatus(token: String, device: QishuiDevice): QrPollResult = withContext(Dispatchers.IO) {
        runCatching {
            val url = "https://open.douyin.com/oauth/check_qrcode/?${qrParams()}" +
                "&token=${URLEncoder.encode(token, "UTF-8")}" +
                "&timestamp=${System.currentTimeMillis()}"
            val json = JSONObject(httpGet(url))
            val data = qishuiResponseData(json)
            when (data.optString("status")) {
                "new" -> QrPollResult.Waiting
                "scanned" -> QrPollResult.Scanned
                "expired" -> QrPollResult.Expired
                "refused" -> QrPollResult.Error("你在抖音上拒绝了授权")
                "confirmed" -> confirmLogin(data.optString("code").ifBlank { data.optString("auth_code") }, device)
                else -> QrPollResult.Error("汽水未返回有效的扫码状态")
            }
        }.getOrElse { error ->
            if (error is IOException) QrPollResult.TransientError
            else QrPollResult.Error(error.message ?: "网络请求失败")
        }
    }

    /** confirmed 后的三步交换：授权码 → access_code → ticket（guard）→ 账号资料。 */
    private fun confirmLogin(authCode: String, device: QishuiDevice): QrPollResult {
        if (authCode.isBlank()) return QrPollResult.Error("授权码缺失")

        // ① access_code
        val accessJson = JSONObject(
            httpGet("https://open.qishui.com$PREFIX/access/code/get/?${lunaParams(device.deviceId)}" +
                "&auth_code=${URLEncoder.encode(authCode, "UTF-8")}")
        )
        val access = qishuiResponseData(accessJson)
        val accessCode = access.optString("access_code").takeIf { it.isNotBlank() }
            ?: return QrPollResult.Error("access_code 缺失")
        val openId = access.optString("open_id").ifBlank { access.optString("open_uid") }

        // ② ticket（bd-ticket-guard：生成 P-256 密钥对 + CSR，换取 ticket 与服务端证书）
        val guard = createGuard()
        val ticketConn = URL(
            "https://open-client.douyin.com/passport/open/get_access_ticket/?aid=1128" +
                "&client_key=$CLIENT_KEY&device_platform=android"
        ).openConnection() as HttpURLConnection
        val serverData: String
        try {
            ticketConn.instanceFollowRedirects = false
            ticketConn.requestMethod = "POST"
            ticketConn.connectTimeout = 25_000
            ticketConn.readTimeout = 25_000
            ticketConn.doOutput = true
            ticketConn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            ticketConn.setRequestProperty("User-Agent", UA)
            ticketConn.setRequestProperty("bd-ticket-guard-version", "1")
            ticketConn.setRequestProperty("bd-ticket-guard-client-csr", guard.csr)
            ticketConn.outputStream.use { out ->
                out.write("access_code=${URLEncoder.encode(accessCode, "UTF-8")}&open_id=${URLEncoder.encode(openId, "UTF-8")}".toByteArray(Charsets.UTF_8))
            }
            val code = ticketConn.responseCode
            if (code !in 200..299) return QrPollResult.Error("票据交换失败(HTTP $code)")
            val body = BufferedReader(InputStreamReader(ticketConn.inputStream, Charsets.UTF_8)).use { it.readText() }
            qishuiResponseData(JSONObject(body))
            serverData = ticketConn.getHeaderField("bd-ticket-guard-server-data")
                ?: return QrPollResult.Error("票据响应缺少 guard 数据")
        } finally {
            ticketConn.disconnect()
        }
        val guardData = JSONObject(
            String(Base64.decode(serverData, Base64.DEFAULT), Charsets.UTF_8)
        )
        val ticket = guardData.optString("ticket").takeIf { it.isNotBlank() }
            ?: return QrPollResult.Error("票据缺失")
        val tsSign = guardData.optString("ts_sign")
        val cert = encodedCertificate(guardData.getString("client_cert"))
        val path = "/me/info/"
        val infoJson = JSONObject(httpPostJson(
            "https://open.douyin.com$PREFIX$path?${lunaParams(device.deviceId)}",
            JSONObject().put("common_params", JSONObject()).toString(),
            guardHeaders(ticket, tsSign, cert, guard.privateKey, path)
        ))
        val user = qishuiResponseData(infoJson).optJSONObject("my_info")
            ?: return QrPollResult.Error("汽水未返回账号资料")
        val userId = user.optString("id").takeIf { it.isNotBlank() }
            ?: return QrPollResult.Error("汽水未识别账号")
        val isVip = user.optBoolean("is_vip", false)

        val avatarUrl = listOf(
            "medium_avatar_url",
            "large_avatar_url",
            "avatar_url",
            "thumb_avatar_url",
            "url_avatar",
            "avatar_larger",
            "avatar_medium",
            "avatar_thumb"
        ).firstNotNullOfOrNull { key -> extractQishuiImageUrl(user.opt(key)) }.orEmpty()

        val account = MusicAccount(
            platform = MusicPlatform.QISHUI,
            userId = userId,
            nickname = user.optString("nickname")
                .ifBlank { user.optString("nick_name") }
                .ifBlank { "汽水音乐用户" },
            avatarUrl = avatarUrl,
            vipType = if (isVip) 1 else 0,
            vipDesc = if (isVip) "汽水VIP" else "普通用户",
            token = ticket,
            extra = mapOf(
                "access_code" to accessCode,
                "open_id" to openId,
                "device_id" to device.deviceId,
                "guard_key" to guard.guardKey,
                "guard_cert" to cert,
                "guard_ts_sign" to tsSign
            )
        )
        return QrPollResult.Success(account)
    }

    internal fun authorizedHeaders(account: MusicAccount, path: String): Map<String, String> {
        val pem = account.extra.getValue("guard_key")
        val key = Base64.decode(
            pem.substringAfter("-----BEGIN PRIVATE KEY-----").substringBefore("-----END PRIVATE KEY-----"),
            Base64.DEFAULT
        )
        val privateKey = KeyFactory.getInstance("EC").generatePrivate(PKCS8EncodedKeySpec(key))
        return guardHeaders(
            account.token, account.extra.getValue("guard_ts_sign"),
            encodedCertificate(account.extra.getValue("guard_cert")), privateKey, path
        )
    }

    private fun encodedCertificate(cert: String): String {
        if (cert.startsWith("-----BEGIN")) {
            return Base64.encodeToString(cert.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        }
        // Older installs sometimes stored a double-encoded certificate.
        val inner = runCatching { String(Base64.decode(cert, Base64.DEFAULT), Charsets.UTF_8) }.getOrNull()
        val innerIsEncodedCertificate = inner != null && runCatching {
            String(Base64.decode(inner, Base64.DEFAULT), Charsets.UTF_8).startsWith("-----BEGIN")
        }.getOrDefault(false)
        return if (innerIsEncodedCertificate) requireNotNull(inner) else cert
    }

    private fun guardHeaders(
        ticket: String, tsSign: String, cert: String, privateKey: PrivateKey, path: String
    ): Map<String, String> {
        val timestamp = System.currentTimeMillis() / 1000
        val request = "ticket=$ticket&path=$PREFIX$path&timestamp=$timestamp"
        val signature = Signature.getInstance("SHA256withECDSA").run {
            initSign(privateKey)
            update(request.toByteArray(Charsets.UTF_8))
            sign()
        }
        val clientData = JSONObject()
            .put("ts_sign", tsSign)
            .put("req_content", "ticket,path,timestamp")
            .put("req_sign", Base64.encodeToString(signature, Base64.NO_WRAP))
            .put("timestamp", timestamp)
        return mapOf(
            "access-token" to ticket,
            "bd-ticket-guard-version" to "1",
            "bd-ticket-guard-client-cert" to cert,
            "bd-ticket-guard-client-data" to Base64.encodeToString(
                clientData.toString().toByteArray(Charsets.UTF_8), Base64.NO_WRAP
            )
        )
    }

    /** Generates a fresh key pair for this user-authorized login. */
    private fun createGuard(): Guard {
        val generator = KeyPairGenerator.getInstance("EC")
        generator.initialize(ECGenParameterSpec("secp256r1"))
        val pair = generator.generateKeyPair()
        val pemBase64 = Base64.encodeToString(createQishuiCertificateRequest(pair), Base64.NO_WRAP)
        val csr = Base64.encodeToString(
            ("-----BEGIN CERTIFICATE REQUEST-----\n" +
                pemBase64.chunked(64).joinToString("\n") +
                "\n-----END CERTIFICATE REQUEST-----\n").toByteArray(Charsets.UTF_8),
            Base64.NO_WRAP
        )
        val pkcs8Pem = Base64.encodeToString(pair.private.encoded, Base64.NO_WRAP)
        return Guard(
            privateKey = pair.private,
            csr = csr,
            guardKey = "-----BEGIN PRIVATE KEY-----\n$pkcs8Pem\n-----END PRIVATE KEY-----"
        )
    }

    private class Guard(val privateKey: java.security.PrivateKey, val csr: String, val guardKey: String)

    internal fun httpGet(urlStr: String, headers: Map<String, String> = emptyMap()): String =
        httpRaw(urlStr, method = "GET", headers = headers, body = null)

    internal fun httpPostJson(urlStr: String, bodyJson: String, headers: Map<String, String>): String =
        httpRaw(urlStr, method = "POST", headers = headers + mapOf("Content-Type" to "application/json"), body = bodyJson.toByteArray(Charsets.UTF_8))

    private fun httpRaw(urlStr: String, method: String, headers: Map<String, String>, body: ByteArray?): String {
        val conn = URL(urlStr).openConnection() as HttpURLConnection
        try {
            conn.instanceFollowRedirects = false
            conn.requestMethod = method
            conn.connectTimeout = 25_000
            conn.readTimeout = 25_000
            conn.setRequestProperty("User-Agent", UA)
            headers.forEach { (k, v) -> conn.setRequestProperty(k, v) }
            if (body != null) {
                conn.doOutput = true
                conn.outputStream.use { it.write(body) }
            }
            val code = conn.responseCode
            if (code !in 200..299) throw IllegalStateException("汽水接口 HTTP $code")
            return BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}

internal class QishuiResponseException(val code: Int) : IllegalStateException("汽水音乐接口错误（$code）")

/** The QR and library hosts return both direct and nested envelopes. */
internal fun qishuiResponseData(response: JSONObject): JSONObject {
    val envelope = response.optJSONObject("data")
    val payload = envelope?.optJSONObject("data")
    for (entry in listOfNotNull(response, envelope, payload)) {
        for (field in listOf("err_no", "error_code")) {
            val code = entry.optInt(field)
            if (code != 0) throw QishuiResponseException(code)
        }
    }
    return payload ?: envelope ?: response
}

/** Builds the PKCS#10 request verified by the ticket service. */
internal fun createQishuiCertificateRequest(pair: KeyPair): ByteArray {
    fun der(tag: Int, vararg values: ByteArray): ByteArray {
        val content = values.fold(byteArrayOf()) { output, value -> output + value }
        val length = when {
            content.size < 128 -> byteArrayOf(content.size.toByte())
            content.size < 256 -> byteArrayOf(0x81.toByte(), content.size.toByte())
            else -> byteArrayOf(0x82.toByte(), (content.size shr 8).toByte(), content.size.toByte())
        }
        return byteArrayOf(tag.toByte()) + length + content
    }
    val subject = der(0x30, *listOf(3 to "bd-ticket-guard", 11 to "", 10 to "").map { (id, value) ->
        der(0x31, der(0x30, der(6, byteArrayOf(0x55, 0x04, id.toByte())), der(12, value.toByteArray())))
    }.toTypedArray())
    val info = der(0x30, der(2, byteArrayOf(0)), subject, pair.public.encoded, der(0xA0))
    val algorithm = der(0x30, der(6, byteArrayOf(0x2a, 0x86.toByte(), 0x48, 0xce.toByte(), 0x3d, 0x04, 0x03, 0x02)))
    val signature = Signature.getInstance("SHA256withECDSA").run {
        initSign(pair.private)
        update(info)
        sign()
    }
    return der(0x30, info, algorithm, der(3, byteArrayOf(0), signature))
}
