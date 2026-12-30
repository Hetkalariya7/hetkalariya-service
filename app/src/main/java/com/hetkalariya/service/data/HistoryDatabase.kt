package com.hetkalariya.service.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.io.File

data class HistoryRecord(
    val id: Long,
    val toolId: String,
    val toolName: String,
    val fileName: String,
    val filePath: String,
    val mimeType: String,
    val sizeBytes: Long,
    val timestamp: Long
)

data class RecentToolRecord(
    val toolId: String,
    val lastUsedAt: Long,
    val useCount: Int
)

class HistoryDatabase(context: Context) :
    SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_HISTORY (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                tool_id TEXT NOT NULL,
                tool_name TEXT NOT NULL,
                file_name TEXT NOT NULL,
                file_path TEXT NOT NULL,
                mime_type TEXT NOT NULL,
                size_bytes INTEGER NOT NULL,
                timestamp INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE $TABLE_RECENT_TOOLS (
                tool_id TEXT PRIMARY KEY,
                last_used_at INTEGER NOT NULL,
                use_count INTEGER NOT NULL DEFAULT 1
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_HISTORY")
        db.execSQL("DROP TABLE IF EXISTS $TABLE_RECENT_TOOLS")
        onCreate(db)
    }

    fun addHistory(
        toolId: String,
        toolName: String,
        file: File,
        mimeType: String
    ): Long {
        val values = ContentValues().apply {
            put("tool_id", toolId)
            put("tool_name", toolName)
            put("file_name", file.name)
            put("file_path", file.absolutePath)
            put("mime_type", mimeType)
            put("size_bytes", file.length())
            put("timestamp", System.currentTimeMillis())
        }
        return writableDatabase.insert(TABLE_HISTORY, null, values)
    }

    fun getHistory(): List<HistoryRecord> {
        val list = mutableListOf<HistoryRecord>()
        readableDatabase.rawQuery(
            "SELECT id, tool_id, tool_name, file_name, file_path, mime_type, size_bytes, timestamp " +
                "FROM $TABLE_HISTORY ORDER BY timestamp DESC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                val path = c.getString(4)
                list.add(
                    HistoryRecord(
                        id = c.getLong(0),
                        toolId = c.getString(1),
                        toolName = c.getString(2),
                        fileName = c.getString(3),
                        filePath = path,
                        mimeType = c.getString(5),
                        sizeBytes = c.getLong(6),
                        timestamp = c.getLong(7)
                    )
                )
            }
        }
        return list
    }

    fun deleteHistoryItem(id: Long, deleteFile: Boolean = false) {
        if (deleteFile) {
            readableDatabase.rawQuery(
                "SELECT file_path FROM $TABLE_HISTORY WHERE id = ?",
                arrayOf(id.toString())
            ).use { c ->
                if (c.moveToFirst()) {
                    val f = File(c.getString(0))
                    if (f.exists()) f.delete()
                }
            }
        }
        writableDatabase.delete(TABLE_HISTORY, "id = ?", arrayOf(id.toString()))
    }

    fun clearHistory(deleteFiles: Boolean = false) {
        if (deleteFiles) {
            getHistory().forEach {
                val f = File(it.filePath)
                if (f.exists()) f.delete()
            }
        }
        writableDatabase.delete(TABLE_HISTORY, null, null)
    }

    fun recordToolUse(toolId: String) {
        val now = System.currentTimeMillis()
        var currentCount = 0
        readableDatabase.rawQuery(
            "SELECT use_count FROM $TABLE_RECENT_TOOLS WHERE tool_id = ?",
            arrayOf(toolId)
        ).use { c ->
            if (c.moveToFirst()) currentCount = c.getInt(0)
        }
        val values = ContentValues().apply {
            put("tool_id", toolId)
            put("last_used_at", now)
            put("use_count", currentCount + 1)
        }
        writableDatabase.insertWithOnConflict(
            TABLE_RECENT_TOOLS,
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    fun getRecentToolIds(limit: Int = 8): List<String> {
        val list = mutableListOf<String>()
        readableDatabase.rawQuery(
            "SELECT tool_id FROM $TABLE_RECENT_TOOLS ORDER BY last_used_at DESC LIMIT ?",
            arrayOf(limit.toString())
        ).use { c ->
            while (c.moveToNext()) {
                list.add(c.getString(0))
            }
        }
        return list
    }

    fun getTotalProcessedCount(): Int {
        readableDatabase.rawQuery("SELECT COUNT(*) FROM $TABLE_HISTORY", null).use { c ->
            return if (c.moveToFirst()) c.getInt(0) else 0
        }
    }

    companion object {
        private const val DB_NAME = "hetkalariya_service.db"
        private const val DB_VERSION = 1
        private const val TABLE_HISTORY = "file_history"
        private const val TABLE_RECENT_TOOLS = "recent_tools"
    }
}
