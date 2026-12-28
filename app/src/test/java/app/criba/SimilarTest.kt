package app.criba

import android.app.Application
import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import androidx.core.graphics.scale
import androidx.test.core.app.ApplicationProvider
import app.criba.data.Decision
import app.criba.data.Likeness
import app.criba.data.MediaItem
import app.criba.data.Store
import app.criba.data.groupSimilar
import app.criba.data.lookOf
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = Application::class)
class SimilarTest {
    private val hour = 3_600_000L

    private fun item(id: Long, date: Long, width: Int = 400, height: Int = 300) =
        MediaItem(id, false, 1000 + id, date, 0, width, height, "Camera", "$id")

    /** Manchas de colores que dependen de [scene], desplazadas [shift] puntos. */
    private fun picture(scene: Int, shift: Float = 0f, width: Int = 400, height: Int = 300): Bitmap {
        val random = Random(scene)
        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { bitmap ->
            Canvas(bitmap).apply {
                drawColor(random.nextInt() or (255 shl 24))
                repeat(14) {
                    val paint = Paint().apply { color = random.nextInt() or (255 shl 24) }
                    drawCircle(random.nextFloat() * width + shift, random.nextFloat() * height, 20 + random.nextFloat() * 70, paint)
                }
            }
        }
    }

    private fun compressed(bitmap: Bitmap): Bitmap {
        val bytes = ByteArrayOutputStream()
        bitmap.scale(bitmap.width / 2, bitmap.height / 2).compress(Bitmap.CompressFormat.JPEG, 40, bytes)
        return BitmapFactory.decodeByteArray(bytes.toByteArray(), 0, bytes.size())
    }

    private fun groups(vararg photos: Pair<MediaItem, Bitmap>) =
        groupSimilar(photos.map { it.first }, photos.associate { it.first.key to lookOf(it.second) })
            .map { group -> group.map { it.id } }

    @Test fun compressedCopiesMatchWhateverTheirDate() {
        assertEquals(
            listOf(listOf(1L, 2L)),
            groups(
                item(1, 0) to picture(1), item(2, 900 * hour, 200, 150) to compressed(picture(1)),
                item(3, 0) to picture(2), item(4, 5 * hour) to picture(3),
            ),
        )
    }

    @Test fun burstsNeedToBeCloseInTime() {
        val burst = arrayOf(item(1, 0) to picture(1), item(2, 1500) to picture(1, 14f), item(3, 3000) to picture(1, 28f))
        assertEquals(listOf(listOf(1L, 2L, 3L)), groups(*burst))
        assertEquals(emptyList<Any>(), groups(burst[0], item(3, hour) to picture(1, 28f)))
        assertEquals("seguidas pero distintas", emptyList<Any>(), groups(burst[0], item(2, 1500) to picture(2)))
    }

    @Test fun plainAndUnreadPhotosDoNotMatch() {
        fun plain() = Bitmap.createBitmap(400, 300, Bitmap.Config.ARGB_8888).apply { eraseColor(-1) }
        assertEquals(emptyList<Any>(), groups(item(1, 0) to plain(), item(2, 100) to plain()))
        assertEquals(emptyList<Any>(), groupSimilar(listOf(item(1, 0), item(2, 0)), emptyMap()))
    }

    @Test fun updatingFrom100KeepsDecisions() {
        val app: Application = ApplicationProvider.getApplicationContext()
        app.getDatabasePath("criba.db").apply { parentFile!!.mkdirs() }.let { SQLiteDatabase.openOrCreateDatabase(it, null) }.use {
            it.execSQL("CREATE TABLE records (key TEXT PRIMARY KEY, decision TEXT NOT NULL, is_video INTEGER NOT NULL, size INTEGER NOT NULL)")
            it.execSQL("INSERT INTO records VALUES ('1-9', 'K', 0, 9), ('2-7', 'T', 1, 7)")
            it.version = 1
        }
        val store = Store(app)
        assertEquals(mapOf("1-9" to Decision.KEEP, "2-7" to Decision.TRASHED), store.records().mapValues { it.value.decision })
        val look = lookOf(picture(1))
        store.changeLooks(mapOf("1-9" to look, "5-5" to look))
        store.changeLooks(emptyMap(), setOf("5-5"))
        store.saveCompared(Likeness.SIMILAR, setOf("1-9"))
        store.close()
        Store(app).apply {
            assertEquals(setOf("1-9"), looks().keys)
            assertArrayEquals(look, looks()["1-9"])
            assertEquals(mapOf(Likeness.IDENTICAL to emptySet(), Likeness.SIMILAR to setOf("1-9")), compared())
        }
    }
}
