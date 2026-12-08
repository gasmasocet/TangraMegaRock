package com.fan.tangrarock

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** +10% contrast for the logo on the start screen. */
val LogoContrast = androidx.compose.ui.graphics.ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix(floatArrayOf(
    1.1f, 0f, 0f, 0f, -12.75f,
    0f, 1.1f, 0f, 0f, -12.75f,
    0f, 0f, 1.1f, 0f, -12.75f,
    0f, 0f, 0f, 1f, 0f)))

// Colours from the mockup
val Bg = Color(0xFF12100B)
val Card = Color(0xFF1E1A12)
val Line = Color(0xFF3A3324)
val Ink = Color(0xFFF3EEE4)
val Mute = Color(0xFFB0A690)
val Accent = Color(0xFFF5B800)   // Tangra yellow
val OnAccent = Color(0xFF1A1406) // text and icons on yellow
val Wine = Color(0xFF241C0A)     // dark warm brown (mini player, header)
val Soft = Color(0xFFCFC3A8)     // secondary text on the header

class MainActivity : ComponentActivity() {
    private var controller: MediaController? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Hub.init(this)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        setContent { App() }
    }

    override fun onStart() {
        super.onStart()
        // Connecting a controller starts the playback service.
        val token = SessionToken(this, ComponentName(this, PlaybackService::class.java))
        val f = MediaController.Builder(this, token).buildAsync()
        f.addListener({ controller = try { f.get() } catch (e: Exception) { null } }, ContextCompat.getMainExecutor(this))
    }

    override fun onStop() {
        controller?.release(); controller = null
        super.onStop()
    }
}

