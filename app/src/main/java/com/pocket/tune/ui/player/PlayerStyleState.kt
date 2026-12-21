package com.pocket.tune.ui.player

import com.pocket.tune.data.repo.AppSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Keep the initial loading state distinct from every valid saved style, including classic. */
internal fun Flow<AppSettings>.playerStyleState(scope: CoroutineScope): StateFlow<Int?> =
    map { it.playerStyle }.distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, null)
