package com.example

import androidx.room.Room
import com.example.data.*
import com.example.sources.YouTubeAudio
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[36])
class PlaylistSyncTest {
    @Test fun immediateDeleteAndUndoPreserveSyncIdAndEntries() = runBlocking {
        val ctx = RuntimeEnvironment.getApplication()
        val db = Room.inMemoryDatabaseBuilder(ctx,MusicDatabase::class.java).build()
        try {
            val dao = db.musicDao()
            val repo = MusicRepository(ctx,dao)
            val id = repo.createPlaylist("Night")
            repo.addTrackToPlaylist(id,"ms_1")
            repo.addTrackToPlaylist(id,"yt_abcdefghijk")
            val original = dao.cloudLists().single()
            val entries = dao.entriesForUndo(id)
            val snapshot = requireNotNull(repo.deletePlaylist(id))
            assertTrue(dao.cloudLists().isEmpty())
            assertTrue(dao.entriesForUndo(id).isEmpty())
            assertTrue(repo.undoDelete(snapshot))
            assertFalse(repo.undoDelete(snapshot))
            assertEquals(original,dao.cloudLists().single())
            assertEquals(entries,dao.entriesForUndo(id))
        } finally { db.close() }
    }

    private fun audit(mode:Int)=runBlocking {
        val ctx=RuntimeEnvironment.getApplication()
        fun open()=Room.inMemoryDatabaseBuilder(ctx,MusicDatabase::class.java).build()
        val a=open()
        val b=open()
        try {
            val repo=MusicRepository(ctx,a.musicDao())
            val t=YouTubeAudio.track("abcdefghijk","Song","Artist",95000)
            repo.rememberYouTube(t)
            repo.recordPlay(t.id)
            val id=repo.createPlaylist("Before")
            repo.addTrackToPlaylist(id,t.id)
            if(mode==1) {
                val y=YouTubeAudio.track("lmnopqrstuv","Song","Artist",95000)
                repo.rememberYouTube(y)
                repo.addTrackToPlaylist(repo.createPlaylist("Before"),y.id)
            }
            val doc=a.snapshot()
            if(mode==6) doc.getJSONArray("lists").getJSONArray(0).remove(2)
            b.mergeLibrary(doc)
            if(mode==5) b.musicDao().addTrackToPlaylist(PlaylistTrackEntity(b.musicDao().cloudLists().single().id,"ms_1"))
            if(mode==4 || mode==5) repo.deletePlaylist(id)
            if(mode==2) repo.renamePlaylist(id,"After")
            if(mode!=1) b.mergeLibrary(if(mode==6) doc else a.snapshot(),true)
            when(mode){
              1 -> assertEquals(2,b.musicDao().cloudLists().size)
              2 -> assertEquals(listOf("After"),b.musicDao().cloudLists().map{it.name})
              4 -> assertTrue(b.musicDao().cloudLists().isEmpty())
              5 -> assertEquals("ms_1",b.musicDao().observeAllPlaylistEntries().first().single().trackId)
              6 -> assertEquals(legacyPlaylistId("Before",0),b.musicDao().cloudLists().single().syncId)
              else -> assertEquals(a.snapshot().toString(),b.snapshot().toString())
            }
        } finally { a.close();b.close() }
    }
    @Test fun duplicateNames()=audit(1)
    @Test fun renameOnFirstDevice()=audit(2)
    @Test fun deleteSyncedList()=audit(4)
    @Test fun preserveLocalSongOnRemoteDelete()=audit(5)
    @Test fun upgradeOldPayload()=audit(6)
    @Test fun repeatPull()=audit(3)
}
