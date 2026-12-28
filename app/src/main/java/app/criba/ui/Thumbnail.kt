package app.criba.ui

import android.os.CancellationSignal
import android.util.Size
import app.criba.data.MediaItem
import coil3.ImageLoader
import coil3.asImage
import coil3.decode.DataSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.key.Keyer
import coil3.request.Options
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException

/** La miniatura que Android guarda de cada foto o vídeo. Evita abrir el original, que puede ser enorme. */
data class Thumbnail(val item: MediaItem)

val MediaItem.thumbnail get() = Thumbnail(this)

/** Siempre del mismo tamaño, para que la lista, las miniaturas y la vista en grande compartan una en memoria. */
private val ThumbnailSize = Size(512, 512)

class ThumbnailFetcher(
    private val thumbnail: Thumbnail,
    private val options: Options,
    private val loader: ImageLoader,
) : Fetcher {
    override suspend fun fetch(): FetchResult? {
        val signal = CancellationSignal()
        val handle = currentCoroutineContext().job.invokeOnCompletion { signal.cancel() }
        return try {
            val bitmap = options.context.contentResolver.loadThumbnail(thumbnail.item.uri, ThumbnailSize, signal)
            ImageFetchResult(bitmap.asImage(), isSampled = false, dataSource = DataSource.DISK)
        } catch (_: IOException) {
            // Android no sabe hacerla: se lee del original.
            val original = loader.components.map(thumbnail.item.uri, options)
            loader.components.newFetcher(original, options, loader)?.first?.fetch()
        } finally {
            handle.dispose()
        }
    }

    object Factory : Fetcher.Factory<Thumbnail> {
        override fun create(data: Thumbnail, options: Options, imageLoader: ImageLoader) =
            ThumbnailFetcher(data, options, imageLoader)
    }

    object Key : Keyer<Thumbnail> {
        override fun key(data: Thumbnail, options: Options) = "miniatura-${data.item.key}"
    }
}

/** Imágenes que se están cargando para la pantalla, a las que el trabajo de fondo cede el paso. */
object ImageLoads {
    private const val MAX_WAIT_MS = 1_500L
    val active = MutableStateFlow(0)

    /** Espera a que no quede ninguna, con un tope para que la búsqueda nunca se pare del todo. */
    suspend fun awaitIdle() {
        withTimeoutOrNull(MAX_WAIT_MS) { active.first { it == 0 } }
    }
}
