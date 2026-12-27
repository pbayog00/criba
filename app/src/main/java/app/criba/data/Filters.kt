package app.criba.data

import java.time.LocalDate
import java.time.ZoneId
import kotlin.random.Random

enum class Kind(val label: String) { ALL("Todo"), PHOTO("Fotos"), VIDEO("Vídeos") }

enum class Order(val label: String) {
    RANDOM("Aleatorio"),
    SIZE_DESC("Más pesadas primero"),
    SIZE_ASC("Más ligeras primero"),
    DATE_DESC("Más recientes primero"),
    DATE_ASC("Más antiguas primero"),
}

data class Filters(
    val kind: Kind = Kind.ALL,
    val order: Order = Order.RANDOM,
    val from: LocalDate? = null,
    val to: LocalDate? = null,
    /** Vacío significa todos los álbumes. */
    val albums: Set<String> = emptySet(),
    val includeKept: Boolean = false,
)

/** Lo que toca revisar, ya filtrado y ordenado. Lo marcado para borrar nunca vuelve a salir. */
fun buildQueue(
    library: List<MediaItem>,
    records: Map<String, Record>,
    filters: Filters,
    seed: Long,
    zone: ZoneId = ZoneId.systemDefault(),
): List<MediaItem> {
    val start = filters.from?.atStartOfDay(zone)?.toInstant()?.toEpochMilli() ?: Long.MIN_VALUE
    val end = filters.to?.plusDays(1)?.atStartOfDay(zone)?.toInstant()?.toEpochMilli() ?: Long.MAX_VALUE
    val matching = library.filter { item ->
        val decision = records[item.key]?.decision
        val pending = decision == null || (decision == Decision.KEEP && filters.includeKept)
        pending &&
            (filters.kind == Kind.ALL || (filters.kind == Kind.VIDEO) == item.isVideo) &&
            item.dateMs >= start && item.dateMs < end &&
            (filters.albums.isEmpty() || item.album in filters.albums)
    }
    return when (filters.order) {
        Order.RANDOM -> matching.shuffled(Random(seed))
        Order.SIZE_DESC -> matching.sortedByDescending { it.size }
        Order.SIZE_ASC -> matching.sortedBy { it.size }
        Order.DATE_DESC -> matching.sortedByDescending { it.dateMs }
        Order.DATE_ASC -> matching.sortedBy { it.dateMs }
    }
}
