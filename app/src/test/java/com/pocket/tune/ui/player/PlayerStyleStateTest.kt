package com.pocket.tune.ui.player

import com.pocket.tune.data.repo.AppSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlayerStyleStateTest {
    @Test fun savedStyleIsNotReplacedByAClassicPlaceholderWhileLoading() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val settings = MutableSharedFlow<AppSettings>()
            val state = settings.playerStyleState(scope)
            assertNull(state.value)
            settings.emit(AppSettings(playerStyle = 8))
            assertEquals(8, state.value)
            settings.emit(AppSettings(playerStyle = 0))
            assertEquals(0, state.value)
            settings.emit(AppSettings(playerStyle = 10))
            assertEquals(10, state.value)
        } finally {
            scope.cancel()
        }
    }
}
