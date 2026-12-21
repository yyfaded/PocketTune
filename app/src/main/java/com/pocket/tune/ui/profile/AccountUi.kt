package com.pocket.tune.ui.profile

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Female
import androidx.compose.material.icons.filled.Male
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocket.tune.R
import com.pocket.tune.ui.components.RemoteCover
import com.pocket.tune.ui.theme.aospCjkFontFamily
import kotlin.math.roundToInt

/**
 * 登录平台。与 [com.pocket.tune.auth.MusicPlatform] 对应，
 * 但这里只保留 UI 需要的标识与品牌色（auth 层不依赖 UI）。
 *
 * 用户 2026-10-31：酷狗拆成两个入口 ——「酷狗音乐」与「酷狗音乐概念版」。两者账号
 * 体系同步（同一个酷狗账号），扫码链路也相同，只是登录入口用各自的官方 App 图标
 * 区分；选哪个入口就把对应口味（[kugouFlavor]）记到账号上，首页「我的歌单」标题下
 * 的连接图标按这个口味显示。
 */
enum class LoginPlatform(
    val id: String,
    val labelRes: Int,
    val glyph: String,
    val brand: Color,
    /** 酷狗双入口专用：concept = 酷狗音乐概念版 / music = 酷狗音乐；非酷狗入口为 null。 */
    val kugouFlavor: String? = null,
    /** 有官方品牌图标资源就用真图标，否则回落字母 [glyph]。 */
    val brandIconRes: Int? = null
) {
    KUGOU("kugou", R.string.account_platform_kugou_concept, "K", Color(0xFF2CA2FF),
        kugouFlavor = "concept", brandIconRes = R.drawable.ic_brand_kugou_concept),
    KUGOU_MUSIC("kugou_music", R.string.account_platform_kugou, "K", Color(0xFF2CA2FF),
        kugouFlavor = "music", brandIconRes = R.drawable.ic_brand_kugou_music),
    QQ("qq", R.string.account_platform_qq, "Q", Color(0xFF31C27C), brandIconRes = R.drawable.ic_brand_qq),
    NETEASE("netease", R.string.account_platform_netease, "网", Color(0xFFC20C0C), brandIconRes = R.drawable.ic_brand_netease),
    QISHUI("qishui", R.string.account_platform_qishui, "汽", Color(0xFF111111), brandIconRes = R.drawable.ic_brand_qishui),
    DOUYIN("douyin", R.string.account_platform_douyin, "抖", Color(0xFF161823), brandIconRes = R.drawable.ic_source_douyin),
    KUAISHOU("kuaishou", R.string.account_platform_kuaishou, "快", Color(0xFFFF6600), brandIconRes = R.drawable.ic_source_kuaishou)
}

/** UI 平台标识 → 真实登录平台（酷狗两个入口都走同一条 Kugou 扫码/登录链路）。 */
fun LoginPlatform.toMusicPlatform(): com.pocket.tune.auth.MusicPlatform =
    when (this) {
        LoginPlatform.KUGOU -> com.pocket.tune.auth.MusicPlatform.KUGOU
        LoginPlatform.KUGOU_MUSIC -> com.pocket.tune.auth.MusicPlatform.KUGOU
        LoginPlatform.QQ -> com.pocket.tune.auth.MusicPlatform.QQ_MUSIC
        LoginPlatform.NETEASE -> com.pocket.tune.auth.MusicPlatform.NETEASE
        LoginPlatform.QISHUI -> com.pocket.tune.auth.MusicPlatform.QISHUI
        LoginPlatform.DOUYIN -> com.pocket.tune.auth.MusicPlatform.DOUYIN
        LoginPlatform.KUAISHOU -> com.pocket.tune.auth.MusicPlatform.KUAISHOU
    }

/** 真实登录平台 → UI 平台标识。 */
fun com.pocket.tune.auth.MusicPlatform.toLoginPlatform(): LoginPlatform =
    when (this) {
        com.pocket.tune.auth.MusicPlatform.KUGOU -> LoginPlatform.KUGOU
        com.pocket.tune.auth.MusicPlatform.QQ_MUSIC -> LoginPlatform.QQ
        com.pocket.tune.auth.MusicPlatform.NETEASE -> LoginPlatform.NETEASE
        com.pocket.tune.auth.MusicPlatform.QISHUI -> LoginPlatform.QISHUI
        com.pocket.tune.auth.MusicPlatform.DOUYIN -> LoginPlatform.DOUYIN
        com.pocket.tune.auth.MusicPlatform.KUAISHOU -> LoginPlatform.KUAISHOU
    }

