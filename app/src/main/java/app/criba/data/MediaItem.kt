package app.criba.data

import android.content.ContentUris
import android.net.Uri
import android.provider.MediaStore

data class MediaItem(
    val id: Long,
    val isVideo: Boolean,
    val size: Long,
    val dateMs: Long,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val album: String,
    val name: String,
    val isFavorite: Boolean = false,
) {
    /** Android puede reutilizar un id; al unirlo al tamaño, una decisión antigua no recae en otro archivo. */
    val key: String get() = "$id-$size"

    val uri: Uri
        get() = ContentUris.withAppendedId(
            if (isVideo) MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            else MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            id,
        )

    val aspectRatio: Float
        get() = if (width > 0 && height > 0) width.toFloat() / height else 3f / 4f
}

enum class Decision(val code: String) {
    /** Se conserva: no vuelve a salir. */
    KEEP("K"),

    /** Se conserva y está pendiente de marcarse como favorita en Android; al hacerlo pasa a [KEEP]. */
    FAVORITE("F"),

    /** Marcada para borrar, pendiente de confirmar. Sigue intacta en el móvil. */
    DISCARD("D"),

    /** Ya movida a la papelera del sistema. */
    TRASHED("T");

    val isKept get() = this == KEEP || this == FAVORITE

    companion object {
        fun of(code: String) = entries.first { it.code == code }
    }
}

data class Record(val decision: Decision, val isVideo: Boolean, val size: Long)
