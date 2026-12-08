package com.fan.tangrarock

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import androidx.core.app.NotificationCompat
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Metadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.metadata.icy.IcyInfo
import android.os.Bundle
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import androidx.media3.session.MediaSessionService

/**
 * Plays in the background with a media notification.
 *
 * It deliberately does NOT take part in Android's audio focus, so other apps
 * cannot pause it. It pauses only when:
 *  - the user presses pause (app, notification, lock screen, headset button),
 *  - a phone call rings or is active (and resumes afterwards),
 *  - headphones are unplugged or disconnected ("becoming noisy").
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null
    private lateinit var player: ExoPlayer
    private val am by lazy { getSystemService(AUDIO_SERVICE) as AudioManager }
    private val main = Handler(Looper.getMainLooper())
    private var pausedForCall = false
    private var modeListener: AudioManager.OnModeChangedListener? = null

    override fun onCreate() {
        super.onCreate()
        Hub.init(this)

        val http = DefaultHttpDataSource.Factory()
            .setUserAgent("TangraFanPlayer/1.0 (Android)")
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15000)
            .setReadTimeoutMs(25000)
        val base = DefaultDataSource.Factory(this, http)
        val recording = DataSource.Factory { RecordingDataSource(base.createDataSource(), Hub.ring) }

        player = ExoPlayer.Builder(this, Beat.renderers(this))
            .setMediaSourceFactory(DefaultMediaSourceFactory(recording))
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),
                /* handleAudioFocus = */ false
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setSeekBackIncrementMs(15_000)
            .setSeekForwardIncrementMs(15_000)
            .build()

        player.addListener(object : Player.Listener {
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                when (reason) {
                    Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY -> Hub.pauseBy(Why.HEADPHONES)
                    Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST -> {
                        // Notification, lock screen or headset button.
                        if (!playWhenReady && Hub.wantPlay && !pausedForCall) Hub.pauseBy(Why.USER)
                        if (playWhenReady && !Hub.wantPlay) {
                            Hub.wantPlay = true
                            if (Hub.state.value.mode == Mode.LIVE) main.post { Hub.playLive() }
                            Hub.update { it.copy(pausedWhy = Why.NONE) }
                        }
                    }
                }
                Hub.tick()
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) Hub.connected()
                Hub.tick()
            }

            override fun onPlaybackStateChanged(state: Int) {
                Hub.update { it.copy(buffering = state == Player.STATE_BUFFERING) }
                if (state == Player.STATE_ENDED) {
                    when (Hub.state.value.mode) {
                        Mode.REWIND -> Hub.playLive()          // caught up: continue live
                        Mode.LIVE -> Hub.retryLive()            // server closed the stream
                        else -> Hub.saveCurrentPos()
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                if (Hub.state.value.mode == Mode.LIVE) Hub.retryLive()
                else Hub.toast(error.errorCodeName)
            }

            override fun onMetadata(metadata: Metadata) {
                for (i in 0 until metadata.length()) {
                    val e = metadata[i]
                    if (e is IcyInfo) Hub.icyTitle(e.title)
                }
            }
        })

        Hub.player = player
        setMediaNotificationProvider(
            DefaultMediaNotificationProvider.Builder(this).build().apply { setSmallIcon(R.drawable.ic_stat_radio) }
        )
        session = MediaSession.Builder(this, blankText(player)).setCallback(callback).build()
        Hub.onModeChanged = { main.post { applyButtons(it) } }
        applyButtons(Hub.state.value.mode)
        watchCalls()
        registerReceiver(screenOff, IntentFilter(Intent.ACTION_SCREEN_OFF))
    }

    // ---------- Android's own card: no text, only the picture and buttons ----------
    private fun strip(m: MediaMetadata): MediaMetadata = m.buildUpon()
        .setTitle("").setArtist("").setDisplayTitle("").setSubtitle("")
        .setAlbumTitle("").setAlbumArtist("").setDescription("")
        .build()

    private fun blankText(p: Player): Player = object : ForwardingPlayer(p) {
        override fun getMediaMetadata(): MediaMetadata = strip(super.getMediaMetadata())
        override fun getCurrentMediaItem(): MediaItem? =
            super.getCurrentMediaItem()?.let { it.buildUpon().setMediaMetadata(strip(it.mediaMetadata)).build() }
    }

    // ---------- Own lock-screen card ----------
    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, i: Intent?) {
            if (Hub.wantPlay && Hub.prefs.lockPlayer) showLockCard()
        }
    }

    /** A full-screen notification is how Android lets an app open its own lock-screen view. */
    private fun showLockCard() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 34 && !nm.canUseFullScreenIntent()) return
        if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(LOCK_CHANNEL) == null) {
            nm.createNotificationChannel(NotificationChannel(LOCK_CHANNEL, T.s(Hub.prefs.lang, "lockPlayer"), NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(null, null); enableVibration(false); setShowBadge(false)
            })
        }
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, LockActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = NotificationCompat.Builder(this, LOCK_CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_radio)
            .setContentTitle("Tangra Mega Rock")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setFullScreenIntent(open, true)
            .setAutoCancel(true)
            .setTimeoutAfter(10_000)
            .build()
        try { nm.notify(LockActivity.LOCK_NOTIFICATION_ID, n) } catch (_: SecurityException) {}
    }

    // ---------- Phone calls ----------
    private fun isCall(mode: Int): Boolean =
        mode == AudioManager.MODE_RINGTONE || mode == AudioManager.MODE_IN_CALL ||
            mode == AudioManager.MODE_IN_COMMUNICATION ||
            (Build.VERSION.SDK_INT >= 30 && mode == AudioManager.MODE_CALL_SCREENING)

    private fun onAudioMode(mode: Int) {
        if (isCall(mode)) {
            if (Hub.wantPlay) { pausedForCall = true; Hub.pauseBy(Why.CALL) }
        } else if (pausedForCall) {
            pausedForCall = false
            main.postDelayed({ if (!isCall(am.mode) && Hub.state.value.pausedWhy == Why.CALL) Hub.resume() }, 1500)
        }
    }

    private val poll = object : Runnable {
        override fun run() { onAudioMode(am.mode); main.postDelayed(this, 1000) }
    }

    private fun watchCalls() {
        if (Build.VERSION.SDK_INT >= 31) {
            val l = AudioManager.OnModeChangedListener { onAudioMode(it) }
            am.addOnModeChangedListener(mainExecutor, l)
            modeListener = l
        } else {
            main.post(poll)
        }
    }

    // ---------- Lock screen and notification buttons ----------
    private val rememberCmd = SessionCommand(ACTION_REMEMBER, Bundle.EMPTY)

    private fun applyButtons(mode: Mode) {
        val s = session ?: return
        val lang = Hub.prefs.lang
        val buttons: List<CommandButton> = when (mode) {
            Mode.LIVE, Mode.REWIND -> listOf(
                CommandButton.Builder()
                    .setDisplayName(T.s(lang, "remember"))
                    .setIconResId(R.drawable.ic_remember)
                    .setSessionCommand(rememberCmd)
                    .build()
            )
            Mode.PODCAST, Mode.CLIP -> listOf(
                CommandButton.Builder()
                    .setDisplayName("-15 s")
                    .setIconResId(R.drawable.ic_back15)
                    .setPlayerCommand(Player.COMMAND_SEEK_BACK)
                    .build(),
                CommandButton.Builder()
                    .setDisplayName("+15 s")
                    .setIconResId(R.drawable.ic_fwd15)
                    .setPlayerCommand(Player.COMMAND_SEEK_FORWARD)
                    .build()
            )
        }
        s.setCustomLayout(ImmutableList.copyOf(buttons))
    }

    private val callback = object : MediaSession.Callback {
        override fun onConnect(session: MediaSession, controller: MediaSession.ControllerInfo): MediaSession.ConnectionResult {
            val cmds = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon().add(rememberCmd).build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(cmds)
                .build()
        }

        override fun onCustomCommand(
            session: MediaSession, controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand, args: Bundle
        ): ListenableFuture<SessionResult> {
            if (customCommand.customAction == ACTION_REMEMBER) main.post { Hub.remember() }
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: android.content.Intent?) {
        // Keep playing when the app is swiped away; stop only if nothing is playing.
        if (!player.playWhenReady) stopSelf()
    }

    override fun onDestroy() {
        try { unregisterReceiver(screenOff) } catch (_: Exception) {}
        Hub.saveCurrentPos()
        if (Build.VERSION.SDK_INT >= 31) modeListener?.let { am.removeOnModeChangedListener(it) }
        main.removeCallbacksAndMessages(null)
        session?.release(); session = null
        player.release()
        Hub.player = null
        Hub.ring.clear()
        super.onDestroy()
    }

    companion object {
        const val ACTION_REMEMBER = "com.fan.tangrarock.REMEMBER"
        const val LOCK_CHANNEL = "lock_card"
    }
}
