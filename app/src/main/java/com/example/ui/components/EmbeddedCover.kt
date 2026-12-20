package com.example.ui.components

import androidx.core.net.toUri

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Read tags only for visible songs. Bound decoding and cache missing covers too. */
internal object EmbeddedCover {
    private class Entry(val image: Bitmap?)
    private val cache = object : LruCache<String,Entry>(8192) {
        override fun sizeOf(key: String, value: Entry) =
            value.image?.let { 1 + it.allocationByteCount/1024 } ?: 16
    }
    private val workers = Dispatchers.IO.limitedParallelism(2)

    suspend fun read(context: Context, uri: String): Bitmap? = withContext(workers) {
        if (!uri.startsWith("content://")) return@withContext null
        cache.get(uri)?.let { return@withContext it.image }
        try {
            val reader = MediaMetadataRetriever()
            val bytes = try {
                reader.setDataSource(context, (uri).toUri())
                reader.embeddedPicture
            } finally { reader.release() }
            val image = bytes?.takeIf { it.size <= 8*1024*1024 }?.let { data ->
                val options = BitmapFactory.Options().apply { inJustDecodeBounds=true }
                BitmapFactory.decodeByteArray(data,0,data.size,options)
                if (options.outWidth<=0 || options.outHeight<=0) return@let null
                options.inJustDecodeBounds=false
                options.inSampleSize=1
                while (maxOf(options.outWidth,options.outHeight)/options.inSampleSize > 768)
                    options.inSampleSize *= 2
                BitmapFactory.decodeByteArray(data,0,data.size,options)
            }
            cache.put(uri,Entry(image))
            image
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
          catch (_: RuntimeException) { null }
          catch (_: java.io.IOException) { null }
    }
}
