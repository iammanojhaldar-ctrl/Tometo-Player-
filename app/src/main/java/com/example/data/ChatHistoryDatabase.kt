package com.example.data

import android.content.Context
import androidx.room.*
import org.json.JSONArray
import org.json.JSONObject

// Separate from music metadata and deliberately excluded from Android backups.
@Entity(tableName = "chat_history")
internal data class ChatHistoryRow(@PrimaryKey val id: Int = 1, val payload: String)

@Dao
internal interface ChatHistoryDao {
    @Query("SELECT payload FROM chat_history WHERE id = 1")
    suspend fun load(): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(row: ChatHistoryRow)

    @Query("DELETE FROM chat_history")
    suspend fun clear()
}

@Database(entities = [ChatHistoryRow::class], version = 1, exportSchema = false)
internal abstract class ChatHistoryDatabase : RoomDatabase() {
    abstract fun chat(): ChatHistoryDao

    companion object {
        private val instances = mutableMapOf<String, ChatHistoryDatabase>()
        fun get(context: Context): ChatHistoryDatabase = synchronized(this) {
            val file = "tometo_chat${context.profileSuffix()}.db"
            instances.getOrPut(file) {
                Room.databaseBuilder(context.applicationContext, ChatHistoryDatabase::class.java, file).build()
            }
        }
    }
}

internal class ChatHistoryStore(private val dao: ChatHistoryDao) {
    suspend fun load(): List<Pair<String, String>> {
        val json = JSONArray(dao.load() ?: "[]")
        return (maxOf(0, json.length() - LIMIT) until json.length()).map {
            val row = json.getJSONObject(it)
            row.getString("question") to row.getString("reply")
        }
    }

    suspend fun save(turns: List<Pair<String, String>>) {
        val json = JSONArray()
        turns.takeLast(LIMIT).forEach { (question, reply) ->
            json.put(JSONObject().put("question", question).put("reply", reply))
        }
        dao.save(ChatHistoryRow(payload = json.toString()))
    }

    suspend fun clear() = dao.clear()

    companion object { const val LIMIT = 100 }
}
