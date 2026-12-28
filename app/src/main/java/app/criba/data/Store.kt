package app.criba.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.time.LocalDate

/** Guarda en el móvil las decisiones y los filtros. */
class Store(context: Context) : SQLiteOpenHelper(context, "criba.db", null, 2) {

    private val prefs = context.getSharedPreferences("filters", Context.MODE_PRIVATE)

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE records (key TEXT PRIMARY KEY, decision TEXT NOT NULL, " +
                "is_video INTEGER NOT NULL, size INTEGER NOT NULL)",
        )
        createComparisons(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = createComparisons(db)

    private fun createComparisons(db: SQLiteDatabase) {
        // Miniaturas de 16 × 16 para no volver a leer cada foto en la siguiente búsqueda.
        db.execSQL("CREATE TABLE looks (key TEXT PRIMARY KEY, look BLOB NOT NULL)")
        // Lo que se queda de los grupos ya decididos, para no volver a preguntar.
        db.execSQL("CREATE TABLE compared (likeness TEXT NOT NULL, key TEXT NOT NULL, PRIMARY KEY (likeness, key))")
    }

    fun records(): Map<String, Record> = buildMap {
        readableDatabase.rawQuery("SELECT key, decision, is_video, size FROM records", null).use { c ->
            while (c.moveToNext()) {
                put(c.getString(0), Record(Decision.of(c.getString(1)), c.getInt(2) == 1, c.getLong(3)))
            }
        }
    }

    /** Un valor nulo borra la decisión. */
    fun save(changes: Map<String, Record?>) = transaction { db ->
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
    }

    fun looks(): Map<String, ByteArray> = buildMap {
        readableDatabase.rawQuery("SELECT key, look FROM looks", null).use { c ->
            while (c.moveToNext()) put(c.getString(0), c.getBlob(1))
        }
    }

    fun changeLooks(add: Map<String, ByteArray>, remove: Set<String> = emptySet()) = transaction { db ->
        for (key in remove) db.delete("looks", "key = ?", arrayOf(key))
        for ((key, look) in add) {
            val row = ContentValues().apply { put("key", key); put("look", look) }
            db.insertWithOnConflict("looks", null, row, SQLiteDatabase.CONFLICT_REPLACE)
        }
    }

    fun compared(): Map<Likeness, Set<String>> = Likeness.entries.associateWith { likeness ->
        buildSet {
            readableDatabase.rawQuery("SELECT key FROM compared WHERE likeness = ?", arrayOf(likeness.name)).use { c ->
                while (c.moveToNext()) add(c.getString(0))
            }
        }
    }

    fun saveCompared(likeness: Likeness, keys: Set<String>) = transaction { db ->
        for (key in keys) {
            val row = ContentValues().apply { put("likeness", likeness.name); put("key", key) }
            db.insertWithOnConflict("compared", null, row, SQLiteDatabase.CONFLICT_IGNORE)
        }
    }

    private fun transaction(work: (SQLiteDatabase) -> Unit) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            work(db)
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
