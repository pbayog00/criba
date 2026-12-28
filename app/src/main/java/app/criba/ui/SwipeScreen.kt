package app.criba.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import app.criba.Step
import app.criba.data.Decision
import app.criba.data.MediaItem
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlin.math.min

private val Direction.color
    get() = when (this) {
        Direction.KEEP -> KeepColor
        Direction.DISCARD -> DiscardColor
        Direction.LATER -> LaterColor
        Direction.OPEN -> OpenColor
    }

private val Direction.icon
    get() = when (this) {
        Direction.KEEP -> Icons.Heart
        Direction.DISCARD -> Icons.Trash
        Direction.LATER -> Icons.Later
        Direction.OPEN -> Icons.Open
    }

private fun Decision?.direction() = when (this) {
    Decision.KEEP -> Direction.KEEP
    null -> Direction.LATER
    else -> Direction.DISCARD
}

private fun Direction.decision() = when (this) {
    Direction.KEEP -> Decision.KEEP
    Direction.DISCARD -> Decision.DISCARD
    Direction.LATER, Direction.OPEN -> null
}

@Composable
fun SwipeScreen(
    queue: List<MediaItem>,
    history: List<Step>,
    undone: Step?,
    pending: List<MediaItem>,
    onDecide: (MediaItem, Decision?) -> Unit,
    onUndo: () -> Unit,
    onOpen: (MediaItem) -> Unit,
    onReview: () -> Unit,
    onBack: () -> Unit,
    viewerOpen: Boolean = false,
) = CribaTheme(dark = true) {
    val top = queue.firstOrNull()
    var muted by rememberSaveable { mutableStateOf(true) }

    Box(Modifier.fillMaxSize().background(Color(0xFF0B0B0D))) {
        Ambient(top)

        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) { Icon(Icons.Back, "Volver", tint = Color.White) }
                Text(
                    if (top == null) "" else "${formatCount(history.size + 1)} de ${formatCount(history.size + queue.size)}",
                    Modifier.weight(1f),
                    color = Color.White.copy(alpha = .75f),
                )
                if (top != null) OpenInPhotos(top)
                PendingPill(pending, onReview)
            }

            if (top == null) {
                Finished(history, pending, onUndo, onReview, onBack)
            } else {
                Deck(queue, undone, muted, { muted = !muted }, onDecide, onUndo, history.isNotEmpty(), onOpen, viewerOpen)
            }
        }
    }
}

