package com.fan.tangrarock

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters
import java.util.Locale

val SOFIA: ZoneId = ZoneId.of("Europe/Sofia")

// ---------- Streams (high quality only) ----------
data class Stream(val id: String, val label: String, val url: String, val canRecord: Boolean)

val STREAMS = listOf(
    Stream("mp3", "MP3", "https://restreamer.radiotangra.com/Tangra-high", true),
    Stream("aac", "AAC", "https://restreamer.radiotangra.com/Tangra-high.aac", true),
    Stream("ogg", "Ogg", "https://restreamer.radiotangra.com/Tangra-high.ogg", false),
)

fun streamById(id: String) = STREAMS.firstOrNull { it.id == id } ?: STREAMS[0]

// ---------- Weekly schedule (always read live from radiotangra.com; nothing hard-coded) ----------
data class Slot(val start: Int, val end: Int, val show: String, val host: String)

/** One show at real instants (Sofia time on the website). */
data class Airing(val slot: Slot, val start: ZonedDateTime, val end: ZonedDateTime)

/** The schedule currently known to the app, in the interface language. */
object Sched {
    @Volatile var airings: List<Airing> = emptyList()
    @Volatile var offline: Boolean = false
    @Volatile var loadedLang: String = ""
    @Volatile var loadedAt: Long = 0
    val version = kotlinx.coroutines.flow.MutableStateFlow(0)
}

private fun schedulePage(lang: String) =
    if (lang == "bg") "https://radiotangra.com/programata/" else "https://radiotangra.com/en/the-program/"

private val TIME_RANGE = Regex("^(\\d{1,2}):(\\d{2})\\s*[-–—]\\s*(\\d{1,2}):(\\d{2})$")
private val YEAR = Regex("\\b(20\\d{2})\\b")

/** Reads a day header such as "ВТОРНИК - 08 декември 2026" or "TUESDAY, December 8, 2026". */
private fun headerDate(line: String): LocalDate? {
    if (line.contains(':')) return null
    val year = YEAR.find(line)?.groupValues?.get(1)?.toInt() ?: return null
    val words = line.lowercase().split(Regex("[^\\p{L}\\d]+")).filter { it.isNotEmpty() }
    val month = words.firstNotNullOfOrNull { w -> MONTHS.indexOfFirst { w in it }.takeIf { it >= 0 } } ?: return null
    val day = words.firstOrNull { it.length <= 2 && it.all(Char::isDigit) }?.toInt() ?: return null
    return try { LocalDate.of(year, month + 1, day) } catch (_: Exception) { null }
}

private fun htmlLines(html: String): List<String> {
    val body = html.replace(Regex("(?is)<(script|style|noscript)[^>]*>.*?</\\1>"), " ")
        .replace(Regex("(?i)<(br|/p|/div|/h\\d|/li|/tr|/td|/span|/a|/strong|/b)[^>]*>"), "\n")
    return body.split('\n').map { cleanHtml(it) }.filter { it.isNotEmpty() }
}

/** Turns the website's lines into shows with real start and end times. */
private fun parseSchedule(lines: List<String>): List<Airing> {
    val out = ArrayList<Airing>()
    var date: LocalDate? = null
    var i = 0
    while (i < lines.size) {
        val l = lines[i]
        val hd = headerDate(l)
        if (hd != null) { date = hd; i++; continue }
        val m = TIME_RANGE.find(l)
        val d = date
        if (m != null && d != null) {
            val show = lines.getOrNull(i + 1)?.takeIf { TIME_RANGE.find(it) == null && headerDate(it) == null }
            val host = if (show != null) lines.getOrNull(i + 2)?.takeIf { TIME_RANGE.find(it) == null && headerDate(it) == null } else null
            if (show != null) {
                val sh = m.groupValues[1].toInt(); val sm = m.groupValues[2].toInt()
                val eh = m.groupValues[3].toInt(); val em = m.groupValues[4].toInt()
                val st = ZonedDateTime.of(d, LocalTime.of(sh % 24, sm), SOFIA)
                var en = if (eh >= 24) ZonedDateTime.of(d.plusDays(1), LocalTime.of(eh - 24, em), SOFIA)
                else ZonedDateTime.of(d, LocalTime.of(eh, em), SOFIA)
                if (!en.isAfter(st)) en = en.plusDays(1) // e.g. 22:00 - 00:00
                out.add(Airing(Slot(sh, if (eh == 0 && em == 0) 24 else eh, show, host ?: ""), st, en))
                i += if (host != null) 3 else 2
                continue
            }
        }
        i++
    }
    return out.sortedBy { it.start }
}

