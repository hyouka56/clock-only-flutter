package com.hyouka.clock

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class Alarm(
    val id: Int,
    val hour: Int,
    val minute: Int,
    val label: String,
    val days: List<Int>,
    val enabled: Boolean = true,
)

// Same file and key as the Flutter version, so saved alarms survive the upgrade.
object AlarmStore {
    private const val FILE = "FlutterSharedPreferences"
    private const val KEY = "flutter.clock_alarms_v1"

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun load(context: Context): List<Alarm> = try {
        val items = JSONArray(prefs(context).getString(KEY, null) ?: "[]")
        List(items.length()) { i ->
            val o = items.getJSONObject(i)
            val days = o.optJSONArray("days") ?: JSONArray()
            Alarm(
                o.getInt("id"), o.getInt("hour"), o.getInt("minute"), o.optString("label"),
                List(days.length()) { days.getInt(it) }, o.optBoolean("enabled", true),
            )
        }.sortedBy { it.hour * 60 + it.minute }
    } catch (_: Exception) {
        emptyList()
    }

    fun save(context: Context, alarms: List<Alarm>) {
        val items = JSONArray()
        alarms.forEach {
            items.put(
                JSONObject().put("id", it.id).put("hour", it.hour).put("minute", it.minute)
                    .put("label", it.label).put("days", JSONArray(it.days)).put("enabled", it.enabled),
            )
        }
        prefs(context).edit().putString(KEY, items.toString()).apply()
    }
}
