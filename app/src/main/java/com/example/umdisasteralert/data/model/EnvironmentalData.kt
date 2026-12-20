package com.example.umdisasteralert.data.model

data class HourlyWeather(
    val validAtMillis: Long,
    val temperatureC: Double?,
    val precipitationMm: Double?,
    val rainProbability: Int?,
    val weatherCode: Int?
)

/** Current and short-term model output for the requested campus location. */
data class WeatherSnapshot(
    val validAtMillis: Long,
    val temperatureC: Double?,
    val humidityPercent: Int?,
    val windKmH: Double?,
    val weatherCode: Int?,
    val completedHour: HourlyWeather?,
    val forecast: List<HourlyWeather>
)

data class AirQualitySnapshot(
    val validAtMillis: Long,
    val usAqi: Int?,
    val pm25: Double?,
    val pm10: Double?
)

data class WeatherNotice(
    val heading: String,
    val body: String,
    val instruction: String,
    val validFromMillis: Long,
    val validToMillis: Long
)

/** The warning API contains national notices and can repeat the same advisory. */
data class WeatherNotices(val notices: List<WeatherNotice>) {
    fun activeAt(nowMillis: Long): List<WeatherNotice> =
        notices.filter { nowMillis in it.validFromMillis..it.validToMillis }
            .sortedByDescending { it.validToMillis }
            .distinctBy { it.heading to it.body }
}