private fun scheduleCache(ctx: Context, lang: String) = File(ctx.filesDir, "schedule_$lang.json")

/** Loads the schedule from the website (or from the last saved copy when offline). Call off the main thread. */
fun loadSchedule(ctx: Context, lang: String) {
    var list: List<Airing> = emptyList()
    var offline = false
    try {
        list = parseSchedule(htmlLines(httpGet(schedulePage(lang))))
    } catch (_: Exception) {}
    if (list.isNotEmpty()) {
        try {
            val a = JSONArray()
            list.forEach { a.put(JSONObject().put("s", it.start.toInstant().toEpochMilli()).put("e", it.end.toInstant().toEpochMilli())
                .put("show", it.slot.show).put("host", it.slot.host)) }
            scheduleCache(ctx, lang).writeText(a.toString())
        } catch (_: Exception) {}
    } else {
        offline = true
        list = try {
            val a = JSONArray(scheduleCache(ctx, lang).readText())
            (0 until a.length()).map { k ->
                val o = a.getJSONObject(k)
                val st = java.time.Instant.ofEpochMilli(o.getLong("s")).atZone(SOFIA)
                val en = java.time.Instant.ofEpochMilli(o.getLong("e")).atZone(SOFIA)
                Airing(Slot(st.hour, if (en.hour == 0) 24 else en.hour, o.getString("show"), o.optString("host")), st, en)
            }
        } catch (_: Exception) { emptyList() }
    }
    Sched.airings = list
    Sched.offline = offline
    Sched.loadedLang = lang
    Sched.loadedAt = System.currentTimeMillis()
    Sched.version.value = Sched.version.value + 1
}

/** Loads the cached copy right away (no network), so screens have something before the website answers. */
fun loadScheduleCache(ctx: Context, lang: String) {
    if (Sched.airings.isNotEmpty() && Sched.loadedLang == lang) return
    try {
        val a = JSONArray(scheduleCache(ctx, lang).readText())
        Sched.airings = (0 until a.length()).map { k ->
            val o = a.getJSONObject(k)
            val st = java.time.Instant.ofEpochMilli(o.getLong("s")).atZone(SOFIA)
            val en = java.time.Instant.ofEpochMilli(o.getLong("e")).atZone(SOFIA)
            Airing(Slot(st.hour, if (en.hour == 0) 24 else en.hour, o.getString("show"), o.optString("host")), st, en)
        }
        Sched.loadedLang = lang
        Sched.version.value = Sched.version.value + 1
    } catch (_: Exception) {}
}

fun nowAndNext(now: ZonedDateTime = ZonedDateTime.now(SOFIA)): Pair<Airing?, Airing?> {
    val all = Sched.airings
    val i = all.indexOfFirst { !now.isBefore(it.start) && now.isBefore(it.end) }
    return if (i < 0) null to all.firstOrNull { it.start.isAfter(now) } else all[i] to all.getOrNull(i + 1)
}

// ---------- English display of Bulgarian names (official Bulgarian transliteration) ----------
private val TRANSLIT = mapOf(
    'а' to "a", 'б' to "b", 'в' to "v", 'г' to "g", 'д' to "d", 'е' to "e", 'ж' to "zh", 'з' to "z", 'и' to "i",
    'й' to "y", 'к' to "k", 'л' to "l", 'м' to "m", 'н' to "n", 'о' to "o", 'п' to "p", 'р' to "r", 'с' to "s",
    'т' to "t", 'у' to "u", 'ф' to "f", 'х' to "h", 'ц' to "ts", 'ч' to "ch", 'ш' to "sh", 'щ' to "sht",
    'ъ' to "a", 'ь' to "y", 'ю' to "yu", 'я' to "ya",
)

/** Writes Cyrillic names in Latin letters, keeping capitals: "Мотел Хентай" -> "Motel Hentay", "МЕГАЧАС" -> "MEGACHAS". */
fun latin(s: String): String {
    if (s.none { it in '\u0400'..'\u04FF' }) return s
    val sb = StringBuilder()
    for ((i, ch) in s.withIndex()) {
        val low = ch.lowercaseChar()
        val m = TRANSLIT[low]
        if (m == null) { sb.append(ch); continue }
        if (!ch.isUpperCase()) { sb.append(m); continue }
        val nextUpper = s.getOrNull(i + 1)?.let { it.isLetter() && it.isUpperCase() } ?: false
        val prevUpper = s.getOrNull(i - 1)?.let { it.isLetter() && it.isUpperCase() } ?: false
        sb.append(if (nextUpper || prevUpper) m.uppercase() else m.replaceFirstChar { it.uppercase() })
    }
    return sb.toString()
}

