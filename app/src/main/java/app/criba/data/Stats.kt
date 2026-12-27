package app.criba.data

data class Tally(val photos: Int = 0, val videos: Int = 0, val bytes: Long = 0) {
    val count get() = photos + videos

    fun plus(isVideo: Boolean, size: Long) =
        if (isVideo) copy(videos = videos + 1, bytes = bytes + size)
        else copy(photos = photos + 1, bytes = bytes + size)
}

data class Stats(
    val kept: Tally = Tally(),
    val trashed: Tally = Tally(),
    val trashedPhotoBytes: Long = 0,
    val trashedVideoBytes: Long = 0,
    val pending: Tally = Tally(),
    val remaining: Tally = Tally(),
) {
    val reviewed get() = kept.count + trashed.count + pending.count
}

fun computeStats(library: List<MediaItem>, records: Map<String, Record>): Stats {
    var stats = Stats()
    for (r in records.values) {
        stats = when (r.decision) {
            Decision.KEEP, Decision.FAVORITE -> stats.copy(kept = stats.kept.plus(r.isVideo, r.size))
            Decision.DISCARD -> stats.copy(pending = stats.pending.plus(r.isVideo, r.size))
            Decision.TRASHED -> stats.copy(
                trashed = stats.trashed.plus(r.isVideo, r.size),
                trashedPhotoBytes = stats.trashedPhotoBytes + if (r.isVideo) 0 else r.size,
                trashedVideoBytes = stats.trashedVideoBytes + if (r.isVideo) r.size else 0,
            )
        }
    }
    var remaining = Tally()
    for (item in library) if (item.key !in records) remaining = remaining.plus(item.isVideo, item.size)
    return stats.copy(remaining = remaining)
}
