package com.pocket.tune.auth

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONObject

/**
 * 已登录音乐账号凭证本地持久化存储
 */
class AccountStorage internal constructor(private val prefs: SharedPreferences) {

    constructor(context: Context) : this(
        context.getSharedPreferences("pocket_tune_music_accounts", Context.MODE_PRIVATE)
    )

    init {
        synchronized(migrationLock) {
            val editor = prefs.edit()
            for (platform in MusicPlatform.entries) {
                val oldKey = "account_" + platform.id
                val raw = prefs.getString(oldKey, null) ?: continue
                val account = decode(raw, platform) ?: continue
                val newKey = storageKey(account.key)
                if (!prefs.contains(newKey)) editor.putString(newKey, raw)
                editor.remove(oldKey)
            }
            editor.apply()
        }
    }

    private fun storageKey(key: MusicAccountKey) = "$PREFIX${key.platform.id}:${key.userId}"

    fun saveAccount(account: MusicAccount) {
        accountEditor(account).apply()
    }

    /** Durably store a provider-confirmed account before exposing login success. */
    internal fun commitConfirmedAccount(account: MusicAccount): Boolean = synchronized(migrationLock) {
        val key = storageKey(account.key)
        val previous = prefs.getString(key, null)
        if (accountEditor(account).commit()) {
            true
        } else {
            // A failed SharedPreferences commit already changed its in-memory map.
            prefs.edit().putString(key, previous).apply()
            false
        }
    }

    private fun accountEditor(account: MusicAccount): SharedPreferences.Editor {
        val json = JSONObject().apply {
            put("platform", account.platform.id)
            put("userId", account.userId)
            put("nickname", account.nickname)
            put("avatarUrl", account.avatarUrl)
            put("vipType", account.vipType)
            put("vipDesc", account.vipDesc)
            put("vipExpireTimeMs", account.vipExpireTimeMs)
            // 等级与听歌资产也要存：否则重启后「我的」页的 Lv 徽章会凭空消失。
            put("level", account.level)
            put("listenSongsCount", account.listenSongsCount)
            put("listenDurationHours", account.listenDurationHours)
            put("token", account.token)
            put("loginTimeMs", account.loginTimeMs)

            val extraJson = JSONObject()
            account.extra.forEach { (k, v) -> extraJson.put(k, v) }
            put("extra", extraJson)
        }

        return prefs.edit().putString(storageKey(account.key), json.toString())
    }

    private fun decode(raw: String, platform: MusicPlatform): MusicAccount? {
        return runCatching {
            val json = JSONObject(raw)
            val extraObj = json.optJSONObject("extra")
            val extraMap = mutableMapOf<String, String>()
            extraObj?.keys()?.forEach { key ->
                extraMap[key] = extraObj.optString(key, "")
            }

            val rawAvatar = json.optString("avatarUrl", "")
            val avatarUrl = if (platform == MusicPlatform.QISHUI &&
                (rawAvatar.trimStart().startsWith("{") || rawAvatar.trimStart().startsWith("["))
            ) {
                QishuiAuthService.extractQishuiImageUrl(rawAvatar).orEmpty()
            } else {
                rawAvatar
            }

            MusicAccount(
                platform = platform,
                userId = json.optString("userId", ""),
                nickname = json.optString("nickname", "已登录用户"),
                avatarUrl = avatarUrl,
                vipType = json.optInt("vipType", 0),
                vipDesc = json.optString("vipDesc", "普通用户"),
                vipExpireTimeMs = json.optLong("vipExpireTimeMs", 0L),
                level = json.optInt("level", 0),
                listenSongsCount = json.optInt("listenSongsCount", 0),
                listenDurationHours = json.optInt("listenDurationHours", 0),
                token = json.optString("token", ""),
                extra = extraMap,
                loginTimeMs = json.optLong("loginTimeMs", System.currentTimeMillis())
            )
        }.getOrNull()
    }

    fun getAllAccounts(): Map<MusicAccountKey, MusicAccount> = prefs.all.asSequence()
        .filter { (key, _) -> key.startsWith(PREFIX) }
        .mapNotNull { (key, value) ->
            val platformId = key.removePrefix(PREFIX).substringBefore(':')
            val platform = MusicPlatform.entries.firstOrNull { it.id == platformId }
            if (value is String && platform != null) decode(value, platform) else null
        }
        .sortedWith(compareBy<MusicAccount> { it.platform.ordinal }.thenBy { it.loginTimeMs }.thenBy { it.userId })
        .associateBy { it.key }

    fun removeAccount(key: MusicAccountKey) {
        prefs.edit().remove(storageKey(key)).apply()
    }

    private companion object {
        const val PREFIX = "account_v2:"
        val migrationLock = Any()
    }
}
