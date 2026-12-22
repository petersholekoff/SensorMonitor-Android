package com.stalker.sensorviewer.data

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class SensorApi {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    fun fetch(nodeId: String, range: TimeRange): SensorData {
        val safeId = nodeId.trim().replace("'", "")
        val fields = listOf(
            Field("TL", "temperature", true),
            Field("HL", "humidity", true),
            Field("PL", "pressure", true),
            Field("TS", "temperature", false),
            Field("HS", "humidity", false),
            Field("PS", "pressure", false)
        )
        val queries = JSONArray()
        for (f in fields) {
            val q = if (f.latest) {
                "SELECT last(${f.field}) FROM sensors WHERE \"node\" = '$safeId' AND time > now() - 30d"
            } else {
                "SELECT mean(${f.field}) FROM sensors WHERE \"node\" = '$safeId' AND time > ${range.sqlFrom} GROUP BY time(${range.interval}) fill(null)"
            }
            queries.put(JSONObject().apply {
                put("refId", f.ref)
                put("datasource", JSONObject().put("type", "influxdb").put("uid", "zVHIU1WMz"))
                put("rawQuery", true)
                put("query", q)
                put("intervalMs", 60000)
                put("maxDataPoints", 240)
            })
        }
        val payload = JSONObject().apply {
            put("queries", queries)
            put("from", range.grafanaFrom)
            put("to", "now")
        }.toString()

        val request = Request.Builder()
            .url("https://api-rrd.madavi.de:3000/grafana/api/ds/query")
            .post(payload.toRequestBody("application/json".toMediaType()))
            .header("Accept", "application/json")
            .build()

        val body = client.newCall(request).execute().use { response ->
            val text = response.body?.string() ?: throw Exception("Empty response")
            if (!response.isSuccessful) {
                val detail = runCatching {
                    val res = JSONObject(text).optJSONObject("results")
                    res?.keys()?.asSequence()?.mapNotNull { res.optJSONObject(it)?.optString("error") }
                        ?.firstOrNull { it.isNotBlank() }
                }.getOrNull()
                throw Exception(detail ?: "Server error ${response.code}")
            }
            text
        }
        return parse(body)
    }

    private data class Field(val ref: String, val field: String, val latest: Boolean)

    companion object {
        fun parse(body: String): SensorData {
            val results = JSONObject(body).getJSONObject("results")
            fun readings(ref: String): List<Reading> {
                val arr = results.optJSONObject(ref)?.optJSONArray("frames") ?: return emptyList()
                if (arr.length() == 0) return emptyList()
                val values = arr.getJSONObject(0).getJSONObject("data").getJSONArray("values")
                if (values.length() < 2) return emptyList()
                val times = values.getJSONArray(0)
                val vals = values.getJSONArray(1)
                val out = ArrayList<Reading>(times.length())
                for (i in 0 until times.length()) {
                    val v = if (vals.isNull(i)) null else vals.getDouble(i)
                    out.add(Reading(times.getLong(i), v))
                }
                return out
            }
            fun lastValue(ref: String): Pair<Double?, Long?> {
                val r = readings(ref).firstOrNull { it.value != null } ?: return null to null
                return r.value to r.timeMs
            }
            val (tLast, tTime) = lastValue("TL")
            val (hLast, hTime) = lastValue("HL")
            val (pRaw, pTime) = lastValue("PL")
            val latestTime = listOfNotNull(tTime, hTime, pTime).maxOrNull()
            return SensorData(
                latest = Latest(tLast, hLast, pRaw?.let { it / 100.0 }, latestTime),
                temperature = readings("TS"),
                humidity = readings("HS"),
                pressure = readings("PS").map { r -> Reading(r.timeMs, r.value?.let { it / 100.0 }) }
            )
        }
    }
}
