package com.example.player

import android.content.Context
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import java.nio.ByteBuffer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.math.sqrt

// Only a scalar leaves the renderer. No recording, buffering or extra audio session.
internal val musicLevel = MutableStateFlow(0f)

internal fun pcmLevel(bytes: ByteBuffer): Float {
    val start = bytes.position()
    val end = bytes.limit() - 1
    val stride = ((end - start) / 128).coerceAtLeast(1) * 2
    var sum = 0f
    var count = 0
    var i = start
    while (i < end) {
        val sample = ((bytes.get(i).toInt() and 255) or (bytes.get(i + 1).toInt() shl 8)) / 32768f
        sum += sample * sample
        count++
        i += stride
    }
    return sqrt(sum / count.coerceAtLeast(1)).coerceIn(0f, 1f)
}

@androidx.annotation.OptIn(UnstableApi::class)
internal class MeteredRenderers(context: Context) : DefaultRenderersFactory(context) {
    override fun buildAudioSink(context: Context, floating: Boolean, speed: Boolean): AudioSink? {
        val sink = super.buildAudioSink(context, floating, speed) ?: return null
        return object : ForwardingAudioSink(sink) {
            private var pcm = false
            private var nextRead = 0L

            override fun configure(format: Format, size: Int, channels: IntArray?) {
                super.configure(format, size, channels)
                pcm = format.pcmEncoding == C.ENCODING_PCM_16BIT
                musicLevel.value = 0f
            }

            override fun handleBuffer(buffer: ByteBuffer, timeUs: Long, units: Int): Boolean {
                if (pcm && musicLevel.subscriptionCount.value > 0 && buffer.remaining() >= 2) {
                    val now = android.os.SystemClock.elapsedRealtime()
                    if (now >= nextRead) {
                        musicLevel.value = pcmLevel(buffer)
                        nextRead = now + 45
                    }
                }
                return super.handleBuffer(buffer, timeUs, units)
            }
        }
    }
}
