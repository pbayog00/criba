package app.criba.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.criba.BuildConfig
import app.criba.data.Filters
import app.criba.data.Kind
import app.criba.data.MediaItem
import app.criba.data.Order
import app.criba.data.Stats
import coil3.compose.AsyncImage
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

private enum class Sheet { ORDER, DATES, ALBUMS }

@Composable
fun HomeScreen(
    library: List<MediaItem>?,
    preview: List<MediaItem>,
    pending: List<MediaItem>,
    stats: Stats,
    filters: Filters,
    partialAccess: Boolean,
    onFilters: (Filters) -> Unit,
    onStart: () -> Unit,
    onReview: () -> Unit,
    onStats: () -> Unit,
    onDuplicates: () -> Unit,
    onLog: () -> Unit,
    onFullAccess: () -> Unit,
) {
    var filtering by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .systemBarsPadding()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(top = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row {
                Text(
                    "Criba",
                    Modifier.alignByBaseline(),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    "v${BuildConfig.VERSION_NAME}",
                    Modifier.alignByBaseline().padding(start = 8.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = onLog) { Text("Informar de un fallo") }
        }

        PhotoStack(preview, Modifier.padding(vertical = 28.dp))

        Text(
            when {
                library == null -> "…"
                else -> formatCount(preview.size)
            },
            fontSize = 52.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-1.5).sp,
        )
        Text(
            when {
                library == null -> "Buscando fotos y vídeos"
                preview.isEmpty() && filters != Filters(order = filters.order) -> "Nada por revisar con estos filtros"
                preview.isEmpty() -> "Todo revisado"
                else -> "por revisar · " + formatSize(remember(preview) { preview.sumOf { it.size } })
            },
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Button(
            onClick = onStart,
            enabled = preview.isNotEmpty(),
            modifier = Modifier.fillMaxWidth().padding(top = 24.dp).height(56.dp),
        ) { Text("Empezar", fontSize = 17.sp) }

        if (pending.isNotEmpty()) {
            TextButton(onClick = onReview, modifier = Modifier.padding(top = 4.dp)) {
                Icon(Icons.Trash, null, Modifier.size(18.dp), tint = DiscardColor)
                Spacer(Modifier.width(8.dp))
                Text(
                    "${countOf(pending.size, "marcada", "marcadas")} para borrar · " +
                        formatSize(pending.sumOf { it.size }),
                )
            }
        }

        if (partialAccess) {
            Surface(
                onClick = onFullAccess,
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            ) {
                Text(
                    "Criba solo ve las fotos que elegiste. Toca para darle acceso a todas.",
                    Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
        ) { SettingRow("Filtros y orden", filtersLabel(filters)) { filtering = true } }

        // Si con letra grande un título ocupa más, los dos bloques crecen a la vez.
        Row(
            Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 24.dp).height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Tile("Duplicados y parecidas", "Buscar", Modifier.weight(1f), onDuplicates)
            Tile("Estadísticas", countOf(stats.reviewed, "revisada", "revisadas"), Modifier.weight(1f), onStats)
        }
    }

    if (filtering) FiltersSheet(library.orEmpty(), preview.size, filters, onFilters) { filtering = false }
}

@Composable
private fun Tile(title: String, detail: String, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxHeight().heightIn(min = 112.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(
                detail,
                Modifier.padding(top = 8.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Todo lo que acota y ordena la ronda. Cada cambio se aplica al momento. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FiltersSheet(
    library: List<MediaItem>,
    count: Int,
    filters: Filters,
    onFilters: (Filters) -> Unit,
    onDismiss: () -> Unit,
) {
    var sheet by remember { mutableStateOf<Sheet?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 24.dp)) {
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Filtros y orden", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                TextButton(
                    onClick = { onFilters(Filters(order = filters.order)) },
                    enabled = filters != Filters(order = filters.order),
                ) { Text("Quitar filtros") }
            }
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                Kind.entries.forEachIndexed { i, kind ->
                    SegmentedButton(
                        selected = filters.kind == kind,
                        onClick = { onFilters(filters.copy(kind = kind)) },
                        shape = SegmentedButtonDefaults.itemShape(i, Kind.entries.size),
                        icon = {},
                    ) { Text(kind.label) }
                }
            }
            SettingRow("Orden", filters.order.label) { sheet = Sheet.ORDER }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SettingRow("Fechas", datesLabel(filters)) { sheet = Sheet.DATES }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SettingRow("Álbumes", albumsLabel(filters)) { sheet = Sheet.ALBUMS }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { onFilters(filters.copy(includeKept = !filters.includeKept)) }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Volver a ver las conservadas", Modifier.weight(1f))
                Switch(filters.includeKept, onCheckedChange = { onFilters(filters.copy(includeKept = it)) })
            }
            Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth().padding(top = 16.dp).height(56.dp)) {
                Text("Listo · ${formatCount(count)} por revisar", fontSize = 16.sp)
            }
        }
    }

    when (sheet) {
        Sheet.ORDER -> OrderSheet(filters, onFilters) { sheet = null }
        Sheet.DATES -> DatesDialog(filters, onFilters) { sheet = null }
        Sheet.ALBUMS -> AlbumsSheet(library, filters, onFilters) { sheet = null }
        null -> Unit
    }
}

