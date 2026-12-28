package app.criba.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.criba.data.MediaItem
import coil3.compose.AsyncImage

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ReviewScreen(
    pending: List<MediaItem>,
    busy: Boolean,
    onRescue: (MediaItem) -> Unit,
    onOpen: (MediaItem) -> Unit,
    onTrash: () -> Unit,
    onBack: () -> Unit,
) {
    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        Column(Modifier.padding(horizontal = 24.dp)) {
            ScreenHeader("Antes de borrar", onBack)
            Text(
                if (pending.isEmpty()) "No hay nada marcado para borrar."
                else "Toca una para conservarla. Mantén pulsado para verla en grande.",
                Modifier.padding(top = 4.dp, bottom = 16.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LazyVerticalGrid(
            GridCells.Fixed(3),
            Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(pending, key = { it.key }) { item ->
                Box(
                    Modifier
                        .animateItem()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        .combinedClickable(
                            enabled = !busy,
                            onClickLabel = "Conservar",
                            onLongClickLabel = "Ver en grande",
                            onLongClick = { onOpen(item) },
                            onClick = { onRescue(item) },
                        ),
                ) {
                    AsyncImage(item.thumbnail, item.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    Text(
                        listOfNotNull(
                            formatDuration(item.durationMs).takeIf { item.isVideo },
                            formatSize(item.size),
                        ).joinToString(" · "),
                        Modifier
                            .align(Alignment.BottomStart)
                            .padding(6.dp)
                            .background(Color.Black.copy(alpha = .6f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        color = Color.White,
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                    )
                }
            }
        }
        if (pending.isNotEmpty()) {
            Column(Modifier.padding(horizontal = 24.dp, vertical = 16.dp)) {
                Button(
                    onClick = onTrash,
                    enabled = !busy,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC9353B), contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                ) {
                    Text(
                        "Mover ${formatCount(pending.size)} a la papelera · ${formatSize(pending.sumOf { it.size })}",
                        fontSize = 16.sp,
                    )
                }
                Text(
                    "Podrás recuperarlas durante 30 días.",
                    Modifier.padding(top = 8.dp).align(Alignment.CenterHorizontally),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
