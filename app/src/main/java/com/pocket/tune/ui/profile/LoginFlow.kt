package com.pocket.tune.ui.profile

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import com.pocket.tune.ui.home.pressSpringScale
import kotlin.math.roundToInt
import com.pocket.tune.ui.components.PocketToast as Toast
import androidx.compose.material.icons.filled.Download
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.LayoutDirection
import com.hakim.liquify.Backdrop
import com.hakim.liquify.backdrops.layerBackdrop
import com.hakim.liquify.backdrops.rememberLayerBackdrop
import com.hakim.liquify.interaction.rememberInteractiveHighlight
import com.hakim.liquify.liquify
import com.hakim.liquify.material.GlassMaterial
import com.hakim.liquify.material.LocalGlassMaterial
import com.pocket.tune.R
import com.pocket.tune.auth.AuthStatus
import androidx.compose.runtime.saveable.rememberSaveable
import com.pocket.tune.auth.QQMusicAuthService
import com.pocket.tune.auth.canReuseOnQqScreenEntry
import com.pocket.tune.ui.theme.aospCjkFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/** 登录平台选择弹窗，材质和拖动交互与账号弹窗一致。 */
@Composable
fun PlatformPickerDialog(
    uiMaterialMode: Int,
    backdrop: Backdrop?,
    progress: Animatable<Float, AnimationVector1D>,
    onDismiss: () -> Unit,
    onPick: (LoginPlatform) -> Unit
) {
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }

    fun dismiss() {
        if (closing) return
        closing = true
        scope.launch {
            progress.animateTo(0f, spring(dampingRatio = 1f, stiffness = 620f))
            onDismiss()
        }
    }

    LaunchedEffect(Unit) { progress.animateTo(1f, spring(dampingRatio = 1f, stiffness = 522f)) }
    BackHandler { dismiss() }

    ProfilePickerSurface(uiMaterialMode, backdrop, progress, onDismiss = ::dismiss) { rowFill, titleColor, subColor ->
    Column(Modifier.fillMaxWidth()
        .heightIn(max = (LocalConfiguration.current.screenHeightDp.dp - 72.dp).coerceAtLeast(200.dp))
        .padding(top = 22.dp, bottom = 12.dp)) {
        Text(
            text = stringResource(R.string.account_login_title),
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 17.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = titleColor,
            fontFamily = aospCjkFontFamily(),
            modifier = Modifier.padding(horizontal = 24.dp)
        )
        Text(
            text = stringResource(R.string.account_login_hint),
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight(500)),
            color = subColor,
            fontFamily = aospCjkFontFamily(),
            modifier = Modifier.padding(start = 24.dp, top = 6.dp, end = 24.dp, bottom = 14.dp)
        )

        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            LoginPlatform.entries.filterNot {
                it == LoginPlatform.DOUYIN || it == LoginPlatform.KUAISHOU
            }.forEach { platform ->
                PlatformRow(
                    platform = platform,
                    fill = rowFill,
                    titleColor = titleColor,
                    subColor = subColor,
                    onClick = {
                        if (!closing) onPick(platform)
                    }
                )
                Spacer(Modifier.height(8.dp))
            }
        }

        Spacer(Modifier.height(8.dp))
        DialogActionButton(
            text = stringResource(R.string.action_cancel),
            fill = rowFill,
            textColor = titleColor,
            onClick = { dismiss() }
        )
    }
    }
}

@Composable
internal fun ProfilePickerSurface(
    uiMaterialMode: Int,
    backdrop: Backdrop?,
    progress: Animatable<Float, AnimationVector1D>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (rowFill: Color, title: Color, subtitle: Color) -> Unit
) {
    val shape: Shape = RoundedCornerShape(30.dp)
    val colors = MaterialTheme.colorScheme
    val isDark = colors.surface.luminance() < 0.5f
    var glassReady by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { withFrameNanos { }; glassReady = true }
    // 全应用弹窗统一固定为「模糊玻璃」（GlassMaterial.Regular），不随全局 UI 材质改变。
    val material = GlassMaterial.Regular
    val useGlass = backdrop != null && glassReady
    val cardBg = if (isDark) colors.surfaceContainerHigh else colors.surfaceBright
    val titleColor = colors.onSurface
    val subColor = colors.onSurfaceVariant
    val rowFill = if (useGlass) (if (isDark) Color.White else Color.Black).copy(alpha = 0.10f)
        else if (isDark) colors.surfaceContainerHighest else androidx.compose.ui.graphics.lerp(colors.surfaceContainer, Color.Black, 0.035f)
    val interaction = rememberInteractiveHighlight()
    val scrim = if (isDark) 0.48f else 0.20f

    Box(
        modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(Color.Black.copy(alpha = scrim * progress.value))
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .padding(horizontal = 36.dp)
                .graphicsLayer {
                    scaleX = 1.04f - 0.04f * progress.value
                    scaleY = 1.04f - 0.04f * progress.value
                    alpha = progress.value
                }
                .widthIn(max = 340.dp)
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .then(
                    if (useGlass) Modifier.liquify(
                        shape = shape, material = material, backdrop = backdrop!!,
                        highlight = null, shadow = null, interaction = interaction,
                        dragging = true, stretching = false, interactiveHighlight = false, scaleOnPress = false
                    ) else Modifier.graphicsLayer {
                        val drag = interaction.dragTranslation(size)
                        translationX = drag.x
                        translationY = drag.y
                    }.then(interaction.gestureModifier).clip(shape).background(cardBg)
                )
        ) {
            content(rowFill, titleColor, subColor)
        }
    }
}