@Composable
private fun PhotoStack(items: List<MediaItem>, modifier: Modifier) {
    val top = items.take(3)
    Box(modifier.height(210.dp).fillMaxWidth(), contentAlignment = Alignment.Center) {
        val poses = listOf(0f to 0, -9f to -46, 9f to 46)
        for (i in 2 downTo 0) {
            val (angle, shift) = poses[i]
            val shape = RoundedCornerShape(22.dp)
            Box(
                Modifier
                    .padding(start = shift.coerceAtLeast(0).dp * 2, end = (-shift).coerceAtLeast(0).dp * 2)
                    .rotate(angle)
                    .size(width = if (i == 0) 150.dp else 132.dp, height = if (i == 0) 200.dp else 176.dp)
                    .shadow(if (i == 0) 14.dp else 4.dp, shape)
                    .clip(shape),
            ) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surfaceContainerHighest) {
                    top.getOrNull(i)?.let {
                        AsyncImage(it.thumbnail, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingRow(label: String, value: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label)
        Text(
            value,
            Modifier.weight(1f).padding(start = 16.dp, end = 8.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Icon(Icons.Next, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Primero los filtros puestos, que son lo que puede extrañar si faltan fotos. */
private fun filtersLabel(f: Filters): String = listOfNotNull(
    f.kind.label.takeIf { f.kind != Kind.ALL },
    datesLabel(f).takeIf { f.from != null || f.to != null },
    albumsLabel(f).takeIf { f.albums.isNotEmpty() },
    "Con conservadas".takeIf { f.includeKept },
    f.order.label,
).joinToString(" · ")

private fun datesLabel(f: Filters): String = when {
    f.from != null && f.to != null && f.from == f.to -> formatDate(f.from)
    f.from != null && f.to != null -> "${formatDate(f.from)} – ${formatDate(f.to)}"
    f.from != null -> "Desde ${formatDate(f.from)}"
    f.to != null -> "Hasta ${formatDate(f.to)}"
    else -> "Cualquiera"
}

private fun albumsLabel(f: Filters): String = when (f.albums.size) {
    0 -> "Todos"
    1 -> f.albums.first()
    else -> "${f.albums.size} elegidos"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OrderSheet(filters: Filters, onFilters: (Filters) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(bottom = 24.dp)) {
            for (order in Order.entries) {
                val choose = { onFilters(filters.copy(order = order)); onDismiss() }
                Row(
                    Modifier.fillMaxWidth().clickable(onClick = choose).padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(filters.order == order, onClick = choose)
                    Text(order.label, Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AlbumsSheet(
    library: List<MediaItem>,
    filters: Filters,
    onFilters: (Filters) -> Unit,
    onDismiss: () -> Unit,
) {
    val albums = remember(library) {
        library.groupBy { it.album }
            .map { (name, items) -> Triple(name, items.size, items.sumOf { it.size }) }
            .sortedByDescending { it.third }
    }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        LazyColumn(Modifier.padding(bottom = 24.dp)) {
            item {
                AlbumRow("Todos los álbumes", null, filters.albums.isEmpty()) {
                    onFilters(filters.copy(albums = emptySet()))
                }
            }
            items(albums) { (name, count, bytes) ->
                AlbumRow(name, "${formatCount(count)} · ${formatSize(bytes)}", name in filters.albums) {
                    onFilters(
                        filters.copy(albums = if (name in filters.albums) filters.albums - name else filters.albums + name),
                    )
                }
            }
        }
    }
}

@Composable
private fun AlbumRow(name: String, detail: String?, checked: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked, onCheckedChange = { onToggle() })
        Text(name, Modifier.weight(1f).padding(horizontal = 8.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (detail != null) {
            Text(
                detail,
                Modifier.padding(end = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DatesDialog(filters: Filters, onFilters: (Filters) -> Unit, onDismiss: () -> Unit) {
    val state = rememberDateRangePickerState(
        initialSelectedStartDateMillis = filters.from?.toPickerMillis(),
        initialSelectedEndDateMillis = filters.to?.toPickerMillis(),
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    // Con un solo día elegido, el rango es ese día.
                    val from = state.selectedStartDateMillis?.toLocalDate()
                    onFilters(filters.copy(from = from, to = state.selectedEndDateMillis?.toLocalDate() ?: from))
                    onDismiss()
                },
            ) { Text("Aplicar") }
        },
        dismissButton = {
            TextButton(onClick = { onFilters(filters.copy(from = null, to = null)); onDismiss() }) {
                Text("Quitar fechas")
            }
        },
    ) {
        DateRangePicker(
            state,
            Modifier.weight(1f),
            title = { Text("Entre dos fechas", Modifier.padding(start = 24.dp, top = 20.dp)) },
        )
    }
}

// El selector de Material trabaja con medianoche UTC.
private fun LocalDate.toPickerMillis() = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
private fun Long.toLocalDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()