// ---------------- App shell ----------------
@Composable
fun App() {
    var lang by remember { mutableStateOf(Hub.prefs.lang) }
    var myTime by remember { mutableStateOf(Hub.prefs.myTime) }
    var tab by remember { mutableIntStateOf(0) }
    val st by Hub.state.collectAsState()
    val t: (String) -> String = { T.s(lang, it) }

    LaunchedEffect(Unit) { while (true) { Hub.tick(); delay(500) } }
    LaunchedEffect(lang) { Hub.refreshSchedule() }
    LaunchedEffect(Unit) { while (true) { delay(30 * 60_000L); Hub.refreshSchedule() } }

    MaterialTheme(colorScheme = darkColorScheme(primary = Accent, background = Bg, surface = Bg, onSurface = Ink)) {
        Scaffold(
            containerColor = Bg,
            topBar = {
                Text(
                    t("notice"),
                    Modifier.fillMaxWidth().background(Color.Black).statusBarsPadding().padding(horizontal = 16.dp, vertical = 4.dp),
                    color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            },
            bottomBar = {
                Column {
                    if (tab != 0 && st.mode != Mode.LIVE && st.mode != Mode.REWIND) MiniBar(st, t)
                    NavigationBar(containerColor = Color(0xFF19160F)) {
                        listOf("live", "podcasts", "history", "settings").forEachIndexed { i, k ->
                            NavigationBarItem(
                                selected = tab == i, onClick = { tab = i },
                                icon = { TabIcon(i, if (tab == i) Accent else Mute) },
                                label = { Text(t(k), fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedTextColor = Accent, unselectedTextColor = Mute, indicatorColor = Color(0x33F5B800)
                                )
                            )
                        }
                    }
                }
            },
            snackbarHost = {
                st.toast?.let { msg ->
                    Snackbar(Modifier.padding(12.dp), containerColor = Ink, contentColor = Wine) { Text(msg) }
                }
            }
        ) { pad ->
            Box(Modifier.padding(pad).fillMaxSize()) {
                when (tab) {
                    0 -> LiveScreen(st, t, lang, myTime) { myTime = it; Hub.prefs.myTime = it }
                    1 -> PodcastScreen(st, t, lang)
                    2 -> HistoryScreen(st, t, myTime)
                    else -> SettingsScreen(t, lang, myTime, { lang = it; Hub.prefs.lang = it }, { myTime = it; Hub.prefs.myTime = it })
                }
            }
        }
    }
}

// ---------------- Small parts ----------------
@Composable
fun PlayPauseIcon(playing: Boolean, color: Color, size: Int) {
    Canvas(Modifier.size(size.dp)) {
        val w = this.size.width; val h = this.size.height
        if (playing) {
            drawRect(color, Offset(w * 0.22f, h * 0.18f), Size(w * 0.18f, h * 0.64f))
            drawRect(color, Offset(w * 0.60f, h * 0.18f), Size(w * 0.18f, h * 0.64f))
        } else {
            val p = Path().apply { moveTo(w * 0.28f, h * 0.16f); lineTo(w * 0.86f, h * 0.5f); lineTo(w * 0.28f, h * 0.84f); close() }
            drawPath(p, color)
        }
    }
}

@Composable
fun TabIcon(i: Int, c: Color) {
    Canvas(Modifier.size(24.dp)) {
        val w = size.width
        val stroke = androidx.compose.ui.graphics.drawscope.Stroke(width = w * 0.09f)
        when (i) {
            0 -> { drawCircle(c, w * 0.1f); drawCircle(c, w * 0.3f, style = stroke); drawCircle(c, w * 0.46f, style = stroke) }
            1 -> { drawRoundRect(c, Offset(w * 0.36f, w * 0.06f), Size(w * 0.28f, w * 0.52f), androidx.compose.ui.geometry.CornerRadius(w * 0.14f)); drawLine(c, Offset(w * 0.5f, w * 0.72f), Offset(w * 0.5f, w * 0.94f), w * 0.09f); drawArc(c, 0f, 180f, false, Offset(w * 0.18f, w * 0.18f), Size(w * 0.64f, w * 0.56f), style = stroke) }
            2 -> { drawCircle(c, w * 0.14f, Offset(w * 0.28f, w * 0.76f)); drawCircle(c, w * 0.14f, Offset(w * 0.76f, w * 0.66f)); drawLine(c, Offset(w * 0.4f, w * 0.76f), Offset(w * 0.4f, w * 0.18f), w * 0.09f); drawLine(c, Offset(w * 0.88f, w * 0.66f), Offset(w * 0.88f, w * 0.08f), w * 0.09f); drawLine(c, Offset(w * 0.4f, w * 0.18f), Offset(w * 0.88f, w * 0.08f), w * 0.09f) }
            else -> { drawCircle(c, w * 0.16f, style = stroke); for (k in 0 until 8) { val a = Math.toRadians(k * 45.0); drawLine(c, Offset(w / 2 + (w * 0.28f * Math.cos(a)).toFloat(), w / 2 + (w * 0.28f * Math.sin(a)).toFloat()), Offset(w / 2 + (w * 0.44f * Math.cos(a)).toFloat(), w / 2 + (w * 0.44f * Math.sin(a)).toFloat()), w * 0.1f) } }
        }
    }
}

@Composable
fun Pill(text: String, on: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (on) Accent else Color.Transparent)
            .border(2.dp, if (on) Accent else Color(0x4DFFFFFF), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) { Text(text, color = if (on) OnAccent else Ink, fontWeight = FontWeight.Bold, fontSize = 14.sp, textAlign = TextAlign.Center) }
}

@Composable
fun H1(s: String) = Text(s, color = Ink, fontSize = 30.sp, fontWeight = FontWeight.Black, lineHeight = 32.sp)

@Composable
fun Label(s: String) = Text(s, color = Mute, fontSize = 13.sp, fontWeight = FontWeight.Bold)

fun mmss(sec: Long): String {
    val s = sec.coerceAtLeast(0)
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, (s % 3600) / 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
}

fun zone(myTime: Boolean): ZoneId = if (myTime) ZoneId.systemDefault() else SOFIA
val HM: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

// ---------------- Live ----------------
@Composable
fun LiveScreen(st: UiState, t: (String) -> String, lang: String, myTime: Boolean, setMyTime: (Boolean) -> Unit) {
    var minute by remember { mutableLongStateOf(System.currentTimeMillis() / 60000) }
    LaunchedEffect(Unit) { while (true) { delay(15000); minute = System.currentTimeMillis() / 60000 } }
    val schedVer by Sched.version.collectAsState()
    val (now, next) = remember(minute, schedVer) { nowAndNext() }
    val z = zone(myTime)
    var quality by remember { mutableStateOf(Hub.prefs.quality) }
    val liveish = st.mode == Mode.LIVE || st.mode == Mode.REWIND
    val playing = liveish && (st.playing || (Hub.wantPlay && st.buffering))

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Column(
            Modifier.fillMaxWidth()
                .background(Color(0xFF080705))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Tangra Mega Rock", color = Ink, fontSize = 28.sp, fontWeight = FontWeight.Black)
                    Text(t("fromSofia"), color = Soft, fontSize = 13.sp)
                }
                Row(Modifier.clip(RoundedCornerShape(99.dp)).background(Color(0x14FFFFFF)).padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(9.dp).clip(CircleShape).background(if (playing) Accent else Color(0xFF857A62)))
                    Spacer(Modifier.width(6.dp))
                    Text(if (st.mode == Mode.REWIND) "−" + mmss(st.behindSec.toLong()) else t("live"), color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }

            val ctx = androidx.compose.ui.platform.LocalContext.current
            val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
            // Pulse with the music: glow ±25%, logo a few percent closer on loud beats.
            var pulse by remember { mutableFloatStateOf(0f) }
            LaunchedEffect(playing) {
                if (!playing) { pulse = 0f; return@LaunchedEffect }
                var smooth = 0f
                while (true) {
                    withFrameNanos { }
                    val p = Beat.pulse()
                    smooth += (p - smooth) * (if (p > smooth) 0.5f else 0.15f) // quick rise, gentle fall
                    pulse = smooth
                }
            }
            // Glow: brightness only (±1/3 of the earlier swing), never scaled. Logo: a few percent closer on beats.
            val glowK = 1f + 0.083f * pulse
            val zoom = 1f + 0.04f * pulse.coerceAtLeast(0f)
            Box(
                Modifier.size(230.dp)
                    .pointerInput(lang) {
                        // Hold the logo for 1.5 seconds to open radiotangra.com
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            val released = withTimeoutOrNull(1500L) { waitForUpOrCancellation() }
                            if (released == null) {
                                haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                val url = if (lang == "bg") "https://radiotangra.com/" else "https://radiotangra.com/en/"
                                try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {}
                                waitForUpOrCancellation()
                            }
                        }
                    }
                    .drawBehind {
                        // yellow glow that falls off fast (exponentially) into black; fixed size
                        val r0 = size.minDimension / 2
                        for (k in 1..14) {
                            drawCircle(Accent.copy(alpha = (glowK * 1.26f * Math.pow(0.82, k.toDouble()).toFloat()).coerceIn(0f, 1f)),
                                radius = r0 + k * 4.dp.toPx(), style = androidx.compose.ui.graphics.drawscope.Stroke(4.4.dp.toPx()))
                        }
                    }
            ) {
                Image(
                    painterResource(R.drawable.logo), "Tangra Mega Rock logo",
                    Modifier.fillMaxSize().graphicsLayer { scaleX = zoom; scaleY = zoom }.clip(CircleShape),
                    colorFilter = LogoContrast
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    now?.let { "${t("onAir")} · ${t("until")} ${it.end.withZoneSameInstant(z).format(HM)}" } ?: t("onAir"),
                    color = Soft, fontSize = 13.sp
                )
                Text(now?.slot?.show?.let { shown(it, lang) } ?: "Tangra Mega Rock", color = Ink, fontSize = 28.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
                Text(now?.slot?.host?.let { shown(it, lang) } ?: "", color = Color(0xFFDCD2BC), fontSize = 15.sp)
            }

            Box(
                Modifier.size(84.dp).shadow(12.dp, CircleShape).clip(CircleShape).background(Accent)
                    .clickable { if (!liveish) Hub.playLive() else Hub.toggle() },
                contentAlignment = Alignment.Center
            ) { if (Hub.wantPlay && st.buffering && liveish) CircularProgressIndicator(color = OnAccent, strokeWidth = 3.dp, modifier = Modifier.size(36.dp)) else PlayPauseIcon(playing, OnAccent, 36) }

            Text(
                when {
                    st.reconnecting -> t("reconnecting")
                    st.pausedWhy == Why.CALL -> t("pausedCall")
                    st.pausedWhy == Why.HEADPHONES -> t("pausedHeadphones")
                    playing -> t("playing")
                    Hub.wantPlay && st.buffering -> t("connecting")
                    else -> t("paused")
                }, color = Color(0xFFDCD2BC), fontSize = 15.sp
            )

            // Rewind
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color(0x33000000)).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val canRec = streamById(quality).canRecord
                val maxBack = st.availableSec.toFloat().coerceAtLeast(1f)
                var drag by remember { mutableStateOf<Float?>(null) }
                val back = drag ?: st.behindSec.toFloat()
                Row(Modifier.fillMaxWidth()) {
                    Text("${t("rewind")} · ${Hub.prefs.rewindMin} ${t("min")} ${t("kept")}", color = Soft, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    Text(if (back < 5) t("atLive") else "${mmss(back.toLong())} ${t("behind")}", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                if (!canRec) Text(t("noRewind"), color = Soft, fontSize = 13.sp)
                else {
                    Slider(
                        value = (maxBack - back).coerceIn(0f, maxBack), valueRange = 0f..maxBack,
                        onValueChange = { drag = maxBack - it },
                        onValueChangeFinished = { drag?.let { Hub.rewindTo(it.toInt()) }; drag = null },
                        enabled = liveish && st.availableSec > 10,
                        colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Accent, inactiveTrackColor = Color(0x33FFFFFF))
                    )
                    Row(Modifier.fillMaxWidth()) {
                        Text("−" + mmss(st.availableSec.toLong()), color = Soft, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        Text(t("live"), color = Soft, fontSize = 12.sp)
                    }
                }
                // Remember this song (small) and Back to live on one line
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = { Hub.remember() }, enabled = liveish,
                        modifier = Modifier.heightIn(min = 44.dp), shape = RoundedCornerShape(99.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x40FFFFFF)),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Black, contentColor = Ink)
                    ) {
                        NoteIcon(Ink, 18.dp)
                        Spacer(Modifier.width(6.dp))
                        Text(t("remember"), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                    Pill(t("backLive"), false) { if (st.mode == Mode.REWIND || !Hub.wantPlay) Hub.backToLive() }
                }
            }

            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(t("quality"), color = Soft, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    STREAMS.forEach { s ->
                        Pill("${s.label}\n${t(s.id + "note")}", quality == s.id, Modifier.weight(1f)) { quality = s.id; Hub.setQuality(s.id) }
                    }
                }
            }
        }

        // Up next
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Label(t("upNext"))
            next?.let { n ->
                val nz = n.start.withZoneSameInstant(z)
                val isTomorrow = nz.toLocalDate() != ZonedDateTime.now(z).toLocalDate()
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Card).border(1.dp, Line, RoundedCornerShape(16.dp)).padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(shown(n.slot.show, lang), color = Ink, fontWeight = FontWeight.Bold)
                        Text(shown(n.slot.host, lang), color = Mute, fontSize = 14.sp)
                    }
                    Text((if (isTomorrow) t("tomorrow") + " " else "") + nz.format(HM), color = Accent, fontWeight = FontWeight.Bold)
                }
            }
        }

        Schedule(t, lang, myTime, setMyTime, now)
        Text(t("about"), color = Color(0xFF8C8270), fontSize = 12.sp, modifier = Modifier.padding(20.dp))
    }
}

