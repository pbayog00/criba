package app.criba.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.time.LocalDate

/** Guarda en el móvil las decisiones y los filtros. */
class Store(context: Context) : SQLiteOpenHelper(context, "criba.db", null, 1) {

    private val prefs = context.getSharedPreferences("filters", Context.MODE_PRIVATE)

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE records (key TEXT PRIMARY KEY, decision TEXT NOT NULL, " +
                "is_video INTEGER NOT NULL, size INTEGER NOT NULL)",
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun records(): Map<String, Record> = buildMap {
        readableDatabase.rawQuery("SELECT key, decision, is_video, size FROM records", null).use { c ->
            while (c.moveToNext()) {
                put(c.getString(0), Record(Decision.of(c.getString(1)), c.getInt(2) == 1, c.getLong(3)))
            }
        }
    }

    /** Un valor nulo borra la decisión. */
    fun save(changes: Map<String, Record?>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            for ((key, record) in changes) {
                if (record == null) {
                    db.delete("records", "key = ?", arrayOf(key))
                } else {
                    db.insertWithOnConflict(
                        "records", null,
                        ContentValues().apply {
                            put("key", key)
                            put("decision", record.decision.code)
                            put("is_video", if (record.isVideo) 1 else 0)
                            put("size", record.size)
                        },
                        SQLiteDatabase.CONFLICT_REPLACE,
                    )
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun filters() = Filters(
        kind = Kind.entries.find { it.name == prefs.getString("kind", null) } ?: Kind.ALL,
        order = Order.entries.find { it.name == prefs.getString("order", null) } ?: Order.RANDOM,
        from = prefs.getString("from", null)?.let(LocalDate::parse),
        to = prefs.getString("to", null)?.let(LocalDate::parse),
        albums = prefs.getStringSet("albums", null).orEmpty().toSet(),
        includeKept = prefs.getBoolean("includeKept", false),
    )

    fun save(filters: Filters) {
        prefs.edit()
            .putString("kind", filters.kind.name)
            .putString("order", filters.order.name)
            .putString("from", filters.from?.toString())
            .putString("to", filters.to?.toString())
            .putStringSet("albums", filters.albums)
            .putBoolean("includeKept", filters.includeKept)
            .apply()
    }
}
