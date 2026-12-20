package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "favorite_tracks")
data class FavoriteTrackEntity(
    @PrimaryKey val trackId: String,
    val addedAt: Long = System.currentTimeMillis()
)

// Version 2 cloud documents have only a name and an ordered array of tracks.
internal fun legacyPlaylistId(name: String, occurrence: Int): String =
    java.util.UUID.nameUUIDFromBytes("legacy-list:$occurrence:$name".toByteArray()).toString()

@Entity(tableName = "playlists", indices = [Index(value = ["syncId"], unique = true)])
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
    val syncId: String = java.util.UUID.randomUUID().toString()
)

@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["playlistId", "trackId"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("playlistId")]
)
data class PlaylistTrackEntity(
    val playlistId: Long,
    val trackId: String,
    val position: Int = 0,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "play_history")
data class PlayHistoryEntity(
    @PrimaryKey val trackId: String,
    val playedAt: Long = System.currentTimeMillis(),
    val playCount: Int = 1,
    val lastPositionMs: Long = 0L
)

@Entity(tableName = "imported_tracks")
data class ImportedTrackEntity(
    @PrimaryKey val trackId: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val uriString: String,
    val addedAt: Long = System.currentTimeMillis()
)

data class RemovedList(val list: PlaylistEntity, val entries: List<PlaylistTrackEntity>)

@Dao
interface MusicDao {
    @Query("DELETE FROM favorite_tracks WHERE trackId GLOB 'yt_*'")
    suspend fun clearSyncedLikes()

    @Query("DELETE FROM playlist_tracks WHERE trackId GLOB 'yt_*'")
    suspend fun clearSyncedEntries()

    @Query("SELECT * FROM imported_tracks WHERE trackId GLOB 'yt_*'")
    suspend fun cloudSongs(): List<ImportedTrackEntity>

    @Query("SELECT trackId FROM favorite_tracks WHERE trackId GLOB 'yt_*'")
    suspend fun cloudLikes(): List<String>

    @Query("SELECT * FROM playlist_tracks WHERE trackId GLOB 'yt_*' ORDER BY addedAt, trackId")
    suspend fun cloudEntries(): List<PlaylistTrackEntity>

    @Query("SELECT * FROM playlists ORDER BY createdAt DESC, id")
    suspend fun cloudLists(): List<PlaylistEntity>


    @Query("DELETE FROM favorite_tracks WHERE trackId GLOB 'web_*' OR trackId GLOB 'bundled_*'")
    suspend fun purgeDemoLikes()

    @Query("DELETE FROM playlist_tracks WHERE trackId GLOB 'web_*' OR trackId GLOB 'bundled_*'")
    suspend fun purgeDemoEntries()

    @Query("DELETE FROM play_history WHERE trackId GLOB 'web_*' OR trackId GLOB 'bundled_*'")
    suspend fun purgeDemoHistory()

    @Query("DELETE FROM imported_tracks WHERE trackId GLOB 'web_*' OR trackId GLOB 'bundled_*'")
    suspend fun purgeDemoImports()

    @Query("SELECT trackId FROM favorite_tracks")
    fun observeFavoriteIds(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addFavorite(entity: FavoriteTrackEntity)

    @Query("DELETE FROM favorite_tracks WHERE trackId = :trackId")
    suspend fun removeFavorite(trackId: String)

    @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlist_tracks ORDER BY addedAt ASC")
    fun observeAllPlaylistEntries(): Flow<List<PlaylistTrackEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :name WHERE id = :playlistId")
    suspend fun renamePlaylist(playlistId: Long, name: String)

    @Query("DELETE FROM playlists WHERE id = :id AND NOT EXISTS (SELECT 1 FROM playlist_tracks WHERE playlistId = :id)")
    suspend fun deleteIfEmpty(id: Long)

    @Query("SELECT * FROM playlists WHERE id = :id")
    suspend fun playlistForUndo(id: Long): PlaylistEntity?

    @Query("SELECT * FROM playlist_tracks WHERE playlistId = :id")
    suspend fun entriesForUndo(id: Long): List<PlaylistTrackEntity>

    @Transaction
    suspend fun takePlaylist(id: Long): RemovedList? {
        val snapshot = RemovedList(playlistForUndo(id) ?: return null, entriesForUndo(id))
        deletePlaylist(id)
        return snapshot
    }

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun restoreList(list: PlaylistEntity): Long

    @Transaction
    suspend fun restorePlaylist(snapshot: RemovedList): Boolean {
        if (restoreList(snapshot.list) == -1L) return false
        snapshot.entries.forEach { addTrackToPlaylist(it) }
        return true
    }

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addTrackToPlaylist(entry: PlaylistTrackEntity)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: String)

