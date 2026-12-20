package com.example.umdisasteralert

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.umdisasteralert.data.repository.EnvironmentalRepository
import com.example.umdisasteralert.utils.EnvironmentPresentation
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EnvironmentalDataTest {
    @Test
    fun weatherUsesCompletedHourAndKeepsForecastSeparate() {
        val weather = EnvironmentalRepository.parseWeather(JSONObject("""
            {
              "current": {
                "time": 1800000900,
                "temperature_2m": 25.3,
                "relative_humidity_2m": 91,
                "wind_speed_10m": 6.4,
                "weather_code": 61
              },
              "hourly": {
                "time": [1799996400,1800000000,1800003600,1800007200],
                "temperature_2m": [25.5,25.3,26.0,26.5],
                "precipitation": [2.4,0.0,1.2,null],
                "precipitation_probability": [45,20,65,null],
                "weather_code": [61,3,80,null]
              }
            }
        """.trimIndent()))

        assertEquals(25.3, weather.temperatureC)
        assertEquals(0.0, weather.completedHour?.precipitationMm)
        assertEquals(1800000000000L, weather.completedHour?.validAtMillis)
        assertEquals(2, weather.forecast.size)
        assertEquals(1.2, weather.forecast.first().precipitationMm)
        assertNull(weather.forecast.last().precipitationMm)
        assertNull(weather.forecast.last().rainProbability)
    }

    @Test
    fun airQualityPreservesMissingPollutantsAndLabelsUsIndex() {
        val air = EnvironmentalRepository.parseAirQuality(JSONObject("""
            {
              "current": {
                "time": 1800000000,
                "us_aqi": 74,
                "pm2_5": 13.5,
                "pm10": null
              }
            }
        """.trimIndent()))

        assertEquals(74, air.usAqi)
        assertEquals(13.5, air.pm25)
        assertNull(air.pm10)
        assertEquals(R.string.aqi_moderate, EnvironmentPresentation.aqiCategory(74))
        assertEquals(R.string.aqi_sensitive, EnvironmentPresentation.aqiCategory(101))
    }

    @Test
    fun activeNoticesIgnoreExpiredNoAdvisoryAndDuplicateRecords() {
        val feed = EnvironmentalRepository.parseNotices(JSONArray("""
            [
              {
                "heading_en": "CONTINUOUS RAIN WARNING",
                "text_en": "Rain in an affected region",
                "instruction_en": "",
                "valid_from": "2026-12-20T00:00:00",
                "valid_to": "2026-12-22T00:00:00"
              },
              {
                "heading_en": "CONTINUOUS RAIN WARNING",
                "text_en": "Rain in an affected region",
                "valid_from": "2026-12-20T00:00:00",
                "valid_to": "2026-12-22T00:00:00"
              },
              {
                "heading_en": "No Advisory",
                "valid_from": null,
                "valid_to": null
              },
              {
                "heading_en": "OLD WARNING",
                "text_en": "Expired",
                "valid_from": "2026-12-17T00:00:00",
                "valid_to": "2026-12-18T00:00:00"
              }
            ]
        """.trimIndent()))
        val activeTime = feed.notices.first().validFromMillis + 3_600_000L
        assertEquals(1, feed.activeAt(activeTime).size)
        assertTrue(feed.activeAt(feed.notices.first().validToMillis + 1).isEmpty())
    }

    @Test
    fun staleModelTimeIsNotTreatedAsCurrent() {
        val valid = 1800000000000L
        assertTrue(EnvironmentPresentation.isModelTimeFresh(valid, valid + 60_000, 7_200_000))
        assertFalse(EnvironmentPresentation.isModelTimeFresh(valid, valid + 7_200_001, 7_200_000))
        assertFalse(EnvironmentPresentation.isModelTimeFresh(valid, valid - 3_600_000, 7_200_000))
    }
}
