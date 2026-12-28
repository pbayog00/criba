package app.criba.data

import android.graphics.Bitmap
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.sqrt

/** Lado de la miniatura con la que se comparan las fotos. */
private const val SIDE = 16

/** Dos fotos hechas con menos de este margen pueden ser de la misma ráfaga. */
private const val BURST_MS = 10_000L

/*
 * Umbrales medidos con 3000 fotos variadas de Open Images y 170 vídeos de Kinetics. Las copias reducidas y
 * recomprimidas dan 0,98 o más; entre fotos distintas, el máximo es 0,92 y el 99 % no llega a 0,6.
 * Con segundos de diferencia, a partir de 0,6 suele ser la misma escena en movimiento.
 */
private const val COPY_LIKENESS = .98f
private val CopyDistance = sqrt(2 - 2 * COPY_LIKENESS) + 1e-3f
private const val BURST_LIKENESS = .6f
private const val COPY_COLOR = 8
private const val COPY_SHAPE = .05

/** Miniatura de 16 × 16 en RGB: tres bytes por punto. Es lo único que se guarda de la foto para compararla. */
fun lookOf(bitmap: Bitmap): ByteArray {
    val w = bitmap.width
    val h = bitmap.height
    val pixels = IntArray(w * h).also { bitmap.getPixels(it, 0, w, 0, 0, w, h) }
    val look = ByteArray(SIDE * SIDE * 3)
    for (row in 0 until SIDE) for (col in 0 until SIDE) {
        val top = row * h / SIDE
        val left = col * w / SIDE
        var r = 0L
        var g = 0L
        var b = 0L
        var n = 0
        for (y in top until ((row + 1) * h / SIDE).coerceAtLeast(top + 1)) {
            for (x in left until ((col + 1) * w / SIDE).coerceAtLeast(left + 1)) {
                val p = pixels[y * w + x]
                r += p shr 16 and 255
                g += p shr 8 and 255
                b += p and 255
                n++
            }
        }
        val i = (row * SIDE + col) * 3
        look[i] = (r / n).toByte()
        look[i + 1] = (g / n).toByte()
        look[i + 2] = (b / n).toByte()
    }
    return look
}

private class Photo(val item: MediaItem, val look: ByteArray) {
    /** Luminosidad sin media y con norma 1, para que el producto de dos fotos sea su correlación. */
    val light = FloatArray(SIDE * SIDE) { i ->
        .299f * look.at(i * 3) + .587f * look.at(i * 3 + 1) + .114f * look.at(i * 3 + 2)
    }

    /** [light] resumida en 4 × 4. La distancia entre resúmenes nunca supera la distancia entre fotos. */
    val coarse = FloatArray(16)

    /** Diferencia entre la mitad de arriba y la de abajo: dos copias tampoco se separan aquí más que en total. */
    val tilt: Float
    val shape = ln(item.aspectRatio.toDouble())

    init {
        val mean = light.average().toFloat()
        for (i in light.indices) light[i] -= mean
        val norm = sqrt(light.fold(0f) { sum, v -> sum + v * v })
        // Una foto lisa no tiene nada que comparar: se queda a cero y no se parece a ninguna.
        for (i in light.indices) light[i] = if (norm < SIDE) 0f else light[i] / norm
        for (i in light.indices) coarse[i / SIDE / 4 * 4 + i % SIDE / 4] += light[i] / 4
        tilt = (coarse.take(8).sum() - coarse.drop(8).sum()) / 4
    }

    fun likeness(other: Photo): Float {
        var sum = 0f
        for (i in light.indices) sum += light[i] * other.light[i]
        return sum
    }

    fun isCopyOf(other: Photo): Boolean {
        if (abs(shape - other.shape) > COPY_SHAPE) return false
        // Descarta casi todo sin comparar los 256 puntos.
        var distance = 0f
        for (i in coarse.indices) {
            val d = coarse[i] - other.coarse[i]
            distance += d * d
            if (distance > CopyDistance * CopyDistance) return false
        }
        return likeness(other) >= COPY_LIKENESS &&
            look.indices.sumOf { abs(look.at(it) - other.look.at(it)) } <= COPY_COLOR * look.size
    }

    private fun ByteArray.at(i: Int) = this[i].toInt() and 255
}

/**
 * Grupos de fotos parecidas: ráfagas, hechas con segundos de diferencia, y versiones de la misma foto con otra
 * calidad o tamaño, sean de cuando sean. [looks] va por clave; lo que no esté ahí no se compara.
 */
fun groupSimilar(photos: List<MediaItem>, looks: Map<String, ByteArray>): List<List<MediaItem>> {
    val all = photos.sortedBy { it.dateMs }.mapNotNull { item -> looks[item.key]?.let { Photo(item, it) } }
    val parent = IntArray(all.size) { it }
    fun root(i: Int): Int {
        var r = i
        while (parent[r] != r) {
            parent[r] = parent[parent[r]]
            r = parent[r]
        }
        return r
    }
    // Ráfagas: van por fecha, así que basta con mirar las inmediatas.
    for (i in all.indices) {
        var j = i + 1
        while (j < all.size && all[j].item.dateMs - all[i].item.dateMs <= BURST_MS) {
            if (all[i].likeness(all[j]) >= BURST_LIKENESS) parent[root(j)] = root(i)
            j++
        }
    }
    // Copias, sean de cuando sean: ordenadas por [Photo.tilt], solo hay que mirar las de valor cercano.
    val byTilt = all.indices.sortedBy { all[it].tilt }
    for (x in byTilt.indices) {
        val a = all[byTilt[x]]
        var y = x + 1
        while (y < byTilt.size && all[byTilt[y]].tilt - a.tilt <= CopyDistance) {
            if (a.isCopyOf(all[byTilt[y]])) parent[root(byTilt[y])] = root(byTilt[x])
            y++
        }
    }
    return all.indices.groupBy(::root).values.filter { it.size > 1 }.map { group -> group.map { all[it].item } }
}