@Composable
fun Schedule(t: (String) -> String, lang: String, myTime: Boolean, setMyTime: (Boolean) -> Unit, now: Airing?) {
    val z = zone(myTime)
    val schedVer by Sched.version.collectAsState()
    val all = remember(schedVer) { Sched.airings }
    val today = ZonedDateTime.now(z).toLocalDate()
    // The website's week, grouped by the day each show starts in the chosen time zone.
    val todaySofia = ZonedDateTime.now(SOFIA).toLocalDate()
    // Days and order follow the website (Sofia); the time switch only changes the times shown.
    val days = remember(schedVer) { all.map { it.start.withZoneSameInstant(SOFIA).toLocalDate() }.distinct().filter { !it.isBefore(todaySofia) } }
    var day by remember(schedVer) { mutableStateOf(days.firstOrNull()) }
    val shows = all.filter { it.start.withZoneSameInstant(SOFIA).toLocalDate() == day }

    Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        H1(t("week"))
        val zn = z.getDisplayName(TextStyle.SHORT, Locale.getDefault())
        Text("${t("timesIn")} ${if (myTime) zn else "Sofia"}", color = Mute, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill(t("sofiaTime"), !myTime, Modifier.weight(1f)) { setMyTime(false) }
            Pill(t("myTime"), myTime, Modifier.weight(1f)) { setMyTime(true) }
        }
        if (all.isEmpty()) {
            Text(t(if (Sched.offline) "schedOffline" else "loading"), color = Mute, fontSize = 14.sp)
            if (Sched.offline) Pill(t("retry"), false) { Hub.refreshSchedule(force = true) }
        } else {
            if (Sched.offline) Text(t("schedOld"), color = Mute, fontSize = 13.sp)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                days.forEach { d ->
                    val label = if (d == todaySofia) t("today") else "${T.days[lang]!![d.dayOfWeek.value - 1]} ${d.dayOfMonth}"
                    Pill(label, day == d) { day = d }
                }
            }
            shows.forEach { a ->
                val on = now != null && a.start == now.start
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (on) Color(0x22F5B800) else Color.Transparent)
                        .padding(vertical = 10.dp, horizontal = 8.dp)
                ) {
                    Text("${a.start.withZoneSameInstant(z).format(HM)}–${a.end.withZoneSameInstant(z).format(HM)}",
                        color = if (on) Color(0xFFFFC83D) else Ink, fontWeight = FontWeight.Bold, modifier = Modifier.width(110.dp))
                    Column {
                        Text(shown(a.slot.show, lang) + if (on) " · ${t("onNow")}" else "", color = Ink, fontWeight = FontWeight.SemiBold)
                        if (a.slot.host.isNotEmpty()) Text(shown(a.slot.host, lang), color = Mute, fontSize = 14.sp)
                    }
                }
                HorizontalDivider(color = Line)
            }
        }
    }
}

