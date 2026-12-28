package app.criba.data

import android.app.PendingIntent
import android.content.Context
import android.graphics.Bitmap
import android.provider.MediaStore
import android.provider.MediaStore.Files.FileColumns
import android.provider.MediaStore.MediaColumns
import android.util.Size
import java.io.FileNotFoundException
import java.io.InputStream

interface MediaLibrary {
    /** Fotos y vídeos del móvil, sin contar lo que ya está en la papelera. */
    fun load(): List<MediaItem>

    /** Contenido del archivo, para compararlo con otros. */
    fun open(item: MediaItem): InputStream

    /** Versión reducida y ya girada, para comparar fotos parecidas. */
    fun thumbnail(item: MediaItem): Bitmap

    /** Petición que muestra el diálogo de Android para mover los elementos a la papelera. */
    fun trashRequest(items: List<MediaItem>): PendingIntent
}

class DeviceMediaLibrary(private val context: Context) : MediaLibrary {

    override fun load(): List<MediaItem> {
        val columns = arrayOf(
            FileColumns._ID, FileColumns.MEDIA_TYPE, MediaColumns.SIZE, MediaColumns.DATE_TAKEN,
            MediaColumns.DATE_MODIFIED, MediaColumns.DURATION, MediaColumns.WIDTH, MediaColumns.HEIGHT,
            MediaColumns.ORIENTATION, MediaColumns.BUCKET_DISPLAY_NAME, MediaColumns.DISPLAY_NAME,
        )
        val items = ArrayList<MediaItem>()
        context.contentResolver.query(
            MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL),
            columns,
            "${FileColumns.MEDIA_TYPE} IN (?, ?)",
            arrayOf("${FileColumns.MEDIA_TYPE_IMAGE}", "${FileColumns.MEDIA_TYPE_VIDEO}"),
            null,
        )?.use { c ->
            while (c.moveToNext()) {
                val rotated = c.getInt(8) % 180 != 0
                val width = c.getInt(6)
                val height = c.getInt(7)
                val taken = c.getLong(3)
                items += MediaItem(
                    id = c.getLong(0),
                    isVideo = c.getInt(1) == FileColumns.MEDIA_TYPE_VIDEO,
                    size = c.getLong(2),
                    dateMs = if (taken > 0) taken else c.getLong(4) * 1000,
                    durationMs = c.getLong(5),
                    width = if (rotated) height else width,
                    height = if (rotated) width else height,
                    album = c.getString(9) ?: "Sin carpeta",
                    name = c.getString(10).orEmpty(),
                )
            }
        }
        return items
    }

    override fun open(item: MediaItem): InputStream =
        context.contentResolver.openInputStream(item.uri) ?: throw FileNotFoundException(item.name)

    override fun thumbnail(item: MediaItem): Bitmap =
        context.contentResolver.loadThumbnail(item.uri, Size(128, 128), null)

    override fun trashRequest(items: List<MediaItem>): PendingIntent =
        MediaStore.createTrashRequest(context.contentResolver, items.map { it.uri }, true)
}