    @Query("DELETE FROM playlist_tracks WHERE trackId = :trackId")
    suspend fun removeTrackFromAllPlaylists(trackId: String)

    @Query("SELECT * FROM play_history ORDER BY playCount DESC, playedAt DESC LIMIT 20")
    fun observePopularHistory(): Flow<List<PlayHistoryEntity>>

    @Query("SELECT trackId FROM play_history ORDER BY playedAt DESC, trackId")
    fun observeHistoryIds(): Flow<List<String>>
    @Query("SELECT * FROM play_history WHERE trackId GLOB 'yt_*' ORDER BY playedAt DESC, trackId LIMIT 50")
    suspend fun cloudHistory(): List<PlayHistoryEntity>

    @Query("SELECT * FROM play_history ORDER BY playedAt DESC LIMIT 20")
    fun observeRecentHistory(): Flow<List<PlayHistoryEntity>>

    @Query("SELECT * FROM play_history WHERE trackId = :trackId LIMIT 1")
    suspend fun getHistoryEntry(trackId: String): PlayHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHistory(entry: PlayHistoryEntity)

    @Query("UPDATE play_history SET lastPositionMs = :positionMs, playedAt = :playedAt WHERE trackId = :trackId")
    suspend fun updatePlaybackPosition(trackId: String, positionMs: Long, playedAt: Long)

    @Query("DELETE FROM play_history WHERE trackId = :trackId")
    suspend fun deleteHistoryEntry(trackId: String)

    @Query("SELECT * FROM imported_tracks ORDER BY addedAt DESC")
    fun observeImportedTracks(): Flow<List<ImportedTrackEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertImportedTrack(track: ImportedTrackEntity)

    @Query("SELECT trackId FROM imported_tracks WHERE uriString = :uri LIMIT 1")
    suspend fun importedIdForUri(uri: String): String?

    @Transaction
    suspend fun removeImportedCompletely(trackId: String) {
        deleteImportedTrack(trackId)
        removeFavorite(trackId)
        deleteHistoryEntry(trackId)
        removeTrackFromAllPlaylists(trackId)
    }

    @Query("DELETE FROM imported_tracks WHERE trackId = :trackId")
    suspend fun deleteImportedTrack(trackId: String)
}

@Database(
    entities = [
        FavoriteTrackEntity::class,
        PlaylistEntity::class,
        PlaylistTrackEntity::class,
        PlayHistoryEntity::class,
        ImportedTrackEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class MusicDatabase : RoomDatabase() {
    abstract fun musicDao(): MusicDao

    companion object {
        private val instances = mutableMapOf<String, MusicDatabase>()

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE play_history ADD COLUMN lastPositionMs INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE playlists ADD COLUMN syncId TEXT NOT NULL DEFAULT ''")
                val counts = mutableMapOf<String, Int>()
                val updates = mutableListOf<Pair<Long, String>>()
                db.query("""SELECT id, name, EXISTS(SELECT 1 FROM playlist_tracks
                    WHERE playlistId = playlists.id AND trackId GLOB 'yt_*')
                    FROM playlists ORDER BY createdAt DESC, id""").use { rows ->
                    while (rows.moveToNext()) {
                        val name = rows.getString(1)
                        val key = if (rows.getInt(2) == 1) {
                            val n = counts[name] ?: 0
                            counts[name] = n + 1
                            legacyPlaylistId(name, n)
                        } else java.util.UUID.randomUUID().toString()
                        updates.add(rows.getLong(0) to key)
                    }
                }
                for ((id, key) in updates)
                    db.execSQL("UPDATE playlists SET syncId = ? WHERE id = ?", arrayOf<Any>(key, id))
                db.execSQL("CREATE UNIQUE INDEX index_playlists_syncId ON playlists(syncId)")
            }
        }

        fun getInstance(context: Context): MusicDatabase {
            val file = "tometo_music${context.profileSuffix()}.db"
            return synchronized(this) {
                instances.getOrPut(file) {
                    Room.databaseBuilder(context.applicationContext, MusicDatabase::class.java, file)
                        .addMigrations(MIGRATION_1_2, MIGRATION_2_3).build()
                }
            }
        }
    }
}
