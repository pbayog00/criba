package app.criba.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.criba.data.MediaItem
import coil3.compose.AsyncImage
import coil3.request.ImageRequest

/** Foto o vídeo a pantalla completa. Las fotos se amplían con dos dedos o con doble toque. */
@Composable
fun Viewer(item: MediaItem, onClose: () -> Unit) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(item.key) {
                detectTransformGestures { _, pan, zoom, _ ->
                    scale = (scale * zoom).coerceIn(1f, 6f)
                    val maxX = size.width * (scale - 1) / 2
                    val maxY = size.height * (scale - 1) / 2
                    offset = Offset(
                        (offset.x + pan.x).coerceIn(-maxX, maxX),
                        (offset.y + pan.y).coerceIn(-maxY, maxY),
                    )
                }
            }
            .pointerInput(item.key) {
                detectTapGestures(
                    onDoubleTap = {
                        scale = if (scale > 1f) 1f else 2.5f
                        offset = Offset.Zero
                    },
                    onTap = { if (scale == 1f) onClose() },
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
        AsyncImage(
            // Más resolución que la pantalla, para que al ampliar se vea nítida.
            if (item.isVideo) item.uri
            else ImageRequest.Builder(LocalContext.current).data(item.uri).size(3000).build(),
            item.name,
            zoomed.fillMaxSize(),
            contentScale = ContentScale.Fit,
        )
        if (item.isVideo) {
            val video = rememberVideo(item, muted = false)
            VideoSurface(video, zoomed.aspectRatio(item.aspectRatio))
        }
        OpenInPhotos(
            item,
            Modifier
                .align(Alignment.TopStart)
                .systemBarsPadding()
                .padding(12.dp)
                .background(Color.Black.copy(alpha = .45f), CircleShape),
        )
        IconButton(
            onClick = onClose,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .systemBarsPadding()
                .padding(12.dp)
                .background(Color.Black.copy(alpha = .45f), CircleShape),
        ) { Icon(Icons.Close, "Cerrar", tint = Color.White) }
    }
}
