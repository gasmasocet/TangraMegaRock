package com.fan.tangrarock

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.File
import java.time.ZonedDateTime

enum class Mode { LIVE, REWIND, PODCAST, CLIP }
enum class Why { NONE, USER, CALL, HEADPHONES }

data class UiState(
    val mode: Mode = Mode.LIVE,
    val playing: Boolean = false,
    val buffering: Boolean = false,
    val reconnecting: Boolean = false,
    val pausedWhy: Why = Why.NONE,
    val behindSec: Int = 0,
    val availableSec: Int = 0,
    val podcastUrl: String? = null,
    val podcastPage: String? = null,
    val title: String = "",
    val sub: String = "",
    val posMs: Long = 0,
    val durMs: Long = 0,
    val toast: String? = null,
    val historyRev: Int = 0,
)

/** Shared state between the playback service and the screens (same process). */
object Hub {
    lateinit var app: Context
    lateinit var prefs: Prefs
    lateinit var ring: Ring
    lateinit var history: History
    var player: ExoPlayer? = null
    val state = MutableStateFlow(UiState())
    private val main = Handler(Looper.getMainLooper())

    /** True while the user wants sound; false after pause, a call or headphones. */
    var wantPlay = false
    @Volatile var recordingWanted = true
    private var rewindStartBack = 0
    private var lastIcy: String? = null
    private var retryDelay = 3000L

    fun init(ctx: Context) {
        if (::app.isInitialized) return
        app = ctx.applicationContext
        prefs = Prefs(app)
        ring = Ring(File(app.cacheDir, "ring")).also { it.maxBytes = mbFor(prefs.rewindMin) * 1024L * 1024L }
        history = History(File(app.filesDir, "history.json"))
        loadScheduleCache(app, prefs.lang)
        refreshSchedule()
    }

    /** Fetches the schedule from the website in the current language, at most every 3 hours unless forced. */
    fun refreshSchedule(force: Boolean = false) {
        val lang = prefs.lang
        val fresh = Sched.loadedLang == lang && !Sched.offline && Sched.airings.isNotEmpty() &&
            System.currentTimeMillis() - Sched.loadedAt < 3 * 3600_000L
        if (!force && fresh) return
        if (Sched.loadedLang != lang) { Sched.airings = emptyList(); Sched.version.value += 1; loadScheduleCache(app, lang) }
        Thread { loadSchedule(app, lang) }.start()
    }

    fun mbFor(min: Int): Int {
        val bps = if (::ring.isInitialized) ring.bytesPerSec() else 16000.0
        return ((bps * 60 * min) / (1024 * 1024)).toInt().coerceAtLeast(1)
    }

    /** Told when live / rewind / podcast / clip changes, to switch the lock-screen buttons. */
    var onModeChanged: ((Mode) -> Unit)? = null

    fun update(f: (UiState) -> UiState) {
        val before = state.value.mode
        state.value = f(state.value)
        if (state.value.mode != before) onModeChanged?.invoke(state.value.mode)
    }
    fun toast(msg: String) { update { it.copy(toast = msg) }; main.postDelayed({ update { it.copy(toast = null) } }, 3500) }
    private fun s(k: String) = T.s(prefs.lang, k)

    private val logo: Uri get() = Uri.parse("android.resource://${app.packageName}/${R.drawable.artwork}")

