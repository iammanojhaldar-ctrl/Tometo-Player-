package com.example.sources

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.room.Room
import com.example.data.MusicDatabase
import com.example.data.MusicRepository
import com.example.player.YouTubeHistory
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[36])
class HistoryTest {
    @Test fun deviceHistoryAndCheckpointsOnlyAfterPlayback() = runBlocking {
        val ctx = RuntimeEnvironment.getApplication()
        val db = Room.inMemoryDatabaseBuilder(ctx, MusicDatabase::class.java).build()
        val prefs = ctx.getSharedPreferences("tometo_profile", Context.MODE_PRIVATE)
        prefs.edit().putBoolean("private", false).commit()
        try {
            val history = YouTubeHistory(ctx, db)
            val item = MediaItem.Builder().setMediaId("ms_42").setUri("content://media/external/audio/media/42").build()
            assertNull(history.started(item, 120000L, false))
            assertNull(history.checkpoint(item.mediaId, 3000L, 120000L))
            checkNotNull(history.started(item, 120000L, true)).join()
            checkNotNull(history.checkpoint(item.mediaId, 30000L, 120000L)).join()
            assertEquals(30000L, db.musicDao().getHistoryEntry(item.mediaId)?.lastPositionMs)
            prefs.edit().putBoolean("private", true).commit()
            assertNull(history.checkpoint(item.mediaId, 50000L, 120000L))
            assertEquals(30000L, db.musicDao().getHistoryEntry(item.mediaId)?.lastPositionMs)
        } finally { db.close(); prefs.edit().remove("private").commit() }
    }

    @Test fun audibleYouTubeSurvivesReopenWithoutCountingResumeOrPrivatePlays() {
        val context = RuntimeEnvironment.getApplication()
        val prefs = context.getSharedPreferences("tometo_profile", Context.MODE_PRIVATE)
        val name = "history-reopen.db"
        fun open() = Room.databaseBuilder(context, MusicDatabase::class.java, name).build()
        val song = YouTubeAudio.track("abcdefghijk","Test title","Singer",124000)
        val item = MediaItem.Builder().setMediaId(song.id).setUri(song.uriString)
            .setMediaMetadata(MediaMetadata.Builder().setTitle(song.title).setArtist(song.artist).build()).build()
        context.deleteDatabase(name)
        val db = open()
        try {
            val history = YouTubeHistory(context, db)
            runBlocking(Dispatchers.IO) { assertTrue(MusicRepository(context,db.musicDao()).allTracks.first().isEmpty()) }
            assertNull(history.started(item, song.durationMs, false))
            prefs.edit().putBoolean("private",true).commit()
            assertNull(history.started(item, song.durationMs, true))
            prefs.edit().putBoolean("private",false).commit()
            history.transition()
            runBlocking { withTimeout(10000) { checkNotNull(history.started(item,song.durationMs,true)).join() } }
            assertNull(history.started(item, song.durationMs, true))
        } finally { db.close(); prefs.edit().remove("private").commit() }
        val fresh = open()
        try {
            runBlocking(Dispatchers.IO) {
                val dao = fresh.musicDao()
                assertEquals(listOf(song.id),dao.observeHistoryIds().first())
                assertEquals(1,dao.getHistoryEntry(song.id)?.playCount)
                assertEquals(song,MusicRepository(context,dao).recentTracks.first().single())
            }
        } finally { fresh.close(); context.deleteDatabase(name) }
    }
}