/**
 * 登录返回的真实账号 → 「我的」页头部展示模型。
 * 真实凭据（token/cookie）留在 [com.pocket.tune.auth.MusicAccount] 里给接口用，
 * 这里只搬运界面需要的展示字段。
 */
fun com.pocket.tune.auth.MusicAccount.toAccountProfile(): AccountProfile = AccountProfile(
    nickname = nickname.ifBlank { userId },
    avatarPath = avatarUrl.ifBlank { null },
    gender = 0,
    level = level.takeIf { it > 0 },
    vip = isVip,
    platform = if (platform == com.pocket.tune.auth.MusicPlatform.KUGOU && extra["kugou_app_flavor"] == "music") {
        LoginPlatform.KUGOU_MUSIC
    } else platform.toLoginPlatform()
)

/**
 * 「我的」页头部展示的账号信息。真实数据由登录接口回填，UI 只读这个模型。
 */
@Immutable
data class AccountProfile(
    val nickname: String,
    val avatarPath: String? = null,
    /** 0 未知 / 1 男 / 2 女 */
    val gender: Int = 0,
    val level: Int? = null,
    val vip: Boolean = false,
    val platform: LoginPlatform = LoginPlatform.KUGOU
)

/**
 * 会话内存态。接口接入前用它驱动界面：登录成功写入、退出登录清空。
 * 换成真实实现时只要保持这两个方法，UI 一行都不用改。
 */
object AccountSession {
    var profile by mutableStateOf<AccountProfile?>(null)
        private set

    fun signIn(profile: AccountProfile) {
        this.profile = profile
    }

    fun signOut() {
        profile = null
    }
}

/**
 * 头部账号区：未登录是一颗「登录」胶囊；登录后是 [昵称][头像]。
 * 名字宽度由调用方按剩余空间给出，超出后两侧渐隐并循环滚动。
 */
@Composable
fun AccountBlock(
    profile: AccountProfile?,
    nameMaxWidth: Dp,
    animateName: Boolean,
    onLogin: () -> Unit,
    onAccount: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (profile == null) {
        LoginPill(onClick = onLogin, modifier = modifier)
        return
    }
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        MarqueeName(
            text = profile.nickname,
            maxWidth = nameMaxWidth,
            animate = animateName
        )
        Spacer(Modifier.width(10.dp))
        AccountAvatar(profile = profile, size = 48.dp, onClick = onAccount)
    }
}

@Composable
private fun LoginPill(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .height(32.dp)
            .clip(CircleShape)
            .background(profileCardColor(MaterialTheme.colorScheme))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Default.Person,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(15.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = stringResource(R.string.profile_login),
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            fontFamily = aospCjkFontFamily(),
            maxLines = 1
        )
    }
}

/**
 * 昵称：按像素宽度判断是否溢出（不按字数），溢出时两侧 18dp alpha 渐隐 + 双份文本无缝循环。
 * 短名字完全静止，也不加渐隐。
 */
