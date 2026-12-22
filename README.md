# Sensor Monitor

Minimal Android 9+ app for visualizing SensorCommunity ESP8266 sensor data (temperature, humidity, pressure) with native charts and a saved list of named sensors.

- Kotlin + Jetpack Compose + OkHttp
- Time ranges: 6H, 24H, 7D, 30D, 6M, 1Y
- Data source: SensorCommunity Grafana/InfluxDB API (`api-rrd.madavi.de:3000`)
- No ads, no trackers, no Google Play Services, no account
- License: MIT

## Build

```bash
export ANDROID_HOME=/path/to/android-sdk
./gradlew assembleRelease
```

## Download

Signed release APK: https://github.com/petersholekoff/SensorMonitor-Android/releases/download/v1.0/SensorMonitor-release.apk
