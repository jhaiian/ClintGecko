package com.jhaiian.clint.browser.webview

import com.jhaiian.clint.media.MediaPlaybackController
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.MediaSession

internal class ClintMediaSessionDelegate(private val view: ClintWebView) : MediaSession.Delegate {
    override fun onActivated(session: GeckoSession, mediaSession: MediaSession) {
        MediaPlaybackController.onActivated(view, mediaSession)
    }

    override fun onDeactivated(session: GeckoSession, mediaSession: MediaSession) {
        MediaPlaybackController.onDeactivated(view)
    }

    override fun onMetadata(session: GeckoSession, mediaSession: MediaSession, meta: MediaSession.Metadata) {
        MediaPlaybackController.onMetadata(view, mediaSession, meta.title, meta.artist, meta.album, meta.artwork)
    }

    override fun onFeatures(session: GeckoSession, mediaSession: MediaSession, features: Long) {
        MediaPlaybackController.onFeatures(view, mediaSession, features)
    }

    override fun onPlay(session: GeckoSession, mediaSession: MediaSession) {
        MediaPlaybackController.onPlay(view, mediaSession)
    }

    override fun onPause(session: GeckoSession, mediaSession: MediaSession) {
        MediaPlaybackController.onPause(view, mediaSession)
    }

    override fun onStop(session: GeckoSession, mediaSession: MediaSession) {
        MediaPlaybackController.onPause(view, mediaSession)
    }

    override fun onFullscreen(session: GeckoSession, mediaSession: MediaSession, enabled: Boolean, meta: MediaSession.ElementMetadata?) {
        view.onFullscreenVideo(if (enabled) meta else null)
    }

    override fun onPositionState(session: GeckoSession, mediaSession: MediaSession, state: MediaSession.PositionState) {
        MediaPlaybackController.onPositionState(view, mediaSession, state.duration, state.position, state.playbackRate)
    }

}
