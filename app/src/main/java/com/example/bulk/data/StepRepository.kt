package com.example.bulk.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class StepEntry(
    val id: Long,
    val dateKey: String,
    val steps: Int,
    val distanceMeters: Float = 0f,
    val durationMs: Long = 0L,
    val source: String = "sensor"
)

data class DayStepSummary(
    val dateKey: String,
    val totalSteps: Int,
    val entries: List<StepEntry>
) {
    val distKm get() = entries.sumOf { it.distanceMeters.toDouble() }.toFloat() / 1000f
    val label get() = friendlyDate(dateKey)
}

class StepRepository(private val context: Context) {

    private val prefs = context.getSharedPreferences("steps_v2", Context.MODE_PRIVATE)
    private val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    fun todayKey(): String = synchronized(fmt) { fmt.format(Date()) }

    fun todayTotal(): Int = entriesFor(todayKey()).sumOf { it.steps }

    fun entriesFor(dateKey: String): List<StepEntry> = loadAll().filter { it.dateKey == dateKey }

    fun addEntry(entry: StepEntry) {
        val list = loadAll().toMutableList()
        list.add(0, entry)
        persist(list)
    }

    /** Merge imported entries: existing ids win, new ids are added. Returns count added. */
    fun merge(imported: List<StepEntry>): Int {
        val existing = loadAll()
        val ids = HashSet<Long>(existing.size)
        existing.forEach { ids.add(it.id) }
        val fresh = imported.filter { it.id !in ids }
        if (fresh.isNotEmpty()) persist((existing + fresh).sortedByDescending { it.id })
        return fresh.size
    }

    fun groupByDay(): List<DayStepSummary> =
        loadAll()
            .groupBy { it.dateKey }
            .entries.sortedByDescending { it.key }
            .map { (key, entries) -> DayStepSummary(key, entries.sumOf { it.steps }, entries) }

    /** Four rolling 7-day windows, oldest first. */
    fun last4Weeks(): List<Pair<String, Int>> {
        val byDay = groupByDay().associateBy { it.dateKey }
        return (3 downTo 0).map { wAgo ->
            val end = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -7 * wAgo) }
            val total = (0 until 7).sumOf { d ->
                val c = end.clone() as Calendar
                c.add(Calendar.DAY_OF_YEAR, -d)
                byDay[keyOf(c.time)]?.totalSteps ?: 0
            }
            val label = when (wAgo) {
                0 -> "This"
                1 -> "-1w"
                else -> "-${wAgo}w"
            }
            label to total
        }
    }

    fun loadAll(): List<StepEntry> {
        synchronized(cacheLock) {
            cache?.let { return it }
            migrateV1IfNeeded()
            val raw = prefs.getString("entries", "[]") ?: "[]"
            val parsed = try {
                val arr = JSONArray(raw)
                List(arr.length()) { i ->
                    val o = arr.getJSONObject(i)
                    StepEntry(
                        id = o.getLong("id"),
                        dateKey = o.getString("date"),
                        steps = o.getInt("steps"),
                        distanceMeters = o.optDouble("dist", 0.0).toFloat(),
                        durationMs = o.optLong("dur", 0L),
                        source = o.optString("src", "sensor")
                    )
                }
            } catch (_: Exception) {
                emptyList()
            }
            cache = parsed
            return parsed
        }
    }

    private fun persist(entries: List<StepEntry>) {
        val arr = JSONArray()
        entries.forEach { e ->
            arr.put(JSONObject().apply {
                put("id", e.id); put("date", e.dateKey); put("steps", e.steps)
                put("dist", e.distanceMeters.toDouble()); put("dur", e.durationMs)
                put("src", e.source)
            })
        }
        prefs.edit().putString("entries", arr.toString()).apply()
        synchronized(cacheLock) { cache = entries }
    }

    private fun migrateV1IfNeeded() {
        if (prefs.getBoolean("migrated_v1", false)) return
        prefs.edit().putBoolean("migrated_v1", true).apply()
        try {
            val old = context.getSharedPreferences("walk_history", Context.MODE_PRIVATE)
            val raw = old.getString("sessions", null) ?: return
            val arr = JSONArray(raw)
            val entries = List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                val date = synchronized(fmt) { fmt.format(Date(o.getLong("startTime"))) }
                StepEntry(
                    id = o.getLong("id"),
                    dateKey = date,
                    steps = o.getInt("steps"),
                    distanceMeters = o.getDouble("dist").toFloat(),
                    durationMs = o.getLong("dur"),
                    source = "sensor"
                )
            }
            if (entries.isNotEmpty()) {
                cache = null
                persist(entries)
            }
        } catch (_: Exception) { }
    }

    private fun keyOf(date: Date): String = synchronized(fmt) { fmt.format(date) }

    companion object {
        private val cacheLock = Any()
        @Volatile private var cache: List<StepEntry>? = null
    }
}

private fun friendlyDate(key: String): String {
    return try {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val d = fmt.parse(key) ?: return key
        val today = fmt.format(Date())
        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        val yesterday = fmt.format(cal.time)
        when (key) {
            today -> "Today"
            yesterday -> "Yesterday"
            else -> SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(d)
        }
    } catch (_: Exception) { key }
}
