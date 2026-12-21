package com.pocket.tune.ui.profile

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hakim.liquify.Backdrop
import com.pocket.tune.R
import com.pocket.tune.auth.MusicAccount
import com.pocket.tune.auth.MusicAccountKey
import com.pocket.tune.ui.theme.aospCjkFontFamily
import kotlinx.coroutines.launch

private enum class AccountRowActionState { CURRENT, SWITCH, LOGOUT }

@Composable
internal fun SignedInAccountsDialog(
    accounts: List<MusicAccount>,
    activeAccountKey: MusicAccountKey?,
    uiMaterialMode: Int,
    backdrop: Backdrop?,
    onClose: () -> Unit,
    onAddAccount: () -> Unit,
    onSwitchAccount: (MusicAccountKey) -> Unit,
    onSignOut: (MusicAccountKey) -> Unit
) {
    var logoutMode by remember { mutableStateOf(false) }
    var signOutTarget by remember { mutableStateOf<MusicAccountKey?>(null) }
    val colors = MaterialTheme.colorScheme
    val isDark = colors.surface.luminance() < 0.5f
    val switchBlue = if (isDark) Color(0xFF0A84FF) else Color(0xFF007AFF)
    val signOutRed = if (isDark) Color(0xFFFF453A) else Color(0xFFFF3B30)
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }
    // 用户 2026-12-10：当前账号必须置顶；切换后新当前账号直接出现在最上面，
    // 只用淡出淡入过渡（placementSpec = null 关掉位移动画），不要滑动/飞过去。
    val orderedAccounts = remember(accounts, activeAccountKey) {
        accounts.sortedByDescending { it.key == activeAccountKey }
    }
    fun dismiss(after: () -> Unit) {
        if (closing) return
        closing = true
        scope.launch {
            progress.animateTo(0f, spring(dampingRatio = 1f, stiffness = 620f))
            after()
        }
    }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, spring(dampingRatio = 1f, stiffness = 522f))
    }
    LaunchedEffect(accounts.isEmpty()) {
        if (accounts.isEmpty()) {
            logoutMode = false
            dismiss(onClose)
        }
    }
    BackHandler(enabled = signOutTarget == null) {
        if (logoutMode) logoutMode = false else dismiss(onClose)
    }

    ProfilePickerSurface(uiMaterialMode, backdrop, progress, onDismiss = { dismiss(onClose) }) { rowFill, titleColor, subColor ->
        Column(Modifier.padding(horizontal = 18.dp, vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(start = 4.dp)) {
                    Text(
                        stringResource(R.string.account_view_accounts),
                        style = MaterialTheme.typography.titleLarge,
                        color = titleColor,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = aospCjkFontFamily()
                    )
                    Text(
                        stringResource(R.string.account_signed_in_count, accounts.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = subColor
                    )
                }
                IconButton(onClick = { dismiss(onClose) }) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_cancel), tint = titleColor)
                }
            }

            if (accounts.isNotEmpty()) {
                LazyColumn(
                    Modifier.fillMaxWidth().heightIn(max = 300.dp).weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // 按行槽位固定 key：第一行右侧固定为「当前」、其余行固定为「切换」，
                    // 账号顺序切换时只在槽位内做「先淡出 → 短暂真空 → 再淡入」的账号内容换血，
                    // 彻底杜绝原「切换」二字带到第一行短暂闪现。
                    itemsIndexed(orderedAccounts, key = { index, _ -> index }) { _, account ->
                        val isCurrent = account.key == activeAccountKey ||
                            (activeAccountKey == null && account == orderedAccounts.firstOrNull())
                        val rowState = when {
                            logoutMode -> AccountRowActionState.LOGOUT
                            isCurrent -> AccountRowActionState.CURRENT
                            else -> AccountRowActionState.SWITCH
                        }
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .animateItem(
                                    fadeInSpec = tween(220, easing = FastOutSlowInEasing),
                                    fadeOutSpec = tween(160, easing = FastOutSlowInEasing),
                                    placementSpec = null
                                )
                                .clip(RoundedCornerShape(18.dp))
                                .background(rowFill)
                                .padding(start = 10.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AnimatedContent(
                                targetState = account,
                                contentKey = { "${it.platform.id}:${it.userId}" },
                                transitionSpec = {
                                    (fadeIn(tween(180, delayMillis = 110, easing = FastOutSlowInEasing)) togetherWith
                                        fadeOut(tween(100, easing = FastOutSlowInEasing)))
                                        .using(SizeTransform(clip = false))
                                },
                                modifier = Modifier.weight(1f),
                                label = "accountRowIdentity"
                            ) { slotAccount ->
                                val profile = slotAccount.toAccountProfile()
                                val platform = profile.platform
                                val platformName = stringResource(platform.labelRes)
                                Row(
                                    Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AccountAvatar(profile, size = 40.dp)
                                    Column(Modifier.weight(1f).padding(start = 10.dp)) {
                                        Text(
                                            profile.nickname,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = titleColor,
                                            fontWeight = FontWeight.SemiBold,
                                            fontFamily = aospCjkFontFamily(),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            platform.brandIconRes?.let { res ->
                                                Image(
                                                    painterResource(res),
                                                    contentDescription = null,
                                                    modifier = Modifier.size(14.dp).clip(CircleShape)
                                                )
                                            }
                                            Text(
                                                platformName,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = subColor,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                            AnimatedContent(
                                targetState = rowState,
                                transitionSpec = {
                                    (fadeIn(tween(190, delayMillis = 90, easing = FastOutSlowInEasing)) togetherWith
                                        fadeOut(tween(110, easing = FastOutSlowInEasing)))
                                        .using(SizeTransform(clip = false))
                                },
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.widthIn(min = 58.dp),
                                label = "accountRowAction"
                            ) { state ->
                                when (state) {
                                    AccountRowActionState.CURRENT -> {
                                        Box(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = stringResource(R.string.account_current_short),
                                                color = subColor,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Medium,
                                                fontFamily = aospCjkFontFamily(),
                                                maxLines = 1
                                            )
                                        }
                                    }
                                    AccountRowActionState.SWITCH -> {
                                        Box(
                                            modifier = Modifier
                                                .clickable(
                                                    interactionSource = remember { MutableInteractionSource() },
                                                    indication = null,
                                                    onClick = { onSwitchAccount(account.key) }
                                                )
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = stringResource(R.string.account_switch_short),
                                                color = switchBlue,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                fontFamily = aospCjkFontFamily(),
                                                maxLines = 1
                                            )
                                        }
                                    }
                                    AccountRowActionState.LOGOUT -> {
                                        Box(
                                            modifier = Modifier
                                                .clickable(
                                                    interactionSource = remember { MutableInteractionSource() },
                                                    indication = null,
                                                    onClick = { signOutTarget = account.key }
                                                )
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = stringResource(R.string.account_sign_out_short),
                                                color = signOutRed,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                fontFamily = aospCjkFontFamily(),
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(onClick = { dismiss(onAddAccount) }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Box(Modifier.padding(start = 6.dp)) {
                        Text(
                            stringResource(R.string.account_add_account),
                            fontFamily = aospCjkFontFamily()
                        )
                    }
                }
                if (accounts.isNotEmpty()) {
                    val logoutBtnBg by animateColorAsState(
                        targetValue = if (logoutMode) rowFill else signOutRed.copy(alpha = if (isDark) 0.18f else 0.11f),
                        animationSpec = tween(220, easing = FastOutSlowInEasing),
                        label = "logoutToggleBg"
                    )
                    val logoutBtnTextColor by animateColorAsState(
                        targetValue = if (logoutMode) titleColor else signOutRed,
                        animationSpec = tween(220, easing = FastOutSlowInEasing),
                        label = "logoutToggleText"
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .clip(RoundedCornerShape(100.dp))
                            .background(logoutBtnBg)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { logoutMode = !logoutMode }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        AnimatedContent(
                            targetState = logoutMode,
                            transitionSpec = {
                                fadeIn(tween(220, easing = FastOutSlowInEasing)) togetherWith
                                    fadeOut(tween(160, easing = FastOutSlowInEasing))
                            },
                            label = "logoutToggleLabel"
                        ) { inLogoutMode ->
                            Text(
                                text = stringResource(
                                    if (inLogoutMode) R.string.account_sign_out_done else R.string.account_sign_out_account
                                ),
                                color = logoutBtnTextColor,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = aospCjkFontFamily(),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }

    val target = accounts.firstOrNull { it.key == signOutTarget }
    if (target != null) {
        FlClashCommonDialogOverlay(
            title = stringResource(R.string.account_sign_out_confirm_title),
            content = stringResource(R.string.account_sign_out_confirm, target.toAccountProfile().nickname),
            confirmText = stringResource(R.string.account_sign_out_confirm_action),
            cancelText = stringResource(R.string.action_cancel),
            onConfirm = {
                signOutTarget = null
                onSignOut(target.key)
            },
            onDismiss = { signOutTarget = null },
            uiMaterialMode = 1,
            backdrop = backdrop
        )
    }
}
