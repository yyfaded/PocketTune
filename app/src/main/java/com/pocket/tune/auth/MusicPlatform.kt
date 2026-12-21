package com.pocket.tune.auth

/**
 * 支持扫码登录的音乐平台枚举
 */
enum class MusicPlatform(
    val id: String,
    val displayName: String,
    val brandColorHex: Long
) {
    KUGOU(
        id = "kugou",
        displayName = "酷狗音乐",
        brandColorHex = 0xFF0084FF
    ),
    QQ_MUSIC(
        id = "qqmusic",
        displayName = "QQ音乐",
        brandColorHex = 0xFF31C27C
    ),
    NETEASE(
        id = "netease",
        displayName = "网易云音乐",
        brandColorHex = 0xFFE60026
    ),
    QISHUI(
        id = "qishui",
        displayName = "汽水音乐",
        brandColorHex = 0xFF111111
    ),
    DOUYIN("douyin", "抖音", 0xFF161823),
    KUAISHOU("kuaishou", "快手", 0xFFFF6600);

    companion object {
        fun fromId(id: String): MusicPlatform = entries.firstOrNull { it.id == id } ?: KUGOU
    }
}
