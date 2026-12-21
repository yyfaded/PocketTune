package com.pocket.tune.auth

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QqLoginLifecycleTest {
    @Test fun recreationReusesOnlyExistingQqAttemptsOrResults() {
        for (state in listOf(AuthStatus.GeneratingQr(MusicPlatform.QQ_MUSIC),
            AuthStatus.ScannedWaitingConfirm(MusicPlatform.QQ_MUSIC))) {
            assertTrue(state.canReuseOnQqScreenEntry())
            assertTrue(state.isQqScanInProgress())
        }
        val failure = AuthStatus.Failed(MusicPlatform.QQ_MUSIC, "fixture")
        assertTrue(failure.canReuseOnQqScreenEntry())
        assertFalse(failure.isQqScanInProgress())
        val expired = AuthStatus.Expired(MusicPlatform.QQ_MUSIC)
        assertTrue(expired.canReuseOnQqScreenEntry())
        assertFalse(expired.isQqScanInProgress())
        assertFalse(AuthStatus.Idle.canReuseOnQqScreenEntry())
        assertFalse(AuthStatus.GeneratingQr(MusicPlatform.KUGOU).canReuseOnQqScreenEntry())
    }

    @Test fun verifiedResultBecomesVisibleOnlyAfterDurableStorageAndSurvivesNewState() = runBlocking {
        val disk = mutableListOf<String>()
        val events = mutableListOf<String>()
        val saved = commitVerifiedQqLogin(
            persist = { events += "save"; disk += "fixture-verified-account"; true },
            publish = { active -> events += "publish"; assertTrue(active); assertEquals(1, disk.size) },
            io = Dispatchers.Unconfined
        )
        assertTrue(saved)
        assertEquals(listOf("save", "publish"), events)
        // New app-side consumer reads durable data, not the previous screen's in-memory status.
        assertEquals(listOf("fixture-verified-account"), disk.toList())
    }

    @Test fun failedStorageNeverPublishesAndCancellationAfterConfirmationIsNotSuccessInNewUi() = runBlocking {
        var published = false
        assertFalse(commitVerifiedQqLogin({ false }, { published = true }, Dispatchers.Unconfined))
        assertFalse(published)
        val durable = mutableListOf<String>()
        val attempt = async(start = CoroutineStart.LAZY) {
            commitVerifiedQqLogin(
                persist = { durable += "fixture"; error("Unexpected execution after pre-start cancellation") },
                publish = { published = true },
                io = Dispatchers.Unconfined
            )
        }
        attempt.cancel()
        attempt.join()
        assertTrue(durable.isEmpty())
        assertFalse(published)
    }

    @Test fun verifiedDiskWriteFinishesIfUserLeavesButCannotOverwriteNewScreenStatus() = runBlocking {
        val saveStarted = CountDownLatch(1)
        val release = CountDownLatch(1)
        var persisted = false
        var displayedAsActive = true
        val attempt = async {
            commitVerifiedQqLogin(
                persist = {
                    saveStarted.countDown()
                    persisted = release.await(5, TimeUnit.SECONDS)
                    persisted
                },
                publish = { displayedAsActive = it }
            )
        }
        try {
            assertTrue(withContext(Dispatchers.IO) { saveStarted.await(5, TimeUnit.SECONDS) })
            attempt.cancel()
        } finally {
            release.countDown()
        }
        attempt.join()
        assertTrue(persisted)
        assertFalse(displayedAsActive)
    }
}
