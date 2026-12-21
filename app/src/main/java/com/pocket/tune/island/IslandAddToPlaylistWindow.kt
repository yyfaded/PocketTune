package com.pocket.tune.island

import android.content.Context
import android.util.Log
import android.widget.FrameLayout
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner

/** Full-screen accessibility-overlay host for the floating "加入歌单" dialog. */
internal class IslandAddToPlaylistWindow(
    context: Context,
    content: @Composable () -> Unit
) : SavedStateRegistryOwner, LifecycleOwner {
    private val registry = LifecycleRegistry(this)
    private val state = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry = state.savedStateRegistry

    private val root = FrameLayout(context)
    private val compose = ComposeView(context)

    init {
        state.performAttach()
        state.performRestore(null)
        registry.currentState = Lifecycle.State.RESUMED
        root.setViewTreeLifecycleOwner(this)
        root.setViewTreeSavedStateRegistryOwner(this)
        root.addView(compose, FrameLayout.LayoutParams(-1, -1))
        compose.setContent(content)
    }

    fun attach(manager: WindowManager, params: WindowManager.LayoutParams): Boolean = runCatching {
        manager.addView(root, params)
    }.onFailure {
        Log.w("MusicIsland", "Could not add playlist dialog", it)
    }.isSuccess

    fun close(manager: WindowManager) {
        runCatching { manager.removeView(root) }
        registry.currentState = Lifecycle.State.DESTROYED
    }
}