/** La propia foto, muy desenfocada, da color al fondo. */
@Composable
private fun Ambient(item: MediaItem?) {
    Crossfade(item, animationSpec = tween(500), label = "fondo") { current ->
        if (current != null) {
            AsyncImage(
                current.thumbnail,
                null,
                Modifier.fillMaxSize().blur(70.dp).alpha(.38f),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

@Composable
private fun PendingPill(pending: List<MediaItem>, onClick: () -> Unit) {
    if (pending.isEmpty()) return
    val pop = remember { androidx.compose.animation.core.Animatable(1f) }
    LaunchedEffect(pending.size) {
        pop.snapTo(1.14f)
        pop.animateTo(1f, spring(dampingRatio = .4f, stiffness = Spring.StiffnessMedium))
    }
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Color.White.copy(alpha = .14f),
        contentColor = Color.White,
        modifier = Modifier.padding(end = 8.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value },
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Trash, "Revisar lo marcado para borrar", Modifier.size(17.dp))
            Spacer(Modifier.width(7.dp))
            Text("${formatCount(pending.size)} · ${formatSize(pending.sumOf { it.size })}", fontSize = 14.sp)
        }
    }
}

@Composable
private fun Deck(
    queue: List<MediaItem>,
    undone: Step?,
    muted: Boolean,
    onMute: () -> Unit,
    onDecide: (MediaItem, Decision?) -> Unit,
    onUndo: () -> Unit,
    canUndo: Boolean,
    onOpen: (MediaItem) -> Unit,
    viewerOpen: Boolean,
) {
    val top = queue.first()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var motion by remember { mutableStateOf<CardMotion?>(null) }
    val decide by rememberUpdatedState(onDecide)
    val video = if (top.isVideo && !viewerOpen) key(top.key) { rememberVideo(top, muted) } else null

    fun leave(direction: Direction, fromButton: Boolean) {
        val m = motion ?: return
        if (m.leaving) return
        scope.launch {
            m.leave(direction, fromButton)
            decide(top, direction.decision())
        }
    }

    // Toda la zona por encima de los botones sirve para deslizar, sea cual sea la forma de la foto.
    var area by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var photo by remember { mutableStateOf<Rect?>(null) }
    val release by rememberUpdatedState { direction: Direction? ->
        if (direction != null && direction != Direction.OPEN) {
            leave(direction, fromButton = false)
        } else {
            motion?.let { scope.launch { it.settle() } }
            if (direction == Direction.OPEN && motion?.leaving == false) context.openInPhotos(top)
        }
        Unit
    }
    val tap by rememberUpdatedState { position: Offset ->
        if (photo?.contains(position) == true) video?.toggle() ?: onOpen(top)
    }
    // Arrastrar y tocar se deciden en un solo sitio: un deslizamiento nunca cuenta como toque.
    val gestures = Modifier
        .onGloballyPositioned { area = it }
        .systemGestureExclusion()
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown()
                val start = awaitTouchSlopOrCancellation(down.id) { change, over ->
                    change.consume()
                    motion?.drag(over)
                }
                if (start != null) {
                    val released = drag(start.id) {
                        motion?.drag(it.positionChange())
                        it.consume()
                    }
                    release(motion?.pull?.takeIf { released && it.armed }?.direction)
                } else {
                    val up = currentEvent.changes.firstOrNull { it.id == down.id }
                    if (up != null && up.changedToUp() && up.uptimeMillis - down.uptimeMillis < 500) tap(down.position)
                }
            }
        }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).then(gestures).testTag("zona")) {
            BoxWithConstraints(
                Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                val areaWidth = constraints.maxWidth.toFloat()
                val areaHeight = constraints.maxHeight.toFloat()
                val current = remember(top.key, areaWidth, areaHeight) {
                    val returning = undone?.takeIf { it.item.key == top.key }
                    CardMotion(areaWidth, areaHeight, returning?.let { it.decision.direction() })
                }
                LaunchedEffect(current) {
                    motion = current
                    current.settle()
                }
                ThresholdHaptics(current)

                // La siguiente ya está cargada debajo y va apareciendo al apartar la de arriba.
                for (item in queue.take(2).asReversed()) {
                    key(item.key) {
                        MediaCard(
                            item = item,
                            isTop = item.key == top.key,
                            motion = current,
                            video = video.takeIf { item.key == top.key },
                            muted = muted,
                            onMute = onMute,
                            onPlaced = { card -> photo = area?.takeIf { it.isAttached }?.localBoundingBoxOf(card, clipBounds = false) },
                        )
                    }
                }
            }

            Column(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (video != null) {
                    Slider(
                        value = video.progress.coerceIn(0f, 1f),
                        onValueChange = video::seek,
                        modifier = Modifier.fillMaxWidth().height(28.dp),
                        colors = SliderDefaults.colors(inactiveTrackColor = Color.White.copy(alpha = .2f)),
                    )
                }
                Text(
                    listOfNotNull(
                        formatSize(top.size),
                        formatDate(top.dateMs),
                        formatDuration(top.durationMs).takeIf { top.isVideo },
                    ).joinToString("  ·  "),
                    Modifier.padding(top = 8.dp),
                    color = Color.White,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    top.album,
                    color = Color.White.copy(alpha = .6f),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundAction(Icons.Trash, "Borrar", 64, DiscardColor) { leave(Direction.DISCARD, true) }
            RoundAction(Icons.Undo, "Deshacer", 48, Color.White, canUndo) { if (motion?.leaving != true) onUndo() }
            RoundAction(Icons.Later, "Decidir luego", 48, Color.White) { leave(Direction.LATER, true) }
            RoundAction(Icons.Heart, "Conservar", 64, KeepColor) { leave(Direction.KEEP, true) }
        }
    }
}

