package app.criba

import android.app.Application
import android.app.PendingIntent
import android.os.SystemClock
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.criba.data.Decision
import app.criba.data.DeviceMediaLibrary
import app.criba.data.CopyGroup
import app.criba.data.EventLog
import app.criba.data.Filters
import app.criba.data.Likeness
import app.criba.data.MediaItem
import app.criba.data.MediaLibrary
import app.criba.data.Record
import app.criba.data.Stats
import app.criba.data.Store
import app.criba.data.buildQueue
import app.criba.data.computeStats
import app.criba.data.currentGroups
import app.criba.data.findDuplicates
import app.criba.data.groupSimilar
import app.criba.data.lookOf
import app.criba.data.suggestedKeeper
import app.criba.ui.ImageLoads
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import kotlin.random.Random

/** De cuántos elementos que Android no ha podido quitar se anotan los detalles en cada tanda. */
private const val MAX_DESCRIBED = 20

/** Miniaturas que se piden a la vez a Android. */
private const val LOOKS_AT_ONCE = 8

/** Lo que se ha hecho con una tarjeta. [decision] nula significa «decidir luego». */
data class Step(val item: MediaItem, val decision: Decision?, val previous: Record?)

class CribaViewModel(
    app: Application,
    private val media: MediaLibrary,
    private val store: Store,
    private val io: CoroutineDispatcher,
) : AndroidViewModel(app) {

    @Suppress("unused") // La usa la fábrica por defecto de Android.
    constructor(app: Application) : this(app, DeviceMediaLibrary(app), Store(app), Dispatchers.IO)

    var library by mutableStateOf<List<MediaItem>?>(null)
        private set
    var records by mutableStateOf<Map<String, Record>>(emptyMap())
        private set
    var filters by mutableStateOf(Filters())
        private set

    /** Lo que saldría al empezar con los filtros actuales. */
    var preview by mutableStateOf<List<MediaItem>>(emptyList())
        private set
    var pending by mutableStateOf<List<MediaItem>>(emptyList())
        private set
    var stats by mutableStateOf(Stats())
        private set

    /** Sesión en curso; la primera es la tarjeta visible. */
    var queue by mutableStateOf<List<MediaItem>>(emptyList())
        private set
    var history by mutableStateOf<List<Step>>(emptyList())
        private set

    /** Último paso deshecho, para que la tarjeta vuelva por donde se fue. */
    var undone by mutableStateOf<Step?>(null)
        private set

    /** Por tipo; falta el que aún se está buscando. */
    private var found by mutableStateOf<Map<Likeness, List<List<MediaItem>>>>(emptyMap())
    private var chosen by mutableStateOf<Map<Likeness, Set<String>>>(emptyMap())
    private var compared by mutableStateOf<Map<Likeness, Set<String>>>(emptyMap())
    private var scan: Job? = null

    val copies: Map<Likeness, List<CopyGroup>> by derivedStateOf {
        found.mapValues { (likeness, groups) ->
            currentGroups(
                groups, library.orEmpty(), records, chosen[likeness].orEmpty(), compared[likeness].orEmpty(),
            )
        }
    }

    /** De la búsqueda en curso, de 0 a 1. */
    var scanProgress by mutableFloatStateOf(0f)
        private set

    private var seed by mutableStateOf(Random.nextLong())
    private val writes = Mutex()
    private var storeLoaded = false

    init {
        viewModelScope.launch {
            snapshotFlow { Snapshot(library.orEmpty(), records, filters, seed) }.collectLatest { s ->
                val result = withContext(Dispatchers.Default) {
                    Triple(
                        buildQueue(s.library, s.records, s.filters, s.seed),
                        s.library.filter { s.records[it.key]?.decision == Decision.DISCARD }
                            .sortedByDescending { it.size },
                        computeStats(s.library, s.records),
                    )
                }
                preview = result.first
                pending = result.second
                stats = result.third
            }
        }
    }

    fun refresh() {
        viewModelScope.launch { reload() }
    }

    private suspend fun reload() {
        if (!storeLoaded) {
            val (savedRecords, savedFilters) = withContext(io) { store.records() to store.filters() }
            if (!storeLoaded) {
                records = savedRecords
                filters = savedFilters
                storeLoaded = true
            }
        }
        val started = SystemClock.elapsedRealtime()
        val items = withContext(io) { media.load() }
        if (items.size != library?.size) {
            val videos = items.count { it.isVideo }
            EventLog.add("galería", "fotos" to items.size - videos, "vídeos" to videos, "ms" to since(started))
        }
        val alive = items.associateBy { it.key }
        // Si algo que estaba en la papelera vuelve a aparecer, lo has restaurado: se revisa de nuevo.
        update(records.filter { it.value.decision == Decision.TRASHED && it.key in alive }.mapValues { null })
        library = items
        queue = queue.filter { it.key in alive }
        history = history.filter { it.item.key in alive }
    }

    fun changeFilters(new: Filters) {
        filters = new
        viewModelScope.launch { writes.withLock { withContext(io) { store.save(new) } } }
    }

    fun start() {
        queue = preview
        EventLog.add("empezar", "tarjetas" to queue.size)
        history = emptyList()
        undone = null
    }

    fun finish() {
        queue = emptyList()
        history = emptyList()
        undone = null
        seed = Random.nextLong()
    }

    fun decide(item: MediaItem, decision: Decision?) {
        if (queue.firstOrNull()?.key != item.key) return
        history = history + Step(item, decision, records[item.key])
        queue = queue.drop(1)
        undone = null
        if (decision != null) update(mapOf(item.key to item.record(decision)))
    }

    fun undo() {
        val step = history.lastOrNull() ?: return
        history = history.dropLast(1)
        undone = step
        queue = listOf(step.item) + queue
        if (step.decision != null) update(mapOf(step.item.key to step.previous))
    }

    /** Saca elementos de la lista de borrado y los conserva. */
    fun rescue(item: MediaItem) = update(mapOf(item.key to item.record(Decision.KEEP)))

    fun discardAgain(item: MediaItem) = update(mapOf(item.key to item.record(Decision.DISCARD)))

    /** Se calcula en el momento, sin esperar a [pending]: lo que acabas de conservar nunca entra. */
    fun discarded(): List<MediaItem> =
        library.orEmpty().filter { records[it.key]?.decision == Decision.DISCARD }

    /** Busca en toda la galería, sin aplicar los filtros. Si ya hay resultados, los mantiene. */
    fun scanCopies() {
        if (scan != null) return
        scanProgress = 0f
        scan = viewModelScope.launch {
            val items = snapshotFlow { library }.filterNotNull().first()
            var started = SystemClock.elapsedRealtime()
            compared = withContext(io) { store.compared() }

            val identical = withContext(io) { findDuplicates(items, media::open) { scanProgress = it } }
            val keepers = identical.map(::suggestedKeeper)
            chosen = mapOf(Likeness.IDENTICAL to keepers.mapTo(HashSet()) { it.key })
            found = mapOf(Likeness.IDENTICAL to identical.sortedByDescending { it.first().size * (it.size - 1) })

            EventLog.add("idénticas", "grupos" to identical.size, "ms" to since(started))

            // De cada grupo idéntico basta con comparar una.
            scanProgress = 0f
            val repeated = identical.flatten().mapTo(HashSet()) { it.key } - keepers.map { it.key }.toSet()
            val photos = items.filter { !it.isVideo && it.key !in repeated }
            val looks = looks(photos, items)
            started = SystemClock.elapsedRealtime()
            val similar = withContext(Dispatchers.Default) { groupSimilar(photos, looks) }
            EventLog.add(
                "parecidas", "comparadas" to looks.size, "grupos" to similar.size,
                "mayor" to (similar.maxOfOrNull { it.size } ?: 0), "ms" to since(started),
            )
            found = found + (Likeness.SIMILAR to similar.sortedByDescending { group -> group.sumOf { it.size } })
        }
    }

    /** Las guardadas de otras veces más las que falten, que se van guardando por si se corta a medias. */
    private suspend fun looks(photos: List<MediaItem>, library: List<MediaItem>): Map<String, ByteArray> {
        val started = SystemClock.elapsedRealtime()
        val looks = HashMap(withContext(io) { store.looks() })
        val stale = looks.keys - library.mapTo(HashSet()) { it.key }
        withContext(io) { store.changeLooks(emptyMap(), stale) }
        val missing = photos.filter { it.key !in looks }
        missing.chunked(LOOKS_AT_ONCE).forEachIndexed { i, chunk ->
            // Lo que está mirando la persona va antes que esta búsqueda.
            ImageLoads.awaitIdle()
            val new = coroutineScope {
                chunk.map { item -> async(io) { look(item)?.let { item.key to it } } }.awaitAll()
            }.filterNotNull().toMap()
            withContext(io) { store.changeLooks(new) }
            looks += new
            scanProgress = ((i + 1f) * LOOKS_AT_ONCE / missing.size).coerceAtMost(1f)
        }
        EventLog.add(
            "miniaturas", "nuevas" to missing.size, "fallidas" to missing.count { it.key !in looks },
            "ms" to since(started),
        )
        return looks
    }

    private fun look(item: MediaItem): ByteArray? = try {
        lookOf(media.thumbnail(item))
    } catch (_: IOException) {
        null // Archivo dañado o que ya no está: no se compara.
    } catch (_: SecurityException) {
        null
    }

    fun closeCopies() {
        scan?.cancel()
        scan = null
        found = emptyMap()
        chosen = emptyMap()
    }

    /** Elige una para quedártela o deja de elegirla. */
    fun toggleCopy(likeness: Likeness, item: MediaItem) {
        val now = chosen[likeness].orEmpty()
        chosen = chosen + (likeness to if (item.key in now) now - item.key else now + item.key)
    }

    fun keepCopy(likeness: Likeness, item: MediaItem) {
        chosen = chosen + (likeness to chosen[likeness].orEmpty() + item.key)
    }

    fun discardCopy(likeness: Likeness, group: CopyGroup, item: MediaItem) {
        chosen = chosen + (likeness to chosen[likeness].orEmpty() - group.chosen + group.without(item))
    }

    /**
     * Aplica lo elegido en los grupos de un tipo. Lo que sobra pasa a la lista de borrado, que aún hay que
     * confirmar. Los grupos sin nada elegido no se tocan. Devuelve si ha marcado algo.
     */
    fun applyChoices(likeness: Likeness): Boolean {
        val changes = HashMap<String, Record?>()
        val decided = HashSet<String>()
        for (group in copies[likeness].orEmpty()) {
            if (group.chosen.isEmpty()) continue
            val extra = group.extra
            val kept = group.items - extra.toSet()
            extra.forEach { changes[it.key] = it.record(Decision.DISCARD) }
            // Entre parecidas, elegir una es decidir conservarla. Entre idénticas la propone Criba, así que
            // solo cuenta como conservada si ya lo estaba alguna de sus copias.
            if (likeness == Likeness.SIMILAR || group.items.any { records[it.key]?.decision == Decision.KEEP }) {
                kept.forEach { changes[it.key] = it.record(Decision.KEEP) }
            }
            kept.mapTo(decided) { it.key }
        }
        EventLog.add(
            if (likeness == Likeness.IDENTICAL) "elegir idénticas" else "elegir parecidas",
            "descartadas" to changes.values.count { it?.decision == Decision.DISCARD }, "se quedan" to decided.size,
        )
        // Si luego rescatas alguna, su grupo vuelve sin nada elegido.
        chosen = chosen + (likeness to chosen[likeness].orEmpty() - decided)
        compared = compared + (likeness to compared[likeness].orEmpty() + decided)
        viewModelScope.launch { writes.withLock { withContext(io) { store.saveCompared(likeness, decided) } } }
        update(changes)
        return changes.values.any { it?.decision == Decision.DISCARD }
    }

    /** [permanent] borra sin pasar por la papelera. */
    fun removalRequest(items: List<MediaItem>, permanent: Boolean): PendingIntent =
        if (permanent) media.deleteRequest(items) else media.trashRequest(items)

    /**
     * Tras confirmar en el diálogo de Android, que responde que sí aunque algún elemento le haya fallado.
     * Solo cuenta lo que de verdad ha desaparecido; [done] recibe eso y lo que sigue ahí.
     */
    fun onRemovalConfirmed(
        requested: List<MediaItem>,
        permanent: Boolean,
        done: (gone: List<MediaItem>, stuck: List<MediaItem>) -> Unit,
    ) {
        viewModelScope.launch {
            val alive = withContext(io) { media.load() }.mapTo(HashSet()) { it.key }
            val (stuck, gone) = requested.partition { it.key in alive }
            EventLog.add(
                if (permanent) "borrado definitivo" else "papelera",
                "pedidas" to requested.size, "hechas" to gone.size,
                "vídeosPedidos" to requested.count { it.isVideo }, "vídeosHechos" to gone.count { it.isVideo },
            )
            withContext(io) {
                for (item in stuck.take(MAX_DESCRIBED)) {
                    runCatching { EventLog.add("sigue ahí ${media.describeStuck(item)}") }
                        .onFailure { EventLog.error("sin datos de lo que sigue ahí", it) }
                }
            }
            update(gone.associate { it.key to it.record(Decision.TRASHED) })
            reload()
            done(gone, stuck)
        }
    }

    private fun since(start: Long) = SystemClock.elapsedRealtime() - start

    private fun MediaItem.record(decision: Decision) = Record(decision, isVideo, size)

    private fun update(changes: Map<String, Record?>) {
        if (changes.isEmpty()) return
        records = HashMap(records).apply {
            for ((key, record) in changes) if (record == null) remove(key) else put(key, record)
        }
        viewModelScope.launch { writes.withLock { withContext(io) { store.save(changes) } } }
    }

    private data class Snapshot(
        val library: List<MediaItem>,
        val records: Map<String, Record>,
        val filters: Filters,
        val seed: Long,
    )
}
