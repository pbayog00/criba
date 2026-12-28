package app.criba

import android.app.Activity
import android.app.Application
import android.app.PendingIntent
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.webkit.MimeTypeMap
import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.test.core.app.ApplicationProvider
import app.criba.data.Decision
import app.criba.data.EventLog
import app.criba.data.Fate
import app.criba.data.Filters
import app.criba.data.Likeness
import app.criba.data.MediaItem
import app.criba.data.MediaLibrary
import app.criba.data.Order
import app.criba.data.Record
import app.criba.data.Store
import app.criba.data.stuckFacts
import app.criba.ui.CribaTheme
import app.criba.ui.Thumbnail
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.asImage
import coil3.test.FakeImageLoaderEngine
import coil3.test.default
import coil3.test.intercept
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.IOException

/** Recorre la app con una galería falsa y guarda capturas en build/capturas. */
@OptIn(DelicateCoilApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "es-w412dp-h915dp-420dpi", application = Application::class)
class AppTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val app: Application = ApplicationProvider.getApplicationContext()
    private val items = (1L..12L).map {
        val landscape = it % 3 == 0L
        MediaItem(
            it, it == 5L, (13 - it) * 3_400_000, 1_700_000_000_000 - it * 86_400_000 * 9, if (it == 5L) 83_000 else 0,
            if (landscape) 1600 else 1200, if (landscape) 1200 else 1600, if (it % 2 == 0L) "WhatsApp Images" else "Camera", "IMG_$it",
        )
    }
    private val media = object : MediaLibrary {
        var gone = emptySet<Long>()
        var added = emptyList<MediaItem>()
        var thumbnails = 0
        override fun load() = (items + added).filter { it.id !in gone }
        /** Las del mismo tamaño son iguales. */
        override fun open(item: MediaItem) = "${item.size}".byteInputStream()
        override fun thumbnail(item: MediaItem): Bitmap = picture(item).also { thumbnails++ }
        val requests = ArrayList<Pair<Boolean, List<Long>>>()
        override fun trashRequest(items: List<MediaItem>) = request(false, items)
        override fun deleteRequest(items: List<MediaItem>) = request(true, items)
        override fun describeStuck(item: MediaItem) = "tipo=video/mp4"
        private fun request(permanent: Boolean, items: List<MediaItem>): PendingIntent {
            requests += permanent to items.map { it.id }
            return PendingIntent.getActivity(app, 0, Intent("borrar"), PendingIntent.FLAG_IMMUTABLE)
        }
    }
    private lateinit var model: CribaViewModel

    @Before fun setUp() {
        val engine = FakeImageLoaderEngine.Builder().apply {
            val copies = (21L..24L) + (31L..33L) + 40L
            (items + copies.map { id -> items[0].copy(id = id, isVideo = id == 24L) })
                .forEach { item -> intercept({ it == item.uri || (it as? Thumbnail)?.item?.id == item.id }, picture(item).asImage()) }
        }.build()
        SingletonImageLoader.setUnsafe(ImageLoader.Builder(app).components { add(engine) }.build())
        val store = Store(app)
        store.save(Filters(order = Order.SIZE_DESC))
        model = CribaViewModel(app, media, store, Dispatchers.Main.immediate)
    }

    private fun picture(item: MediaItem): Bitmap {
        val b = Bitmap.createBitmap(item.width / 2, item.height / 2, Bitmap.Config.ARGB_8888)
        // Las copias añadidas comparten escena con su original; en la ráfaga, el sol se mueve un poco.
        val scene = when (item.id) { 23L -> 4L; 24L -> 5L; 40L -> 2L; in 21L..33L -> 1L; else -> item.id }
        val move = if (item.id in 31L..33L) (item.id - 30) * .04f else 0f
        val hue = scene * 47f % 360
        val w = b.width.toFloat()
        val h = b.height.toFloat()
        fun color(shift: Float, s: Float, v: Float) = android.graphics.Color.HSVToColor(floatArrayOf((hue + shift) % 360, s, v))
        Canvas(b).apply {
            drawPaint(Paint().apply { shader = LinearGradient(0f, 0f, 0f, h, color(0f, .35f, .95f), color(40f, .5f, .8f), Shader.TileMode.CLAMP) })
            drawCircle(w * (.68f - move), h * .3f, w * .11f, Paint().apply { color = android.graphics.Color.WHITE; alpha = 220 })
            drawOval(-w * .3f, h * .62f, w * .8f, h * 1.4f, Paint().apply { color = color(80f, .55f, .55f) })
            drawOval(w * .25f, h * .72f, w * 1.4f, h * 1.5f, Paint().apply { color = color(100f, .6f, .38f) })
        }
        return b
    }

    private fun launch(dark: Boolean = false) {
        model.refresh()
        compose.setContent {
            CribaTheme(dark) { Surface(Modifier.fillMaxSize()) { Navigation(model, partialAccess = false) {} } }
        }
        until { model.preview.isNotEmpty() }
        compose.waitForIdle()
    }

    private fun until(condition: () -> Boolean) = compose.waitUntil(5_000) {
        compose.waitForIdle()
        condition()
    }

    private fun shot(name: String) {
        val file = File("build/capturas/$name.png").apply { parentFile!!.mkdirs() }
        val view = compose.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        compose.runOnUiThread {
            PixelCopy.request(compose.activity.window, bitmap, {}, Handler(Looper.getMainLooper()))
        }
        compose.waitForIdle()
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** Arrastra una fracción del ancho de la zona de juego, sin soltar. */
    private fun drag(dx: Float, dy: Float = 0f) = compose.onNodeWithTag("tarjeta").performTouchInput {
        down(center)
        val step = Offset(dx * 1000f, dy * 1000f) / 20f
        repeat(20) { moveBy(step, 16) }
    }

    private fun release() {
        compose.onNodeWithTag("tarjeta").performTouchInput { up() }
        compose.waitForIdle()
    }

    private fun decision(id: Long) = model.records[items.first { it.id == id }.key]?.decision

    @Test fun shortDragDoesNothing() {
        launch()
        compose.onNodeWithText("Empezar").performClick()
        // Rápido pero corto: la velocidad no debe bastar.
        compose.onNodeWithTag("tarjeta").performTouchInput {
            down(center); moveBy(Offset(-90f, 0f), 8); moveBy(Offset(-90f, 0f), 8); up()
        }
        compose.waitForIdle()
        assertEquals(1L, model.queue.first().id)
        assertTrue(model.records.isEmpty())
        // Un único salto largo, como llega el gesto si el móvil va lento, también cuenta y no abre la foto.
        compose.onNodeWithTag("tarjeta").performTouchInput { down(center); moveBy(Offset(-500f, 0f), 16); up() }
        compose.waitForIdle()
        assertEquals(Decision.DISCARD, decision(1))
        compose.onNodeWithContentDescription("Cerrar").assertDoesNotExist()
        // Un toque sí la abre.
        compose.onNodeWithTag("tarjeta").performClick()
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Cerrar").assertExists()
    }

    @Test fun landscapePhotoSwipesFromAnywhere() {
        media.gone = setOf(1, 2) // La primera pasa a ser la 3, horizontal.
        launch()
        compose.onNodeWithText("Empezar").performClick(); compose.waitForIdle()
        shot("horizontal")
        val area = compose.onNodeWithTag("zona")
        // Un toque fuera de la foto no hace nada.
        area.performTouchInput { click(Offset(centerX, 40f)) }; compose.waitForIdle()
        compose.onNodeWithContentDescription("Cerrar").assertDoesNotExist()
        fun swipe(y: Float) {
            area.performTouchInput { down(Offset(centerX, y)); repeat(10) { moveBy(Offset(-50f, 0f), 16) }; up() }
            compose.waitForIdle()
        }
        swipe(40f) // Muy por encima de la foto.
        assertEquals(Decision.DISCARD, decision(3))
        swipe(area.fetchSemanticsNode().size.height - 20f) // Sobre los datos, justo encima de los botones.
        assertEquals(Decision.DISCARD, decision(4))
    }

    @Test fun swipeDownOpensGooglePhotosWithoutDeciding() {
        launch()
        compose.onNodeWithText("Empezar").performClick(); compose.waitForIdle()
        drag(0f, .15f); release() // Corto: no cuenta.
        assertEquals(null, shadowOf(compose.activity).nextStartedActivity)
        drag(0f, .5f); compose.waitForIdle(); shot("abrir"); release()
        val intent = shadowOf(compose.activity).nextStartedActivity
        assertEquals("com.google.android.apps.photos", intent.`package`)
        assertEquals(items[0].uri, intent.data)
        assertEquals(1L, model.queue.first().id)
        assertTrue(model.records.isEmpty())
        // La tarjeta ha vuelto a su sitio y se puede decidir.
        drag(-.5f); release()
        assertEquals(Decision.DISCARD, decision(1))
    }

    @Test fun favoritesFromVersion14StayKept() {
        val store = Store(app)
        store.writableDatabase.execSQL("INSERT INTO records VALUES ('${items[0].key}', 'F', 0, ${items[0].size})")
        launch()
        assertEquals(Decision.KEEP, decision(1))
        assertTrue(model.preview.none { it.id == 1L })
    }

    @Test fun opensInGooglePhotos() {
        launch()
        compose.onNodeWithText("Empezar").performClick(); compose.waitForIdle()
        compose.onNodeWithContentDescription("Abrir en Google Fotos").performClick(); compose.waitForIdle()
        val intent = shadowOf(compose.activity).nextStartedActivity
        assertEquals("com.google.android.apps.photos", intent.`package`)
        assertEquals(items[0].uri, intent.data)
        assertEquals(Intent.ACTION_VIEW, intent.action)
    }

    @Test fun fullTour() {
        launch()
        compose.onNodeWithText("v${BuildConfig.VERSION_NAME}").assertExists()
        shot("1-inicio")
        for (text in listOf("Empezar", "Filtros y orden", "Duplicados y parecidas", "Estadísticas", "Informar de un fallo")) {
            compose.onNodeWithText(text).assertIsDisplayed()
        }
        compose.onNodeWithText("Empezar").performClick()
        compose.waitForIdle()
        shot("2-tarjeta")

        drag(-.5f); compose.waitForIdle(); shot("3-borrar")
        release()
        assertEquals(Decision.DISCARD, decision(1))
        drag(.5f); compose.waitForIdle(); shot("4-conservar")
        release()
        assertEquals(Decision.KEEP, decision(2))
        drag(0f, -.6f); compose.waitForIdle(); shot("5-luego")
        release()
        assertEquals(null, decision(3))
        assertEquals(4L, model.queue.first().id)

        compose.onNodeWithContentDescription("Deshacer").performClick(); compose.waitForIdle()
        compose.onNodeWithContentDescription("Deshacer").performClick(); compose.waitForIdle()
        assertEquals(2L, model.queue.first().id)
        assertEquals(null, decision(2))
        // Tras deshacer, la tarjeta vuelve y se puede volver a decidir.
        repeat(6) { compose.onNodeWithContentDescription("Borrar").performClick(); compose.waitForIdle() }
        assertEquals(8L, model.queue.first().id)

        compose.onNodeWithContentDescription("Revisar lo marcado para borrar").performClick()
        compose.waitForIdle(); shot("6-revision")
        compose.onNodeWithContentDescription("IMG_1").performClick()
        until { model.pending.size == 6 }
        assertEquals(Decision.KEEP, decision(1))

        // Android confirma el borrado, pero uno de los archivos sigue ahí: ese no se cuenta.
        media.gone = setOf(2, 3, 4, 5, 6)
        var gone = 0
        compose.runOnIdle { model.onRemovalConfirmed(model.pending, false) { done, _ -> gone = done.size } }
        until { gone > 0 }
        assertEquals(5, gone)
        assertEquals(Decision.DISCARD, decision(7))
        until { model.stats.trashed.count == 5 }
        assertEquals(1, model.stats.trashed.videos)
        repeat(2) { compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }; compose.waitForIdle() }
        compose.onNodeWithText("Estadísticas").performClick(); compose.waitForIdle()
        shot("8-estadisticas")

        // Lo decidido sobrevive a cerrar la app.
        assertEquals(model.records, Store(app).records())

        // Restaurar una desde la papelera la devuelve a «por revisar».
        media.gone = setOf(3, 4, 5, 6)
        compose.runOnIdle { model.refresh() }
        until { decision(2) == null }
    }

    @Test fun statsAndDarkHome() {
        media.gone = setOf(1, 2)
        launch(dark = true)
        shot("7-inicio-oscuro")
        compose.onNodeWithText("Filtros y orden").performClick(); compose.waitForIdle()
        compose.onNodeWithText("Vídeos").performClick()
        until { model.preview.size == 1 }
        compose.onNodeWithText("Listo · 1 por revisar").assertExists()
        compose.onNodeWithText("Quitar filtros").performClick()
        until { model.preview.size == 10 }
        compose.onNodeWithText("Orden").performClick()
        compose.onNodeWithText("Más antiguas primero").performClick()
        compose.waitForIdle()
        assertEquals(Order.DATE_ASC, model.filters.order)
        compose.onNodeWithText("Fechas").performClick(); compose.waitForIdle()
        compose.onNodeWithText("Quitar fechas").performClick(); compose.waitForIdle()
        compose.onNodeWithText("Álbumes").performClick(); compose.waitForIdle()
        compose.onNodeWithText("WhatsApp Images").performClick(); compose.waitForIdle()
        assertEquals(setOf("WhatsApp Images"), model.filters.albums)
        pressBack()
        compose.onNodeWithText("Listo", substring = true).performClick(); compose.waitForIdle()
        compose.onNodeWithText("WhatsApp Images · Más antiguas primero").assertExists()
        compose.onNodeWithText("Estadísticas").performClick(); compose.waitForIdle()
        compose.onNodeWithText("Todavía nada.").assertExists()
    }

    @Test fun finishing() {
        media.gone = (4L..12L).toSet()
        launch()
        compose.onNodeWithText("Empezar").performClick(); compose.waitForIdle()
        compose.onNodeWithContentDescription("Borrar").performClick(); compose.waitForIdle()
        repeat(2) { compose.onNodeWithContentDescription("Conservar").performClick(); compose.waitForIdle() }
        compose.onAllNodesWithTag("tarjeta").assertCountEquals(0)
        until { model.pending.size == 1 }
        shot("9-final")
    }

    private fun pressBack() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    private fun tap(description: String) {
        compose.onNodeWithContentDescription(description).performClick()
        compose.waitForIdle()
    }

    private fun copyOf(id: Long, newId: Long, album: String) =
        items.first { it.id == id }.copy(id = newId, album = album, name = "COPIA_$newId")

    private fun openCopies(likeness: Likeness) {
        compose.onNodeWithText("Duplicados y parecidas").performScrollTo().performClick()
        until { likeness in model.copies }
        compose.waitForIdle()
    }

    @Test fun duplicates() {
        // Copias de la 1 (tres en total), de la 4 y del vídeo, la 5. La de WhatsApp de la 1 ya se había conservado.
        media.added = listOf(
            copyOf(1, 21, "WhatsApp Images"), copyOf(1, 22, "Download"), copyOf(4, 23, "Camera"), copyOf(5, 24, "WhatsApp Video"),
        )
        val kept = media.added[0]
        Store(app).save(mapOf(kept.key to Record(Decision.KEEP, false, kept.size)))
        launch()
        fun groups() = model.copies.getValue(Likeness.IDENTICAL)

        shot("10-inicio")
        openCopies(Likeness.IDENTICAL)
        shot("11-identicas")
        assertEquals(3, groups().size)
        compose.onNodeWithText("Descartar 4 copias", substring = true).assertExists()

        // Quitar la única elegida deja el grupo intacto; elegir otra cambia la que se queda.
        tap("IMG_1")
        compose.onNodeWithText("Descartar 2 copias", substring = true).assertExists()
        tap("COPIA_22")
        assertEquals(1, model.records.size)
        compose.onNodeWithText("Descartar 4 copias", substring = true).performClick()
        until { model.pending.size == 4 }
        compose.onNodeWithText("Antes de borrar").assertExists()
        assertEquals(Decision.DISCARD, decision(1))
        assertEquals("hereda que ya estaba conservada", Decision.KEEP, model.records[media.added[1].key]?.decision)
        assertEquals("las demás siguen por revisar", null, model.records[media.added[2].key]?.decision)
        assertTrue(groups().isEmpty())

        // Al rescatar una, su grupo vuelve sin nada elegido.
        tap("IMG_1")
        pressBack()
        assertEquals(setOf(1L, 22L), groups().single().items.map { it.id }.toSet())
        compose.onNodeWithText("Elige con cuáles te quedas").assertExists()

        media.gone = setOf(22)
        compose.runOnIdle { model.refresh() }
        until { groups().isEmpty() }
        compose.onNodeWithText("No hay copias idénticas.").assertExists()
        pressBack()
        compose.onNodeWithText("Empezar").assertExists()
        assertTrue(model.copies.isEmpty())
    }

    @Test fun similarPhotos() {
        // Una ráfaga de cuatro con la 1, y dos versiones de la 2.
        val first = items[0]
        media.added = (1L..3L).map { first.copy(id = 30 + it, size = first.size - it * 90_000, dateMs = first.dateMs + it * 900, name = "RAFAGA_$it") } +
            items[1].copy(id = 40, size = 310_000, width = 900, height = 1200, dateMs = 1_700_000_000_000, album = "WhatsApp Images", name = "RECIBIDA")
        media.gone = setOf(10) // Se dibuja casi igual que la 2.
        launch()
        fun groups() = model.copies.getValue(Likeness.SIMILAR)
        fun decisions(vararg ids: Long) = ids.map { id -> model.records.entries.find { it.key.startsWith("$id-") }?.value?.decision }

        openCopies(Likeness.SIMILAR)
        compose.onNodeWithText("No hay copias idénticas.").assertExists()
        compose.onNodeWithText("Parecidas", substring = true).performClick(); compose.waitForIdle()
        assertEquals(setOf(setOf(1L, 31L, 32L, 33L), setOf(2L, 40L)), groups().map { g -> g.items.map { it.id }.toSet() }.toSet())
        // De entrada no se descarta ninguna.
        compose.onNodeWithText("Elige con cuáles te quedas").assertIsNotEnabled()
        tap("RAFAGA_1"); tap("RAFAGA_3")
        shot("12-parecidas")
        compose.onNodeWithText("Descartar 2 fotos", substring = true).performClick(); compose.waitForIdle()
        assertEquals(listOf(Decision.DISCARD, Decision.KEEP, Decision.DISCARD, Decision.KEEP), decisions(1, 31, 32, 33))
        assertEquals("el grupo sin elegir no se toca", listOf(null, null), decisions(2, 40))

        // Quedarse con todas también cierra el grupo.
        pressBack()
        assertEquals(1, groups().size)
        tap("IMG_2"); tap("RECIBIDA")
        compose.onNodeWithText("Conservar las elegidas").performClick(); compose.waitForIdle()
        assertEquals(listOf(Decision.KEEP, Decision.KEEP), decisions(2, 40))
        compose.onNodeWithText("No hay fotos parecidas.").assertExists()

        // Y no vuelve en la siguiente búsqueda, que ya no necesita leer las fotos.
        pressBack()
        val read = media.thumbnails
        openCopies(Likeness.SIMILAR)
        assertTrue(groups().isEmpty())
        assertEquals(read, media.thumbnails)
    }

    @Test fun logHasNothingPersonal() {
        val folder = File(app.filesDir, "prueba").apply { mkdirs() }
        val handler = Thread.getDefaultUncaughtExceptionHandler()
        EventLog.start(folder)
        try {
            media.added = listOf(copyOf(1, 21, "WhatsApp Images"))
            launch()
            openCopies(Likeness.SIMILAR)
            compose.onNodeWithText("Descartar 1 copia", substring = true).performClick(); compose.waitForIdle()
            pressBack(); pressBack()
            EventLog.error("fallo", IllegalStateException("/storage/emulated/0/DCIM/IMG_1.jpg", IOException("IMG_2")))
            compose.onNodeWithText("Informar de un fallo").performScrollTo().performClick(); compose.waitForIdle()
            until { compose.onAllNodesWithText("Criba ${BuildConfig.VERSION_NAME}", substring = true).fetchSemanticsNodes().isNotEmpty() }
            shot("13-registro")

            val text = EventLog.text()
            for (expected in listOf("galería fotos=12 vídeos=1", "idénticas grupos=1", "elegir idénticas descartadas=1", "IllegalStateException", "causa: java.io.IOException")) {
                assertTrue("falta «$expected» en:\n$text", expected in text)
            }
            for (private in listOf("IMG_", "COPIA_", "WhatsApp", "Camera", "DCIM", "storage", "content:", items[0].key, "${items[0].size}")) {
                assertTrue("«$private» en:\n$text", private !in text)
            }

            compose.onNodeWithText("Abrir un issue").performClick()
            assertEquals("https://github.com/pbayog00/criba/issues/new", shadowOf(compose.activity).nextStartedActivity.dataString)

            // No crece sin límite y conserva lo último.
            repeat(9_000) { EventLog.add("relleno para llenar el registro", "n" to it) }
            assertTrue(EventLog.text().endsWith("n=8999\n"))
            assertTrue(folder.listFiles()!!.sumOf { it.length() } < 270 * 1024)
            EventLog.clear()
            assertEquals(0, folder.listFiles()!!.size)
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(handler)
        }
    }

    /** Responde como Android: que sí, aunque [works] diga que parte sigue ahí. */
    private fun answerAndroid(works: Set<Long>) {
        media.gone = media.gone + works
        val request = shadowOf(compose.activity).nextStartedActivityForResult
        compose.runOnUiThread {
            compose.activity.activityResultRegistry.dispatchResult(request.requestCode, Activity.RESULT_OK, null)
        }
        compose.waitForIdle()
    }

    @Test fun offersPermanentRemovalForWhatAndroidLeavesBehind() {
        Store(app).save(listOf(1, 5).associate { items[it - 1].key to Record(Decision.DISCARD, it == 5, items[it - 1].size) })
        launch()
        compose.onNodeWithText("2 marcadas para borrar", substring = true).performClick(); compose.waitForIdle()
        fun trash() { compose.onNodeWithText("a la papelera ·", substring = true).performClick(); compose.waitForIdle() }

        trash()
        answerAndroid(works = setOf(1))
        until { compose.onAllNodesWithText("Borrar para siempre").fetchSemanticsNodes().isNotEmpty() }
        shot("14-no-se-mueve")
        assertEquals("el que falla sigue marcado", Decision.DISCARD, decision(5))
        assertEquals(Decision.TRASHED, decision(1))
        // Decir que no lo deja todo igual.
        compose.onNodeWithText("Dejarlos").performClick(); compose.waitForIdle()
        assertEquals(listOf(false to listOf(1L, 5L)), media.requests)

        trash()
        answerAndroid(works = emptySet())
        until { compose.onAllNodesWithText("Borrar para siempre").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Borrar para siempre").performClick(); compose.waitForIdle()
        assertEquals("solo se borra para siempre lo que ha fallado", true to listOf(5L), media.requests.last())
        answerAndroid(works = setOf(5))
        until { decision(5) == Decision.TRASHED }
        compose.onNodeWithText("Empezar").assertExists()
    }

    @Test fun stuckFactsHideNames() {
        shadowOf(MimeTypeMap.getSingleton()).addExtensionMimeTypeMapping("mp4", "video/mp4")
        assertEquals(
            "tipo=video/mp4 extensión=mp4 carpeta=Android niveles=6 carpetaRara=no carpetaOculta=no nombreRaro=sí nombreBytes=15 MB=12 legible=sí",
            stuckFacts("video/mp4", "Android/media/com.whatsapp/WhatsApp/Media/Ana/", "Boda: Ana 1.mp4", 12_500_000, true),
        )
        val unknown = stuckFacts("video/ana", "Viaje con Ana/.x/", "boda.ana", 5, false)
        assertEquals(
            "tipo=desconocido extensión=desconocida carpeta=otra niveles=2 carpetaRara=no carpetaOculta=sí nombreRaro=no nombreBytes=8 MB=0 legible=no",
            unknown,
        )
    }

    @Test fun comparesAGroupInLarge() {
        media.added = (31L..33L).map { items[0].copy(id = it, size = items[0].size - it * 90_000, dateMs = items[0].dateMs + (it - 30) * 900, name = "RAFAGA_$it") }
        media.gone = setOf(10) // Se dibuja casi igual que la 2.
        launch()
        fun group() = model.copies.getValue(Likeness.SIMILAR).single()
        fun fates() = group().items.map(group()::fate)
        fun swipe(dx: Float) {
            compose.onNodeWithTag("grupo").performTouchInput { down(center); repeat(10) { moveBy(Offset(dx / 10, 0f), 16) }; up() }
            compose.waitForIdle()
        }
        openCopies(Likeness.SIMILAR)
        compose.onNodeWithText("Parecidas", substring = true).performClick(); compose.waitForIdle()
        compose.onNodeWithContentDescription("RAFAGA_31").performTouchInput { longClick() }; compose.waitForIdle()
        compose.onNodeWithText("2 de 4").assertExists()

        // Descartar una sin haber elegido deja las demás.
        compose.onNodeWithText("Descartar").performClick(); compose.waitForIdle()
        assertEquals(listOf(Fate.STAYS, Fate.GOES, Fate.STAYS, Fate.STAYS), fates())
        swipe(-700f)
        compose.onNodeWithText("3 de 4").assertExists()
        shot("15-grupo")
        compose.onNodeWithText("Descartar").performClick(); compose.waitForIdle()
        compose.onNodeWithContentDescription("4 de 4: Se queda").performClick(); compose.waitForIdle()
        compose.onNodeWithText("Descartar").performClick(); compose.waitForIdle()
        compose.onNodeWithContentDescription("1 de 4: Se queda").performClick(); compose.waitForIdle()
        compose.onNodeWithText("Descartar").assertIsNotEnabled()
        swipe(-700f)
        compose.onNodeWithText("Conservar").performClick(); compose.waitForIdle()
        assertEquals(listOf(Fate.STAYS, Fate.STAYS, Fate.GOES, Fate.GOES), fates())

        // Ampliada, arrastrar mueve la foto y no cambia de página.
        compose.onNodeWithTag("grupo").performTouchInput { doubleClick() }; compose.waitForIdle()
        swipe(-300f)
        compose.onNodeWithText("2 de 4").assertExists()
        compose.onNodeWithTag("grupo").performTouchInput { doubleClick() }; compose.waitForIdle()
        swipe(700f)
        compose.onNodeWithText("1 de 4").assertExists()

        // Al volver, la lista refleja lo elegido y sigue sin aplicarse.
        pressBack()
        compose.onNodeWithText("Descartar 2 fotos", substring = true).assertExists()
        assertTrue(model.records.isEmpty())
    }
}
