package app.criba.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.criba.data.Stats

@Composable
fun StatsScreen(stats: Stats, onBack: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .systemBarsPadding()
            .padding(horizontal = 24.dp),
    ) {
        ScreenHeader("Estadísticas", onBack)

        Text(
            formatSize(stats.trashed.bytes),
            Modifier.padding(top = 24.dp),
            fontSize = 52.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-1.5).sp,
        )
        Text(
            "enviados a la papelera. El espacio queda libre cuando se vacía, a los 30 días o antes si lo haces tú.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Card("Progreso") {
            val total = stats.reviewed + stats.remaining.count
            val fraction = if (total == 0) 0f else stats.reviewed.toFloat() / total
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp).height(8.dp),
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                drawStopIndicator = {},
            )
            Line("Revisadas", formatCount(stats.reviewed))
            Line("Por revisar", "${formatCount(stats.remaining.count)} · ${formatSize(stats.remaining.bytes)}")
        }

        Card("Tus decisiones") {
            Line("Conservadas", "${formatCount(stats.kept.count)} · ${formatSize(stats.kept.bytes)}")
            Line("En la papelera", "${formatCount(stats.trashed.count)} · ${formatSize(stats.trashed.bytes)}")
            Line("Marcadas sin confirmar", "${formatCount(stats.pending.count)} · ${formatSize(stats.pending.bytes)}")
        }

        Card("Qué has borrado") {
            if (stats.trashed.count == 0) {
                Text("Todavía nada.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 12.dp).height(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    val shape = RoundedCornerShape(4.dp)
                    if (stats.trashedPhotoBytes > 0) {
                        Box(Modifier.weight(stats.trashedPhotoBytes.toFloat()).height(12.dp).background(PhotoSeries, shape))
                    }
                    if (stats.trashedVideoBytes > 0) {
                        Box(Modifier.weight(stats.trashedVideoBytes.toFloat()).height(12.dp).background(VideoSeries, shape))
                    }
                }
                Line("Fotos", "${formatCount(stats.trashed.photos)} · ${formatSize(stats.trashedPhotoBytes)}", PhotoSeries)
                Line("Vídeos", "${formatCount(stats.trashed.videos)} · ${formatSize(stats.trashedVideoBytes)}", VideoSeries)
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun ScreenHeader(title: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().offset(x = (-14).dp).padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.Back, "Volver") }
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun Card(title: String, content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(title, Modifier.padding(bottom = 12.dp), fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

@Composable
private fun Line(label: String, value: String, mark: Color? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        if (mark != null) {
            Box(Modifier.padding(end = 8.dp).size(10.dp).background(mark, CircleShape))
        }
        Text(label, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value)
    }
}
