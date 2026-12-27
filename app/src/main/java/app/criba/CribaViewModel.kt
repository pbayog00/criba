package app.criba

import android.app.Application
import android.app.PendingIntent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.criba.data.Decision
import app.criba.data.DeviceMediaLibrary
import app.criba.data.Filters
import app.criba.data.MediaItem
import app.criba.data.MediaLibrary
import app.criba.data.Record
import app.criba.data.Stats
import app.criba.data.Store
import app.criba.data.buildQueue
import app.criba.data.computeStats
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.random.Random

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
        val items = withContext(io) { media.load() }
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

    fun trashRequest(items: List<MediaItem>): PendingIntent = media.trashRequest(items)

    /** Tras confirmar en el diálogo de Android. Solo cuenta lo que de verdad ha desaparecido. */
    fun onTrashConfirmed(requested: List<MediaItem>, done: (List<MediaItem>) -> Unit) {
        viewModelScope.launch {
            val alive = withContext(io) { media.load() }.mapTo(HashSet()) { it.key }
            val gone = requested.filter { it.key !in alive }
            update(gone.associate { it.key to it.record(Decision.TRASHED) })
            reload()
            done(gone)
        }
    }

    fun toFavorite(): List<MediaItem> =
        library.orEmpty().filter { records[it.key]?.decision == Decision.FAVORITE }

    fun favoriteRequest(items: List<MediaItem>): PendingIntent = media.favoriteRequest(items)

    /** [done] recibe cuántas tienen de verdad la marca en Android. */
    fun onFavoritesConfirmed(requested: List<MediaItem>, done: (Int) -> Unit) {
        update(requested.associate { it.key to it.record(Decision.KEEP) })
        viewModelScope.launch {
            reload()
            val keys = requested.mapTo(HashSet()) { it.key }
            done(library.orEmpty().count { it.key in keys && it.isFavorite })
        }
    }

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
