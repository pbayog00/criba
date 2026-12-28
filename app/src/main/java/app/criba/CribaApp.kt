package app.criba

import android.app.Application
import app.criba.data.EventLog
import coil3.EventListener
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.request.ErrorResult
import coil3.request.ImageRequest
import coil3.video.VideoFrameDecoder

class CribaApp : Application(), SingletonImageLoader.Factory {
    override fun onCreate() {
        super.onCreate()
        EventLog.start(filesDir)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components { add(VideoFrameDecoder.Factory()) }
            // Las miniaturas no se copian a disco: la app no deja duplicados de las fotos.
            .diskCache(null)
            .eventListener(object : EventListener() {
                override fun onError(request: ImageRequest, result: ErrorResult) =
                    EventLog.error("no se ha podido mostrar una imagen", result.throwable)
            })
            .build()
}
