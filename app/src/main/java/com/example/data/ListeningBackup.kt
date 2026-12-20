package com.example.data

import android.content.ContentResolver
import android.net.Uri
import androidx.room.withTransaction
import java.security.MessageDigest
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

/** Explicit, local library transfer. Never serialize tracks, filesystem paths, credentials or audio. */
internal object ListeningBackup {
    private const val LIMIT = 2_000_000

    fun key(song:Track):String? = when(song.sourceType) {
        AudioSourceType.IMPORTED_DOCUMENT -> null
        AudioSourceType.DEVICE_MEDIA_STORE -> {
            val (title, artist) = song.originalTags ?: (song.title to song.artist)
            val text=listOf(title,artist,song.durationMs.toString()).joinToString("\u0000")
            "device-"+MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }
        }
        else -> song.id
    }

    suspend fun save(db:MusicDatabase, resolver:ContentResolver, uri:Uri, tracks:List<Track>,
                     playlists:List<PlaylistWithTracks>, privateMode:Boolean) {
        val keys=tracks.associate { it.id to key(it) }
        val doc = JSONObject().put("format","tometo-library-v1")
            .put("likes",JSONArray(tracks.filter { it.isFavorite }.mapNotNull { keys[it.id] }))
        val groups=JSONArray()
        playlists.forEach { list ->
            groups.put(JSONObject().put("title",list.name.take(120))
                .put("songs",JSONArray(list.tracks.mapNotNull { keys[it.id] })))
        }
        doc.put("lists",groups)
        val plays=JSONArray()
        if(!privateMode) db.musicDao().observeRecentHistory().first().forEach { entry ->
            keys[entry.trackId]?.let { id ->
                plays.put(JSONObject().put("id",id).put("count",entry.playCount).put("last",entry.playedAt))
            }
        }
        val bytes=doc.put("recent",plays).toString().toByteArray()
        require(bytes.size<=LIMIT)
        requireNotNull(resolver.openOutputStream(uri,"wt")).use { it.write(bytes) }
    }

    suspend fun load(db:MusicDatabase,resolver:ContentResolver,uri:Uri,tracks:List<Track>,privateMode:Boolean) {
        val doc = requireNotNull(resolver.openInputStream(uri)).bufferedReader().use { stream ->
            val buf=CharArray(4096)
            val text=StringBuilder()
            while(true) {
                val n=stream.read(buf)
                if(n<0) break
                require(text.length+n<=LIMIT)
                text.append(buf,0,n)
            }
            JSONObject(text.toString())
        }
        require(doc.getString("format")=="tometo-library-v1")
        val available=tracks.mapNotNull { t -> key(t)?.let { it to t.id } }.toMap()
        val dao=db.musicDao()
        fun ids(a:JSONArray):List<String> {
            require(a.length()<=10000)
            return (0 until a.length()).mapNotNull { available[a.getString(it)] }.distinct()
        }
        db.withTransaction {
            for(id in ids(doc.getJSONArray("likes"))) dao.addFavorite(FavoriteTrackEntity(id))
            val lists=doc.getJSONArray("lists")
            require(lists.length()<=500)
            val names=dao.observePlaylists().first().map { it.name }.toMutableSet()
            for(i in 0 until lists.length()) {
                val list=lists.getJSONObject(i)
                val title=list.getString("title").trim().take(120)
                if(title.isBlank() || !names.add(title)) continue
                val songs=ids(list.getJSONArray("songs"))
                if (songs.isEmpty() && list.getJSONArray("songs").length()>0) continue
                val group=dao.insertPlaylist(PlaylistEntity(name=title))
                val time=System.currentTimeMillis()
                songs.forEachIndexed { n,song ->
                    dao.addTrackToPlaylist(PlaylistTrackEntity(group,song,n,time+n))
                }
            }
            if(!privateMode) {
                val recents=doc.getJSONArray("recent")
                for(i in 0 until minOf(20,recents.length())) {
                    val item=recents.getJSONObject(i)
                    val id=available[item.getString("id")] ?: continue
                    if(dao.getHistoryEntry(id)==null) dao.upsertHistory(PlayHistoryEntity(id,
                        item.getLong("last").coerceIn(0,System.currentTimeMillis()), item.getInt("count").coerceIn(1,1_000_000)))
                }
            }
        }
    }
}
