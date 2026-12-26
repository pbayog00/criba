package app.criba.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import app.criba.data.MediaItem

private const val GOOGLE_PHOTOS = "com.google.android.apps.photos"

@Composable
fun OpenInPhotos(item: MediaItem, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    IconButton(onClick = { context.openInPhotos(item) }, modifier = modifier) {
        Icon(Icons.Open, "Abrir en Google Fotos", tint = Color.White)
    }
}

// No usar la acción REVIEW de las cámaras: Google Fotos abre entonces la foto suelta y sin menú.
private fun Context.openInPhotos(item: MediaItem) {
    val view = Intent(Intent.ACTION_VIEW)
        .setDataAndType(item.uri, if (item.isVideo) "video/*" else "image/*")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    try {
        startActivity(Intent(view).setPackage(GOOGLE_PHOTOS))
    } catch (_: ActivityNotFoundException) {
        // Sin Google Fotos instalada, que la abra otra galería.
        try {
            startActivity(view)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "No hay ninguna app para abrirla", Toast.LENGTH_SHORT).show()
        }
    }
}
