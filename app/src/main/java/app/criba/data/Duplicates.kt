package app.criba.data

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest

enum class Likeness { IDENTICAL, SIMILAR }

enum class Fate { OPEN, STAYS, GOES }

/**
 * Fotos o vídeos entre los que elegir. Las de [chosen] se quedan y las demás sobran.
 * Mientras no se elija ninguna, se quedan todas: nunca sobra un grupo entero.
 */
data class CopyGroup(val items: List<MediaItem>, val chosen: Set<String>) {
    fun fate(item: MediaItem) = when {
        chosen.isEmpty() -> Fate.OPEN
        item.key in chosen -> Fate.STAYS
        else -> Fate.GOES
    }

    /** La única que se queda no se puede descartar. */
    fun canDiscard(item: MediaItem) = chosen != setOf(item.key)

    /** Las elegidas tras descartar [item]. Si aún no se había elegido, se quedan todas las demás. */
    fun without(item: MediaItem): Set<String> = when {
        !canDiscard(item) -> chosen
        chosen.isEmpty() -> items.map { it.key }.toSet() - item.key
        else -> chosen - item.key
    }

    val extra get() = if (chosen.isEmpty()) emptyList() else items.filter { it.key !in chosen }
}

private const val HEAD = 64 * 1024

/**
 * Grupos de archivos con el mismo contenido, aunque cambien el nombre o la carpeta.
 * Solo lee los que coinciden en tamaño, y enteros solo si además empiezan igual.
 */
suspend fun findDuplicates(
    library: List<MediaItem>,
    open: (MediaItem) -> InputStream,
    onProgress: (Float) -> Unit = {},
): List<List<MediaItem>> {
    val candidates = library.filter { it.size > 0 }.groupBy { it.size }.values.filter { it.size > 1 }
    val total = candidates.sumOf { group -> group.sumOf { it.size } }.toFloat()
    var done = 0L
    val found = ArrayList<List<MediaItem>>()
    for (sameSize in candidates) {
        val size = sameSize.first().size
        val sameStart = sameSize.groupByHash { hash(open(it), HEAD.toLong()) }
        for (group in sameStart) {
            found += if (size <= HEAD) listOf(group) else group.groupByHash { item ->
                val before = done
                hash(open(item)) { read -> onProgress((before + read.coerceAtMost(size)) / total) }
                    .also { done += size }
            }
        }
        done += size * (sameSize.size - if (size <= HEAD) 0 else sameStart.sumOf { it.size })
        onProgress(done / total)
    }
    return found
}

/** Lo que no se puede leer se deja fuera: ante la duda, no es un duplicado. */
private suspend fun List<MediaItem>.groupByHash(hash: suspend (MediaItem) -> String): List<List<MediaItem>> {
    val groups = LinkedHashMap<String, MutableList<MediaItem>>()
    for (item in this) {
        val value = try {
            hash(item)
        } catch (_: IOException) {
            continue
        } catch (_: SecurityException) {
            continue
        }
        groups.getOrPut(value) { ArrayList() } += item
    }
    return groups.values.filter { it.size > 1 }
}

private suspend fun hash(stream: InputStream, limit: Long = Long.MAX_VALUE, onRead: (Long) -> Unit = {}): String =
    stream.use {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(HEAD)
        var read = 0L
        while (read < limit) {
            currentCoroutineContext().ensureActive()
            val n = it.read(buffer, 0, minOf(buffer.size.toLong(), limit - read).toInt())
            if (n < 0) break
            digest.update(buffer, 0, n)
            read += n
            onRead(read)
        }
        digest.digest().toHexString()
    }

/** La copia que se propone conservar: la de la cámara y, si no hay o hay varias, la más antigua. */
fun suggestedKeeper(copies: List<MediaItem>): MediaItem =
    copies.minWith(compareBy({ it.album != "Camera" }, { it.dateMs }, { it.id }))

/**
 * Los grupos tal como están ahora: sin lo que ya no existe ni lo que ya está marcado para borrar.
 * Tampoco salen los que ya se decidieron enteros, que están en [compared].
 */
fun currentGroups(
    found: List<List<MediaItem>>,
    library: List<MediaItem>,
    records: Map<String, Record>,
    chosen: Set<String>,
    compared: Set<String>,
): List<CopyGroup> {
    val alive = library.mapTo(HashSet()) { it.key }
    return found.mapNotNull { copies ->
        val items = copies.filter { it.key in alive && records[it.key]?.decision != Decision.DISCARD }
        if (items.size < 2 || items.all { it.key in compared }) null
        else CopyGroup(items, items.map { it.key }.filterTo(HashSet()) { it in chosen })
    }
}
