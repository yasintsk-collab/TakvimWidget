package com.example.calwidget

import android.content.Context
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate

data class DailyWeather(
    val date: LocalDate,
    val code: Int,
    val minTemp: Int,
    val maxTemp: Int
)

data class WeatherBundle(
    val currentTemp: Int,
    val currentCode: Int,
    val days: Map<LocalDate, DailyWeather>
)

class WeatherRepository(private val context: Context) {

    private val prefs = context.getSharedPreferences("widget_weather_cache", Context.MODE_PRIVATE)

    fun getForecast(
        lat: Double = 39.96,
        lon: Double = 32.58
    ): WeatherBundle? {
        val key = "forecast_${lat}_${lon}"
        val raw = fetch(lat, lon) ?: prefs.getString(key, null) ?: return null
        prefs.edit().putString(key, raw).apply()
        return parse(raw)
    }

    private fun fetch(lat: Double, lon: Double): String? {
        return try {
            val url = URL(
                "https://api.open-meteo.com/v1/forecast" +
                    "?latitude=$lat&longitude=$lon" +
                    "&current=temperature_2m,weather_code" +
                    "&daily=weather_code,temperature_2m_min,temperature_2m_max" +
                    "&timezone=auto&forecast_days=7"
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

    private fun parse(jsonStr: String): WeatherBundle? {
        return try {
            val root = JSONObject(jsonStr)
            val current = root.getJSONObject("current")
            val daily = root.getJSONObject("daily")
            val times = daily.getJSONArray("time")
            val codes = daily.getJSONArray("weather_code")
            val mins = daily.getJSONArray("temperature_2m_min")
            val maxs = daily.getJSONArray("temperature_2m_max")

            val map = LinkedHashMap<LocalDate, DailyWeather>()
            for (i in 0 until times.length()) {
                val date = LocalDate.parse(times.getString(i))
                map[date] = DailyWeather(
                    date = date,
                    code = codes.optInt(i, 0),
                    minTemp = Math.round(mins.optDouble(i, 0.0)).toInt(),
                    maxTemp = Math.round(maxs.optDouble(i, 0.0)).toInt()
                )
            }

            WeatherBundle(
                currentTemp = Math.round(current.optDouble("temperature_2m", 0.0)).toInt(),
                currentCode = current.optInt("weather_code", 0),
                days = map
            )
        } catch (_: Exception) {
            null
        }
    }
}
