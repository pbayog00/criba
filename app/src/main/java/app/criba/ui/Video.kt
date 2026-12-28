package app.criba.ui

import android.view.TextureView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.C
import androidx.media3.common.AudioAttributes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import app.criba.data.EventLog
import app.criba.data.MediaItem
import kotlinx.coroutines.delay

/** Reproductor de un vídeo concreto. */
class VideoState(val player: ExoPlayer) {
    var progress by mutableFloatStateOf(0f)
    var playing by mutableStateOf(true)
    var ready by mutableStateOf(false)

    fun toggle() {
        playing = !playing
        player.playWhenReady = playing
    }

    fun seek(fraction: Float) {
        progress = fraction
        val duration = player.duration
        if (duration != C.TIME_UNSET) player.seekTo((duration * fraction).toLong())
    }
}

@Composable
fun rememberVideo(item: MediaItem, muted: Boolean): VideoState {
    val context = LocalContext.current
    val state = remember(item.key) {
        VideoState(
            ExoPlayer.Builder(context).build().apply {
                setMediaItem(androidx.media3.common.MediaItem.fromUri(item.uri))
                repeatMode = Player.REPEAT_MODE_ONE
                playWhenReady = true
                volume = if (muted) 0f else 1f
                prepare()
            },
        )
    }
    DisposableEffect(state) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                state.ready = true
            }

            override fun onPlayerError(error: PlaybackException) = EventLog.error("no se ha podido reproducir un vídeo", error)
        }
        state.player.addListener(listener)
        onDispose { state.player.release() }
    }
    LaunchedEffect(state, muted) {
        state.player.volume = if (muted) 0f else 1f
        // Solo se interrumpe la música que esté sonando cuando activas el sonido.
        state.player.setAudioAttributes(AudioAttributes.DEFAULT, !muted)
    }
    LaunchedEffect(state) {
        while (true) {
            val duration = state.player.duration
            if (duration > 0) state.progress = state.player.currentPosition.toFloat() / duration
            delay(100)
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { state.player.playWhenReady = false }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { state.player.playWhenReady = state.playing }
    return state
}

@Composable
fun VideoSurface(state: VideoState, modifier: Modifier) {
    // Hasta el primer fotograma se deja ver la miniatura que hay debajo.
    AndroidView(
        factory = { TextureView(it).also(state.player::setVideoTextureView) },
        modifier = modifier.alpha(if (state.ready) 1f else 0f),
    )
}
