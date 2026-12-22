package com.stalker.sensorviewer.data

data class SavedSensor(val number: String, val name: String) {
    val nodeId: String get() = "esp8266-$number"
}

enum class TimeRange(val label: String, val grafanaFrom: String, val sqlFrom: String, val interval: String) {
    H6("6H", "now-6h", "now() - 6h", "3m"),
    H24("24H", "now-24h", "now() - 24h", "15m"),
    D7("7D", "now-7d", "now() - 7d", "1h"),
    D30("30D", "now-30d", "now() - 30d", "1d"),
    M6("6M", "now-180d", "now() - 180d", "3d"),
    Y1("1Y", "now-365d", "now() - 365d", "7d")
}

data class Reading(val timeMs: Long, val value: Double?)

data class Latest(val temperature: Double?, val humidity: Double?, val pressure: Double?, val timeMs: Long?)

data class SensorData(
    val latest: Latest,
    val temperature: List<Reading>,
    val humidity: List<Reading>,
    val pressure: List<Reading>
)
