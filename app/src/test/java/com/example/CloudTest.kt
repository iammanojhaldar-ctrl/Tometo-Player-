package com.example

import androidx.room.Room
import com.example.data.*
import com.example.sources.YouTubeAudio
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[36])
class CloudTest {
    @Test fun keyNeedsCorrectPhraseAndOwner() {
        val phrase="several words for a test only"
        val sealed=protectKey("alice",phrase,"test-value",false)
        assertFalse(sealed.contains("test-value"))
        assertEquals("test-value",protectKey("alice",phrase,sealed,true))
        assertTrue(runCatching { protectKey("bob",phrase,sealed,true) }.isFailure)
        assertTrue(runCatching { protectKey("alice",phrase+"X",sealed,true) }.isFailure)
    }

    @Test fun onlyYoutubeReferencesRoundTrip() = runBlocking {
        val ctx=RuntimeEnvironment.getApplication()
        fun open()=Room.inMemoryDatabaseBuilder(ctx,MusicDatabase::class.java).build()
        val a=open()
        val b=open()
        try {
            val dao=a.musicDao()
            val repo=MusicRepository(ctx,dao)
            val song=YouTubeAudio.track("abcdefghijk","Song","Artist",95000)
            repo.rememberYouTube(song)
            val list=repo.createPlaylist("Mix")
            for(id in listOf("ms_2","saf_123",song.id)) {
                repo.recordPlay(id)
                repo.addTrackToPlaylist(list,id)
                dao.addFavorite(FavoriteTrackEntity(id))
            }
            val data=a.snapshot()
            assertFalse(data.toString().contains("ms_2"))
            assertFalse(data.toString().contains("saf_123"))
            assertFalse(data.toString().contains("content://"))
            b.mergeLibrary(data)
            b.mergeLibrary(data)
            assertEquals(data.toString(),b.snapshot().toString())
        } finally { a.close();b.close() }
    }

    @Test fun guestHasSeparateLibraryAndChats() = runBlocking {
        val ctx=RuntimeEnvironment.getApplication()
        val prefs=ctx.getSharedPreferences("gemini_secret",0)
        val guest=MusicDatabase.getInstance(ctx)
        val chat=ChatHistoryDatabase.get(ctx)
        try {
            prefs.edit().putString("uid", java.util.UUID.randomUUID().toString()).commit()
            assertNotSame(guest,MusicDatabase.getInstance(ctx))
            assertNotSame(chat,ChatHistoryDatabase.get(ctx))
        } finally { prefs.edit().remove("uid").commit() }
        assertSame(guest,MusicDatabase.getInstance(ctx))
        assertSame(chat,ChatHistoryDatabase.get(ctx))
    }

    @Test fun historyLimitAffectsOnlyCloudSelection() = runBlocking {
        val db=Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(),MusicDatabase::class.java).build()
        try {
            val dao=db.musicDao()
            for(i in 1..55) dao.upsertHistory(PlayHistoryEntity("yt_$i",i.toLong()))
            dao.upsertHistory(PlayHistoryEntity("ms_56",56))
            assertEquals((55 downTo 6).map { "yt_$it" }, dao.cloudHistory().map { it.trackId })
            assertNotNull(dao.getHistoryEntry("ms_56"))
            assertNotNull(dao.getHistoryEntry("yt_1"))
        } finally { db.close() }
    }
}
