package com.example.umdisasteralert.data.repository

import com.example.umdisasteralert.data.model.AirQualitySnapshot
import com.example.umdisasteralert.data.model.HourlyWeather
import com.example.umdisasteralert.data.model.HydrologySnapshot
import com.example.umdisasteralert.data.model.WeatherNotice
import com.example.umdisasteralert.data.model.WeatherNotices
import com.example.umdisasteralert.data.model.WeatherSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * Public, keyless feeds for non-commercial use. The point is the approximate UM campus centre,
 * rather than the device's location, and readings are model estimates for that geographic grid.
 */
class EnvironmentalRepository {
    suspend fun getWeather(): WeatherSnapshot = withContext(Dispatchers.IO) {
        parseWeather(JSONObject(request(WEATHER_URL)))
    }

    suspend fun getAirQuality(): AirQualitySnapshot = withContext(Dispatchers.IO) {
        parseAirQuality(JSONObject(request(AIR_QUALITY_URL)))
    }

    suspend fun getWeatherNotices(): WeatherNotices = withContext(Dispatchers.IO) {
        parseNotices(JSONArray(request(WARNINGS_URL)))
    }

    suspend fun getHydrology(): HydrologySnapshot = withContext(Dispatchers.IO) {
        HydrologyParser.parse(JSONArray(request(HYDROLOGY_URL)))
    }

    private fun request(url: String): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 12_000
            connection.readTimeout = 15_000
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("User-Agent", "AwasUM-Student-Project/1.0")
            val status = connection.responseCode
            if (status !in 200..299) throw IOException("HTTP $status")
            return connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        private const val CAMPUS_QUERY = "latitude=3.1208&longitude=101.6564"
        private const val CAMPUS_TIME = "timezone=Asia%2FKuala_Lumpur&timeformat=unixtime"
        private const val WEATHER_URL = "https://api.open-meteo.com/v1/forecast?$CAMPUS_QUERY" +
            "&current=temperature_2m,relative_humidity_2m,weather_code,wind_speed_10m" +
            "&hourly=temperature_2m,precipitation,precipitation_probability,weather_code" +
            "&forecast_hours=7&past_hours=1&temperature_unit=celsius&wind_speed_unit=kmh" +
            "&precipitation_unit=mm&$CAMPUS_TIME"
        private const val AIR_QUALITY_URL = "https://air-quality-api.open-meteo.com/v1/air-quality?$CAMPUS_QUERY" +
            "&current=us_aqi,pm2_5,pm10&domains=cams_global&$CAMPUS_TIME"
        private const val WARNINGS_URL = "https://api.data.gov.my/weather/warning?limit=100"
        private const val HYDROLOGY_URL = "https://publicinfobanjir.water.gov.my/wp-content/themes/enlighten/data/latestreadingstrend.json"

        internal fun parseWeather(response: JSONObject): WeatherSnapshot {
            val current = response.getJSONObject("current")
            val validAt = current.getLong("time") * 1_000L
            require(validAt > 0) { "Missing weather valid time" }

            val hourly = response.optJSONObject("hourly")
            val times = hourly?.optJSONArray("time")
            val rows = if (hourly == null || times == null) emptyList() else {
                (0 until times.length()).mapNotNull { index ->
                    val seconds = times.optLong(index, 0)
                    if (seconds <= 0) return@mapNotNull null
                    HourlyWeather(
                        validAtMillis = seconds * 1_000L,
                        temperatureC = hourly.optJSONArray("temperature_2m")?.finiteAt(index),
                        precipitationMm = hourly.optJSONArray("precipitation")?.finiteAt(index)
                            ?.takeIf { it >= 0 },
                        rainProbability = hourly.optJSONArray("precipitation_probability")
                            ?.finiteAt(index)?.toInt()?.takeIf { it in 0..100 },
                        weatherCode = hourly.optJSONArray("weather_code")?.finiteAt(index)?.toInt()
                    )
                }.sortedBy { it.validAtMillis }
            }

            // Open-Meteo hourly precipitation is the total for the preceding hour.
            val completedHour = rows.lastOrNull { it.validAtMillis <= validAt }
                ?.takeIf { validAt - it.validAtMillis < 3_600_000L }

            val snapshot = WeatherSnapshot(
                validAtMillis = validAt,
                temperatureC = current.finite("temperature_2m"),
                humidityPercent = current.finite("relative_humidity_2m")?.toInt()?.takeIf { it in 0..100 },
                windKmH = current.finite("wind_speed_10m")?.takeIf { it >= 0 },
                weatherCode = current.finite("weather_code")?.toInt(),
                completedHour = completedHour,
                forecast = rows.filter { it.validAtMillis > validAt }.take(6)
            )
            require(snapshot.temperatureC != null || snapshot.weatherCode != null ||
                snapshot.completedHour?.precipitationMm != null) { "No usable weather readings" }
            return snapshot
        }

        internal fun parseAirQuality(response: JSONObject): AirQualitySnapshot {
            val current = response.getJSONObject("current")
            val validAt = current.getLong("time") * 1_000L
            require(validAt > 0) { "Missing air-quality valid time" }

            val snapshot = AirQualitySnapshot(
                validAtMillis = validAt,
                usAqi = current.finite("us_aqi")?.takeIf { it >= 0 }?.toInt(),
                pm25 = current.finite("pm2_5")?.takeIf { it >= 0 },
                pm10 = current.finite("pm10")?.takeIf { it >= 0 }
            )
            require(snapshot.usAqi != null || snapshot.pm25 != null || snapshot.pm10 != null) {
                "No usable air-quality readings"
            }
            return snapshot
        }

        internal fun parseNotices(response: JSONArray): WeatherNotices {
            val notices = (0 until response.length()).mapNotNull { index ->
                val item = response.optJSONObject(index)
                    ?: throw JSONException("Invalid warning record")
                val from = parseMalaysiaTime(item.optString("valid_from"))
                val to = parseMalaysiaTime(item.optString("valid_to"))
                // The feed also contains "No Advisory" records with null validity dates.
                val heading = item.optString("heading_en").ifBlank {
                    item.optString("heading_bm")
                }
                if (from == null && to == null && heading.equals("No Advisory", ignoreCase = true)) {
                    return@mapNotNull null
                }
                if (from == null || to == null || to < from || heading.isBlank()) {
                    throw JSONException("Warning record has invalid validity details")
                }
                WeatherNotice(
                    heading = heading,
                    body = item.optString("text_en").ifBlank { item.optString("text_bm") },
                    instruction = item.optString("instruction_en").ifBlank { item.optString("instruction_bm") },
                    validFromMillis = from,
                    validToMillis = to
                )
            }
            return WeatherNotices(notices)
        }

        private fun parseMalaysiaTime(value: String): Long? {
            val formatter = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("Asia/Kuala_Lumpur")
                isLenient = false
            }
            val position = ParsePosition(0)
            val date = formatter.parse(value, position) ?: return null
            return date.time.takeIf { position.index == value.length }
        }

        private fun JSONObject.finite(name: String): Double? =
            optDouble(name, Double.NaN).takeIf { it.isFinite() }

        private fun JSONArray.finiteAt(index: Int): Double? =
            optDouble(index, Double.NaN).takeIf { it.isFinite() }
    }
}
