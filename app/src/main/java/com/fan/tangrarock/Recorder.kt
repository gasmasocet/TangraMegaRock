package com.fan.tangrarock

import android.net.Uri
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min

/**
 * Rolling recording of the live stream: the newest audio is kept in small segment
 * files, and the oldest are deleted once the total passes the limit.
 */
class Ring(private val dir: File) {
    @Volatile var maxBytes: Long = 20L * 1024 * 1024
    private val segSize = 256 * 1024
    private val segs = ArrayDeque<File>()
    private var out: FileOutputStream? = null
    private var curSize = 0
    private var total = 0L
    private var counter = 0
    // Byte rate measured from what has been recorded.
    private var recMs = 0L
    private var recBytes = 0L
    private var sessionStart = 0L
    private var sessionBytes = 0L

    init { clear() }

    @Synchronized fun clear() {
        out?.close(); out = null
        dir.mkdirs()
        dir.listFiles()?.forEach { it.delete() }
        segs.clear(); curSize = 0; total = 0; recMs = 0; recBytes = 0
    }

    @Synchronized fun startSession() { sessionStart = System.currentTimeMillis(); sessionBytes = 0 }

    @Synchronized fun endSession() {
        if (sessionStart > 0) {
            recMs += System.currentTimeMillis() - sessionStart
            recBytes += sessionBytes
        }
        sessionStart = 0; sessionBytes = 0
        out?.close(); out = null; curSize = 0
    }

    @Synchronized fun write(b: ByteArray, off: Int, len: Int) {
        if (len <= 0) return
        if (out == null || curSize >= segSize) {
            out?.close()
            val f = File(dir, "seg_${counter++}.bin")
            segs.addLast(f); out = FileOutputStream(f); curSize = 0
        }
        out!!.write(b, off, len)
        curSize += len; total += len; sessionBytes += len
        while (total > maxBytes && segs.size > 1) {
            val f = segs.removeFirst(); total -= f.length(); f.delete()
        }
    }

    /** Bytes per second of the stream (defaults to 128 kbps until measured). */
    @Synchronized fun bytesPerSec(): Double {
        val ms = recMs + if (sessionStart > 0) System.currentTimeMillis() - sessionStart else 0
        val bytes = recBytes + sessionBytes
        // Ignore the first seconds: servers send a burst at connect.
        return if (ms < 20000 || bytes <= 0) 16000.0 else bytes * 1000.0 / ms
    }

    @Synchronized fun secondsAvailable(): Int = (total / bytesPerSec()).toInt()

    /**
     * Copies audio to [dest], starting [fromBackSec] seconds before the newest audio,
     * for [lenSec] seconds (or up to the newest audio when null).
     */
    @Synchronized fun export(fromBackSec: Int, lenSec: Int?, dest: File): Boolean {
        out?.flush()
        val bps = bytesPerSec()
        val startByte = max(0L, total - (fromBackSec * bps).toLong())
        val endByte = if (lenSec == null) total else min(total, startByte + (lenSec * bps).toLong())
        if (endByte - startByte < bps * 3) return false
        dest.parentFile?.mkdirs()
        FileOutputStream(dest).use { o ->
            var pos = 0L
            val buf = ByteArray(64 * 1024)
            for (f in segs) {
                val len = f.length()
                val segStart = pos; val segEnd = pos + len
                pos = segEnd
                if (segEnd <= startByte || segStart >= endByte) continue
                f.inputStream().use { i ->
                    var skip = max(0L, startByte - segStart)
                    while (skip > 0) { val s = i.skip(skip); if (s <= 0) break; skip -= s }
                    var left = min(segEnd, endByte) - max(segStart, startByte)
                    while (left > 0) {
                        val n = i.read(buf, 0, min(buf.size.toLong(), left).toInt())
                        if (n <= 0) break
                        o.write(buf, 0, n); left -= n
                    }
                }
            }
        }
        return true
    }
}

/**
 * Passes the live stream through to the player unchanged and copies the audio
 * (without the in-stream song-title blocks) into the [Ring].
 */
@UnstableApi
class RecordingDataSource(private val up: DataSource, private val ring: Ring) : DataSource {
    private var rec = false
    private var metaint = 0
    private var audioLeft = 0
    private var metaLeft = 0
    private var state = 0 // 0 audio, 1 length byte, 2 metadata

    override fun addTransferListener(transferListener: TransferListener) = up.addTransferListener(transferListener)

    override fun open(dataSpec: DataSpec): Long {
        val n = up.open(dataSpec)
        val u = dataSpec.uri
        rec = Hub.recordingWanted && u.host?.contains("radiotangra") == true &&
            streamById(Hub.prefs.quality).canRecord
        metaint = 0
        for ((k, v) in up.responseHeaders) {
            @Suppress("SENSELESS_COMPARISON")
            if (k != null && k.equals("icy-metaint", true)) metaint = v.firstOrNull()?.trim()?.toIntOrNull() ?: 0
        }
        state = 0; audioLeft = metaint; metaLeft = 0
        if (rec) ring.startSession()
        return n
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        val r = up.read(buffer, offset, length)
        if (r > 0 && rec) copy(buffer, offset, r)
        return r
    }

    private fun copy(b: ByteArray, off: Int, n: Int) {
        if (metaint <= 0) { ring.write(b, off, n); return }
        var i = off
        val end = off + n
        while (i < end) {
            when (state) {
                0 -> {
                    val k = min(audioLeft, end - i)
                    ring.write(b, i, k); i += k; audioLeft -= k
                    if (audioLeft == 0) state = 1
                }
                1 -> {
                    metaLeft = (b[i].toInt() and 0xff) * 16; i++
                    if (metaLeft == 0) { state = 0; audioLeft = metaint } else state = 2
                }
                else -> {
                    val k = min(metaLeft, end - i)
                    i += k; metaLeft -= k
                    if (metaLeft == 0) { state = 0; audioLeft = metaint }
                }
            }
        }
    }

    override fun getUri(): Uri? = up.uri
    override fun getResponseHeaders(): Map<String, List<String>> = up.responseHeaders

    override fun close() {
        try { up.close() } finally { if (rec) ring.endSession(); rec = false }
    }
}
