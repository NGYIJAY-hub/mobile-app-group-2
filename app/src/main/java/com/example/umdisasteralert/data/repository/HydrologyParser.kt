package com.example.umdisasteralert.data.repository

import com.example.umdisasteralert.data.model.GaugeReading
import com.example.umdisasteralert.data.model.HydrologySnapshot
import com.example.umdisasteralert.data.model.MonitoringSite
import com.example.umdisasteralert.data.model.RiverSeverity
import org.json.JSONArray
import org.json.JSONObject
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * Translates the public map's station feed. The portal publishes the water-level severity
 * and sensor status; the app does not invent a flood threshold or infer flooded campus routes.
 */
object HydrologyParser {
    fun parse(records: JSONArray): HydrologySnapshot {
        val stationById = MonitoringSite.entries.associateBy { it.stationId }
        val bySite = mutableMapOf<MonitoringSite, GaugeReading>()
        for (index in 0 until records.length()) {
            val record = records.optJSONObject(index) ?: continue
            val site = stationById[record.optString("station_id")] ?: continue
            val expectedType = if (site.rainfallOnly) "RF" else "WL"
            if (expectedType !in record.optString("station_type").split(',').map { it.trim() }) continue
            bySite[site] = reading(site, record)
        }
        require(bySite.isNotEmpty()) { "No selected JPS stations found in the feed" }
        return HydrologySnapshot(MonitoringSite.entries.map { bySite[it] ?: GaugeReading(it) })
    }

    private fun reading(site: MonitoringSite, record: JSONObject): GaugeReading {
        val stationOnline = record.optString("station_status").equals("ON", true)
        val sensorOnline = if (site.rainfallOnly) {
            record.optString("rf_status").equals("ON", true)
        } else {
            listOf("wl1_status", "wl2_status", "wl2status").any {
                record.optString(it).equals("ON", true)
            }
        }
        val measurement = record.measurement(if (site.rainfallOnly) "cum_hourly" else "clean_water_level")
            ?.takeIf { !site.rainfallOnly || it >= 0 }
        val timestamp = parseMalaysiaTime(
            record.optString(if (site.rainfallOnly) "rf_date_time" else "wl_date_time")
        )
        val severity = RiverSeverity.entries.firstOrNull {
            it.name.equals(record.optString("wl_severity_level"), ignoreCase = true)
        }
        return GaugeReading(
            site = site,
            latitude = record.optDouble("latitude").takeIf { it.isFinite() && it in -90.0..90.0 }
                ?: site.latitude,
            longitude = record.optDouble("longitude").takeIf { it.isFinite() && it in -180.0..180.0 }
                ?: site.longitude,
            value = measurement,
            observedAtMillis = timestamp,
            online = stationOnline && sensorOnline,
            severity = severity,
            trend = record.optString("trend").takeIf {
                it.isNotBlank() && !it.equals("null", ignoreCase = true)
            }
        )
    }

    private fun JSONObject.measurement(key: String): Double? =
        optDouble(key, Double.NaN).takeIf { it.isFinite() && it != -9999.0 && it != -8888.0 }

    private fun parseMalaysiaTime(value: String): Long? {
        val formatter = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("Asia/Kuala_Lumpur")
            isLenient = false
        }
        val position = ParsePosition(0)
        val date = formatter.parse(value, position) ?: return null
        return date.time.takeIf { position.index == value.length }
    }
}