@Composable
private fun PlatformRow(
    platform: LoginPlatform,
    fill: Color,
    titleColor: Color,
    subColor: Color,
    onClick: () -> Unit
) {
    Row(
        Modifier
            .padding(horizontal = 12.dp)
            .fillMaxWidth()
            .height(62.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(fill)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(platform.brand.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            if (platform.brandIconRes != null) {
                // 用户 2026-10-31：酷狗双入口用官方 App 图标区分（酷狗音乐 / 酷狗音乐概念版）。
                Image(
                    painter = painterResource(platform.brandIconRes),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = platform.glyph,
                    color = platform.brand,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Column(Modifier.weight(1f).padding(start = 12.dp, end = 4.dp)) {
            com.pocket.tune.RadioSongTitle(
                text = stringResource(
                    if (platform == LoginPlatform.QISHUI) R.string.account_platform_qishui_picker else platform.labelRes
                ),
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 16.sp,
                    lineHeight = 21.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = titleColor,
                holdMs = 2000L,
                marqueeGutter = 8.dp,
                softVerticalEdges = false,
                alwaysActive = true
            )
            // 用户 2026-10-31：删掉行尾的「扫码登录」小字 —— 登录方式（手机号/扫码）
            // 应该点进平台之后再选，不该在这一级就标出来。
        }
        Icon(
            Icons.Default.ChevronRight,
            null,
            tint = subColor,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
internal fun DialogActionButton(
    text: String,
    fill: Color,
    textColor: Color,
    onClick: () -> Unit
) {
    Box(
        Modifier
            .padding(horizontal = 12.dp)
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(fill)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = 16.sp,
            // 用户 2026-11-04：退出登录/取消与弹窗里的账号名（SemiBold）同粗细。
            fontWeight = FontWeight.SemiBold,
            fontFamily = aospCjkFontFamily()
        )
    }
}

/**
 * 账号浮层：点头像/名字后出现，只放账号信息和退出登录，不做二级设置页。
 */
@Composable
fun AccountMenuDialog(
    profile: AccountProfile,
    uiMaterialMode: Int,
    backdrop: Backdrop?,
    onDismiss: () -> Unit,
    onViewAccounts: () -> Unit,
    onSignOut: () -> Unit = {}
) {
    val colors = MaterialTheme.colorScheme
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }

    fun dismiss(afterDismiss: () -> Unit = {}) {
        if (closing) return
        closing = true
        scope.launch {
            progress.animateTo(0f, spring(dampingRatio = 1f, stiffness = 620f))
            onDismiss()
            afterDismiss()
        }
    }

    LaunchedEffect(Unit) { progress.animateTo(1f, spring(dampingRatio = 1f, stiffness = 522f)) }
    BackHandler { dismiss() }

    ProfilePickerSurface(
        uiMaterialMode, backdrop, progress,
        onDismiss = { dismiss() }, modifier = Modifier.zIndex(300f)
    ) { rowFill, titleColor, subColor ->
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AccountAvatar(profile = profile, size = 64.dp)
            Spacer(Modifier.height(12.dp))
            Text(
                text = profile.nickname,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
                fontWeight = FontWeight.SemiBold,
                color = titleColor,
                fontFamily = aospCjkFontFamily(),
                maxLines = 1
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(profile.platform.labelRes),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, fontWeight = FontWeight(500)),
                color = subColor,
                maxLines = 1
            )
            Spacer(Modifier.height(16.dp))
            DialogActionButton(
                text = stringResource(R.string.account_view_accounts),
                fill = rowFill,
                textColor = titleColor,
                onClick = { dismiss(onViewAccounts) }
            )
            Spacer(Modifier.height(8.dp))
            DialogActionButton(
                text = stringResource(R.string.action_cancel),
                fill = rowFill,
                textColor = titleColor,
                onClick = { dismiss() }
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 扫码登录页
// ─────────────────────────────────────────────────────────────────────────────

private enum class LoginQrState { Loading, Waiting, Scanned, Success, Expired, Failed }

/**
 * 扫码登录页。二维码、轮询、状态全部来自真实的 [AuthStatus]：
 *  - [onStart] 进页面时拉一次二维码（重新获取也走它）；
 *  - 登录成功后 [AuthStatus.Success] 自带账号，映射成 [AccountProfile] 交给 [onSignedIn]；
 *  - 失败与过期分开显示，不要拿"二维码已失效"去盖住网络错误。
 *
 * 背景不是死板纯色：页面底色上叠两团主题色柔光，玻璃卡从这一层实时取样，
 * 所以五档 UI 材质在这页同样有真实的模糊/折射差别。
 */
@Composable
fun LoginScreen(
    platform: LoginPlatform,
    systemBarsTop: Dp,
    systemBarsBottom: Dp,
    authStatus: AuthStatus,
    onClose: () -> Unit,
    onStart: () -> Unit,
    onSignedIn: (AccountProfile) -> Unit,
    onPreparingSuccess: () -> Unit = {},
    onStartQqChannel: (QQMusicAuthService.LoginChannel) -> Unit = { onStart() },
    // 用户 2026-10-31：该平台是否提供「手机号验证码」登录入口（酷狗双入口 / 网易云）。
    phoneLoginSupported: Boolean = false,
    /** 发送验证码；结果经回调返回（成功 = 已发出）。 */
    onRequestPhoneCode: (String, (Result<Unit>) -> Unit) -> Unit = { _, _ -> },
    /** 提交手机号 + 验证码；成败走 authStatus（Success/Failed）。 */
    onLoginByPhone: (String, String) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val isDark = colors.surface.luminance() < 0.5f
    val pageColor = profilePageColor(colors)
    val backdrop = rememberLayerBackdrop()
    val enter = remember { Animatable(0f) }

    val state = when (authStatus) {
        is AuthStatus.GeneratingQr -> LoginQrState.Loading
        is AuthStatus.WaitingScan -> LoginQrState.Waiting
        is AuthStatus.ScannedWaitingConfirm -> LoginQrState.Scanned
        is AuthStatus.Success -> LoginQrState.Success
        is AuthStatus.Expired -> LoginQrState.Expired
        is AuthStatus.Failed -> LoginQrState.Failed
        AuthStatus.Idle -> LoginQrState.Loading
    }
    val failureReason = (authStatus as? AuthStatus.Failed)?.reason.orEmpty()
    // ---- 用户 2026-10-31：手机号验证码登录（酷狗 SMS / 网易云验证码） ----
    val focusManager = LocalFocusManager.current
    var usePhoneLogin by remember(platform) { mutableStateOf(false) }
    var selectedQqChannel by rememberSaveable(platform) { mutableStateOf(QQMusicAuthService.LoginChannel.QQ) }
    val triggerStart: () -> Unit = {
        if (platform == LoginPlatform.QQ) onStartQqChannel(selectedQqChannel) else onStart()
    }
    var phoneInput by remember(platform) { mutableStateOf("") }
    var smsCodeInput by remember(platform) { mutableStateOf("") }
    var smsSecondsLeft by remember(platform) { mutableIntStateOf(0) }
    var smsBusy by remember(platform) { mutableStateOf(false) }
    var smsHint by remember(platform) { mutableStateOf<String?>(null) }
    LaunchedEffect(platform, smsSecondsLeft) {
        while (smsSecondsLeft > 0) {
            kotlinx.coroutines.delay(1000)
            smsSecondsLeft -= 1
        }
    }
    fun handleCodeResult(result: Result<Unit>) {
        smsBusy = false
        result.onSuccess {
            smsSecondsLeft = 60
            smsHint = null
        }.onFailure { e ->
            smsHint = e.message ?: "验证码发送失败"
        }
    }

    // 服务端只在"等待扫码"这一态带位图；已扫码/过期时要留住上一张，
    // 否则遮罩底下会闪回假二维码。
    val waitingQr = (authStatus as? AuthStatus.WaitingScan)?.qrBitmap
    var lastQr by remember(platform) { mutableStateOf<android.graphics.Bitmap?>(null) }
    LaunchedEffect(waitingQr) { if (waitingQr != null) lastQr = waitingQr }

    val lifetime = (authStatus as? AuthStatus.WaitingScan)?.expireTimeSeconds ?: QrLifetimeSeconds
    var remaining by remember(platform) { mutableIntStateOf(lifetime) }
    LaunchedEffect(platform, state, waitingQr, lifetime) {
        if (state == LoginQrState.Waiting) {
            remaining = lifetime
            while (remaining > 0) {
                delay(1000)
                remaining -= 1
            }
        }
    }
    // 刷新一次二维码就换一个占位种子（真图还没到时不至于纹丝不动）
    val qrSeed = remember(waitingQr) {
        waitingQr?.let { System.identityHashCode(it) } ?: (System.currentTimeMillis() / 1000L).toInt()
    }

    LaunchedEffect(Unit) { enter.animateTo(1f, tween(300, easing = FastOutSlowInEasing)) }
    // 进页面就开始拉码；离开时父层会 cancelLogin()
    LaunchedEffect(platform) {
        // An Activity can be recreated while QQ is open. Keep the original live
        // attempt (or its real result) instead of canceling it on UI remount.
        if (platform != LoginPlatform.QQ || !authStatus.canReuseOnQqScreenEntry()) triggerStart()
    }
    BackHandler { onClose() }

    // 登录成功：先让"成功"那一帧画出来，再把账号交出去
    LaunchedEffect(authStatus) {
        val account = (authStatus as? AuthStatus.Success)?.account ?: return@LaunchedEffect
        // 用户 2026-10-31：酷狗拆成了「酷狗音乐 / 酷狗音乐概念版」两个 UI 入口，但底层
        // 是同一个 MusicPlatform.KUGOU 账号 —— 成功判定按真实平台比，别按 UI 入口比，
        // 否则从「酷狗音乐」入口登录时成功态永远对不上。
        if (platform.toMusicPlatform() != account.platform) return@LaunchedEffect
        delay(760)
        onPreparingSuccess()
        // Remove the picker while the QR page is still opaque, then fade the
        // complete page (including its background) to the profile underneath.
        withFrameNanos { }
        enter.animateTo(0f, tween(260, easing = FastOutSlowInEasing))
        onSignedIn(account.toAccountProfile())
    }

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = enter.value }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
    ) {
        // 背景：底色 + 两团柔和主题色光晕。只这一层被录进取样层，
        // 上面的玻璃卡从它取样 —— 千万不能让取样层包住玻璃卡自己（自采样会崩）。
        Canvas(Modifier.fillMaxSize().layerBackdrop(backdrop)) {
            drawRect(pageColor)
            val w = size.width
            val h = size.height
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(colors.primary.copy(alpha = if (isDark) 0.22f else 0.16f), Color.Transparent),
                    center = Offset(w * 0.82f, h * 0.14f),
                    radius = w * 0.85f
                ),
                radius = w * 0.85f,
                center = Offset(w * 0.82f, h * 0.14f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(colors.tertiary.copy(alpha = if (isDark) 0.16f else 0.11f), Color.Transparent),
                    center = Offset(w * 0.10f, h * 0.72f),
                    radius = w * 0.9f
                ),
                radius = w * 0.9f,
                center = Offset(w * 0.10f, h * 0.72f)
            )
        }

        val coroutineScope = rememberCoroutineScope()
        var isClosing by remember { mutableStateOf(false) }
        val performClose: () -> Unit = {
            if (!isClosing) {
                isClosing = true
                coroutineScope.launch {
                    enter.animateTo(0f, tween(240, easing = FastOutSlowInEasing))
                    onClose()
                }
            }
        }
        BackHandler(enabled = true) { performClose() }
        val qrInteraction = rememberInteractiveHighlight()
        // Match the 44dp PageHeader back button's interaction geometry exactly.
        val qrDragLimitPx = with(LocalDensity.current) { 44.dp.toPx() }

        Column(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = (1f - enter.value) * 16.dp.toPx()
                }
                .padding(top = systemBarsTop + 8.dp, bottom = systemBarsBottom + 12.dp)
        ) {
            PageHeader(
                title = stringResource(R.string.login_screen_title),
                top = 0.dp,
                onBack = performClose,
                bgBackdrop = backdrop
            )

            BoxWithConstraints(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
            ) {
                val qrContentHeight = when {
                    platform == LoginPlatform.QISHUI -> 500.dp
                    platform == LoginPlatform.QQ -> 475.dp
                    phoneLoginSupported -> 470.dp
                    else -> 430.dp
                }
                val topGap = ((maxHeight - qrContentHeight) / 2 - 36.dp).coerceAtLeast(0.dp)
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = topGap),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    platform.brandIconRes?.let { iconRes ->
                        Image(
                            painter = painterResource(iconRes),
                            contentDescription = null,
                            modifier = Modifier.size(26.dp).clip(RoundedCornerShape(7.dp))
                        )
                    }
                    Text(
                        text = stringResource(platform.labelRes),
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp, lineHeight = 28.sp),
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface,
                        fontFamily = aospCjkFontFamily(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(8.dp))
                if (platform == LoginPlatform.QISHUI) {
                    // 汽水音乐 App 本身无相册扫码入口，必须用醒目卡片提示用户打开「抖音 App」扫一扫
                    Column(
                        modifier = Modifier
                            .widthIn(max = 320.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.primary.copy(alpha = if (isDark) 0.18f else 0.10f))
                            .border(
                                width = 1.dp,
                                color = colors.primary.copy(alpha = if (isDark) 0.42f else 0.30f),
                                shape = RoundedCornerShape(16.dp)
                            )
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Image(
                                painter = painterResource(R.drawable.ic_source_douyin),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(RoundedCornerShape(6.dp))
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(
                                text = stringResource(R.string.login_qishui_douyin_title),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 14.sp,
                                    lineHeight = 19.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = colors.primary,
                                fontFamily = aospCjkFontFamily(),
                                maxLines = 1
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.login_qishui_douyin_subtitle),
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                                fontWeight = FontWeight(500)
                            ),
                            color = colors.onSurface.copy(alpha = 0.86f),
                            fontFamily = aospCjkFontFamily(),
                            textAlign = TextAlign.Center,
                            maxLines = 2
                        )
                    }
                } else {
                    val scanHint = if (platform == LoginPlatform.QQ) {
                        stringResource(
                            when (selectedQqChannel) {
                                QQMusicAuthService.LoginChannel.QQ -> R.string.login_qq_hint_qq
                                QQMusicAuthService.LoginChannel.WECHAT -> R.string.login_qq_hint_wechat
                                QQMusicAuthService.LoginChannel.QQ_MUSIC -> R.string.login_qq_hint_qqmusic
                            }
                        )
                    } else {
                        stringResource(R.string.login_scan_hint, stringResource(platform.labelRes))
                    }
                    val methodHint = if (usePhoneLogin) stringResource(R.string.login_phone_hint) else scanHint
                    Crossfade(targetState = methodHint, animationSpec = tween(180), label = "LoginMethodHint") { hint ->
                        Text(
                            text = hint,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium
                            ),
                            color = colors.onSurfaceVariant,
                            fontFamily = aospCjkFontFamily(),
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                val methodLabels = when {
                    platform == LoginPlatform.QQ -> listOf(
                        stringResource(R.string.login_qq_channel_qq),
                        stringResource(R.string.login_qq_channel_wechat),
                        stringResource(R.string.login_qq_channel_qqmusic)
                    )
                    platform == LoginPlatform.QISHUI -> listOf(stringResource(R.string.login_douyin_channel))
                    phoneLoginSupported -> listOf(
                        stringResource(R.string.login_platform_scan_channel, stringResource(platform.labelRes)),
                        stringResource(R.string.login_phone_channel)
                    )
                    else -> listOf(stringResource(R.string.login_platform_scan_channel, stringResource(platform.labelRes)))
                }
                Spacer(Modifier.height(10.dp))
                LoginMethodCapsule(
                    labels = methodLabels,
                    selectedIndex = when {
                        platform == LoginPlatform.QQ -> qqChannels.indexOf(selectedQqChannel)
                        usePhoneLogin -> 1
                        else -> 0
                    },
                    onSelect = { index ->
                        if (platform == LoginPlatform.QQ) {
                            val channel = qqChannels[index]
                            if (selectedQqChannel != channel) {
                                selectedQqChannel = channel
                                lastQr = null
                                onStartQqChannel(channel)
                            }
                        } else if (phoneLoginSupported) {
                            focusManager.clearFocus()
                            usePhoneLogin = index == 1
                        }
                    }
                )
                Spacer(Modifier.height(4.dp))

                AnimatedContent(
                    modifier = Modifier.zIndex(1f),
                    targetState = usePhoneLogin,
                    transitionSpec = {
                        fadeIn(tween(220, delayMillis = 25)).togetherWith(fadeOut(tween(165)))
                    },
                    label = "LoginModeContent"
                ) { isPhone ->
                    if (!isPhone) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Spacer(Modifier.height(10.dp))

                            // 二维码卡片：直接用背景色，去掉液态玻璃，支持带阻尼拖拽与弹性回弹
                            Box(
                                Modifier
                                    .widthIn(max = 340.dp)
                                    .fillMaxWidth()

                            ) {
                    Column(
                        Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            Modifier
                                .size(212.dp)
                                .zIndex(1f)
                                .graphicsLayer {
                                    val translation = qrInteraction.dragTranslation(Size(qrDragLimitPx, qrDragLimitPx))
                                    translationX = translation.x
                                    translationY = translation.y
                                }
                                .then(qrInteraction.gestureModifier)
                                .clip(RoundedCornerShape(22.dp))
                                .background(Color.White),
                            contentAlignment = Alignment.Center
                        ) {
                            // Never blend two live QR patterns over each other. Let the old code
                            // fade to the white card before the new bitmap becomes readable.
                            AnimatedContent(
                                targetState = lastQr,
                                transitionSpec = {
                                    fadeIn(tween(150, delayMillis = 105))
                                        .togetherWith(fadeOut(tween(105)))
                                },
                                contentAlignment = Alignment.Center,
                                label = "LoginQrArtwork"
                            ) { qrBitmap ->
                                Box(Modifier.size(186.dp), contentAlignment = Alignment.Center) {
                                    if (qrBitmap != null) {
                                        Image(
                                            bitmap = qrBitmap.asImageBitmap(),
                                            contentDescription = null,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else if (platform != LoginPlatform.DOUYIN && platform != LoginPlatform.KUAISHOU) {
                                        QrPlaceholder(
                                            seed = qrSeed,
                                            modifier = Modifier.fillMaxSize(),
                                            brand = platform.brand,
                                            glyph = platform.glyph
                                        )
                                    }
                                }
                            }
                            val overlay = when (state) {
                                LoginQrState.Loading -> 0.85f
                                LoginQrState.Scanned -> 0.72f
                                LoginQrState.Success -> 0.92f
                                LoginQrState.Expired -> 0.78f
                                LoginQrState.Failed -> 0.82f
                                LoginQrState.Waiting -> 0f
                            }
                            if (overlay > 0f) {
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .background(Color.White.copy(alpha = overlay))
                                )
                            }
                            when (state) {
                                LoginQrState.Loading -> Text(
                                    text = stringResource(R.string.login_status_loading),
                                    color = Color(0xFF666666),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight(500)
                                )
                                LoginQrState.Scanned -> Column(
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        Icons.Default.CheckCircle,
                                        null,
                                        tint = platform.brand,
                                        modifier = Modifier.size(34.dp)
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = stringResource(R.string.login_status_scanned),
                                        color = Color(0xFF333333),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight(500),
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    )
                                }
                                LoginQrState.Success -> Column(
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        Icons.Default.CheckCircle,
                                        null,
                                        tint = platform.brand,
                                        modifier = Modifier.size(40.dp)
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = stringResource(R.string.login_status_success),
                                        color = Color(0xFF333333),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight(500)
                                    )
                                }
                                LoginQrState.Expired, LoginQrState.Failed -> Column(
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = if (state == LoginQrState.Failed && failureReason.isNotBlank()) {
                                            failureReason
                                        } else {
                                            stringResource(R.string.login_status_expired)
                                        },
                                        color = Color(0xFF333333),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight(500),
                                        lineHeight = 17.sp,
                                        textAlign = TextAlign.Center,
                                        maxLines = 3,
                                        modifier = Modifier.padding(horizontal = 18.dp)
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    Row(
                                        Modifier
                                            .clip(CircleShape)
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null,
                                                onClick = triggerStart
                                            )
                                            .padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Default.Refresh,
                                            null,
                                            tint = platform.brand,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            text = stringResource(R.string.login_refresh),
                                            color = platform.brand,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                                LoginQrState.Waiting -> Unit
                            }
                        }

                        Spacer(Modifier.height(14.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when (state) {
                                            LoginQrState.Success -> platform.brand
                                            LoginQrState.Expired, LoginQrState.Failed ->
                                                colors.onSurfaceVariant.copy(alpha = 0.5f)
                                            else -> colors.onSurface.copy(alpha = 0.35f)
                                        }
                                    )
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(
                                text = when (state) {
                                    LoginQrState.Loading -> stringResource(R.string.login_status_loading)
                                    LoginQrState.Waiting -> stringResource(R.string.login_status_waiting)
                                    LoginQrState.Scanned -> stringResource(R.string.login_status_scanned)
                                    LoginQrState.Success -> stringResource(R.string.login_status_success)
                                    LoginQrState.Expired -> stringResource(R.string.login_status_expired)
                                    LoginQrState.Failed -> stringResource(R.string.login_status_failed)
                                },
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, fontWeight = FontWeight(500)),
                                color = colors.onSurfaceVariant,
                                fontFamily = aospCjkFontFamily(),
                                maxLines = 1
                            )
                            if (state == LoginQrState.Waiting) {
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = formatCountdown(remaining),
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, fontWeight = FontWeight(500)),
                                    color = colors.onSurfaceVariant.copy(alpha = 0.7f),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                // 保存二维码到相册按钮
                Row(
                    modifier = Modifier
                        .pressSpringScale()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isDark) colors.surfaceContainerHighest else colors.surfaceContainer)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {
                                val bmp = lastQr
                                if (bmp != null && (platform !in setOf(LoginPlatform.DOUYIN, LoginPlatform.KUAISHOU) || state == LoginQrState.Waiting)) {
                                    val ok = saveBitmapToGallery(context, bmp, platform.name)
                                    val msg = if (ok) {
                                        context.getString(R.string.login_qr_saved)
                                    } else {
                                        context.getString(R.string.login_qr_save_failed)
                                    }
                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, context.getString(R.string.login_status_loading), Toast.LENGTH_SHORT).show()
                                }
                            }
                        )
                        .padding(horizontal = 20.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Download,
                        contentDescription = stringResource(R.string.login_save_qr),
                        tint = colors.onSurface,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.login_save_qr),
                        color = colors.onSurface,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = aospCjkFontFamily()
                    )
                }
                        }
                    } else {
                        PhoneLoginForm(
                            phone = phoneInput,
                            code = smsCodeInput,
                            secondsLeft = smsSecondsLeft,
                            busy = smsBusy,
                            hint = smsHint,
                            onPhoneChange = { phoneInput = it.filter { c -> c.isDigit() }.take(11) },
                            onCodeChange = { smsCodeInput = it.filter { c -> c.isDigit() }.take(6) },
                            onRequestCode = {
                                if (phoneInput.length == 11 && !smsBusy) {
                                    smsBusy = true
                                    smsHint = null
                                    onRequestPhoneCode(phoneInput) { handleCodeResult(it) }
                                }
                            },
                            onLogin = {
                                smsHint = null
                                onLoginByPhone(phoneInput, smsCodeInput)
                            }
                        )
                    }
                }
            }
            }


        }
    }
}

