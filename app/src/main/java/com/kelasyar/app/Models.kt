package com.kelasyar.app

import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

/** One class. [days] use Calendar.DAY_OF_WEEK values. Times are "HH:mm". [end] is "" when not set. */
data class ClassItem(
    val id: String,
    var name: String,
    var url: String,
    var days: List<Int>,
    var start: String,
    var end: String,
    var lead: Int,
    var retry: Boolean,
    var idSel: String,
    var btnSel: String
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("url", url)
        put("days", JSONArray(days))
        put("start", start)
        put("end", end)
        put("lead", lead)
        put("retry", retry)
        put("idSel", idSel)
        put("btnSel", btnSel)
    }

    companion object {
        fun fromJson(o: JSONObject): ClassItem {
            val d = o.optJSONArray("days") ?: JSONArray()
            return ClassItem(
                id = o.getString("id"),
                name = o.optString("name"),
                url = o.optString("url"),
                days = (0 until d.length()).map { d.getInt(it) },
                start = o.optString("start", "08:00"),
                end = o.optString("end", ""),
                lead = o.optInt("lead", 0),
                retry = o.optBoolean("retry", true),
                idSel = o.optString("idSel", ""),
                btnSel = o.optString("btnSel", "")
            )
        }
    }
}

object Times {
    fun parse(hhmm: String): Pair<Int, Int> {
        val p = hhmm.split(":")
        return Pair(p.getOrNull(0)?.toIntOrNull() ?: 0, p.getOrNull(1)?.toIntOrNull() ?: 0)
    }

    private fun at(day: Calendar, hhmm: String): Calendar {
        val (h, m) = parse(hhmm)
        return (day.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, h)
            set(Calendar.MINUTE, m)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }

    /** End of the session that is running now (or ends today), or null when the class has no end time. */
    fun currentEnd(c: ClassItem, nowMs: Long): Long? {
        if (c.end.isBlank()) return null
        for (back in intArrayOf(1, 0)) {
            val day = Calendar.getInstance().apply {
                timeInMillis = nowMs
                add(Calendar.DAY_OF_YEAR, -back)
            }
            val start = at(day, c.start).timeInMillis
            var end = at(day, c.end).timeInMillis
            if (end <= start) end += 24L * 3600 * 1000 // crosses midnight
            if (nowMs < end) return end
        }
        return null
    }
}
