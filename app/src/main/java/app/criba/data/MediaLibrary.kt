package app.criba.data

import android.app.PendingIntent
import android.content.Context
import android.graphics.Bitmap
import android.provider.MediaStore
import android.provider.MediaStore.Files.FileColumns
import android.provider.MediaStore.MediaColumns
import android.util.Size
import android.webkit.MimeTypeMap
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

    /** Igual, pero para borrarlos sin pasar por la papelera. No se pueden recuperar. */
    fun deleteRequest(items: List<MediaItem>): PendingIntent

    /** Lo que puede explicar que Android no haya movido un elemento, sin nada que lo identifique. */
    fun describeStuck(item: MediaItem): String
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

    override fun deleteRequest(items: List<MediaItem>): PendingIntent =
        MediaStore.createDeleteRequest(context.contentResolver, items.map { it.uri })

    override fun describeStuck(item: MediaItem): String {
        val columns = arrayOf(MediaColumns.MIME_TYPE, MediaColumns.RELATIVE_PATH, MediaColumns.DISPLAY_NAME)
        val row = context.contentResolver.query(item.uri, columns, null, null, null)?.use { c ->
            if (c.moveToFirst()) List(columns.size) { c.getString(it).orEmpty() } else null
        } ?: return "ya no está en la galería"
        val readable = runCatching { open(item).use { it.read() >= 0 } }.getOrDefault(false)
        return stuckFacts(row[0], row[1], row[2], item.size, readable)
    }
}

private val CommonFolders = setOf("DCIM", "Pictures", "Movies", "Download", "Documents", "Android")

/**
 * Para mover algo a la papelera, Android lo renombra en su carpeta y antes valida tipo, nombre y ruta. Esto resume
 * esas tres cosas. Solo salen valores de listas conocidas, números y sí o no: nunca el nombre ni la carpeta.
 */
internal fun stuckFacts(mime: String, folder: String, name: String, size: Long, readable: Boolean): String {
    val types = MimeTypeMap.getSingleton()
    val extension = name.substringAfterLast('.', "").lowercase()
    fun yes(value: Boolean) = if (value) "sí" else "no"
    fun odd(text: String) = text.any { it < ' ' || it in "\"*:<>?|\u007f" }
    return listOf(
        "tipo" to if (types.hasMimeType(mime)) mime else "desconocido",
        "extensión" to if (types.hasExtension(extension)) extension else "desconocida",
        "carpeta" to (folder.substringBefore('/').takeIf { it in CommonFolders } ?: "otra"),
        "niveles" to folder.split('/').count { it.isNotEmpty() },
        "carpetaRara" to yes(odd(folder)),
        "carpetaOculta" to yes(folder.split('/').any { it.startsWith(".") }),
        "nombreRaro" to yes(odd(name)),
        "nombreBytes" to name.toByteArray().size,
        "MB" to size / 1_000_000,
        "legible" to yes(readable),
    ).joinToString(" ") { (key, value) -> "$key=$value" }
}
