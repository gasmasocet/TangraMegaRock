package com.fan.tangrarock

import android.app.KeyguardManager
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.ZonedDateTime

/**
 * The app's own player card, shown only on the lock screen while music plays.
 * Swipe up or tap outside the card to unlock. It closes as soon as the phone is unlocked.
 */
class LockActivity : ComponentActivity() {
    private val km by lazy { getSystemService(KEYGUARD_SERVICE) as KeyguardManager }

    private val unlocked = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, i: Intent?) { finish() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Hub.init(this)
        if (Build.VERSION.SDK_INT >= 27) setShowWhenLocked(true)
        else @Suppress("DEPRECATION") window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).cancel(LOCK_NOTIFICATION_ID)
        registerReceiver(unlocked, IntentFilter(Intent.ACTION_USER_PRESENT))
        setContent { LockCard(onUnlock = ::unlock) }
    }

    override fun onResume() {
        super.onResume()
        // Only for the lock screen: if the phone is already unlocked, or nothing plays, go away.
        if (!km.isKeyguardLocked || Hub.player == null) finish()
    }

    private fun unlock() {
        km.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() {
            override fun onDismissSucceeded() { finish() }
        })
    }

    override fun onDestroy() {
        try { unregisterReceiver(unlocked) } catch (_: Exception) {}
        super.onDestroy()
    }

    companion object { const val LOCK_NOTIFICATION_ID = 77 }
}

private val Glow = Color(0xFFFFB000)
private val Outline = Color(0xFFD9A640)
private val IconCol = Color(0xFFE6BC5C)
private val BtnFill = Color(0xFF2A2008)

@Composable
fun LockCard(onUnlock: () -> Unit) {
    val st by Hub.state.collectAsState()
    var minute by remember { mutableLongStateOf(System.currentTimeMillis() / 60000) }
    LaunchedEffect(Unit) { while (true) { Hub.tick(); delay(1000); minute = System.currentTimeMillis() / 60000 } }
    val lang = Hub.prefs.lang
    val zone = zone(Hub.prefs.myTime)
    val live = st.mode == Mode.LIVE || st.mode == Mode.REWIND
    val (now, _) = remember(minute, st.behindSec) { nowAndNext(ZonedDateTime.now(SOFIA).minusSeconds(st.behindSec.toLong())) }
    val line1 = if (live) now?.slot?.show?.let { shown(it, lang) } ?: "Tangra Mega Rock" else st.title
    val line2 = if (live) listOfNotNull(now?.slot?.host?.takeIf { it.isNotEmpty() }?.let { shown(it, lang) }, now?.end?.withZoneSameInstant(zone)?.format(HM)?.let { "${T.s(lang, "until")} $it" }).joinToString(" · ")
    else st.sub
    val playing = st.playing || (Hub.wantPlay && st.buffering)
    var drag by remember { mutableFloatStateOf(0f) }
    val none = remember { MutableInteractionSource() }

    Box(
        Modifier.fillMaxSize()
            .clickable(interactionSource = none, indication = null) { onUnlock() } // tap outside the card
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragEnd = { if (drag < -160f) onUnlock(); drag = 0f },
                    onVerticalDrag = { _, dy -> drag += dy }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier.padding(horizontal = 16.dp).fillMaxWidth().aspectRatio(1000f / 430f)
                .clip(RoundedCornerShape(28.dp))
                .background(Color.Black)
                .clickable(interactionSource = none, indication = null) { } // taps on the card don't unlock
        ) {
            Image(painterResource(R.drawable.artwork), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            // dark band so the programme reads
            Box(Modifier.fillMaxWidth().fillMaxHeight(0.3f).align(Alignment.BottomCenter)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xAA000000)))))
            Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp, start = 80.dp, end = 80.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Text(line1, color = Color(0xFFFFF4E0), fontSize = 15.sp, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                if (line2.isNotEmpty()) Text(line2, color = Color(0xFFE6D3A8), fontSize = 12.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            }
            Row(Modifier.fillMaxSize().padding(horizontal = 20.dp).padding(bottom = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                GlowButton(enabled = live, onClick = { Hub.remember() }) { NoteIcon(it) }
                GlowButton(enabled = true, onClick = { Hub.toggle() }) { PlayIcon(playing, it) }
            }
            st.toast?.let {
                Text(it, color = Color(0xFFFFF4E0), fontSize = 12.sp, modifier = Modifier.align(Alignment.TopCenter)
                    .padding(top = 8.dp).clip(RoundedCornerShape(99.dp)).background(Color(0xCC2A2008)).padding(horizontal = 10.dp, vertical = 4.dp))
            }
        }
    }
}

/** Dark square button with a saturated red glow around its outline. */
@Composable
fun GlowButton(enabled: Boolean, size: Dp = 56.dp, onClick: () -> Unit, icon: @Composable (Color) -> Unit) {
    val a = if (enabled) 1f else 0.35f
    Box(
        Modifier.size(size)
            .drawBehind {
                val r = 14.dp.toPx()
                // glow: a few outward strokes with fast (exponential) falloff
                for (k in 1..8) {
                    val spread = k * 2.2.dp.toPx()
                    drawRoundRect(
                        Glow.copy(alpha = a * 0.32f * Math.pow(0.62, k.toDouble()).toFloat()),
                        topLeft = Offset(-spread, -spread),
                        size = Size(this.size.width + 2 * spread, this.size.height + 2 * spread),
                        cornerRadius = CornerRadius(r + spread), style = Stroke(width = 2.6.dp.toPx())
                    )
                }
                drawRoundRect(BtnFill, cornerRadius = CornerRadius(r))
                drawRoundRect(Outline.copy(alpha = a), cornerRadius = CornerRadius(r), style = Stroke(1.5.dp.toPx()))
            }
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { icon(IconCol.copy(alpha = a)) }
}

@Composable
fun PlayIcon(playing: Boolean, c: Color) = Canvas(Modifier.size(24.dp)) {
    val w = size.width; val h = size.height
    if (playing) {
        drawRoundRect(c, Offset(w * 0.2f, h * 0.1f), Size(w * 0.22f, h * 0.8f), CornerRadius(w * 0.05f))
        drawRoundRect(c, Offset(w * 0.58f, h * 0.1f), Size(w * 0.22f, h * 0.8f), CornerRadius(w * 0.05f))
    } else {
        drawPath(Path().apply { moveTo(w * 0.25f, h * 0.1f); lineTo(w * 0.9f, h * 0.5f); lineTo(w * 0.25f, h * 0.9f); close() }, c)
    }
}

@Composable
fun NoteIcon(c: Color, iconSize: Dp = 24.dp) = Canvas(Modifier.size(iconSize)) {
    val w = size.width
    drawLine(c, Offset(w * 0.36f, w * 0.78f), Offset(w * 0.36f, w * 0.2f), w * 0.1f)
    drawLine(c, Offset(w * 0.86f, w * 0.68f), Offset(w * 0.86f, w * 0.1f), w * 0.1f)
    drawPath(Path().apply { moveTo(w * 0.33f, w * 0.14f); lineTo(w * 0.89f, w * 0.04f); lineTo(w * 0.89f, w * 0.22f); lineTo(w * 0.33f, w * 0.32f); close() }, c)
    drawCircle(c, w * 0.15f, Offset(w * 0.22f, w * 0.8f))
    drawCircle(c, w * 0.15f, Offset(w * 0.72f, w * 0.7f))
}
