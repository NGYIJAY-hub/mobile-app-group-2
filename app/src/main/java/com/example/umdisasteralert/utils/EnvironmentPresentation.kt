package com.example.umdisasteralert.utils

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.umdisasteralert.R
import com.example.umdisasteralert.data.model.WeatherNotices
import com.example.umdisasteralert.viewmodel.FeedState
import com.google.android.material.dialog.MaterialAlertDialogBuilder

object EnvironmentPresentation {
    fun weatherDescription(code: Int?): Int = when (code) {
        0 -> R.string.weather_clear
        1 -> R.string.weather_mainly_clear
        2 -> R.string.weather_partly_cloudy
        3 -> R.string.weather_overcast
        45, 48 -> R.string.weather_fog
        51, 53, 55 -> R.string.weather_drizzle
        56, 57, 66, 67 -> R.string.weather_freezing_precip
        61, 63, 65 -> R.string.weather_rain
        71, 73, 75, 77, 85, 86 -> R.string.weather_snow
        80, 81, 82 -> R.string.weather_showers
        95 -> R.string.weather_thunderstorm
        96, 99 -> R.string.weather_thunder_hail
        else -> R.string.weather_unknown
    }

    fun weatherIcon(code: Int?): Int = when (code) {
        0, 1 -> R.drawable.weather_clear
        2 -> R.drawable.weather_partly
        45, 48 -> R.drawable.weather_fog
        51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> R.drawable.weather_rain
        71, 73, 75, 77, 85, 86 -> R.drawable.weather_snow
        95, 96, 99 -> R.drawable.weather_storm
        else -> R.drawable.weather_cloud
    }

    fun aqiCategory(aqi: Int): Int = when {
        aqi <= 50 -> R.string.aqi_good
        aqi <= 100 -> R.string.aqi_moderate
        aqi <= 150 -> R.string.aqi_sensitive
        aqi <= 200 -> R.string.aqi_unhealthy
        aqi <= 300 -> R.string.aqi_very_unhealthy
        else -> R.string.aqi_hazardous
    }

    fun aqiColor(aqi: Int): Int = when {
        aqi <= 50 -> R.color.green
        aqi <= 100 -> R.color.gold_dark
        aqi <= 150 -> R.color.river_warning
        aqi <= 200 -> R.color.danger
        aqi <= 300 -> R.color.violet
        else -> R.color.danger
    }

    fun isModelTimeFresh(validAtMillis: Long, now: Long, maxAgeMillis: Long): Boolean =
        validAtMillis <= now + 15 * 60_000L && now - validAtMillis <= maxAgeMillis

    private fun warningFeedFresh(feed: FeedState<WeatherNotices>, now: Long): Boolean =
        !feed.failed && feed.fetchedAtMillis?.let { now - it in 0..15 * 60_000L } == true

    fun warningsStatus(context: Context, feed: FeedState<WeatherNotices>, refreshing: Boolean): String {
        val now = System.currentTimeMillis()
        val data = feed.data
        return when {
            data == null && refreshing -> context.getString(R.string.warnings_loading)
            data == null -> context.getString(R.string.warnings_offline)
            !warningFeedFresh(feed, now) -> context.getString(R.string.warnings_stale)
            else -> {
                val count = data.activeAt(now).size
                when (count) {
                    0 -> context.getString(R.string.warnings_no_active)
                    1 -> context.getString(R.string.warnings_active_single)
                    else -> context.getString(R.string.warnings_active_count, count)
                }
            }
        }
    }

    fun warningsDetails(context: Context, feed: FeedState<WeatherNotices>): String {
        val scope = context.getString(R.string.warnings_scope)
        return feed.fetchedAtMillis?.let {
            context.getString(R.string.warnings_checked, CampusTime.dateTime(it), scope)
        } ?: scope
    }

    fun showWarnings(context: Context, feed: FeedState<WeatherNotices>) {
        val now = System.currentTimeMillis()
        val data = feed.data
        val message = if (data == null) {
            context.getString(R.string.warnings_dialog_offline)
        } else {
            val active = data.activeAt(now)
            val fresh = warningFeedFresh(feed, now)
            val notices = active.joinToString("\n\n──────────\n\n") { notice ->
                context.getString(
                    R.string.warning_notice_format,
                    notice.heading,
                    CampusTime.dateTime(notice.validFromMillis),
                    CampusTime.dateTime(notice.validToMillis),
                    notice.body,
                    notice.instruction
                )
            }
            when {
                active.isEmpty() && fresh -> context.getString(R.string.warnings_dialog_empty)
                !fresh -> context.getString(R.string.warnings_dialog_last_known) +
                    if (notices.isNotBlank()) "\n\n$notices" else ""
                else -> notices
            }
        }
        MaterialAlertDialogBuilder(context)
            .setTitle(R.string.warnings_dialog_title)
            .setMessage(message)
            .setNeutralButton(R.string.open_met_portal) { _, _ ->
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.met.gov.my/"))
                runCatching { context.startActivity(intent) }
            }
            .setPositiveButton(R.string.dialog_close, null)
            .show()
    }
}
