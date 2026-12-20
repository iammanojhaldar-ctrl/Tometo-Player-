package com.example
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[36])
class PlaybackPersistenceTest {
    @Test fun migrationPreservesExistingHistory() = runBlocking {
        val ctx = RuntimeEnvironment.getApplication()
        val name = "migration-v1-test.db"
        ctx.deleteDatabase(name)
        try {
            ctx.openOrCreateDatabase(name, 0, null).use { old ->
                old.execSQL("CREATE TABLE favorite_tracks (trackId TEXT NOT NULL PRIMARY KEY, addedAt INTEGER NOT NULL)")
                old.execSQL("CREATE TABLE playlists (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, createdAt INTEGER NOT NULL)")
                old.execSQL("CREATE TABLE playlist_tracks (playlistId INTEGER NOT NULL, trackId TEXT NOT NULL, position INTEGER NOT NULL, addedAt INTEGER NOT NULL, PRIMARY KEY(playlistId, trackId), FOREIGN KEY(playlistId) REFERENCES playlists(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
                old.execSQL("CREATE INDEX index_playlist_tracks_playlistId ON playlist_tracks (playlistId)")
                old.execSQL("CREATE TABLE play_history (trackId TEXT NOT NULL PRIMARY KEY, playedAt INTEGER NOT NULL, playCount INTEGER NOT NULL)")
                old.execSQL("CREATE TABLE imported_tracks (trackId TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, artist TEXT NOT NULL, album TEXT NOT NULL, durationMs INTEGER NOT NULL, uriString TEXT NOT NULL, addedAt INTEGER NOT NULL)")
                old.execSQL("INSERT INTO play_history VALUES ('ms_42',12345,7)")
                old.execSQL("INSERT INTO favorite_tracks VALUES ('ms_42',12345)")
                old.execSQL("INSERT INTO playlists VALUES (1,'Mix',1),(2,'Mix',2)")
                old.execSQL("INSERT INTO playlist_tracks VALUES (1,'yt_abcdefghijk',0,1),(2,'yt_lmnopqrstuv',0,2)")
                old.version = 1
            }
            val db = Room.databaseBuilder(ctx, MusicDatabase::class.java, name)
                .addMigrations(MusicDatabase.MIGRATION_1_2, MusicDatabase.MIGRATION_2_3).build()
            try {
                val lists = db.musicDao().cloudLists()
                assertEquals(listOf(legacyPlaylistId("Mix",0),legacyPlaylistId("Mix",1)), lists.map { it.syncId })
                assertEquals(2, db.musicDao().cloudEntries().size)
                val entry = db.musicDao().getHistoryEntry("ms_42")
                assertEquals(7, entry?.playCount)
                assertEquals(0L, entry?.lastPositionMs)
                assertEquals(listOf("ms_42"), db.musicDao().observeFavoriteIds().first())
            } finally { db.close() }
        } finally { ctx.deleteDatabase(name) }
    }

    @Test fun stableImportIdAvoidsJavaHashCollisions() {
        val a = "content://test/Aa"
        val b = "content://test/BB"
        assertEquals(a.hashCode(), b.hashCode())
        assertNotEquals(documentTrackId(a), documentTrackId(b))
        assertEquals(documentTrackId(a), documentTrackId(a))
    }

    @Test fun unopenedTrackDoesNotCreateHistoryAndInvalidUriIsRejected() = runBlocking {
        val ctx = RuntimeEnvironment.getApplication()
        val db = Room.inMemoryDatabaseBuilder(ctx, MusicDatabase::class.java).build()
        try {
            val repo = MusicRepository(ctx, db.musicDao())
            repo.savePlaybackPosition("saf_never_played", 10000, 120000)
            assertNull(db.musicDao().getHistoryEntry("saf_never_played"))
            assertEquals(0, repo.importAudioDocuments(listOf(android.net.Uri.parse("file:///bad.mp3"))))
            assertTrue(db.musicDao().observeImportedTracks().first().isEmpty())
        } finally { db.close() }
    }

    @Test fun importedHistoryPositionAndRemoval() = runBlocking {
        val ctx=RuntimeEnvironment.getApplication()
        val db=Room.inMemoryDatabaseBuilder(ctx,MusicDatabase::class.java).allowMainThreadQueries().build()
        try {
            val dao=db.musicDao()
            val repo=MusicRepository(ctx,dao)
            dao.insertImportedTrack(ImportedTrackEntity("saf_audit","Imported","Artist","Album",120000,"content://audit.test/song"))
            repo.recordPlay("saf_audit")
            repo.savePlaybackPosition("saf_audit",25000,120000)
            val song=repo.recentTracks.first().single()
            assertEquals(25000L,song.lastPositionMs)
            dao.addFavorite(FavoriteTrackEntity(song.id))
            val id=repo.createPlaylist("Audit playlist")
            repo.addTrackToPlaylist(id,song.id)
            repo.removeImportedTrack(song)
            assertTrue(dao.observeImportedTracks().first().isEmpty())
            assertTrue(dao.observeFavoriteIds().first().isEmpty())
            assertTrue(dao.observeAllPlaylistEntries().first().isEmpty())
            assertNull(dao.getHistoryEntry(song.id))
        } finally {db.close()}
    }
}