@Composable
fun MarqueeName(
    text: String,
    maxWidth: Dp,
    animate: Boolean,
    modifier: Modifier = Modifier,
    // 用户 2026-10-25：「我的」页头部用户名要当主标题用，字号/字重可调；默认保持原样。
    fontSize: TextUnit = 15.sp,
    fontWeight: FontWeight = FontWeight.Medium
) {
    val style = MaterialTheme.typography.bodyLarge.copy(
        fontSize = fontSize,
        lineHeight = fontSize * (20f / 15f),
        fontWeight = fontWeight,
        fontFamily = aospCjkFontFamily()
    )
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val textWidthPx = measurer.measure(
        AnnotatedString(text),
        style = style,
        maxLines = 1
    ).size.width
    val textWidth = with(density) { textWidthPx.toDp() }
    val overflow = textWidth > maxWidth + 0.5.dp
    val gap = 40.dp
    val gapPx = with(density) { gap.toPx() }
    val travelPx = textWidthPx + gapPx

    val offsetPx = if (overflow && animate) {
        val speedPxPerSecond = with(density) { 26.dp.toPx() }
        val travelMs = (travelPx / speedPxPerSecond * 1000f).roundToInt().coerceIn(1800, 12_000)
        val pauseMs = 900
        val total = (travelMs + pauseMs * 2).coerceAtLeast(2400)
        val transition = rememberInfiniteTransition(label = "accountNameMarquee")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(
                animation = keyframes {
                    durationMillis = total
                    0f at 0 using LinearEasing
                    0f at pauseMs
                    -travelPx at pauseMs + travelMs
                    -travelPx at total
                },
                repeatMode = RepeatMode.Restart
            ),
            label = "accountNameOffset"
        )
        value
    } else {
        0f
    }

    val contentWidth = if (overflow) textWidth * 2 + gap else textWidth
    val fadeWidth = 18.dp
    val fadeFraction = with(density) { (fadeWidth / maxWidth).coerceIn(0f, 0.35f) }

    Box(
        modifier
            .width(if (overflow) maxWidth else textWidth)
            // 用户 2026-10-25：视口高度跟随字号（行高 + 2dp；15sp 时 = 22dp，与原版一致）。
            // 原来写死 22dp，放大字号后的用户名会被拦腰硬切出一条「分割线」。
            .height(fontSize.value.dp * (20f / 15f) + 2.dp)
            .clipToBounds()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                if (overflow) {
                    drawRect(
                        brush = Brush.horizontalGradient(
                            0f to Color.Transparent,
                            fadeFraction to Color.Black,
                            1f - fadeFraction to Color.Black,
                            1f to Color.Transparent
                        ),
                        blendMode = BlendMode.DstIn
                    )
                }
            }
    ) {
        Row(
            Modifier
                .width(contentWidth)
                .graphicsLayer { translationX = offsetPx },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = text,
                style = style,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Visible
            )
            if (overflow) {
                Spacer(Modifier.width(gap))
                Text(
                    text = text,
                    style = style,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Visible
                )
            }
        }
    }
}

@Composable
fun AccountAvatar(
    profile: AccountProfile,
    size: Dp,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val clickModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onClick
        )
    } else {
        Modifier
    }
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .then(clickModifier)
    ) {
        if (!profile.avatarPath.isNullOrBlank()) {
            // 头像可能是远端 URL（扫码登录直接给的高清头像地址），走下载缓存再解码。
            RemoteCover(
                path = profile.avatarPath,
                modifier = Modifier.fillMaxSize(),
                corner = size / 2
            )
        } else {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            listOf(
                                profile.platform.brand.copy(alpha = 0.92f),
                                profile.platform.brand.copy(alpha = 0.62f)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = profile.nickname.take(1).uppercase(),
                    color = Color.White,
                    fontSize = (size.value * 0.40f).sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }
    }
}

/** 性别 / 等级 / VIP 徽章，右对齐到名字右端，落在副标题那一行，不额外占高度。 */
@Composable
fun AccountBadges(profile: AccountProfile, modifier: Modifier = Modifier) {
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (profile.gender == 1 || profile.gender == 2) {
            BadgeChip(
                icon = if (profile.gender == 1) Icons.Default.Male else Icons.Default.Female,
                text = stringResource(
                    if (profile.gender == 1) R.string.account_gender_male
                    else R.string.account_gender_female
                )
            )
        }
        profile.level?.let { level ->
            BadgeChip(text = stringResource(R.string.account_level, level))
        }
        if (profile.vip) {
            BadgeChip(
                icon = Icons.Default.WorkspacePremium,
                text = stringResource(R.string.account_vip),
                accent = true
            )
        }
    }
}

@Composable
private fun BadgeChip(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    accent: Boolean = false
) {
    val tint = if (accent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier
            .height(19.dp)
            .clip(CircleShape)
            .background(
                if (accent) MaterialTheme.colorScheme.primary.copy(alpha = 0.13f)
                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f)
            )
            .padding(horizontal = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(11.dp)
            )
            Spacer(Modifier.width(3.dp))
        }
        Text(
            text = text,
            color = tint,
            fontSize = 10.sp,
            lineHeight = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}
