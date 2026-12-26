package app.criba

import app.criba.data.Decision
import app.criba.data.Filters
import app.criba.data.Kind
import app.criba.data.MediaItem
import app.criba.data.Order
import app.criba.data.Record
import app.criba.data.buildQueue
import app.criba.data.computeStats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class QueueTest {
    private val zone = ZoneId.of("Europe/Madrid")

    private fun item(id: Long, size: Long, date: String, video: Boolean = false, album: String = "Camera") = MediaItem(
        id, video, size, LocalDateTime.parse(date).atZone(zone).toInstant().toEpochMilli(), 0, 100, 100, album, "$id",
    )

    private val library = listOf(
        item(1, 30, "2023-01-01T00:00"),
        item(2, 10, "2023-06-30T23:59", video = true),
        item(3, 20, "2023-07-01T00:00", album = "WhatsApp"),
        item(4, 40, "2022-12-31T23:59", video = true),
    )

    private fun ids(filters: Filters, records: Map<String, Record> = emptyMap(), seed: Long = 1) =
        buildQueue(library, records, filters, seed, zone).map { it.id }

    @Test fun orders() {
        assertEquals(listOf(4L, 1L, 3L, 2L), ids(Filters(order = Order.SIZE_DESC)))
        assertEquals(listOf(2L, 3L, 1L, 4L), ids(Filters(order = Order.SIZE_ASC)))
        assertEquals(listOf(3L, 2L, 1L, 4L), ids(Filters(order = Order.DATE_DESC)))
        assertEquals(listOf(4L, 1L, 2L, 3L), ids(Filters(order = Order.DATE_ASC)))
    }

    @Test fun randomKeepsEverythingAndDependsOnSeed() {
        assertEquals(setOf(1L, 2L, 3L, 4L), ids(Filters()).toSet())
        assertEquals(ids(Filters(), seed = 5), ids(Filters(), seed = 5))
        assertNotEquals(1, (1L..20L).map { ids(Filters(), seed = it) }.toSet().size)
    }

    @Test fun dateRangeIncludesBothDaysInLocalTime() {
        val range = Filters(order = Order.DATE_ASC, from = LocalDate.parse("2023-01-01"), to = LocalDate.parse("2023-06-30"))
        assertEquals(listOf(1L, 2L), ids(range))
        assertEquals(listOf(2L), ids(range.copy(kind = Kind.VIDEO)))
    }

    @Test fun albums() = assertEquals(listOf(3L), ids(Filters(albums = setOf("WhatsApp"))))

    @Test fun reviewedItemsStayOut() {
        val records = mapOf(
            library[0].key to Record(Decision.KEEP, false, 30),
            library[1].key to Record(Decision.DISCARD, true, 10),
        )
        assertEquals(listOf(3L, 4L), ids(Filters(order = Order.DATE_DESC), records))
        assertEquals(listOf(3L, 1L, 4L), ids(Filters(order = Order.DATE_DESC, includeKept = true), records))
    }

    @Test fun stats() {
        val stats = computeStats(
            library,
            mapOf(
                library[0].key to Record(Decision.KEEP, false, 30),
                "9-500" to Record(Decision.TRASHED, true, 500),
                "8-7" to Record(Decision.TRASHED, false, 7),
            ),
        )
        assertEquals(507, stats.trashed.bytes)
        assertEquals(500, stats.trashedVideoBytes)
        assertEquals(3, stats.reviewed)
        assertEquals(70, stats.remaining.bytes)
    }
}
