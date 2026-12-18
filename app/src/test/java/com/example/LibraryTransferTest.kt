package com.example

import android.net.Uri
import androidx.room.Room
import com.example.data.*
import com.example.sources.OpenCatalog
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
    @Test fun localBackupAvoidsAudioAndRestoresOnlyKnownIds() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        fun database() = Room.inMemoryDatabaseBuilder(context, MusicDatabase::class.java)
            .allowMainThreadQueries().build()
        val source=database()
        val target=database()
        val temp=File.createTempFile("library", ".json", context.cacheDir)
        val file=Uri.fromFile(temp)
        try {
            val song=OpenCatalog.tracks.first().copy(isFavorite=true)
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
