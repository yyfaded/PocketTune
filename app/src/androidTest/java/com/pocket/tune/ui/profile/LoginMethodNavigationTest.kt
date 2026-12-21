package com.pocket.tune.ui.profile

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.pocket.tune.R
import com.pocket.tune.auth.AuthStatus
import com.pocket.tune.auth.MusicPlatform
import com.pocket.tune.auth.QQMusicAuthService
import com.pocket.tune.ui.theme.PocketTuneTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class LoginMethodNavigationTest {
    @get:Rule val compose = createComposeRule()

    @Test fun qqOptionsSelectExactlyOneChannelAndDoNotRestartForCurrentSelection() {
        val starts = mutableListOf<QQMusicAuthService.LoginChannel>()
        showLogin(LoginPlatform.QQ, onStartQqChannel = { starts += it })
        val qq = compose.onNodeWithText(string(R.string.login_qq_channel_qq))
        val weChat = compose.onNodeWithText(string(R.string.login_qq_channel_wechat))
        val qqMusic = compose.onNodeWithText(string(R.string.login_qq_channel_qqmusic))
        qq.assertIsSelected()
        qq.performClick()
        weChat.performClick().assertIsSelected()
        qqMusic.performClick().assertIsSelected()
        compose.onNodeWithText(string(R.string.login_phone_channel)).assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(
                listOf(
                    QQMusicAuthService.LoginChannel.QQ,
                    QQMusicAuthService.LoginChannel.WECHAT,
                    QQMusicAuthService.LoginChannel.QQ_MUSIC
                ),
                starts
            )
        }
    }

    @Test fun restoredQqScreenDoesNotRestartAnInProgressScan() {
        val restoration = StateRestorationTester(compose)
        val status = mutableStateOf<AuthStatus>(AuthStatus.Idle)
        var starts = 0
        restoration.setContent {
            PocketTuneTheme {
                LoginScreen(
                    platform = LoginPlatform.QQ,
                    systemBarsTop = 0.dp,
                    systemBarsBottom = 0.dp,
                    authStatus = status.value,
                    onClose = {},
                    onStart = {},
                    onSignedIn = {},
                    onStartQqChannel = {
                        starts++
                        status.value = AuthStatus.GeneratingQr(MusicPlatform.QQ_MUSIC)
                    }
                )
            }
        }
        compose.runOnIdle {
            assertEquals(1, starts)
            status.value = AuthStatus.ScannedWaitingConfirm(MusicPlatform.QQ_MUSIC)
        }
        restoration.emulateSavedInstanceStateRestore()
        compose.runOnIdle { assertEquals(1, starts) }
    }

    @Test fun kugouConceptCanChangeModesWithoutStartingAnotherQrRequest() {
        var qrRequests = 0
        showLogin(LoginPlatform.KUGOU, phoneLoginSupported = true, onStart = { qrRequests++ })
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val qr = compose.onNodeWithText(
            context.getString(R.string.login_platform_scan_channel, string(LoginPlatform.KUGOU.labelRes))
        )
        val phone = compose.onNodeWithText(string(R.string.login_phone_channel))
        qr.assertIsSelected()
        phone.performClick().assertIsSelected()
        compose.onNodeWithText(string(R.string.login_phone_hint)).assertIsDisplayed()
        compose.onNodeWithText("手机号").assertIsDisplayed()
        qr.performClick().assertIsSelected()
        compose.onNodeWithText("手机号").assertDoesNotExist()
        compose.runOnIdle { assertEquals(1, qrRequests) }
    }

    @Test fun qishuiDoesNotOfferUnsupportedPhoneLogin() {
        showLogin(LoginPlatform.QISHUI)
        compose.onNodeWithText(string(R.string.login_douyin_channel)).assertIsDisplayed()
        compose.onNodeWithText(string(R.string.login_phone_channel)).assertDoesNotExist()
    }

    private fun string(id: Int): String =
        InstrumentationRegistry.getInstrumentation().targetContext.getString(id)

    private fun showLogin(
        platform: LoginPlatform,
        phoneLoginSupported: Boolean = false,
        onStart: () -> Unit = {},
        onStartQqChannel: (QQMusicAuthService.LoginChannel) -> Unit = {}
    ) {
        compose.setContent {
            PocketTuneTheme {
                LoginScreen(
                    platform = platform,
                    systemBarsTop = 0.dp,
                    systemBarsBottom = 0.dp,
                    authStatus = AuthStatus.Idle,
                    onClose = {},
                    onStart = onStart,
                    onSignedIn = {},
                    onStartQqChannel = onStartQqChannel,
                    phoneLoginSupported = phoneLoginSupported
                )
            }
        }
    }
}
