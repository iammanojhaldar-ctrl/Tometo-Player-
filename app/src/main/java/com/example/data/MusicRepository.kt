package com.example.data

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.example.R
import com.example.sources.OpenCatalog
import com.example.sources.YouTubeAudio
import com.example.sources.youtubeProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext

class MusicRepository(
    private val context: Context,
    private val dao: MusicDao
) {
    private val deviceTracksFlow = MutableStateFlow<List<Track>>(emptyList())

    private val bundledTracks: List<Track> = listOf(
        Track(
            id = "bundled_afterglow",
            title = "Afterglow",
            artist = "Aren Vale",
            album = "Tidal Glass",
            genre = "Ambient Pop",
            durationMs = 36_000L,
            uriString = rawResourceUri(R.raw.track_midnight_tomato),
            fallbackCoverRes = R.drawable.img_cover_afterglow,
            sourceType = AudioSourceType.BUNDLED,
            waveform = listOf(18,24,40,27,24,51,14,14,11,97,35,43,54,78,100,31,45,51,63,84,63,9,34,53,32,44,49,68,91,80,34,54,48,63,75,10,18,33,75,38,51,68,98,100,44,62,34,23,39,18,14,29,35,19,46,52,73,93,36,35,61,61,71,78,11,27,38,30,44,52,68,77,91,39,55,57,71,73,9,16,34,91,18,21,41,54,66,23,14,9,6,6)
        ),
        Track(
            id = "bundled_slow_burn",
            title = "Slow Burn",
            artist = "Mira Sol",
            album = "Late Frequencies",
            genre = "Neo-Soul",
            durationMs = 38_000L,
            uriString = rawResourceUri(R.raw.track_velvet_groove),
            fallbackCoverRes = R.drawable.img_cover_slow_burn,
            sourceType = AudioSourceType.BUNDLED,
            waveform = listOf(13,46,24,32,21,26,41,29,50,86,59,51,45,56,98,54,52,86,100,59,55,57,54,93,46,55,87,100,56,51,49,55,91,40,55,84,100,52,53,52,52,87,39,57,87,72,44,23,32,21,27,43,34,54,71,41,48,47,50,80,45,55,88,79,51,49,58,55,75,40,57,85,77,51,49,49,51,70,46,53,84,70,41,21,31,21,26,7,16,23,6,6)
        ),
        Track(
            id = "bundled_altitude",
            title = "Altitude",
            artist = "Northline",
            album = "Obsidian Skyline",
            genre = "Synthwave",
            durationMs = 34_000L,
            uriString = rawResourceUri(R.raw.track_crimson_horizon),
            fallbackCoverRes = R.drawable.img_cover_altitude,
            sourceType = AudioSourceType.BUNDLED,
            waveform = listOf(20,24,11,33,19,32,19,12,25,10,40,17,81,48,10,61,36,90,38,42,50,13,59,35,100,44,22,60,27,67,35,100,48,17,76,31,74,47,12,56,13,67,35,88,45,13,30,18,43,27,27,27,13,31,18,56,22,18,68,23,74,45,100,48,16,64,38,74,46,30,57,24,79,42,85,43,18,88,30,55,21,32,33,12,33,17,37,11,16,15,6,6)
        ),
        Track(
            id = "bundled_drift",
            title = "Drift",
            artist = "Eli Arden",
            album = "Morning Tide",
            genre = "Chillstep",
            durationMs = 40_000L,
            uriString = rawResourceUri(R.raw.track_ivory_rain),
            fallbackCoverRes = R.drawable.img_cover_drift,
            sourceType = AudioSourceType.BUNDLED,
            waveform = listOf(18,23,11,30,20,11,57,20,10,60,15,12,98,42,21,67,44,22,85,40,24,100,36,22,91,42,22,62,49,22,82,40,21,100,44,23,88,43,20,49,46,20,73,36,24,39,27,14,40,26,12,38,32,10,44,26,14,99,49,27,74,46,23,58,48,20,69,51,27,91,50,28,72,40,24,63,46,19,58,35,15,35,15,10,43,24,6,18,6,6,6,6)
        ),
        Track(
            id = "bundled_bloom",
            title = "Bloom",
            artist = "Luna Grey",
            album = "Mint Horizon",
            genre = "Electronic",
            durationMs = 32_000L,
            uriString = rawResourceUri(R.raw.track_neon_pulse),
            fallbackCoverRes = R.drawable.img_cover_bloom,
            sourceType = AudioSourceType.BUNDLED,
            waveform = listOf(20,46,35,26,37,17,27,9,64,19,72,38,52,35,63,63,72,46,61,85,37,48,51,94,26,59,34,100,39,70,26,100,33,79,56,69,24,75,55,51,28,59,69,52,49,60,34,33,29,47,29,9,25,36,96,28,67,30,77,45,74,26,85,36,88,77,59,28,78,71,40,33,65,88,48,59,51,100,41,70,60,100,18,60,23,15,7,46,7,10,6,6)
        )
    )

    private fun rawResourceUri(resId: Int): String =
        "android.resource://${context.packageName}/$resId"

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
            Track(
                id = entity.trackId,
                title = entity.title,
                artist = entity.artist,
                album = entity.album,
                genre = "Imported",
                durationMs = entity.durationMs,
                uriString = entity.uriString,
                fallbackCoverRes = R.drawable.img_cover_slow_burn,
                sourceType = AudioSourceType.IMPORTED_DOCUMENT
            )
        }
        (bundledTracks + importedTracks + deviceTracks + OpenCatalog.tracks)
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
        history.mapNotNull { entry -> trackMap[entry.trackId] }
    }

    suspend fun ensureDefaultFavoriteSeeded() {
        dao.addFavorite(FavoriteTrackEntity(trackId = "bundled_afterglow"))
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
                    if (!DeviceSongPolicy.include(
                        if (Build.VERSION.SDK_INT >= 29) path else path.substringBeforeLast('/', ""),
                        cursor.getString(fileCol).orEmpty(), cursor.getString(titleCol).orEmpty(),
                        cursor.getString(artistCol).orEmpty(), durationMs
                    )) continue

                    val contentUri = ContentUris.withAppendedId(collection, mediaId)
                    val albumId = cursor.getLong(albumIdCol)
                    val artworkUri = ContentUris.withAppendedId(
                        Uri.parse("content://media/external/audio/albumart"),
                        albumId
                    )
                    val rawTitle = cursor.getString(titleCol).orEmpty().ifBlank { "Untitled Track" }
                    val rawArtist = cursor.getString(artistCol).orEmpty()
                        .let { if (it == "<unknown>" || it.isBlank()) "Unknown Artist" else it }
                    val rawAlbum = cursor.getString(albumCol).orEmpty().ifBlank { "Device Library" }

                    scanned.add(
                        Track(
                            id = "ms_$mediaId",
                            title = rawTitle,
                            artist = rawArtist,
                            album = rawAlbum,
                            genre = "Local",
                            durationMs = durationMs,
                            uriString = contentUri.toString(),
                            artworkUriString = artworkUri.toString(),
                            fallbackCoverRes = R.drawable.img_cover_afterglow,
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
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val metadata = extractDocumentMetadata(uri)
            dao.insertImportedTrack(
                ImportedTrackEntity(
                    trackId = "saf_${uri.toString().hashCode()}",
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
            DocumentAudioMetadata(title, artist, album, durationMs)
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
                playCount = (existing?.playCount ?: 0) + 1
            )
        )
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

    suspend fun deletePlaylist(playlistId: Long) {
        dao.deletePlaylist(playlistId)
    }

    suspend fun addTrackToPlaylist(playlistId: Long, trackId: String) {
        dao.addTrackToPlaylist(PlaylistTrackEntity(playlistId = playlistId, trackId = trackId))
    }

    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: String) {
        dao.removeTrackFromPlaylist(playlistId = playlistId, trackId = trackId)
    }
}