/** A show or host name as it should appear in the chosen interface language. */
fun shown(s: String, lang: String) = if (lang == "bg") s else latin(s)

// ---------- Podcasts (always read live from radiotangra.com; nothing hard-coded) ----------
data class Episode(val title: String, val page: String, val date: String = "", var mp3: String? = null)

/** The result of loading the list: [offline] is true when the website could not be reached and the last saved list is shown. */
data class EpisodeList(val items: List<Episode>, val offline: Boolean)

private fun httpGet(url: String): String {
    val c = URL(url).openConnection() as HttpURLConnection
    c.connectTimeout = 15000
    c.readTimeout = 20000
    c.setRequestProperty("User-Agent", "Mozilla/5.0 (Android) TangraFanPlayer")
    return try { c.inputStream.bufferedReader().readText() } finally { c.disconnect() }
}

private fun cleanHtml(s: String) = s.replace(Regex("<[^>]+>"), " ")
    .replace(Regex("&#(\\d+);")) { it.groupValues[1].toInt().toChar().toString() }
    .replace("&amp;", "&").replace("&quot;", "\"").replace("&nbsp;", " ")
    .replace(Regex("\\s+"), " ").trim()

private val MONTHS = listOf(
    listOf("януари", "january"), listOf("февруари", "february"), listOf("март", "march"),
    listOf("април", "april"), listOf("май", "may"), listOf("юни", "june"), listOf("юли", "july"),
    listOf("август", "august"), listOf("септември", "september"), listOf("октомври", "october"),
    listOf("ноември", "november"), listOf("декември", "december"),
)
private val DATE_AT_END = Regex("\\s(\\d{1,2})\\s+(\\p{L}+)\\s*$")

/** Splits "TITLE 01 декември" into the title and "01.12". */
private fun splitDate(text: String): Pair<String, String> {
    val m = DATE_AT_END.find(text) ?: return text to ""
    val month = MONTHS.indexOfFirst { m.groupValues[2].lowercase() in it }
    if (month < 0) return text to ""
    return text.substring(0, m.range.first).trim() to "%02d.%02d".format(m.groupValues[1].toInt(), month + 1)
}

private fun podcastPage(lang: String) =
    if (lang == "bg") "https://radiotangra.com/podkast/" else "https://radiotangra.com/en/podcast/"

private fun cacheFile(ctx: Context, lang: String) = File(ctx.filesDir, "podcasts_$lang.json")

/** Reads the current podcast list from the website in the chosen language. Call off the main thread. */
fun fetchEpisodes(ctx: Context, lang: String): EpisodeList {
    try {
        val html = httpGet(podcastPage(lang))
        val path = if (lang == "bg") "podcast" else "en/podcast"
        val re = Regex("<a[^>]+href=\"(?:https?://radiotangra\\.com)?/($path/[^\"#?]+)\"[^>]*>(.*?)</a>", RegexOption.DOT_MATCHES_ALL)
        val seen = LinkedHashMap<String, String>()
        for (m in re.findAll(html)) {
            val link = "https://radiotangra.com/" + m.groupValues[1].trimEnd('/') + "/"
            val text = cleanHtml(m.groupValues[2])
            if (text.length > 3 && !seen.containsKey(link)) seen[link] = text
        }
        val list = seen.map { (link, text) -> val (title, date) = splitDate(text); Episode(title, link, date) }
        if (list.isNotEmpty()) {
            try {
                val a = JSONArray()
                list.forEach { a.put(JSONObject().put("t", it.title).put("p", it.page).put("d", it.date)) }
                cacheFile(ctx, lang).writeText(a.toString())
            } catch (_: Exception) {}
            return EpisodeList(list, false)
        }
    } catch (_: Exception) {}
    // Website not reachable: show the list from the last successful visit, if any.
    return try {
        val a = JSONArray(cacheFile(ctx, lang).readText())
        EpisodeList((0 until a.length()).map { a.getJSONObject(it).let { o -> Episode(o.getString("t"), o.getString("p"), o.optString("d")) } }, true)
    } catch (_: Exception) { EpisodeList(emptyList(), true) }
}

