package com.example.data

import androidx.core.net.toUri

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.room.withTransaction
import com.example.sources.YouTubeAudio
import com.example.sources.youtubeProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext

internal fun documentTrackId(uri: String): String =
    "saf_" + java.security.MessageDigest.getInstance("SHA-256")
        .digest(uri.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it.toInt() and 255) }

class MusicRepository(
    private val context: Context,
    private val dao: MusicDao
) {
    private val deviceTracksFlow = MutableStateFlow<List<Track>>(emptyList())

    val allTracks: Flow<List<Track>> = combine(
        deviceTracksFlow,
        dao.observeImportedTracks(),
        dao.observeFavoriteIds()
    ) { deviceTracks, importedEntities, favoriteIds ->
        val favoriteSet = favoriteIds.toSet()
        val importedTracks = importedEntities.mapNotNull { entity ->
            if (entity.trackId.startsWith("yt_")) {
                if (youtubeProvider == null) return@mapNotNull null
                val id = YouTubeAudio.idForMedia(entity.uriString) ?: return@mapNotNull null
                if (entity.trackId != "yt_$id") return@mapNotNull null
                return@mapNotNull YouTubeAudio.track(id, entity.title, entity.artist, entity.durationMs)
            }
            val labels = if (knownTag(entity.artist)) entity.title to entity.artist
                else songLabels(entity.title,entity.artist,entity.title,true)
            Track(
                id = entity.trackId,
                title = labels.first,
                artist = labels.second,
                album = entity.album,
                genre = "Imported",
                durationMs = entity.durationMs,
                uriString = entity.uriString,
                sourceType = AudioSourceType.IMPORTED_DOCUMENT
            )
        }
        (importedTracks + deviceTracks)
            .distinctBy { it.id }
            .map { track -> track.copy(isFavorite = track.id in favoriteSet) }
    }

    val playlists: Flow<List<PlaylistWithTracks>> = combine(
        dao.observePlaylists(),
        dao.observeAllPlaylistEntries(),
        allTracks
    ) { playlistEntities, entries, tracks ->
        val trackMap = tracks.associateBy { it.id }
        val entriesByPlaylist = entries.groupBy { it.playlistId }
        playlistEntities.map { playlist ->
            val playlistTracks = entriesByPlaylist[playlist.id]
                .orEmpty()
                .mapNotNull { entry -> trackMap[entry.trackId] }
            PlaylistWithTracks(
                id = playlist.id,
                name = playlist.name,
                createdAt = playlist.createdAt,
                tracks = playlistTracks
            )
        }
    }

    val popularTracks = combine(dao.observePopularHistory(), allTracks) { history, tracks ->
        val catalog = tracks.associateBy { it.id }
        history.mapNotNull { catalog[it.trackId] }
    }

    val recentTracks: Flow<List<Track>> = combine(
        dao.observeRecentHistory(),
        allTracks
    ) { history, tracks ->
        val trackMap = tracks.associateBy { it.id }
        history.mapNotNull { entry ->
            trackMap[entry.trackId]?.copy(lastPositionMs = entry.lastPositionMs)
        }
    }

    // Old releases used web_ and bundled_ only for the discontinued demo catalog.
    suspend fun removeLegacyCatalog(db: MusicDatabase) = db.withTransaction {
        dao.purgeDemoLikes()
        dao.purgeDemoEntries()
        dao.purgeDemoHistory()
        dao.purgeDemoImports()
    }

    fun clearDeviceTracks() { deviceTracksFlow.value = emptyList() }

    suspend fun scanDeviceAudio(): Int = withContext(Dispatchers.IO) {
        val scanned = mutableListOf<Track>()
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val folderColumn = if (Build.VERSION.SDK_INT >= 29) MediaStore.MediaColumns.RELATIVE_PATH
            else MediaStore.MediaColumns.DATA
        val projection = arrayOf(
            MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM, MediaStore.Audio.Media.ALBUM_ID, MediaStore.Audio.Media.DURATION,
            MediaStore.MediaColumns.DISPLAY_NAME, folderColumn
        )
        val exclusions = mutableListOf(
            MediaStore.Audio.Media.IS_ALARM, MediaStore.Audio.Media.IS_RINGTONE,
            MediaStore.Audio.Media.IS_NOTIFICATION, MediaStore.Audio.Media.IS_PODCAST
        )
        if (Build.VERSION.SDK_INT >= 29) exclusions.add(MediaStore.Audio.Media.IS_AUDIOBOOK)
        if (Build.VERSION.SDK_INT >= 31) exclusions.add(MediaStore.Audio.Media.IS_RECORDING)
        val selection = (listOf("${MediaStore.Audio.Media.IS_MUSIC} != 0") +
            exclusions.map { "($it = 0 OR $it IS NULL)" }).joinToString(" AND ")
        val sortOrder = "${MediaStore.Audio.Media.TITLE} ASC"

        runCatching {
            context.contentResolver.query(
                collection,
                projection,
                selection,
                null,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)

                val pathCol = cursor.getColumnIndexOrThrow(folderColumn)
                val fileCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                while (cursor.moveToNext()) {
                    ensureActive()
                    val mediaId = cursor.getLong(idCol)
                    val durationMs = cursor.getLong(durationCol)
                    val path = cursor.getString(pathCol).orEmpty()
                    val file = cursor.getString(fileCol).orEmpty()
                    val title = cursor.getString(titleCol).orEmpty()
                    val artist = cursor.getString(artistCol).orEmpty()
                    if (!DeviceSongPolicy.include(
                        if (Build.VERSION.SDK_INT >= 29) path else path.substringBeforeLast('/', ""),
                        file, title, artist, durationMs
                    )) continue

                    val contentUri = ContentUris.withAppendedId(collection, mediaId)
                    val albumId = cursor.getLong(albumIdCol)
                    val (songTitle, songArtist) = songLabels(title, artist, file)
                    val oldTitle = title.ifBlank { "Untitled Track" }
                    val oldArtist = if (artist.isBlank() || artist == "<unknown>") "Unknown Artist" else artist
                    val rawAlbum = cursor.getString(albumCol).orEmpty().trim().takeIf(::knownTag)
                    val artworkUri = if (rawAlbum != null && albumId > 0)
                        ContentUris.withAppendedId(("content://media/external/audio/albumart").toUri(),albumId)
                        else null

                    scanned.add(
                        Track(
                            id = "ms_$mediaId",
                            title = songTitle,
                            artist = songArtist,
                            originalTags = if (oldTitle != songTitle || oldArtist != songArtist)
                                oldTitle to oldArtist else null,
                            album = rawAlbum ?: "Device Library",
                            genre = "Local",
                            durationMs = durationMs,
                            uriString = contentUri.toString(),
                            artworkUriString = artworkUri?.toString(),
                            sourceType = AudioSourceType.DEVICE_MEDIA_STORE
                        )
                    )
                }
            } ?: error("Device music unavailable")
        }.onFailure {
            ensureActive()
            deviceTracksFlow.value = emptyList()
            return@withContext -1
        }
        ensureActive()
        deviceTracksFlow.value = scanned
        scanned.size
    }

    suspend fun importAudioDocuments(uris: List<Uri>): Int = withContext(Dispatchers.IO) {
        var addedCount = 0
        uris.forEach { uri ->
            ensureActive()
            if (uri.scheme != "content") return@forEach
            val metadata = extractDocumentMetadata(uri)
            if (metadata.durationMs <= 0L) return@forEach
            val resolver = context.contentResolver
            val existingGrant = resolver.persistedUriPermissions.any { it.uri == uri && it.isReadPermission }
            if (!existingGrant && runCatching {
                    resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }.isFailure) return@forEach
            ensureActive()
            val uriString = uri.toString()
            val trackId = dao.importedIdForUri(uriString) ?: documentTrackId(uriString)
            dao.insertImportedTrack(
                ImportedTrackEntity(
                    trackId = trackId,
                    title = metadata.title,
                    artist = metadata.artist,
                    album = metadata.album,
                    durationMs = metadata.durationMs,
                    uriString = uri.toString()
                )
            )
            addedCount++
        }
        addedCount
    }

    suspend fun removeImportedTrack(track: Track) = withContext(Dispatchers.IO) {
        if (track.sourceType != AudioSourceType.IMPORTED_DOCUMENT) return@withContext
        dao.removeImportedCompletely(track.id)
        runCatching {
            context.contentResolver.releasePersistableUriPermission(
                (track.uriString).toUri(),
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
    }

    private data class DocumentAudioMetadata(
        val title: String,
        val artist: String,
        val album: String,
        val durationMs: Long
    )

    private fun extractDocumentMetadata(uri: Uri): DocumentAudioMetadata {
        var displayName = "Imported Audio"
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (nameIdx >= 0) {
                            displayName = cursor.getString(nameIdx)
                                ?.substringBeforeLast('.')
                                ?.ifBlank { "Imported Audio" }
                                ?: "Imported Audio"
                        }
                    }
                }
        }

        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.takeIf { it.isNotBlank() } ?: displayName
            val artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.takeIf { it.isNotBlank() } ?: "Local File"
            val album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                ?.takeIf { it.isNotBlank() } ?: "Imported"
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            val hasAudio = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO)
            val labels = songLabels(title,artist,displayName,true)
            DocumentAudioMetadata(labels.first, labels.second, album, if (hasAudio == "yes") durationMs else 0L)
        } catch (_: Exception) {
            DocumentAudioMetadata(displayName, "Local File", "Imported", 0L)
        } finally {
            runCatching { retriever.release() }
        }
    }

    suspend fun toggleFavorite(trackId: String, currentlyFavorite: Boolean) {
        if (currentlyFavorite) {
            dao.removeFavorite(trackId)
        } else {
            dao.addFavorite(FavoriteTrackEntity(trackId = trackId))
        }
    }

    suspend fun rememberYouTube(track: Track) {
        val id = YouTubeAudio.idForMedia(track.uriString) ?: return
        if (track.id != "yt_$id") return
        dao.insertImportedTrack(ImportedTrackEntity(
            track.id, track.title, track.artist, track.album, track.durationMs, track.uriString
        ))
    }

    suspend fun recordPlay(trackId: String) {
        val existing = dao.getHistoryEntry(trackId)
        dao.upsertHistory(
            PlayHistoryEntity(
                trackId = trackId,
                playedAt = System.currentTimeMillis(),
                playCount = (existing?.playCount ?: 0) + 1,
                lastPositionMs = existing?.lastPositionMs ?: 0L
            )
        )
    }

    suspend fun savePlaybackPosition(trackId: String, positionMs: Long, durationMs: Long) {
        val safePosition = when {
            positionMs < 1_000L -> 0L
            durationMs > 5_000L && positionMs >= durationMs - 3_000L -> 0L
            else -> positionMs
        }
        val now = System.currentTimeMillis()
        dao.updatePlaybackPosition(trackId, safePosition, now)
    }

    suspend fun createPlaylist(name: String): Long {
        val cleanName = name.trim().ifBlank { "Untitled Mix" }
        return dao.insertPlaylist(PlaylistEntity(name = cleanName))
    }

    suspend fun renamePlaylist(playlistId: Long, newName: String) {
        val cleanName = newName.trim()
        if (cleanName.isNotEmpty()) {
            dao.renamePlaylist(playlistId, cleanName)
        }
    }

    suspend fun deletePlaylist(playlistId: Long) = dao.takePlaylist(playlistId)
    suspend fun undoDelete(snapshot: RemovedList) = dao.restorePlaylist(snapshot)

    suspend fun addTrackToPlaylist(playlistId: Long, trackId: String) {
        dao.addTrackToPlaylist(PlaylistTrackEntity(playlistId = playlistId, trackId = trackId))
    }

    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: String) {
        dao.removeTrackFromPlaylist(playlistId = playlistId, trackId = trackId)
    }
}
