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

// ---------- Weekly schedule (Sofia time, from radiotangra.com/programata) ----------
data class Slot(val start: Int, val end: Int, val show: String, val host: String)

private const val V = "Васил Върбанов"
private const val P = "Мони Панчев"
private const val B = "Александър Бояджиев"
private const val A = "Андрей Владов от Лондон"
private const val R = "Васко Райков"
private const val N = "Насо Русков"
private const val S = "Д-р Стифенщайн"
private const val VS = "Велислав Стоянов"
private const val K = "КЕДЪРА и КОКО 100"
private const val M = "МА-ШИ-НА-ТА!"
private const val L = "Mr. Live"

val SCHEDULE: Map<DayOfWeek, List<Slot>> = mapOf(
    DayOfWeek.MONDAY to listOf(Slot(0, 2, "Мотел Хентай", N), Slot(2, 4, "Тангра Метъл Шок", V), Slot(4, 6, "Пришълецът 2112", R), Slot(6, 8, "Rockenroll", P), Slot(8, 10, "Джитбол", K), Slot(10, 12, "Brazz Jamboree", VS), Slot(12, 16, "MALL Върбанов", V), Slot(16, 18, "Мегачас", A), Slot(18, 20, "Мотел Хентай", N), Slot(20, 22, "Automatic for the People!", M), Slot(22, 24, "Мегачас", A)),
    DayOfWeek.TUESDAY to listOf(Slot(0, 2, "Тангра Метъл Шок", V), Slot(2, 4, "Мотел Хентай", N), Slot(4, 6, "Necronomicon", S), Slot(6, 10, "MALL Върбанов", V), Slot(10, 12, "Мегачас", A), Slot(12, 16, "MALL Върбанов", V), Slot(16, 18, "Panic Attack", B), Slot(18, 20, "Тангра Метъл Шок", V), Slot(20, 22, "Automatic for the People!", M), Slot(22, 24, "Panic Attack", B)),
    DayOfWeek.WEDNESDAY to listOf(Slot(0, 2, "Мегачас", A), Slot(2, 4, "Тангра Метъл Шок", V), Slot(4, 6, "Tangra Mega Live", L), Slot(6, 10, "MALL Върбанов", V), Slot(10, 12, "Panic Attack", B), Slot(12, 16, "MALL Върбанов", V), Slot(16, 18, "Rockenroll", P), Slot(18, 20, "Мегачас", A), Slot(20, 22, "Necronomicon", S), Slot(22, 24, "Rockenroll", P)),
    DayOfWeek.THURSDAY to listOf(Slot(0, 2, "Panic Attack", B), Slot(2, 4, "Мегачас", A), Slot(4, 6, "Тангра Метъл Шок", V), Slot(6, 10, "MALL Върбанов", V), Slot(10, 12, "Rockenroll", P), Slot(12, 14, "Tangra Top 40", V), Slot(14, 16, "Тангра Метъл Шок", V), Slot(16, 18, "Пришълецът 2112", R), Slot(18, 20, "Panic Attack", B), Slot(20, 22, "Тангра Метъл Шок", V), Slot(22, 24, "Пришълецът 2112", R)),
    DayOfWeek.FRIDAY to listOf(Slot(0, 2, "Rockenroll", P), Slot(2, 4, "Panic Attack", B), Slot(4, 6, "Мегачас", A), Slot(6, 8, "Tangra Top 40", V), Slot(8, 10, "Panic Attack", B), Slot(10, 12, "Пришълецът 2112", R), Slot(12, 14, "Джитбол", K), Slot(14, 16, "Brazz Jamboree", VS), Slot(16, 18, "Мотел Хентай", N), Slot(18, 20, "Джитбол", L), Slot(20, 22, "Brazz Jamboree", VS), Slot(22, 24, "Мотел Хентай", N)),
    DayOfWeek.SATURDAY to listOf(Slot(0, 2, "Пришълецът 2112", R), Slot(2, 4, "Rockenroll", P), Slot(4, 6, "Panic Attack", B), Slot(6, 10, "Мегачас", A), Slot(10, 12, "Пришълецът 2112", A), Slot(12, 14, "Джитбол", K), Slot(14, 16, "Brazz Jamboree", VS), Slot(16, 18, "Rockenroll", P), Slot(18, 20, "Necronomicon", S), Slot(20, 22, "Пришълецът 2112", R), Slot(22, 24, "Tangra Mega Live", L)),
    DayOfWeek.SUNDAY to listOf(Slot(0, 2, "Necronomicon", S), Slot(2, 4, "Пришълецът 2112", R), Slot(4, 6, "Rockenroll", P), Slot(6, 8, "Panic Attack", B), Slot(8, 10, "Brazz Jamboree", VS), Slot(10, 12, "Мотел Хентай", N), Slot(12, 16, "Джитбол", K), Slot(16, 18, "Тангра Метъл Шок", V), Slot(18, 20, "Джитбол", K), Slot(20, 22, "Мотел Хентай", N), Slot(22, 24, "Мегачас", A)),
)

/** One show placed at real instants this week. */
data class Airing(val slot: Slot, val start: ZonedDateTime, val end: ZonedDateTime)

/** All shows of the current Sofia week (plus next Monday, for "up next" on Sunday night). */
fun weekAirings(now: ZonedDateTime = ZonedDateTime.now(SOFIA)): List<Airing> {
    val monday = now.withZoneSameInstant(SOFIA).toLocalDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val out = ArrayList<Airing>()
    for (d in 0..7) {
        val date: LocalDate = monday.plusDays(d.toLong())
        for (s in SCHEDULE[date.dayOfWeek].orEmpty()) {
            val st = ZonedDateTime.of(date, LocalTime.of(s.start, 0), SOFIA)
            val en = if (s.end >= 24) ZonedDateTime.of(date.plusDays(1), LocalTime.MIDNIGHT, SOFIA)
            else ZonedDateTime.of(date, LocalTime.of(s.end, 0), SOFIA)
            out.add(Airing(s, st, en))
        }
    }
    return out
}

fun nowAndNext(now: ZonedDateTime = ZonedDateTime.now(SOFIA)): Pair<Airing?, Airing?> {
    val all = weekAirings(now)
    val i = all.indexOfFirst { !now.isBefore(it.start) && now.isBefore(it.end) }
    return if (i < 0) null to all.firstOrNull { it.start.isAfter(now) } else all[i] to all.getOrNull(i + 1)
}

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
