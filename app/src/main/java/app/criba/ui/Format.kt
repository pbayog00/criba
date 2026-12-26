package app.criba.ui

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

val Spanish: Locale = Locale.forLanguageTag("es-ES")
private val dayFormat = DateTimeFormatter.ofPattern("d MMM yyyy", Spanish)

/** Unidades decimales, igual que los ajustes de almacenamiento de Android. */
fun formatSize(bytes: Long): String = when {
    bytes >= 1_000_000_000 -> String.format(Spanish, "%.1f GB", bytes / 1e9)
    bytes >= 10_000_000 -> String.format(Spanish, "%.0f MB", bytes / 1e6)
    bytes >= 1_000_000 -> String.format(Spanish, "%.1f MB", bytes / 1e6)
    bytes > 0 -> String.format(Spanish, "%d kB", (bytes / 1000).coerceAtLeast(1))
    else -> "0 MB"
}

fun formatCount(n: Int): String =
    if (n < 10_000) n.toString() else String.format(Spanish, "%,d", n)

fun formatDate(date: LocalDate): String = dayFormat.format(date)

fun formatDate(ms: Long): String =
    formatDate(Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate())

fun formatDuration(ms: Long): String {
    val s = ms / 1000
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60)
    else "%d:%02d".format(s / 60, s % 60)
}

fun countOf(n: Int, one: String, many: String) = "${formatCount(n)} ${if (n == 1) one else many}"

fun describe(photos: Int, videos: Int): String = listOfNotNull(
    countOf(photos, "foto", "fotos").takeIf { photos > 0 || videos == 0 },
    countOf(videos, "vídeo", "vídeos").takeIf { videos > 0 },
).joinToString(" y ")
