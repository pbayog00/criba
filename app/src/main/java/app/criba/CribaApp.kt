package app.criba

import android.app.Application
import android.os.SystemClock
import app.criba.data.EventLog
import app.criba.ui.ImageLoads
import app.criba.ui.Thumbnail
import app.criba.ui.ThumbnailFetcher
import coil3.EventListener
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.request.ErrorResult
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.video.VideoFrameDecoder
import kotlinx.coroutines.flow.update

class CribaApp : Application(), SingletonImageLoader.Factory {
    override fun onCreate() {
        super.onCreate()
        EventLog.start(filesDir)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components { add(ThumbnailFetcher.Factory); add(ThumbnailFetcher.Key); add(VideoFrameDecoder.Factory()) }
            // Las miniaturas no se copian a disco: la app no deja duplicados de las fotos.
            .diskCache(null)
            .eventListenerFactory { LoadListener() }
            .build()
}

private const val SLOW_MS = 1_000

/** Uno por imagen: lleva la cuenta de las que están en marcha y anota las que fallan o tardan. */
private class LoadListener : EventListener() {
    private var started = 0L

    override fun onStart(request: ImageRequest) {
        started = SystemClock.elapsedRealtime()
        ImageLoads.active.update { it + 1 }
    }

    override fun onSuccess(request: ImageRequest, result: SuccessResult) {
        finish()
        val ms = SystemClock.elapsedRealtime() - started
        if (ms > SLOW_MS) EventLog.add(if (request.data is Thumbnail) "miniatura lenta" else "imagen lenta", "ms" to ms)
    }

    override fun onError(request: ImageRequest, result: ErrorResult) {
        finish()
        EventLog.error("no se ha podido mostrar una imagen", result.throwable)
    }

    override fun onCancel(request: ImageRequest) = finish()

    private fun finish() = ImageLoads.active.update { it - 1 }
}