private val qqChannels = listOf(
    QQMusicAuthService.LoginChannel.QQ,
    QQMusicAuthService.LoginChannel.WECHAT,
    QQMusicAuthService.LoginChannel.QQ_MUSIC
)

@Composable
private fun LoginMethodCapsule(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val trackColor = if (colors.surface.luminance() < 0.5f) colors.surfaceContainerHighest else colors.surfaceContainer
    val position = remember(labels.size) { Animatable(selectedIndex.toFloat()) }
    var stretch by remember(labels.size) { mutableFloatStateOf(0f) }
    LaunchedEffect(labels.size, selectedIndex) {
        val start = position.value
        val distance = selectedIndex - start
        if (abs(distance) > 0.001f) {
            position.animateTo(selectedIndex.toFloat(), tween(280, easing = FastOutSlowInEasing)) {
                val fraction = ((value - start) / distance).coerceIn(0f, 1f)
                stretch = 0.13f * abs(distance).coerceAtMost(1f) *
                    sin(kotlin.math.PI * fraction).toFloat()
            }
        } else {
            position.snapTo(selectedIndex.toFloat())
        }
        stretch = 0f
    }

    Row(
        modifier = Modifier
            .widthIn(max = if (labels.size == 1) 200.dp else 340.dp)
            .fillMaxWidth()
            .height(46.dp)
            .clip(CircleShape)
            .background(trackColor)
            .padding(3.dp)
            .selectableGroup()
            .drawBehind {
                val width = size.width / labels.size
                val center = (position.value + 0.5f) * width
                val half = (0.5f + stretch / 2f) * width - 1.5.dp.toPx()
                val left = (center - half).coerceIn(0f, size.width)
                val right = (center + half).coerceIn(left, size.width)
                val x = if (layoutDirection == LayoutDirection.Ltr) left else size.width - right
                drawRoundRect(
                    color = Color(0xFF0869CF),
                    topLeft = Offset(x, 0f),
                    size = Size(right - left, size.height),
                    cornerRadius = CornerRadius(size.height / 2)
                )
            },
        verticalAlignment = Alignment.CenterVertically
    ) {
        labels.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            val labelColor by animateColorAsState(
                targetValue = if (selected) Color.White else colors.onSurfaceVariant,
                animationSpec = tween(165),
                label = "LoginMethodLabel"
            )
            val option = if (labels.size > 1) {
                Modifier.selectable(selected = selected, role = Role.Tab, onClick = { onSelect(index) })
            } else {
                Modifier
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(CircleShape)
                    .then(option)
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = labelColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = aospCjkFontFamily(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private const val QrLifetimeSeconds = 120

private fun formatCountdown(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    return "%d:%02d".format(safe / 60, safe % 60)
}

/**
 * 二维码占位：确定性的模块矩阵 + 三个定位角，看起来就是一张真二维码。
 * 接口接好后把这里换成真实二维码位图/Canvas 即可，外层尺寸与留白已经按扫码规范留好。
 */
@Composable
private fun QrPlaceholder(
    seed: Int,
    brand: Color,
    glyph: String,
    modifier: Modifier = Modifier
) {
    val modules = remember(seed) { buildQrModules(seed) }
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val n = QrModules
            val cell = size.minDimension / n
            drawRect(Color.White)
            for (y in 0 until n) {
                for (x in 0 until n) {
                    if (modules[y * n + x]) {
                        drawRect(
                            color = Color(0xFF141414),
                            topLeft = Offset(x * cell, y * cell),
                            size = Size(cell + 0.4f, cell + 0.4f)
                        )
                    }
                }
            }
        }
        Box(
            Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(brand),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = glyph,
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

private const val QrModules = 25

private fun buildQrModules(seed: Int): BooleanArray {
    val n = QrModules
    val cells = BooleanArray(n * n)
    val random = Random(seed)
    for (y in 0 until n) {
        for (x in 0 until n) {
            cells[y * n + x] = random.nextFloat() > 0.52f
        }
    }
    fun clearArea(left: Int, top: Int, size: Int) {
        for (y in top until (top + size).coerceAtMost(n)) {
            for (x in left until (left + size).coerceAtMost(n)) {
                if (x in 0 until n && y in 0 until n) cells[y * n + x] = false
            }
        }
    }
    // 三个定位角（含 1 模块 quiet zone），中心 logo 区留白
    clearArea(0, 0, 8); clearArea(n - 8, 0, 8); clearArea(0, n - 8, 8)
    clearArea(n / 2 - 3, n / 2 - 3, 7)

    fun drawFinder(left: Int, top: Int) {
        for (y in 0 until 7) {
            for (x in 0 until 7) {
                val ring = x == 0 || x == 6 || y == 0 || y == 6
                val core = x in 2..4 && y in 2..4
                cells[(top + y) * n + (left + x)] = ring || core
            }
        }
    }
    drawFinder(0, 0); drawFinder(n - 7, 0); drawFinder(0, n - 7)

    // 少量时序线，避免看起来太随机
    for (i in 8 until n - 8) {
        cells[(6 * n) + i] = i % 2 == 0
        cells[(i * n) + 6] = i % 2 == 0
    }
    return cells
}


internal fun saveBitmapToGallery(context: Context, bitmap: Bitmap, platformName: String): Boolean {
    return runCatching {
        val resolver = context.contentResolver
        val filename = "PocketTune_${platformName}_${System.currentTimeMillis()}.png"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, filename)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/PocketTune")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
        resolver.openOutputStream(uri)?.use { stream ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        }
        true
    }.getOrDefault(false)
}

/**
 * 用户 2026-10-31：手机号验证码登录表单（酷狗 SMS / 网易云验证码共用）。
 * 白卡风格与平台选择弹窗一致：圆角输入行 + 主色胶囊按钮。
 */
@Composable
private fun PhoneLoginForm(
    phone: String,
    code: String,
    secondsLeft: Int,
    busy: Boolean,
    hint: String?,
    onPhoneChange: (String) -> Unit,
    onCodeChange: (String) -> Unit,
    onRequestCode: () -> Unit,
    onLogin: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val isDark = colors.surface.luminance() < 0.5f
    val fieldFill = if (isDark) colors.surfaceContainerHighest else colors.surfaceContainer
    Column(
        Modifier.fillMaxWidth().widthIn(max = 340.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        PhoneField(value = phone, placeholder = "手机号", fill = fieldFill, onValueChange = onPhoneChange)
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                PhoneField(value = code, placeholder = "验证码", fill = fieldFill, onValueChange = onCodeChange)
            }
            Spacer(Modifier.width(10.dp))
            val canSend = phone.length == 11 && secondsLeft <= 0 && !busy
            // 用户 2026-10-31：按钮的状态切换（获取验证码 ↔ 发送中… ↔ 倒计时秒数）旧版
            // 全部瞬间硬切 —— 文字、宽度、颜色都是「啪」地跳。现在：① 文字用 Crossfade
            // 交叉淡出淡入；② 宽度交给 animateContentSize 用与项目一致的 FlClash 弹簧
            // （0.754/400）平滑收缩；③ 文字色与底色同步渐变，避免硬切颜色在宽度动画里突兀。
            val smsButtonLabel = when {
                secondsLeft > 0 -> "${secondsLeft}s"
                busy -> "发送中…"
                else -> "获取验证码"
            }
            val smsButtonTextColor by animateColorAsState(
                targetValue = if (canSend) colors.primary else colors.onSurfaceVariant,
                animationSpec = tween(180),
                label = "smsButtonTextColor"
            )
            val smsButtonFill by animateColorAsState(
                targetValue = if (canSend) colors.primary.copy(alpha = 0.14f)
                else colors.onSurface.copy(alpha = 0.06f),
                animationSpec = tween(180),
                label = "smsButtonFill"
            )
            Box(
                Modifier
                    .pressSpringScale()
                    .clip(RoundedCornerShape(14.dp))
                    .background(smsButtonFill)
                    .clickable(enabled = canSend) { onRequestCode() }
                    .animateContentSize(spring(dampingRatio = 0.754f, stiffness = 400f))
                    .padding(horizontal = 14.dp, vertical = 15.dp)
            ) {
                Crossfade(
                    targetState = smsButtonLabel,
                    animationSpec = tween(160),
                    label = "smsButtonLabel"
                ) { label ->
                    Text(
                        text = label,
                        color = smsButtonTextColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        val canLogin = phone.length == 11 && code.isNotBlank() && !busy
        Box(
            Modifier
                .fillMaxWidth()
                .pressSpringScale()
                .clip(RoundedCornerShape(16.dp))
                .background(if (canLogin) colors.primary else colors.onSurface.copy(alpha = 0.12f))
                .clickable(enabled = canLogin) { onLogin() }
                .padding(vertical = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "登录",
                color = if (canLogin) colors.onPrimary else colors.onSurfaceVariant,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        hint?.let {
            Spacer(Modifier.height(10.dp))
            Text(text = it, color = colors.error, fontSize = 12.sp, fontWeight = FontWeight(500), maxLines = 2)
        }
    }
}

@Composable
private fun PhoneField(
    value: String,
    placeholder: String,
    fill: Color,
    onValueChange: (String) -> Unit
) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(fill)
            .padding(horizontal = 14.dp, vertical = 14.dp)
    ) {
        androidx.compose.foundation.text.BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
            ),
            textStyle = androidx.compose.ui.text.TextStyle(
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 15.sp
            ),
            modifier = Modifier.fillMaxWidth()
        )
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                // 用户 2026-10-31（修）：占位字必须与输入框同一套文字度量。旧版占位字吃到
                // 环境样式（LocalTextStyle 的更大行高/字体度量），行盒比输入框高出一截，
                // 又是顶对齐 —— 「手机号」三个字沉到下半截，光标看着就比它高了半个身位。
                // 现在占位字用与 textStyle 完全相同的裸样式（同字号、同默认字体、自然
                // 行高），两者行盒逐像素一致，光标与文字齐平；手机号/验证码两框共用本组件。
                style = androidx.compose.ui.text.TextStyle(
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 15.sp
                )
            )
        }
    }
}
