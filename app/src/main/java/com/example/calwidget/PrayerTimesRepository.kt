package com.example.calwidget

import android.content.Context
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate

data class PrayerTimes(
    val fajr: String,
    val sunrise: String,
    val dhuhr: String,
    val asr: String,
    val maghrib: String,
    val isha: String
)

class PrayerTimesRepository(private val context: Context) {

    private val prefs = context.getSharedPreferences("widget_prayer_cache", Context.MODE_PRIVATE)

    fun getTodayTimes(
        lat: Double = 39.96,
        lon: Double = 32.58,
        method: Int = 13
    ): PrayerTimes? {
        val today = LocalDate.now().toString()
        val cacheKey = "prayer_${today}_${lat}_${lon}_$method"
        val raw = fetch(today, lat, lon, method) ?: prefs.getString(cacheKey, null) ?: return null
        prefs.edit().putString(cacheKey, raw).apply()
        return parse(raw)
    }

    private fun fetch(date: String, lat: Double, lon: Double, method: Int): String? {
        return try {
            val url = URL(
                "https://api.aladhan.com/v1/timings/$date" +
                    "?latitude=$lat&longitude=$lon&method=$method"
            )
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 5000
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            body
        } catch (_: Exception) {
            null
        }
    }

    private fun parse(jsonStr: String): PrayerTimes? {
        return try {
            val timings = JSONObject(jsonStr)
                .getJSONObject("data")
                .getJSONObject("timings")
            PrayerTimes(
                fajr = timings.optString("Fajr", "06:30").take(5),
                sunrise = timings.optString("Sunrise", "08:00").take(5),
                dhuhr = timings.optString("Dhuhr", "13:00").take(5),
                asr = timings.optString("Asr", "15:30").take(5),
                maghrib = timings.optString("Maghrib", "17:43").take(5),
                isha = timings.optString("Isha", "19:05").take(5)
            )
        } catch (_: Exception) {
            null
        }
    }
}
