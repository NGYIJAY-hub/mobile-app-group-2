package com.example.umdisasteralert.utils

import android.content.Context
import android.location.Location
import com.example.umdisasteralert.R
import com.example.umdisasteralert.data.model.GaugeReading
import com.example.umdisasteralert.data.model.HydrologySnapshot
import com.example.umdisasteralert.data.model.MonitoringSite
import com.example.umdisasteralert.data.model.RiverSeverity
import com.example.umdisasteralert.viewmodel.FeedState

enum class GaugeCondition { NORMAL, ALERT, WARNING, DANGER, RAIN, STALE, OFFLINE, UNAVAILABLE }

object HydrologyPresentation {
    const val CAMPUS_LATITUDE = 3.1208
    const val CAMPUS_LONGITUDE = 101.6564

    fun condition(reading: GaugeReading?, failed: Boolean, now: Long = System.currentTimeMillis()): GaugeCondition {
        if (reading?.value == null || reading.observedAtMillis == null) return GaugeCondition.UNAVAILABLE
        if (!reading.online) return GaugeCondition.OFFLINE
        if (failed || now - reading.observedAtMillis !in -5 * 60_000L..60 * 60_000L) return GaugeCondition.STALE
        if (reading.site.rainfallOnly) return GaugeCondition.RAIN
        return when (reading.severity) {
            RiverSeverity.NORMAL -> GaugeCondition.NORMAL
            RiverSeverity.ALERT -> GaugeCondition.ALERT
            RiverSeverity.WARNING -> GaugeCondition.WARNING
            RiverSeverity.DANGER -> GaugeCondition.DANGER
            null -> GaugeCondition.UNAVAILABLE
        }
    }

    fun status(condition: GaugeCondition): Int = when (condition) {
        GaugeCondition.NORMAL -> R.string.gauge_normal
        GaugeCondition.ALERT -> R.string.gauge_alert
        GaugeCondition.WARNING -> R.string.gauge_warning
        GaugeCondition.DANGER -> R.string.gauge_danger
        GaugeCondition.RAIN -> R.string.gauge_rain_observed
        GaugeCondition.STALE -> R.string.gauge_stale
        GaugeCondition.OFFLINE -> R.string.gauge_offline
        GaugeCondition.UNAVAILABLE -> R.string.gauge_unavailable
    }

    fun color(condition: GaugeCondition): Int = when (condition) {
        GaugeCondition.NORMAL -> R.color.green
        GaugeCondition.ALERT -> R.color.gold_dark
        GaugeCondition.WARNING -> R.color.river_warning
        GaugeCondition.DANGER -> R.color.danger
        GaugeCondition.RAIN -> R.color.blue
        else -> R.color.muted
    }

    fun backgroundColor(condition: GaugeCondition): Int = when (condition) {
        GaugeCondition.NORMAL -> R.color.green_soft
        GaugeCondition.ALERT -> R.color.gold_soft
        GaugeCondition.WARNING -> R.color.orange_soft
        GaugeCondition.DANGER -> R.color.danger_soft
        GaugeCondition.RAIN -> R.color.blue_soft
        else -> R.color.line
    }

    fun value(context: Context, reading: GaugeReading?): String =
        reading?.value?.let {
            context.getString(if (reading.site.rainfallOnly) R.string.campus_rain_value else R.string.river_level_value, it)
        } ?: context.getString(R.string.gauge_missing_value)

    fun time(context: Context, reading: GaugeReading?): String = reading?.observedAtMillis?.let {
        context.getString(R.string.gauge_time, CampusTime.dateTime(it))
    } ?: context.getString(R.string.gauge_time_missing)

    fun distanceKm(site: MonitoringSite, reading: GaugeReading?): Float {
        val result = FloatArray(1)
        Location.distanceBetween(CAMPUS_LATITUDE, CAMPUS_LONGITUDE,
            reading?.latitude ?: site.latitude, reading?.longitude ?: site.longitude, result)
        return result[0] / 1000f
    }

    fun summary(context: Context, feed: FeedState<HydrologySnapshot>, refreshing: Boolean): String {
        val snapshot = feed.data ?: return context.getString(
            if (refreshing) R.string.gauge_fetching else R.string.gauge_feed_unavailable)
        val conditions = snapshot.rivers.map { condition(it, feed.failed) }
        val current = conditions.count {
            it in listOf(GaugeCondition.NORMAL, GaugeCondition.ALERT, GaugeCondition.WARNING, GaugeCondition.DANGER)
        }
        val elevated = conditions.count {
            it in listOf(GaugeCondition.ALERT, GaugeCondition.WARNING, GaugeCondition.DANGER)
        }
        return context.getString(R.string.gauge_summary, current, snapshot.rivers.size, elevated)
    }
}
