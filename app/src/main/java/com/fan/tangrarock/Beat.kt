package com.fan.tangrarock

import android.content.Context
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

/**
 * Measures how loud the app's own music is, as it is decoded, so the logo can pulse with it.
 * No microphone and no permission: it only reads the audio this app plays.
 */
object Beat {
    private const val SLOTS = 256
    private val times = LongArray(SLOTS)
    private val levels = FloatArray(SLOTS)
    private var head = 0
    @Volatile private var avg = 0f

    /** Sound is decoded a little before it is heard; this is roughly how much earlier. */
    private const val LATENCY_NS = 250_000_000L

    @Synchronized private fun push(rms: Float) {
        avg = if (avg == 0f) rms else avg * 0.985f + rms * 0.015f // slow running average (a few seconds)
        times[head] = System.nanoTime(); levels[head] = rms; head = (head + 1) % SLOTS
    }

    /**
     * How the music right now compares with its recent average: about -1 (quiet) to +1 (a loud beat).
     * Returns 0 when nothing has been measured lately.
     */
    @Synchronized fun pulse(): Float {
        val target = System.nanoTime() - LATENCY_NS
        var best = -1; var bestDiff = Long.MAX_VALUE
        for (i in 0 until SLOTS) {
            val d = kotlin.math.abs(times[i] - target)
            if (times[i] != 0L && d < bestDiff) { bestDiff = d; best = i }
        }
        if (best < 0 || bestDiff > 400_000_000L || avg <= 1e-4f) return 0f
        return ((levels[best] - avg) / avg).coerceIn(-1f, 1f)
    }

    @Synchronized fun reset() { times.fill(0L); avg = 0f }

    @UnstableApi
    private val sink = object : TeeAudioProcessor.AudioBufferSink {
        private var encoding = C.ENCODING_PCM_16BIT
        override fun flush(sampleRateHz: Int, channelCount: Int, encoding: Int) { this.encoding = encoding }
        override fun handleBuffer(buffer: ByteBuffer) {
            if (encoding != C.ENCODING_PCM_16BIT) return
            val b = buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)
            val n = b.remaining() / 2
            if (n == 0) return
            var sum = 0.0
            // Every 4th sample is plenty for a loudness reading.
            var i = 0
            var count = 0
            while (i < n) { val s = b.getShort(b.position() + i * 2) / 32768.0; sum += s * s; i += 4; count++ }
            push(sqrt(sum / count).toFloat())
        }
    }

    /** Renderers whose audio passes through the loudness meter on its way to the speaker. */
    @UnstableApi
    fun renderers(ctx: Context) = object : DefaultRenderersFactory(ctx) {
        override fun buildAudioSink(context: Context, enableFloatOutput: Boolean, enableAudioTrackPlaybackParams: Boolean): AudioSink =
            DefaultAudioSink.Builder(context)
                .setAudioProcessors(arrayOf<AudioProcessor>(TeeAudioProcessor(sink)))
                .build()
    }
}