/** Vibra al cruzar el umbral en ambos sentidos: se nota cuándo soltar cuenta y cuándo no. */
@Composable
private fun ThresholdHaptics(motion: CardMotion) {
    val view = LocalView.current
    LaunchedEffect(motion) {
        snapshotFlow { motion.pull.armed }.drop(1).collect { armed ->
            if (!motion.leaving) {
                view.performHapticFeedback(
                    if (armed) HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE
                    else HapticFeedbackConstants.GESTURE_THRESHOLD_DEACTIVATE,
                )
            }
        }
    }
}

@Composable
private fun MediaCard(
    item: MediaItem,
    isTop: Boolean,
    motion: CardMotion,
    video: VideoState?,
    muted: Boolean,
    onMute: () -> Unit,
    onPlaced: (LayoutCoordinates) -> Unit,
) {
    // Si las dimensiones guardadas no cuadran con la imagen real, manda la imagen.
    var ratio by remember { mutableFloatStateOf(item.aspectRatio) }
    fun adjust(state: AsyncImagePainter.State.Success) {
        val image = state.result.image
        if (image.width > 0 && image.height > 0) ratio = image.width.toFloat() / image.height
    }
    val density = LocalDensity.current
    val fit = min(motion.width / ratio, motion.height)
    val width = with(density) { (fit * ratio).toDp() }
    val height = with(density) { fit.toDp() }
    val shape = RoundedCornerShape(26.dp)

    Box(
        Modifier
            .zIndex(if (isTop) 1f else 0f)
            .onGloballyPositioned { if (isTop) onPlaced(it) }
            .graphicsLayer {
                // Al abrir en Google Fotos la tarjeta se queda, así que la siguiente no asoma.
                val pull = motion.pull
                val progress = if (pull.direction == Direction.OPEN) 0f else pull.progress.coerceIn(0f, 1f)
                if (isTop) {
                    val offset = motion.offset
                    translationX = offset.x
                    translationY = offset.y
                    rotationZ = offset.x / motion.width * 14f
                    if (motion.leaving && motion.pull.direction == Direction.DISCARD) {
                        val away = ((-offset.x / motion.width) - HORIZONTAL_THRESHOLD).coerceIn(0f, 1f)
                        scaleX = 1f - away * .45f
                        scaleY = scaleX
                    }
                } else {
                    alpha = progress
                    scaleX = .9f + .1f * progress
                    scaleY = scaleX
                }
            }
            .size(width, height)
            .clip(shape)
            .background(Color(0xFF1D1D22))
            .testTag(if (isTop) "tarjeta" else "siguiente"),
    ) {
        // La miniatura se ve al momento, mientras llega el original o arranca el vídeo.
        AsyncImage(
            item.thumbnail,
            if (item.isVideo) "Vídeo ${item.name}" else "Foto ${item.name}",
            Modifier.fillMaxSize(),
            contentScale = ContentScale.Fit,
            // La proporción exacta de una foto la da el original; la miniatura está redondeada.
            onSuccess = { if (item.isVideo || item.width <= 0 || item.height <= 0) adjust(it) },
        )
        if (!item.isVideo) {
            AsyncImage(item.uri, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit, onSuccess = ::adjust)
        }
        if (video != null) {
            VideoSurface(video, Modifier.fillMaxSize())
            if (!video.playing) {
                Icon(
                    Icons.Play, "En pausa",
                    Modifier.align(Alignment.Center).size(64.dp).background(Color.Black.copy(alpha = .4f), CircleShape).padding(16.dp),
                    tint = Color.White,
                )
            }
            IconButton(
                onClick = onMute,
                modifier = Modifier.align(Alignment.TopEnd).padding(10.dp).background(Color.Black.copy(alpha = .4f), CircleShape),
            ) {
                Icon(if (muted) Icons.Muted else Icons.Sound, if (muted) "Activar sonido" else "Silenciar", tint = Color.White)
            }
        } else if (item.isVideo) {
            Icon(
                Icons.Play, null,
                Modifier.align(Alignment.Center).size(64.dp).background(Color.Black.copy(alpha = .4f), CircleShape).padding(16.dp),
                tint = Color.White,
            )
        }
        if (isTop) Verdict(motion)
    }
}

