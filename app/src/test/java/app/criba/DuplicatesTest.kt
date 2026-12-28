package app.criba

import app.criba.data.CopyGroup
import app.criba.data.Decision
import app.criba.data.Fate
import app.criba.data.MediaItem
import app.criba.data.Record
import app.criba.data.currentGroups
import app.criba.data.findDuplicates
import app.criba.data.suggestedKeeper
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class DuplicatesTest {
    private val big = ByteArray(200_000) { (it * 31).toByte() }

    private fun item(id: Long, size: Int, album: String = "Camera", date: Long = id) =
        MediaItem(id, false, size.toLong(), date, 0, 100, 100, album, "$id")

    private fun find(files: Map<MediaItem, ByteArray?>, read: MutableList<Long> = ArrayList()) = runBlocking {
        var last = 0f
        findDuplicates(files.keys.toList(), { read += it.id; (files[it] ?: throw IOException()).inputStream() }) {
            assertTrue("$it tras $last", it in last..1.0001f)
            last = it
        }.map { group -> group.map { it.id } }
    }

    @Test fun onlyIdenticalContentCounts() {
        val lastByte = big.copyOf().also { it[it.size - 1]++ }
        val firstByte = big.copyOf().also { it[0]++ }
        val small = byteArrayOf(1, 2, 3)
        val files = mapOf(
            item(1, big.size) to big, item(2, big.size) to lastByte, item(3, big.size) to firstByte,
            item(4, big.size, "WhatsApp Images") to big.copyOf(),
            item(5, 3) to small, item(6, 3) to small, item(7, 3) to byteArrayOf(1, 2, 4),
            item(8, 50) to ByteArray(50),
        )
        val read = ArrayList<Long>()
        assertEquals(setOf(listOf(1L, 4L), listOf(5L, 6L)), find(files, read).toSet())
        assertTrue("un tamaño único no se lee", 8L !in read)
        assertEquals("si empieza distinto, no se lee entero", 1, read.count { it == 3L })
    }

    @Test fun unreadableAndEmptyFilesAreNeverDuplicates() {
        assertEquals(emptyList<List<Long>>(), find(mapOf(item(1, 9) to null, item(2, 9) to null, item(3, 9) to ByteArray(9))))
        assertEquals(emptyList<List<Long>>(), find(mapOf(item(1, 0) to ByteArray(0), item(2, 0) to ByteArray(0))))
    }

    @Test fun proposesTheCameraCopyAndThenTheOldest() {
        val copies = listOf(item(1, 9, "WhatsApp Images", date = 0), item(2, 9, date = 50), item(3, 9, "Download", date = 10))
        assertEquals(2L, suggestedKeeper(copies).id)
        assertEquals(1L, suggestedKeeper(copies - copies[1]).id)
    }

    @Test fun discardingOneByOneLeavesAtLeastOne() {
        val (a, b, c) = listOf(item(1, 9), item(2, 9), item(3, 9))
        val open = CopyGroup(listOf(a, b, c), emptySet())
        val withoutA = open.copy(chosen = open.without(a))
        assertEquals("al descartar una, se quedan las demás", setOf(b.key, c.key), withoutA.chosen)
        val onlyC = withoutA.copy(chosen = withoutA.without(b))
        assertEquals(listOf(Fate.GOES, Fate.GOES, Fate.STAYS), listOf(a, b, c).map(onlyC::fate))
        assertTrue(!onlyC.canDiscard(c))
        assertEquals("la última no se puede descartar", setOf(c.key), onlyC.without(c))
    }

    @Test fun neverAWholeGroup() {
        val copies = listOf(item(1, 9), item(2, 9), item(3, 9))
        val (a, b, c) = copies
        fun extra(
            library: List<MediaItem> = copies, records: Map<String, Record> = emptyMap(),
            chosen: Set<String> = setOf(b.key), compared: Set<String> = emptySet(),
        ) = currentGroups(listOf(copies), library, records, chosen, compared).map { group -> group.extra.map { it.id } }

        assertEquals(listOf(listOf(1L, 3L)), extra())
        assertEquals("sin elegir, se quedan todas", listOf(emptyList<Long>()), extra(chosen = emptySet()))
        assertEquals("si la elegida ya no está, tampoco sobra ninguna", listOf(emptyList<Long>()), extra(library = listOf(a, c)))
        val discarded = mapOf(b.key to Record(Decision.DISCARD, false, 9))
        assertEquals("ni si ya está marcada para borrar", listOf(emptyList<Long>()), extra(records = discarded))
        assertEquals("una sola no es un grupo", emptyList<List<Long>>(), extra(library = listOf(b)))
        assertEquals("lo ya decidido no vuelve", emptyList<List<Long>>(), extra(compared = copies.map { it.key }.toSet()))
        assertEquals("salvo que aparezca otra", 1, extra(compared = setOf(a.key, b.key)).size)
    }
}