/** The podcast list kept in memory while the app runs. */
private object PodList { @Volatile var lang = ""; @Volatile var list: EpisodeList? = null }

/**
 * The podcast list for [lang]. Reads the website only on first start or a language change,
 * and at most once a day; otherwise uses the saved copy. [force] is the "Try again" button.
 * Call off the main thread.
 */
fun episodes(ctx: Context, lang: String, force: Boolean = false): EpisodeList {
    val file = cacheFile(ctx, lang)
    val fresh = file.exists() && System.currentTimeMillis() - file.lastModified() < 24 * 3600_000L
    if (!force && fresh) {
        PodList.list?.takeIf { PodList.lang == lang }?.let { return it }
        try {
            val a = JSONArray(file.readText())
            val l = EpisodeList((0 until a.length()).map { a.getJSONObject(it).let { o -> Episode(o.getString("t"), o.getString("p"), o.optString("d")) } }, false)
            if (l.items.isNotEmpty()) { PodList.lang = lang; PodList.list = l; return l }
        } catch (_: Exception) {}
    }
    val l = fetchEpisodes(ctx, lang)
    PodList.lang = lang; PodList.list = l
    return l
}

/** Finds the current MP3 link on an episode page, fresh each time it is played. Call off the main thread. */
fun resolveMp3(ep: Episode): String? = try {
    val html = httpGet(ep.page).replace("\\/", "/")
    Regex("https?://[^\"'\\s<>]+?\\.mp3(?:\\?[^\"'\\s<>]*)?").find(html)?.value?.also { ep.mp3 = it }
} catch (e: Exception) { null }

// ---------- Settings ----------
class Prefs(ctx: Context) {
    private val p = ctx.getSharedPreferences("settings", Context.MODE_PRIVATE)
    var lang: String
        get() = p.getString("lang", null) ?: if (Locale.getDefault().language == "bg") "bg" else "en"
        set(v) = p.edit().putString("lang", v).apply()
    var myTime: Boolean
        get() = p.getBoolean("myTime", false)
        set(v) = p.edit().putBoolean("myTime", v).apply()
    var quality: String
        get() = p.getString("quality", "mp3")!!
        set(v) = p.edit().putString("quality", v).apply()
    var rewindMin: Int
        get() = p.getInt("rewindMin", 20)
        set(v) = p.edit().putInt("rewindMin", v).apply()
    var clipMin: Int
        get() = p.getInt("clipMin", 3)
        set(v) = p.edit().putInt("clipMin", v).apply()
    var lockPlayer: Boolean
        get() = p.getBoolean("lockPlayer", true)
        set(v) = p.edit().putBoolean("lockPlayer", v).apply()
    fun pos(url: String) = p.getLong("pos:$url", 0L)
    fun savePos(url: String, ms: Long) = p.edit().putLong("pos:$url", ms).apply()
}

// ---------- Song history ----------
data class Entry(
    val time: Long,
    val remembered: Boolean,
    val title: String,
    val show: String,
    val host: String,
    val clip: String? = null,
    val note: String = "",
)

class History(private val file: File) {
    @Synchronized
    fun all(): List<Entry> = try {
        val a = JSONArray(file.readText())
        (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            Entry(o.getLong("t"), o.optBoolean("r"), o.optString("title"), o.optString("show"),
                o.optString("host"), o.optString("clip").ifEmpty { null }, o.optString("note"))
        }.sortedByDescending { it.time }
    } catch (e: Exception) { emptyList() }

    @Synchronized
    fun save(list: List<Entry>) {
        val a = JSONArray()
        list.forEach {
            a.put(JSONObject().put("t", it.time).put("r", it.remembered).put("title", it.title)
                .put("show", it.show).put("host", it.host).put("clip", it.clip ?: "").put("note", it.note))
        }
        val tmp = File(file.path + ".tmp")
        tmp.writeText(a.toString())
        tmp.renameTo(file)
    }

    fun add(e: Entry) = save(listOf(e) + all())

    fun remove(e: Entry) {
        e.clip?.let { File(it).delete() }
        save(all().filterNot { it.time == e.time && it.title == e.title })
    }

    fun update(old: Entry, new: Entry) = save(all().map { if (it.time == old.time && it.title == old.title) new else it })
}
