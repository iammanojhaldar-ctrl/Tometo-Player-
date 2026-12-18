package com.example

import android.net.Uri
import androidx.room.Room
import com.example.data.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[36])
class LibraryTransferTest {
    @Test fun purgeRemovesOnlyOldPresets() = runBlocking {
        val app=RuntimeEnvironment.getApplication()
        val db=Room.inMemoryDatabaseBuilder(app,MusicDatabase::class.java).allowMainThreadQueries().build()
        try {
            val dao=db.musicDao()
            val playlist=dao.insertPlaylist(PlaylistEntity(name="My list"))
            val keep=listOf("yt_abcdefghijk","ms_45","saf_3")
            for(id in keep+listOf("web_old","bundled_old")) {
                dao.addFavorite(FavoriteTrackEntity(id))
                dao.upsertHistory(PlayHistoryEntity(id))
                dao.addTrackToPlaylist(PlaylistTrackEntity(playlist,id))
                dao.insertImportedTrack(ImportedTrackEntity(id,"Song","Artist","Album",3000,"file"))
            }
            repeat(2) { MusicRepository(app,dao).removeLegacyCatalog(db) }
            assertEquals(keep.toSet(),dao.observeHistoryIds().first().toSet())
            assertEquals(keep.toSet(),dao.observeFavoriteIds().first().toSet())
            assertEquals(keep.toSet(),dao.observeAllPlaylistEntries().first().map{it.trackId}.toSet())
            assertEquals(keep.toSet(),dao.observeImportedTracks().first().map{it.trackId}.toSet())
        } finally { db.close() }
    }

    @Test fun localBackupAvoidsAudioAndRestoresOnlyKnownIds() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        fun database() = Room.inMemoryDatabaseBuilder(context, MusicDatabase::class.java)
            .allowMainThreadQueries().build()
        val source=database()
        val target=database()
        val temp=File.createTempFile("library", ".json", context.cacheDir)
        val file=Uri.fromFile(temp)
        try {
            val song=testSongs.first().copy(isFavorite=true)
            val privateTrack=song.copy(id="recording",sourceType=AudioSourceType.IMPORTED_DOCUMENT,
                uriString="content://private/voice")
            val all=listOf(song,privateTrack)
            source.musicDao().upsertHistory(PlayHistoryEntity(song.id))
            val lists=listOf(PlaylistWithTracks(1,"Night walk",0,all))
            ListeningBackup.save(source,context.contentResolver,file,all,lists,true)
            val json=temp.readText()
            assertFalse(json.contains("recording"))
            assertFalse(json.contains("voice"))
            assertFalse(json.contains("https:"))
            assertFalse(json.contains("count"))
            ListeningBackup.save(source,context.contentResolver,file,all,lists,false)
            repeat(2) { ListeningBackup.load(target,context.contentResolver,file,all,false) }
            val dao=target.musicDao()
            assertEquals(listOf(song.id),dao.observeFavoriteIds().first())
            assertEquals(listOf(song.id),dao.observeAllPlaylistEntries().first().map{it.trackId})
            assertNotNull(dao.getHistoryEntry(song.id))
            assertEquals(1,dao.observePlaylists().first().size)
        } finally {
            temp.delete()
            source.close()
            target.close()
        }
    }
}