// ---------------- Podcast / clip mini player ----------------
@Composable
fun MiniBar(st: UiState, t: (String) -> String) {
    val playing = st.playing || (Hub.wantPlay && st.buffering)
    Column(Modifier.fillMaxWidth().background(Wine).padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.logo), null, Modifier.size(40.dp).clip(CircleShape))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(st.title, color = Ink, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(st.sub, color = Soft, fontSize = 13.sp)
            }
        }
        var drag by remember { mutableStateOf<Float?>(null) }
        val dur = st.durMs.toFloat().coerceAtLeast(1f)
        Slider(
            value = (drag ?: st.posMs.toFloat()).coerceIn(0f, dur), valueRange = 0f..dur,
            onValueChange = { drag = it }, onValueChangeFinished = { drag?.let { Hub.seekTo(it.toLong()) }; drag = null },
            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Accent, inactiveTrackColor = Color(0x33FFFFFF)),
            modifier = Modifier.height(28.dp)
        )
        Row(Modifier.fillMaxWidth()) {
            Text(mmss(st.posMs / 1000), color = Soft, fontSize = 12.sp, modifier = Modifier.weight(1f))
            if (st.mode == Mode.PODCAST) Text(t("resumes"), color = Soft, fontSize = 12.sp, modifier = Modifier.weight(2f), textAlign = TextAlign.Center)
            Text(mmss(st.durMs / 1000), color = Soft, fontSize = 12.sp, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Pill("−5 m", false, Modifier.width(62.dp)) { Hub.seekBy(-300_000) }
            Pill("−15 s", false, Modifier.width(62.dp)) { Hub.seekBy(-15_000) }
            Box(Modifier.size(56.dp).clip(CircleShape).background(Accent).clickable { Hub.toggle() }, contentAlignment = Alignment.Center) {
                PlayPauseIcon(playing, OnAccent, 24)
            }
            Pill("+15 s", false, Modifier.width(62.dp)) { Hub.seekBy(15_000) }
            Pill("+5 m", false, Modifier.width(62.dp)) { Hub.seekBy(300_000) }
        }
    }
}

