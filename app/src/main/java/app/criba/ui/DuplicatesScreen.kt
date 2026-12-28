package app.criba.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.criba.data.CopyGroup
import app.criba.data.Likeness
import app.criba.data.MediaItem
import coil3.compose.AsyncImage

private const val COLUMNS = 3

/** Copias idénticas y fotos parecidas, por grupos. En [copies] falta el tipo que aún se está buscando. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DuplicatesScreen(
    copies: Map<Likeness, List<CopyGroup>>,
    progress: Float,
    likeness: Likeness,
    onLikeness: (Likeness) -> Unit,
    onToggle: (MediaItem) -> Unit,
    onOpen: (MediaItem) -> Unit,
    onApply: () -> Unit,
    onBack: () -> Unit,
) {
    val groups = copies[likeness]
    val identical = likeness == Likeness.IDENTICAL
    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        Column(Modifier.padding(horizontal = 24.dp)) {
            ScreenHeader("Duplicados y parecidas", onBack)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Likeness.entries.forEachIndexed { i, option ->
                    SegmentedButton(
                        selected = likeness == option,
                        onClick = { onLikeness(option) },
                        shape = SegmentedButtonDefaults.itemShape(i, Likeness.entries.size),
                        icon = {},
                    ) {
                        val name = if (option == Likeness.IDENTICAL) "Idénticas" else "Parecidas"
                        Text(listOfNotNull(name, copies[option]?.let { formatCount(it.size) }).joinToString(" · "))
                    }
                }
            }
            Text(
                when {
                    groups == null && identical -> "Comparando archivos. Los vídeos grandes tardan más."
                    groups == null && Likeness.IDENTICAL !in copies -> "Empezará al terminar con las idénticas."
                    groups == null -> "Comparando fotos. La primera vez tarda más."
                    groups.isEmpty() -> if (identical) "No hay copias idénticas." else "No hay fotos parecidas."
                    identical -> "Toca para elegir con cuáles te quedas. Mantén pulsado para ver en grande."
                    else -> "Toca las que quieras conservar: una, varias o todas. Mantén pulsado para ver en grande."
                },
                Modifier.padding(vertical = 16.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (groups == null && (identical || Likeness.IDENTICAL in copies)) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().height(8.dp),
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    drawStopIndicator = {},
                )
            }
        }
        if (groups.isNullOrEmpty()) return@Column

        key(likeness) {
            LazyColumn(
                Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(groups, key = { it.items.first().key }) { group ->
                    Group(group, identical, onToggle, onOpen, Modifier.animateItem())
                }
            }
        }

        val extra = groups.flatMap { it.extra }
        val chosen = groups.any { it.chosen.isNotEmpty() }
        Column(Modifier.padding(horizontal = 24.dp, vertical = 16.dp)) {
            Button(onClick = onApply, enabled = chosen, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                Text(
                    when {
                        !chosen -> "Elige con cuáles te quedas"
                        extra.isEmpty() -> "Conservar las elegidas"
                        else -> "Descartar ${
                            if (identical) countOf(extra.size, "copia", "copias") else countOf(extra.size, "foto", "fotos")
                        } · ${formatSize(extra.sumOf { it.size })}"
                    },
                    fontSize = 16.sp,
                )
            }
            Text(
                "Los grupos sin elegir no se tocan. Podrás revisar antes de borrar.",
                Modifier.padding(top = 8.dp).align(Alignment.CenterHorizontally),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Group(
    group: CopyGroup,
    identical: Boolean,
    onToggle: (MediaItem) -> Unit,
    onOpen: (MediaItem) -> Unit,
    modifier: Modifier,
) {
    val first = group.items.first()
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row {
                Text(
                    if (identical) countOf(group.items.size, "copia", "copias")
                    else countOf(group.items.size, "foto", "fotos"),
                    Modifier.weight(1f),
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    listOfNotNull(
                        "Vídeo de ${formatDuration(first.durationMs)}".takeIf { first.isVideo },
                        if (identical) "${formatSize(first.size)} cada una" else formatDate(first.dateMs),
                    ).joinToString(" · "),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            for (row in group.items.chunked(COLUMNS)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (item in row) {
                        val fate = when {
                            group.chosen.isEmpty() -> Fate.OPEN
                            item.key in group.chosen -> Fate.STAYS
                            else -> Fate.GOES
                        }
                        val details =
                            if (identical) listOf(item.album, item.name)
                            else listOf(formatSize(item.size), "${item.width} × ${item.height}", item.album)
                        Copy(item, fate, details, { onToggle(item) }, { onOpen(item) }, Modifier.weight(1f))
                    }
                    repeat(COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

private enum class Fate(val label: String) { OPEN("Sin elegir"), STAYS("Se queda"), GOES("Se descarta") }

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Copy(
    item: MediaItem,
    fate: Fate,
    details: List<String>,
    onToggle: () -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier,
) {
    Column(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(
                onClickLabel = if (fate == Fate.STAYS) "Dejar de elegir" else "Conservar",
                onLongClickLabel = "Ver en grande",
                onLongClick = onOpen,
                onClick = onToggle,
            ),
    ) {
        Box(
            Modifier
                .aspectRatio(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        ) {
            AsyncImage(
                item.uri, item.name, Modifier.fillMaxSize(),
                alpha = if (fate == Fate.GOES) .4f else 1f,
                contentScale = ContentScale.Crop,
            )
            val badge = Modifier.align(Alignment.TopEnd).padding(6.dp).size(26.dp)
            when (fate) {
                Fate.OPEN -> Box(badge.background(Color.Black.copy(alpha = .25f), CircleShape).border(2.dp, Color.White, CircleShape))
                Fate.STAYS -> Icon(Icons.Check, null, badge.background(KeepColor, CircleShape).padding(5.dp), tint = Color.White)
                Fate.GOES -> Icon(Icons.Trash, null, badge.background(DiscardColor, CircleShape).padding(5.dp), tint = Color.White)
            }
        }
        Text(
            fate.label,
            Modifier.padding(top = 6.dp),
            fontSize = 13.sp,
            lineHeight = 17.sp,
            fontWeight = FontWeight.SemiBold,
        )
        for (line in details) {
            Text(
                line,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
