package app.criba

import android.app.Application
import android.content.ContentProvider
import android.content.ContentValues
import android.content.res.AssetFileDescriptor
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import androidx.test.core.app.ApplicationProvider
import app.criba.data.MediaItem
import app.criba.ui.ThumbnailFetcher
import app.criba.ui.thumbnail
import coil3.ImageLoader
import coil3.request.ErrorResult
import coil3.request.ImageRequest
import coil3.request.ImageResult
import coil3.request.SuccessResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileNotFoundException

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = Application::class)
class ThumbnailTest {
    private val app: Application = ApplicationProvider.getApplicationContext()

    /** Da miniatura de la 1, solo el original de la 2 y nada de la 3. */
    class FakeMediaProvider : ContentProvider() {
        private fun png(size: Int): AssetFileDescriptor {
            val file = File.createTempFile("foto", ".png")
            file.outputStream().use { Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it) }
            return AssetFileDescriptor(ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY), 0, AssetFileDescriptor.UNKNOWN_LENGTH)
        }

        override fun openTypedAssetFile(uri: Uri, mimeTypeFilter: String, opts: Bundle?) =
            if (uri.lastPathSegment == "1" && opts != null) png(300) else openAssetFile(uri, "r")

        override fun openAssetFile(uri: Uri, mode: String) =
            if (uri.lastPathSegment == "2" && Thread.currentThread().stackTrace.none { it.methodName == "loadThumbnail" }) png(900)
            else throw FileNotFoundException()

        override fun onCreate() = true
        override fun getType(uri: Uri) = "image/png"
        override fun query(uri: Uri, p: Array<String>?, s: String?, a: Array<String>?, o: String?) = null
        override fun insert(uri: Uri, values: ContentValues?) = null
        override fun update(uri: Uri, values: ContentValues?, s: String?, a: Array<String>?) = 0
        override fun delete(uri: Uri, s: String?, a: Array<String>?) = 0
    }

    private fun load(id: Long): ImageResult = runBlocking {
        val loader = ImageLoader.Builder(app).components { add(ThumbnailFetcher.Factory); add(ThumbnailFetcher.Key) }.build()
        val item = MediaItem(id, false, 9, 0, 0, 900, 900, "Camera", "$id")
        loader.execute(ImageRequest.Builder(app).data(item.thumbnail).size(900).build())
    }

    @Test fun usesTheSystemThumbnailAndFallsBackToTheOriginal() {
        Robolectric.setupContentProvider(FakeMediaProvider::class.java, MediaStore.AUTHORITY)
        val first = load(1)
        assertTrue("$first ${(first as? ErrorResult)?.throwable}", first is SuccessResult)
        assertEquals(300, first.image!!.width)
        val second = load(2)
        assertTrue("$second ${(second as? ErrorResult)?.throwable}", second is SuccessResult)
        assertEquals(900, second.image!!.width)
        assertTrue(load(3) is ErrorResult)
    }
}