    // ---------- Live ----------
    fun playLive() {
        val p = player ?: return
        main.removeCallbacksAndMessages(RETRY)
        val (now, _) = nowAndNext()
        val st = streamById(prefs.quality)
        recordingWanted = st.canRecord
        val item = MediaItem.Builder()
            .setUri(st.url)
            .setMediaId("live")
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(now?.slot?.show ?: "Tangra Mega Rock")
                    .setArtist(now?.slot?.host ?: s("fromSofia"))
                    .setAlbumTitle("Tangra Mega Rock").setArtworkUri(logo)
                    .setIsPlayable(true)
                    .build()
            ).build()
        p.setMediaItem(item)
        p.prepare()
        wantPlay = true
        p.play()
        update { it.copy(mode = Mode.LIVE, behindSec = 0, pausedWhy = Why.NONE, title = now?.slot?.show ?: "", sub = now?.slot?.host ?: "") }
    }

    fun retryLive() {
        if (!wantPlay || state.value.mode != Mode.LIVE) return
        update { it.copy(reconnecting = true) }
        main.postAtTime({ if (wantPlay && state.value.mode == Mode.LIVE) playLive() }, RETRY,
            android.os.SystemClock.uptimeMillis() + retryDelay)
        retryDelay = (retryDelay * 2).coerceAtMost(30000)
    }

    fun connected() { retryDelay = 3000; update { it.copy(reconnecting = false) } }

    fun setQuality(id: String) {
        if (id == prefs.quality) return
        prefs.quality = id
        ring.clear()
        if (state.value.mode == Mode.LIVE && wantPlay) playLive()
    }

    fun setRewindMin(min: Int) {
        prefs.rewindMin = min
        ring.maxBytes = mbFor(min) * 1024L * 1024L
    }

    // ---------- Rewind ----------
    fun rewindTo(backSec: Int) {
        val p = player ?: return
        if (backSec < 5) { backToLive(); return }
        val f = File(app.cacheDir, "rewind.bin")
        if (!ring.export(backSec, null, f)) return
        rewindStartBack = backSec
        recordingWanted = false
        p.setMediaItem(MediaItem.Builder().setUri(Uri.fromFile(f)).setMediaId("rewind")
            .setMediaMetadata(MediaMetadata.Builder().setTitle(state.value.title).setArtist(s("rewind")).setAlbumTitle("Tangra Mega Rock").setArtworkUri(logo).build()).build())
        p.prepare(); wantPlay = true; p.play()
        update { it.copy(mode = Mode.REWIND, behindSec = backSec) }
    }

    fun backToLive() { playLive() }

    /** How far behind live the listener is right now. */
    private fun currentBack(): Int {
        val p = player ?: return 0
        return if (state.value.mode == Mode.REWIND) (rewindStartBack - (p.currentPosition / 1000).toInt()).coerceAtLeast(0) else 0
    }

    // ---------- Remember this song ----------
    fun remember() {
        val mode = state.value.mode
        if (mode != Mode.LIVE && mode != Mode.REWIND) return
        if (!streamById(prefs.quality).canRecord) { toast(s("noRewind")); return }
        val clipSec = prefs.clipMin * 60
        val back = currentBack()
        val t = System.currentTimeMillis()
        val f = File(app.filesDir, "clips/clip_$t.audio")
        val have = ring.secondsAvailable()
        val from = (back + clipSec).coerceAtMost(have)
        val ok = from - back > 5 && ring.export(from, from - back, f)
        val (now, _) = nowAndNext(ZonedDateTime.now(SOFIA).minusSeconds(back.toLong()))
        history.add(Entry(t - back * 1000L, true, lastIcy ?: "", now?.slot?.show ?: "", now?.slot?.host ?: "", if (ok) f.path else null))
        update { it.copy(historyRev = it.historyRev + 1) }
        toast(if (ok) s("remembered") else s("notEnough"))
    }

    /** A song title arrived inside the live stream. */
    fun icyTitle(raw: String?) {
        val title = raw?.trim().orEmpty()
        if (title.isEmpty() || title == lastIcy || state.value.mode != Mode.LIVE) return
        lastIcy = title
        val (now, _) = nowAndNext()
        history.add(Entry(System.currentTimeMillis(), false, title, now?.slot?.show ?: "", now?.slot?.host ?: ""))
        update { it.copy(historyRev = it.historyRev + 1) }
    }

    // ---------- Podcasts and clips ----------
    fun playPodcast(url: String, title: String, page: String? = null) {
        val p = player ?: return
        saveCurrentPos()
        recordingWanted = false
        p.setMediaItem(
            MediaItem.Builder().setUri(url).setMediaId(url)
                .setMediaMetadata(MediaMetadata.Builder().setTitle(title).setArtist(s("podcasts")).setAlbumTitle("Tangra Mega Rock").setArtworkUri(logo).build()).build(),
            prefs.pos(url)
        )
        p.prepare(); wantPlay = true; p.play()
        update { it.copy(mode = Mode.PODCAST, podcastUrl = url, podcastPage = page, title = title, sub = s("podcasts"), pausedWhy = Why.NONE) }
    }

    fun playClip(e: Entry) {
        val p = player ?: return
        val path = e.clip ?: return
        saveCurrentPos()
        recordingWanted = false
        p.setMediaItem(MediaItem.Builder().setUri(Uri.fromFile(File(path))).setMediaId("clip")
            .setMediaMetadata(MediaMetadata.Builder().setTitle(e.title.ifEmpty { e.show }).setArtist(s("clipOf")).setAlbumTitle("Tangra Mega Rock").setArtworkUri(logo).build()).build())
        p.prepare(); wantPlay = true; p.play()
        update { it.copy(mode = Mode.CLIP, podcastUrl = null, title = e.title.ifEmpty { e.show }, sub = s("nowPlayingClip")) }
    }

    fun seekBy(ms: Long) {
        val p = player ?: return
        val d = p.duration
        var t = p.currentPosition + ms
        if (d > 0) t = t.coerceAtMost(d - 1000)
        p.seekTo(t.coerceAtLeast(0))
    }

    fun seekTo(ms: Long) { player?.seekTo(ms) }

    fun saveCurrentPos() {
        val p = player ?: return
        val url = state.value.podcastUrl ?: return
        if (state.value.mode == Mode.PODCAST) prefs.savePos(url, p.currentPosition)
    }

    // ---------- Transport ----------
    fun toggle() {
        val p = player ?: return
        if (p.playWhenReady) pauseBy(Why.USER) else resume()
    }

    fun pauseBy(why: Why) {
        val p = player ?: return
        wantPlay = false
        main.removeCallbacksAndMessages(RETRY)
        p.pause()
        saveCurrentPos()
        update { it.copy(pausedWhy = why, reconnecting = false) }
    }

    fun resume() {
        val p = player ?: return
        when (state.value.mode) {
            Mode.LIVE -> playLive() // reconnect to what is on air now
            else -> { wantPlay = true; if (p.playbackState == androidx.media3.common.Player.STATE_IDLE) p.prepare(); p.play() }
        }
        update { it.copy(pausedWhy = Why.NONE) }
    }

    /** Called often by the screens to refresh position and rewind info. */
    fun tick() {
        val p = player
        update {
            it.copy(
                playing = p?.isPlaying == true,
                posMs = p?.currentPosition ?: 0,
                durMs = (p?.duration ?: 0).coerceAtLeast(0),
                behindSec = currentBack(),
                availableSec = ring.secondsAvailable().coerceAtMost(prefs.rewindMin * 60),
            )
        }
        if (state.value.mode == Mode.PODCAST && p?.isPlaying == true && (p.currentPosition / 1000) % 10 == 0L) saveCurrentPos()
    }

    private val RETRY = Any()
}
