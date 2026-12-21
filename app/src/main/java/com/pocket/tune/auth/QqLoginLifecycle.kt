package com.pocket.tune.auth

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext

internal fun AuthStatus.isQqScanInProgress(): Boolean = when (this) {
    is AuthStatus.GeneratingQr -> platform == MusicPlatform.QQ_MUSIC
    is AuthStatus.WaitingScan -> platform == MusicPlatform.QQ_MUSIC
    is AuthStatus.ScannedWaitingConfirm -> platform == MusicPlatform.QQ_MUSIC
    else -> false
}

internal fun AuthStatus.canReuseOnQqScreenEntry(): Boolean = when (this) {
    is AuthStatus.Success -> account.platform == MusicPlatform.QQ_MUSIC
    is AuthStatus.Failed -> platform == MusicPlatform.QQ_MUSIC
    is AuthStatus.Expired -> platform == MusicPlatform.QQ_MUSIC
    else -> isQqScanInProgress()
}

/** Used only after QQ's existing provider flow has returned genuine success. */
internal suspend fun commitVerifiedQqLogin(
    persist: () -> Boolean,
    publish: (attemptStillActive: Boolean) -> Unit,
    io: CoroutineDispatcher = Dispatchers.IO
): Boolean {
    val loginAttempt = currentCoroutineContext().job
    return withContext(NonCancellable) {
        // Once confirmed, finish the small disk write even if the QR page closes.
        val saved = withContext(io) { persist() }
        if (saved) publish(loginAttempt.isActive)
        saved
    }
}
