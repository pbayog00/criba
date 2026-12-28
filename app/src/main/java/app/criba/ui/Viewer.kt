package app.criba.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.criba.data.MediaItem
import coil3.compose.AsyncImage
import coil3.request.ImageRequest

/** Foto o vídeo a pantalla completa. */
@Composable
fun Viewer(item: MediaItem, onClose: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        ZoomableMedia(item, playing = true, onTap = onClose)
        OpenInPhotos(item, Modifier.align(Alignment.TopStart).systemBarsPadding().padding(12.dp).background(Scrim, CircleShape))
        CloseButton(onClose, Modifier.align(Alignment.TopEnd).systemBarsPadding().padding(12.dp))
    }
}

private val Scrim = Color.Black.copy(alpha = .45f)

@Composable
fun CloseButton(onClose: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onClose, modifier = modifier.background(Scrim, CircleShape)) {
        Icon(Icons.Close, "Cerrar", tint = Color.White)
    }
}

/**
 * Se amplía con dos dedos o con doble toque. Sin ampliar, un dedo no se consume, para que lo use quien la contiene.
 * El vídeo solo se carga si [playing].
 */
@Composable
fun ZoomableMedia(item: MediaItem, playing: Boolean, modifier: Modifier = Modifier, onTap: () -> Unit = {}) {
    var scale by remember(item.key) { mutableFloatStateOf(1f) }
    var offset by remember(item.key) { mutableStateOf(Offset.Zero) }

    Box(
        modifier
            .fillMaxSize()
            .clipToBounds()
            .pointerInput(item.key) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        if (event.changes.count { it.pressed } > 1 || scale > 1f) {
                            scale = (scale * event.calculateZoom()).coerceIn(1f, 6f)
                            val pan = event.calculatePan()
                            val maxX = size.width * (scale - 1) / 2
                            val maxY = size.height * (scale - 1) / 2
                            offset = Offset(
                                (offset.x + pan.x).coerceIn(-maxX, maxX),
                                (offset.y + pan.y).coerceIn(-maxY, maxY),
                            )
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
            .pointerInput(item.key) {
                detectTapGestures(
                    onDoubleTap = {
                        scale = if (scale > 1f) 1f else 2.5f
                        offset = Offset.Zero
                    },
                    onTap = { if (scale == 1f) onTap() },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        val zoomed = Modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
            translationX = offset.x
            translationY = offset.y
        }
        // La miniatura se ve al momento, mientras llega el original o arranca el vídeo.
        AsyncImage(item.thumbnail, item.name, zoomed.fillMaxSize(), contentScale = ContentScale.Fit)
        if (!item.isVideo) {
            AsyncImage(
                // Más resolución que la pantalla, para que al ampliar se vea nítida.
                ImageRequest.Builder(LocalContext.current).data(item.uri).size(3000).build(),
                null,
                zoomed.fillMaxSize(),
                contentScale = ContentScale.Fit,
            )
        }
        if (item.isVideo && playing) {
            val video = rememberVideo(item, muted = false)
            VideoSurface(video, zoomed.aspectRatio(item.aspectRatio))
        }
    }
}
