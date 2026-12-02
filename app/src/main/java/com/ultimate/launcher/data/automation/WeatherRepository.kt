package com.ultimate.launcher.data.automation

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class Weather(val tempC: Double, val code: Int, val highC: Double, val lowC: Double, val fetchedAt: Long, val isDay: Boolean) {
    val description: String get() = when (code) {
        0 -> "Clear"; 1, 2 -> "Partly cloudy"; 3 -> "Cloudy"; 45, 48 -> "Fog"
        in 51..57 -> "Drizzle"; in 61..67 -> "Rain"; in 71..77 -> "Snow"; in 80..82 -> "Showers"
        in 85..86 -> "Snow showers"; in 95..99 -> "Thunderstorm"; else -> "—"
    }
}

/**
 * Optional weather integration (off by default). Uses the free, key-less open-meteo.com API with
 * a coarse location the user has granted or entered. Results are cached for 30 minutes.
 */
class WeatherRepository(private val context: Context) {
    private val _weather = MutableStateFlow<Weather?>(null)
    val weather: StateFlow<Weather?> = _weather.asStateFlow()
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    fun lastKnownLocation(): Pair<Double, Double>? {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) return null
        val lm = context.getSystemService(LocationManager::class.java)
        return runCatching {
            lm.getProviders(true).mapNotNull { lm.getLastKnownLocation(it) }.maxByOrNull { it.time }?.let { it.latitude to it.longitude }
        }.getOrNull()
    }

    suspend fun refresh(lat: Double, lon: Double, force: Boolean = false) = withContext(Dispatchers.IO) {
        val cur = _weather.value
        if (!force && cur != null && System.currentTimeMillis() - cur.fetchedAt < 30 * 60_000) return@withContext
        runCatching {
            val url = URL("https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,weather_code,is_day&daily=temperature_2m_max,temperature_2m_min&forecast_days=1&timezone=auto")
            val conn = (url.openConnection() as HttpURLConnection).apply { connectTimeout = 8000; readTimeout = 8000 }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val c = json.getJSONObject("current")
            val d = json.getJSONObject("daily")
            _weather.value = Weather(
                c.getDouble("temperature_2m"), c.getInt("weather_code"),
                d.getJSONArray("temperature_2m_max").getDouble(0), d.getJSONArray("temperature_2m_min").getDouble(0),
                System.currentTimeMillis(), c.optInt("is_day", 1) == 1,
            )
            _error.value = null
        }.onFailure { _error.value = "Weather unavailable" }
    }
}
