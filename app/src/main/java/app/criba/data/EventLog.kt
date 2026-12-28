package app.criba.data

import android.os.Build
import android.os.SystemClock
import app.criba.BuildConfig
import java.io.File
import java.io.IOException
import java.util.concurrent.Executors

/**
 * Registro para acompañar un fallo en un issue. Vive en el almacenamiento privado y solo sale si lo exportas.
 *
 * No debe contener nada personal: ni nombres, álbumes, rutas, identificadores o fechas. Por eso los datos de cada
 * línea solo pueden ser números, el momento se cuenta desde que se abrió la app y de los errores se anota el tipo
 * y el lugar del código, nunca el mensaje, que puede llevar rutas. El texto de [add] debe ser siempre fijo o salir de valores
 * conocidos, como los de [stuckFacts].
 */
object EventLog {
    private const val MAX_BYTES = 128 * 1024L
    private const val MAX_FRAMES = 12

    private val writer = Executors.newSingleThreadExecutor { Thread(it, "registro").apply { isDaemon = true } }
    private val openedAt = SystemClock.elapsedRealtime()

    @Volatile private var dir: File? = null

    /** Hasta que se llama, lo que se anota se ignora. */
    fun start(folder: File) {
        dir = folder
        append("--- Criba abierta ${BuildConfig.VERSION_NAME}")
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            // La app se cierra ya: se escribe sin esperar turno.
            runCatching { write(line("cierre inesperado: ${describe(error)}")) }
            previous?.uncaughtException(thread, error)
        }
    }

    fun add(event: String, vararg data: Pair<String, Number>) =
        append(line(event + data.joinToString("") { (name, value) -> " $name=$value" }))

    fun error(event: String, error: Throwable) = append(line("$event: ${describe(error)}"))

    /** El registro completo, tal como se exporta. Lee del disco. */
    fun text(): String {
        val body = writer.submit<String> { files().joinToString("") { if (it.exists()) it.readText() else "" } }.get()
        return "Criba ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})\n" +
            "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})\n" +
            "${Build.MANUFACTURER} ${Build.MODEL}\n\n" + body
    }

    fun clear() {
        writer.submit { files().forEach { it.delete() } }.get()
    }

    private fun line(text: String): String {
        val ms = SystemClock.elapsedRealtime() - openedAt
        return "+${ms / 1000}.${(ms % 1000).toString().padStart(3, '0')} $text"
    }

    private fun describe(error: Throwable): String = buildString {
        var current: Throwable? = error
        var depth = 0
        while (current != null && depth++ < 4) {
            if (depth > 1) append("\n  causa: ")
            append(current.javaClass.name)
            current.stackTrace.take(MAX_FRAMES).forEach { append("\n    en $it") }
            current = current.cause
        }
    }

    private fun append(line: String) {
        if (dir != null) writer.execute { runCatching { write(line) } }
    }

    /** El anterior y el actual. Al llenarse el actual pasa a ser el anterior, así que nunca crecen sin límite. */
    private fun files() = dir?.let { listOf(File(it, "registro-anterior.txt"), File(it, "registro.txt")) }.orEmpty()

    @Throws(IOException::class)
    @Synchronized
    private fun write(line: String) {
        val (old, current) = files()
        if (current.length() > MAX_BYTES) {
            old.delete()
            current.renameTo(old)
        }
        current.appendText(line + "\n")
    }
}