// ---------------- Podcasts ----------------
@Composable
fun PodcastScreen(st: UiState, t: (String) -> String, lang: String) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var eps by remember(lang) { mutableStateOf<List<Episode>>(emptyList()) }
    var offline by remember(lang) { mutableStateOf(false) }
    var fetching by remember(lang) { mutableStateOf(true) }
    var reload by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(lang, reload) {
        fetching = true
        val r = withContext(Dispatchers.IO) { episodes(ctx, lang, force = reload > 0) }
        eps = r.items; offline = r.offline; fetching = false
    }
    val scope = rememberCoroutineScope()

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp)) {
        item {
            H1(t("podcasts"))
            Text(t("podSub"), color = Mute, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp, bottom = 8.dp))
            if (fetching && eps.isEmpty()) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 12.dp)) {
                CircularProgressIndicator(color = Accent, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp)); Text(t("loading"), color = Mute)
            }
            if (!fetching && offline) Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(t(if (eps.isEmpty()) "podOffline" else "podOld"), color = Mute, fontSize = 14.sp)
                Pill(t("retry"), false) { reload++ }
            }
        }
        items(eps, key = { it.page }) { ep ->
            val current = st.mode == Mode.PODCAST && (st.podcastPage == ep.page || (ep.mp3 != null && ep.mp3 == st.podcastUrl))
            val playing = current && (st.playing || (Hub.wantPlay && st.buffering))
            Row(
                Modifier.fillMaxWidth().clickable {
                    if (current) Hub.toggle() else {
                        loading = ep.page
                        scope.launch {
                            val url = withContext(Dispatchers.IO) { resolveMp3(ep) }
                            loading = null
                            if (url == null) Hub.toast(t("noMp3")) else Hub.playPodcast(url, ep.title, ep.page)
                        }
                    }
                }.padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size(44.dp).clip(CircleShape).background(if (current) Accent else Color.Transparent)
                        .border(1.dp, if (current) Accent else Color(0x4DFFFFFF), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (loading == ep.page) CircularProgressIndicator(color = Ink, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                    else PlayPauseIcon(playing, if (current) OnAccent else Ink, 18)
                }
                Spacer(Modifier.width(12.dp))
                Text(ep.title, color = Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                if (ep.date.isNotEmpty()) Text(ep.date, color = Mute, fontSize = 13.sp)
            }
            HorizontalDivider(color = Line)
        }
    }
}

