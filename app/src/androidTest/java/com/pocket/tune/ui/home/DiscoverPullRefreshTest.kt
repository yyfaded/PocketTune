package com.pocket.tune.ui.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Rule
import org.junit.Test

class DiscoverPullRefreshTest {
    @get:Rule val compose = createComposeRule()

    @Test fun aPageComposedBeforeSignInRefreshesTheCurrentAccount() {
        var account by mutableStateOf<String?>(null)
        val refreshes = mutableListOf<String>()
        lateinit var refresh: DiscoverPullRefreshState
        compose.setContent {
            val signedInAccount = account
            refresh = rememberDiscoverPullRefreshState {
                signedInAccount?.let { refreshes += it }
            }
        }

        val initial = compose.runOnIdle { refresh }
        compose.runOnIdle { account = "first" }
        compose.runOnIdle { runBlocking { refresh.onRefresh() } }
        compose.runOnIdle { account = "second" }
        compose.runOnIdle {
            assertSame(initial, refresh)
            runBlocking { refresh.onRefresh() }
            assertEquals(listOf("first", "second"), refreshes)
        }
    }
}
