package com.stalker.sensorviewer.ui

import android.content.Context
import com.stalker.sensorviewer.data.SavedSensor
import com.stalker.sensorviewer.data.TimeRange
import org.json.JSONArray
import org.json.JSONObject

class SensorStore(context: Context) {
    private val prefs = context.getSharedPreferences("sensor_viewer", Context.MODE_PRIVATE)

    fun getSensors(): List<SavedSensor> {
        val raw = prefs.getString("sensors", null)
        if (raw != null) {
            return try {
                val arr = JSONArray(raw)
                val list = (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    SavedSensor(o.getString("number"), o.optString("name", ""))
                }.filter { it.number.matches(Regex("\\d+")) }
                    .distinctBy { it.number }
                    .map { it.copy(name = it.name.ifBlank { "Sensor ${it.number}" }) }
                list.ifEmpty { defaults() }
            } catch (e: Exception) {
                defaults()
            }
        }
        // migrate old chip list if present
        val old = prefs.getString("chips", null)
        if (old != null) {
            val numbers = try {
                val arr = JSONArray(old)
                (0 until arr.length()).map { arr.getString(it).substringAfterLast('-') }
                    .filter { it.matches(Regex("\\d+")) }.distinct()
            } catch (e: Exception) { emptyList() }
            if (numbers.isNotEmpty()) {
                val migrated = numbers.map { SavedSensor(it, "Sensor $it") }
                saveSensors(migrated)
                return migrated
            }
        }
        return defaults()
    }

    private fun defaults() = listOf(SavedSensor("3941152", "My Sensor"))

    fun saveSensors(sensors: List<SavedSensor>) {
        val arr = JSONArray()
        sensors.forEach { s ->
            arr.put(JSONObject().put("number", s.number).put("name", s.name))
        }
        prefs.edit().putString("sensors", arr.toString()).apply()
    }

    fun getSelected(): String {
        val sel = prefs.getString("selected", null)
        val sensors = getSensors()
        return if (sel != null && sensors.any { it.number == sel }) sel else sensors.first().number
    }

    fun setSelected(number: String) {
        prefs.edit().putString("selected", number).apply()
    }

    fun getRange(): TimeRange {
        return runCatching { TimeRange.valueOf(prefs.getString("range", "H6") ?: "H6") }
            .getOrDefault(TimeRange.H6)
    }

    fun setRange(range: TimeRange) {
        prefs.edit().putString("range", range.name).apply()
    }
}