// ---------------- History ----------------
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HistoryScreen(st: UiState, t: (String) -> String, myTime: Boolean) {
    var q by remember { mutableStateOf("") }
    var filter by remember { mutableIntStateOf(0) }
    var noteFor by remember { mutableStateOf<Entry?>(null) }
    var rev by remember { mutableIntStateOf(0) }
    val list = remember(st.historyRev, rev) { Hub.history.all() }
    val z = zone(myTime)
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val shown = list.filter {
        (filter == 0 || (filter == 1) == it.remembered) &&
            (q.isBlank() || listOf(it.title, it.show, it.host, it.note, latin(it.show), latin(it.host)).any { f -> f.contains(q, true) })
    }
    val dayFmt = DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            H1(t("playedWhile"))
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                q, { q = it }, Modifier.fillMaxWidth(), label = { Text(t("search")) }, singleLine = true,
                keyboardOptions = KeyboardOptions.Default
            )
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("all", "rememberedF", "fromStream").forEachIndexed { i, k -> Pill(t(k), filter == i) { filter = i } }
            }
            if (shown.isEmpty()) Text(t("empty"), color = Mute, modifier = Modifier.padding(top = 20.dp))
        }
        var lastDay = ""
        shown.forEach { e ->
            val at = Instant.ofEpochMilli(e.time).atZone(z)
            val d = at.format(dayFmt)
            if (d != lastDay) {
                lastDay = d
                item(key = "d$d") { Label(d) }
            }
            item(key = "${e.time}${e.title}") {
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Text(at.format(HM), color = Ink, fontWeight = FontWeight.Bold, modifier = Modifier.width(56.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (e.remembered) {
                                Text(t("rememberedF"), color = OnAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                                    modifier = Modifier.clip(RoundedCornerShape(99.dp)).background(Accent).padding(horizontal = 8.dp, vertical = 2.dp))
                                Spacer(Modifier.width(6.dp))
                            }
                            Text(e.title.ifEmpty { t("unknownSong") }, color = Ink, fontWeight = FontWeight.Bold)
                        }
                        Text(listOf(e.show, e.host).filter { it.isNotEmpty() }.joinToString(" · ") { shown(it, Hub.prefs.lang) }, color = Mute, fontSize = 13.sp)
                        if (e.note.isNotEmpty()) Text("“${e.note}”", color = Ink, fontSize = 14.sp)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (e.clip != null && File(e.clip).exists()) Pill(t("playClip"), true) { Hub.playClip(e) }
                            if (e.title.isNotEmpty()) {
                                Pill("YouTube", false) { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(e.title)))) }
                                Pill("Spotify", false) { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://open.spotify.com/search/" + Uri.encode(e.title)))) }
                            }
                            Pill(t("addNote"), false) { noteFor = e }
                            Pill(t("delete"), false) { Hub.history.remove(e); rev++ }
                        }
                    }
                }
                HorizontalDivider(color = Line)
            }
        }
    }

    noteFor?.let { e ->
        var text by remember(e) { mutableStateOf(e.note) }
        AlertDialog(
            onDismissRequest = { noteFor = null },
            title = { Text(t("addNote")) },
            text = { OutlinedTextField(text, { text = it }, placeholder = { Text(t("noteHint")) }) },
            confirmButton = { TextButton({ Hub.history.update(e, e.copy(note = text.trim())); noteFor = null; rev++ }) { Text(t("save")) } },
            dismissButton = { TextButton({ noteFor = null }) { Text(t("cancel")) } },
            containerColor = Card, titleContentColor = Ink, textContentColor = Ink
        )
    }
}