/** Tinte y sello que crecen con el gesto; al cruzar el umbral el sello se rellena y da un salto. */
@Composable
private fun Verdict(motion: CardMotion) {
    val pull by remember(motion) { derivedStateOf { motion.pull } }
    val direction by remember(motion) { derivedStateOf { motion.pull.direction } }
    val armed by remember(motion) { derivedStateOf { motion.pull.armed } }
    val shown = direction ?: return
    val pop by animateFloatAsState(
        if (armed) 1.22f else .85f,
        spring(dampingRatio = .4f, stiffness = Spring.StiffnessMedium),
        label = "sello",
    )
    val fill by animateColorAsState(if (armed) shown.color else Color.Black.copy(alpha = .45f), label = "relleno")

    Box(
        Modifier.fillMaxSize().drawBehind {
            drawRect(shown.color, alpha = (pull.progress.coerceIn(0f, 1f) * .42f))
        },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .graphicsLayer {
                    alpha = (pull.progress * 1.6f - .2f).coerceIn(0f, 1f)
                    scaleX = pop
                    scaleY = pop
                    // Se queda más cerca del centro de la pantalla para que no se salga por el borde.
                    translationX = -motion.offset.x * .4f
                    rotationZ = -motion.offset.x / motion.width * 14f
                }
                .size(92.dp)
                .background(fill, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(shown.icon, null, Modifier.size(44.dp), tint = Color.White)
        }
    }
}

@Composable
private fun RoundAction(
    icon: ImageVector,
    label: String,
    size: Int,
    tint: Color,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = Color.White.copy(alpha = .1f),
        modifier = Modifier.size(size.dp).alpha(if (enabled) 1f else .35f),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, label, Modifier.size((size * .42f).dp), tint = tint)
        }
    }
}

@Composable
private fun Finished(
    history: List<Step>,
    pending: List<MediaItem>,
    onUndo: () -> Unit,
    onReview: () -> Unit,
    onBack: () -> Unit,
) {
    val discarded = history.filter { it.decision == Decision.DISCARD }
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(88.dp).background(KeepColor, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Check, null, Modifier.size(44.dp), tint = Color.White)
        }
        Text(
            "Has llegado al final",
            Modifier.padding(top = 24.dp),
            color = Color.White,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            "${countOf(history.count { it.decision == Decision.KEEP }, "conservada", "conservadas")} · " +
                "${countOf(discarded.size, "para borrar", "para borrar")} · " +
                "${countOf(history.count { it.decision == null }, "para luego", "para luego")}",
            Modifier.padding(top = 8.dp, bottom = 28.dp),
            color = Color.White.copy(alpha = .7f),
        )
        if (pending.isNotEmpty()) {
            Button(onClick = onReview, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                Text("Revisar y borrar · ${formatSize(pending.sumOf { it.size })}", fontSize = 16.sp)
            }
        }
        TextButton(onClick = onBack, modifier = Modifier.padding(top = 8.dp)) { Text("Volver al inicio") }
        if (history.isNotEmpty()) TextButton(onClick = onUndo) { Text("Deshacer la última") }
    }
}
