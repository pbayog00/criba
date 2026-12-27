package app.criba.data

import android.app.PendingIntent
import android.content.Context
import android.provider.MediaStore
import android.provider.MediaStore.Files.FileColumns
import android.provider.MediaStore.MediaColumns

interface MediaLibrary {
    /** Fotos y vídeos del móvil, sin contar lo que ya está en la papelera. */
    fun load(): List<MediaItem>

    /** Petición que muestra el diálogo de Android para mover los elementos a la papelera. */
    fun trashRequest(items: List<MediaItem>): PendingIntent

    /** Petición para ponerles la marca de favorito del sistema. */
    fun favoriteRequest(items: List<MediaItem>): PendingIntent
}

class DeviceMediaLibrary(private val context: Context) : MediaLibrary {

    override fun load(): List<MediaItem> {
        val columns = arrayOf(
            FileColumns._ID, FileColumns.MEDIA_TYPE, MediaColumns.SIZE, MediaColumns.DATE_TAKEN,
            MediaColumns.DATE_MODIFIED, MediaColumns.DURATION, MediaColumns.WIDTH, MediaColumns.HEIGHT,
            MediaColumns.ORIENTATION, MediaColumns.BUCKET_DISPLAY_NAME, MediaColumns.DISPLAY_NAME,
            MediaColumns.IS_FAVORITE,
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
                    isFavorite = c.getInt(11) == 1,
                )
            }
        }
        return items
    }

    override fun trashRequest(items: List<MediaItem>): PendingIntent =
        MediaStore.createTrashRequest(context.contentResolver, items.map { it.uri }, true)

    override fun favoriteRequest(items: List<MediaItem>): PendingIntent =
        MediaStore.createFavoriteRequest(context.contentResolver, items.map { it.uri }, true)
}