// ---------------- Settings ----------------
@Composable
fun SettingsScreen(t: (String) -> String, lang: String, myTime: Boolean, setLang: (String) -> Unit, setMyTime: (Boolean) -> Unit) {
    var quality by remember { mutableStateOf(Hub.prefs.quality) }
    var rewind by remember { mutableIntStateOf(Hub.prefs.rewindMin) }
    var clip by remember { mutableIntStateOf(Hub.prefs.clipMin) }
    val clipsDir = File(Hub.app.filesDir, "clips")
    val clipFiles = clipsDir.listFiles()?.toList().orEmpty()
    val clipMb = (clipFiles.sumOf { it.length() } / (1024 * 1024)).toInt()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        H1(t("settings"))
        Section(t("language")) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill("Български", lang == "bg", Modifier.weight(1f)) { setLang("bg") }
                Pill("English", lang == "en", Modifier.weight(1f)) { setLang("en") }
            }
        }
        Section(t("showTimesIn")) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill(t("sofiaTime"), !myTime, Modifier.weight(1f)) { setMyTime(false) }
                Pill(t("myTime"), myTime, Modifier.weight(1f)) { setMyTime(true) }
            }
            val mine = ZoneId.systemDefault()
            val diffH = (ZonedDateTime.now(mine).offset.totalSeconds - ZonedDateTime.now(SOFIA).offset.totalSeconds) / 3600.0
            Text("${t("yourPhone")}: ${mine.id} (${if (diffH >= 0) "+" else ""}${"%.1f".format(diffH).removeSuffix(".0").removeSuffix(",0")} h vs Sofia)", color = Mute, fontSize = 13.sp)
        }
        Section(t("quality")) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                STREAMS.forEach { s -> Pill(s.label, quality == s.id, Modifier.weight(1f)) { quality = s.id; Hub.setQuality(s.id) } }
            }
        }
        Section(t("rewindRec")) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(5, 10, 20, 30).forEach { m -> Pill("$m ${t("min")}", rewind == m, Modifier.weight(1f)) { rewind = m; Hub.setRewindMin(m) } }
            }
            Text(t("rewindNote").format(Hub.mbFor(rewind)), color = Mute, fontSize = 13.sp)
        }
        Section(t("clips")) {
            Text(t("clipLen"), color = Ink)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1, 2, 3, 5).forEach { m -> Pill("$m ${t("min")}", clip == m, Modifier.weight(1f)) { clip = m; Hub.prefs.clipMin = m } }
            }
            Text(t("clipsCount").format(clipFiles.size, clipMb), color = Mute, fontSize = 13.sp)
        }
        Section(t("lockPlayer")) {
            var lockOn by remember { mutableStateOf(Hub.prefs.lockPlayer) }
            val ctx = androidx.compose.ui.platform.LocalContext.current
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(t("lockOn"), color = Ink, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(12.dp))
                Switch(lockOn, { lockOn = it; Hub.prefs.lockPlayer = it },
                    colors = SwitchDefaults.colors(checkedThumbColor = OnAccent, checkedTrackColor = Accent))
            }
            if (lockOn && Build.VERSION.SDK_INT >= 34) {
                val nm = ctx.getSystemService(android.app.NotificationManager::class.java)
                if (!nm.canUseFullScreenIntent()) {
                    Text(t("fsiNeeded"), color = Mute, fontSize = 13.sp)
                    Pill(t("allow"), true) {
                        ctx.startActivity(Intent(android.provider.Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                            Uri.parse("package:" + ctx.packageName)))
                    }
                }
            }
        }
        Section(t("stopsWhen")) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Card).border(1.dp, Line, RoundedCornerShape(14.dp)).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("stop1", "stop2", "stop3").forEach { Text("• " + t(it), color = Ink) }
            }
        }
        Text(t("about"), color = Color(0xFF8C8270), fontSize = 12.sp)
    }
}

@Composable
fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { Label(title); content() }
}
