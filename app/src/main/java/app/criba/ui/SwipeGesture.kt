package app.criba.ui

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs

enum class Direction {
    KEEP, DISCARD, LATER,

    /** Abrir en Google Fotos: no decide nada y la tarjeta vuelve a su sitio. */
    OPEN,
}

/** Parte del ancho (o del alto, hacia arriba y hacia abajo) que hay que superar para que soltar cuente. */
const val HORIZONTAL_THRESHOLD = .35f
const val VERTICAL_THRESHOLD = .22f

data class Pull(val direction: Direction?, val progress: Float) {
    /** Si se suelta ahora, cuenta. */
    val armed get() = direction != null && progress >= 1f
}

/** Hacia dónde va la tarjeta y cuánto falta: progreso 1 es el umbral. La velocidad no influye. */
fun pullOf(offset: Offset, width: Float, height: Float): Pull {
    if (width <= 0 || height <= 0) return Pull(null, 0f)
    val horizontal = abs(offset.x) / (width * HORIZONTAL_THRESHOLD)
    val vertical = abs(offset.y) / (height * VERTICAL_THRESHOLD)
    return when {
        vertical > horizontal -> Pull(if (offset.y < 0) Direction.LATER else Direction.OPEN, vertical)
        offset.x > 0 -> Pull(Direction.KEEP, horizontal)
        offset.x < 0 -> Pull(Direction.DISCARD, horizontal)
        else -> Pull(null, 0f)
    }
}

/** Posición de la tarjeta visible. [width] y [height] son los de la zona de juego. */
class CardMotion(val width: Float, val height: Float, enterFrom: Direction?) {
    var offset by mutableStateOf(enterFrom?.let(::exitPoint) ?: Offset.Zero)
        private set

    /** Ya se ha decidido y está saliendo: ignora más gestos. */
    var leaving by mutableStateOf(false)
        private set

    private var animation: Job? = null

    val pull get() = pullOf(offset, width, height)

    /** Es inmediato para que, al soltar, se juzgue la posición exacta del dedo. */
    fun drag(delta: Offset) {
        if (leaving) return
        animation?.cancel()
        offset += delta
    }

    suspend fun settle() {
        if (!leaving) animateTo(Offset.Zero, spring(dampingRatio = .55f, stiffness = Spring.StiffnessMediumLow))
    }

    suspend fun leave(direction: Direction, fromButton: Boolean = false) {
        if (leaving) return
        leaving = true
        val target = exitPoint(direction).let {
            if (direction == Direction.LATER) it.copy(x = offset.x) else it.copy(y = it.y + offset.y)
        }
        animateTo(target, tween(if (fromButton) 340 else 230, easing = FastOutLinearInEasing))
    }

    private suspend fun animateTo(target: Offset, spec: AnimationSpec<Offset>) {
        animation?.cancel()
        coroutineScope {
            animation = launch {
                animate(Offset.VectorConverter, offset, target, animationSpec = spec) { value, _ -> offset = value }
            }
        }
    }

    private fun exitPoint(direction: Direction) = when (direction) {
        Direction.KEEP -> Offset(width * 1.35f, 0f)
        Direction.DISCARD -> Offset(-width * 1.35f, height * .12f)
        Direction.LATER -> Offset(0f, -height * 1.3f)
        Direction.OPEN -> Offset.Zero
    }
}
