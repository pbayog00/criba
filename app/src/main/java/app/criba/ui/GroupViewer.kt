package app.criba.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.criba.data.CopyGroup
import app.criba.data.Fate
import app.criba.data.MediaItem
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch

/** Un grupo en grande: se desliza entre sus fotos y se decide cada una sin volver a la lista. */
@Composable
fun GroupViewer(
    group: CopyGroup,
    start: MediaItem,
    onKeep: (MediaItem) -> Unit,
    onDiscard: (MediaItem) -> Unit,
    onClose: () -> Unit,
) {
    val items = group.items
    val pager = rememberPagerState(items.indexOfFirst { it.key == start.key }.coerceAtLeast(0)) { items.size }
    val current = items[pager.currentPage.coerceAtMost(items.lastIndex)]
    val fate = group.fate(current)

    Column(Modifier.fillMaxSize().background(Color.Black).systemBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            OpenInPhotos(current)
            Text(
                "${pager.currentPage + 1} de ${items.size}",
                Modifier.weight(1f),
                color = Color.White,
                textAlign = TextAlign.Center,
            )
            CloseButton(onClose)
        }
        HorizontalPager(pager, Modifier.weight(1f).testTag("grupo"), beyondViewportPageCount = 1, key = { items[it].key }, pageSpacing = 12.dp) { page ->
            ZoomableMedia(items[page], playing = page == pager.settledPage)
        }
        Text(
            listOf(formatSize(current.size), "${current.width} × ${current.height}", current.album).joinToString(" · "),
            Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 10.dp),
            color = Color.White.copy(alpha = .7f),
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Thumbnails(group, pager.currentPage) { pager.animateScrollToPage(it) }
        Row(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // En el mismo orden que al deslizar tarjetas: borrar a la izquierda, conservar a la derecha.
            Choice("Descartar", Icons.Trash, DiscardColor, fate == Fate.GOES, group.canDiscard(current), Modifier.weight(1f)) {
                onDiscard(current)
            }
            Choice("Conservar", Icons.Check, KeepColor, fate == Fate.STAYS, true, Modifier.weight(1f)) { onKeep(current) }
        }
    }
}

@Composable
private fun Thumbnails(group: CopyGroup, current: Int, onSelect: suspend (Int) -> Unit) {
    val scope = rememberCoroutineScope()
    val list = rememberLazyListState(current)
    LaunchedEffect(current) { list.animateScrollToItem((current - 2).coerceAtLeast(0)) }
    // Si caben, centradas; si no, se desplazan.
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        LazyRow(
            state = list,
            contentPadding = PaddingValues(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(group.items, key = { _, item -> item.key }) { i, item ->
                val fate = group.fate(item)
                val shape = RoundedCornerShape(10.dp)
                Box(
                    Modifier
                        .size(60.dp)
                        .clip(shape)
                        .background(Color.White.copy(alpha = .12f))
                        .then(if (i == current) Modifier.border(2.dp, Color.White, shape) else Modifier)
                        .clickable { scope.launch { onSelect(i) } }
                        .semantics { contentDescription = "${i + 1} de ${group.items.size}: ${fate.label}" },
                ) {
                    AsyncImage(
                        item.thumbnail, null, Modifier.fillMaxSize().padding(if (i == current) 2.dp else 0.dp),
                        alpha = if (fate == Fate.GOES) .45f else 1f,
                        contentScale = ContentScale.Crop,
                    )
                    FateBadge(fate, 20.dp, Modifier.align(Alignment.TopEnd).padding(4.dp))
                }
            }
        }
    }
}

@Composable
private fun Choice(
    label: String,
    icon: ImageVector,
    color: Color,
    active: Boolean,
    enabled: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (active) color else Color.White.copy(alpha = .14f),
            contentColor = Color.White,
            disabledContainerColor = Color.White.copy(alpha = .06f),
            disabledContentColor = Color.White.copy(alpha = .35f),
        ),
        modifier = modifier.height(56.dp),
    ) {
        Icon(icon, null, Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, fontSize = 16.sp)
    }
}
