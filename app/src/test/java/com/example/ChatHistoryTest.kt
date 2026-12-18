package com.example

import androidx.room.Room
import com.example.data.ChatHistoryDatabase
import com.example.data.ChatHistoryStore
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[36])
class ChatHistoryTest {
    @Test fun savedChatSurvivesDatabaseReopenAndCanBeDeleted() = runBlocking {
        val app=RuntimeEnvironment.getApplication()
        val name="chat-history-test.db"
        app.deleteDatabase(name)
        fun open()=Room.databaseBuilder(app,ChatHistoryDatabase::class.java,name).build()
        val exchanges=(1..105).map {"গান $it" to "উত্তর $it 🍅"}
        open().let { db ->
            try { ChatHistoryStore(db.chat()).save(exchanges) } finally {db.close()}
        }
        open().let { db ->
            try {
                val store=ChatHistoryStore(db.chat())
                assertEquals(exchanges.takeLast(100),store.load())
                store.clear()
            } finally {db.close()}
        }
        open().let { db ->
            try { assertTrue(ChatHistoryStore(db.chat()).load().isEmpty()) }
            finally { db.close(); app.deleteDatabase(name) }
        }
    }
}
