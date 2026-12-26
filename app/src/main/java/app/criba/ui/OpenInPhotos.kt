package app.criba.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import app.criba.data.MediaItem

private const val GOOGLE_PHOTOS = "com.google.android.apps.photos"

/** La acción de revisar de las cámaras antiguas. */
private const val CAMERA_REVIEW = "com.android.camera.action.REVIEW"

@Composable
fun OpenInPhotos(item: MediaItem, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    IconButton(onClick = { context.openInPhotos(item) }, modifier = modifier) {
        Icon(Icons.Open, "Abrir en Google Fotos", tint = Color.White)
    }
}

/**
 * VIEW enseña solo esa foto. REVIEW es lo que usan las apps de cámara para abrirla dentro del carrete,
 * con las vecinas a los lados; si Google Fotos no lo admite, se recurre a VIEW y luego a otra galería.
 */
private fun Context.openInPhotos(item: MediaItem) {
    fun intent(action: String, app: String?) = Intent(action)
        .setDataAndType(item.uri, if (item.isVideo) "video/*" else "image/*")
        .setPackage(app)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

    val attempts = listOf(
        intent(MediaStore.ACTION_REVIEW, GOOGLE_PHOTOS),
        intent(CAMERA_REVIEW, GOOGLE_PHOTOS),
        intent(Intent.ACTION_VIEW, GOOGLE_PHOTOS),
        intent(Intent.ACTION_VIEW, null),
    )
    for (attempt in attempts) {
        try {
            return startActivity(attempt)
        } catch (_: ActivityNotFoundException) {
            continue
        } catch (_: SecurityException) {
            continue
        }
    }
    Toast.makeText(this, "No hay ninguna app para abrirla", Toast.LENGTH_SHORT).show()
}
