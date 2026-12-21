package com.pocket.tune.ui.player

import android.view.TextureView

/** One player has one video output. Transfer ownership while the picker is visible. */
internal class StylePreviewVideoOutput(private val attach: (TextureView?) -> Unit) {
    private var playerView: TextureView? = null
    private var playerOwner: Any? = null
    private var previewView: TextureView? = null
    private var previewOwner: Any? = null
    private var previewVisible = false
    private var attachedView: TextureView? = null

    fun setPlayerView(owner: Any, view: TextureView?) {
        if (view == null && playerOwner !== owner) return
        playerOwner = if (view == null) null else owner
        playerView = view
        updateOutput()
    }

    fun setPreviewView(owner: Any, view: TextureView?) {
        if (view == null && previewOwner !== owner) return
        previewOwner = if (view == null) null else owner
        previewView = view
        updateOutput()
    }

    fun setPreviewVisible(visible: Boolean) {
        previewVisible = visible
        updateOutput()
    }

    private fun updateOutput() {
        val next = if (previewVisible) previewView else playerView
        if (next === attachedView) return
        attachedView = next
        attach(next)
    }
}
