package com.krealoop.loopsmith.video

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.krealoop.loopsmith.KreaLoopApplication
import com.krealoop.loopsmith.ui.SampleMedia
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Player status and ExoPlayer life cycle.
 *
 * Three things related to sound are here:
 * 1. `AudioAttributes(USAGE_MEDIA, CONTENT_TYPE_MOVIE)` + audio focus to ensure correct preemption with music/incoming calls
 * 2. `setHandleAudioBecomingNoisy(true)`: Automatically pauses when the headphones are unplugged and will not be played externally.
 * 3. Default volume is 1.0, and there is also a mute switch
 */
class VideoViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as KreaLoopApplication).container

    val player: ExoPlayer = ExoPlayer.Builder(application)
        .setMediaSourceFactory(
            DefaultMediaSourceFactory(application)
                .setDataSourceFactory(container.mediaDataSourceFactory),
        )
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build(),
            /* handleAudioFocus = */ true,
        )
        .setHandleAudioBecomingNoisy(true)
        .build()

    private val _url = MutableStateFlow(SampleMedia.videos.first().url)
    val url: StateFlow<String> = _url.asStateFlow()

    private val _playbackError = MutableStateFlow<String?>(null)
    val playbackError: StateFlow<String?> = _playbackError.asStateFlow()

    private val _muted = MutableStateFlow(false)
    val muted: StateFlow<Boolean> = _muted.asStateFlow()

    init {
        player.volume = 1f
        player.addListener(
            object : Player.Listener {
                override fun onPlayerError(error: PlaybackException) {
                    _playbackError.value = error.message?.takeIf { it.isNotBlank() } ?: "Playback failed"
                }

                override fun onRenderedFirstFrame() {
                    _playbackError.value = null
                }
            },
        )
        load(SampleMedia.videos.first().url, PLAY_WHEN_READY)
    }

    /** Load an http(s) address and return whether to accept it. */
    fun load(url: String, playWhenReady: Boolean): Boolean {
        val normalized = url.trim()
        if (!normalized.startsWith("http://") && !normalized.startsWith("https://")) return false
        _url.value = normalized
        _playbackError.value = null
        player.setMediaItem(MediaItem.fromUri(normalized))
        player.prepare()
        player.playWhenReady = playWhenReady
        return true
    }

    fun playCurrent() {
        if (player.mediaItemCount == 0) {
            load(_url.value, true)
        } else {
            player.play()
        }
    }

    fun pause() {
        player.pause()
    }

    fun toggleMute() {
        val next = !_muted.value
        _muted.value = next
        player.volume = if (next) 0f else 1f
    }

    override fun onCleared() {
        player.release()
    }

    companion object {
        /** When entering the play page, the sound will not be played automatically until the user clicks play. */
        const val PLAY_WHEN_READY = false
    }
}