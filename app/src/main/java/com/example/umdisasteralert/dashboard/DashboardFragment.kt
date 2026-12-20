package com.example.umdisasteralert.dashboard

import android.os.Bundle
import android.content.res.ColorStateList
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.example.umdisasteralert.R
import com.example.umdisasteralert.data.model.HourlyWeather
import com.example.umdisasteralert.data.model.MonitoringSite
import com.example.umdisasteralert.logic.FloodRiskService
import com.example.umdisasteralert.logic.RiskLevel
import com.example.umdisasteralert.utils.CampusTime
import com.example.umdisasteralert.utils.EnvironmentPresentation
import com.example.umdisasteralert.utils.HydrologyPresentation
import com.example.umdisasteralert.viewmodel.EnvironmentState
import com.example.umdisasteralert.viewmodel.EnvironmentViewModel
import com.google.android.material.button.MaterialButton
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class DashboardFragment : Fragment(R.layout.fragment_dashboard) {
    private val environment: EnvironmentViewModel by activityViewModels()
    private val rainRisk = FloodRiskService()
    private var renderedForecast: List<HourlyWeather>? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        renderedForecast = null
        view.findViewById<View>(R.id.dashboardReportButton).setOnClickListener {
            findNavController().navigate(R.id.reportFragment)
        }
        view.findViewById<View>(R.id.dashboardMapButton).setOnClickListener {
            findNavController().navigate(R.id.mapFragment)
        }
        view.findViewById<View>(R.id.dashboardAlertsButton).setOnClickListener {
            findNavController().navigate(R.id.alertsFragment)
        }
        view.findViewById<View>(R.id.dashboardRiverMap).setOnClickListener {
            findNavController().navigate(R.id.mapFragment, Bundle().apply {
                putString("monitoringStation", "nearby")
            })
        }
        view.findViewById<View>(R.id.dashboardRefresh).setOnClickListener {
            if (!environment.refresh(force = true)) {
                Snackbar.make(view, R.string.refresh_recent, Snackbar.LENGTH_SHORT).show()
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { environment.state.collect { render(view, it) } }
                while (true) {
                    environment.refresh()
                    delay(EnvironmentViewModel.REFRESH_INTERVAL_MILLIS)
                }
            }
        }
    }

    private fun render(view: View, state: EnvironmentState) {
        val now = System.currentTimeMillis()
        val weather = state.weather.data
        val air = state.airQuality.data
        val weatherFresh = weather != null && !state.weather.failed &&
            EnvironmentPresentation.isModelTimeFresh(weather.validAtMillis, now, 2 * 3_600_000L)
        val airFresh = air != null && !state.airQuality.failed &&
            EnvironmentPresentation.isModelTimeFresh(air.validAtMillis, now, 3 * 3_600_000L)

        view.findViewById<MaterialButton>(R.id.dashboardRefresh).apply {
            isEnabled = !state.refreshing
            setText(if (state.refreshing) R.string.dashboard_model_updating else R.string.refresh_data)
        }
        view.text(R.id.dashboardDataBadge, when {
            state.refreshing -> getString(R.string.dashboard_model_updating)
            weatherFresh -> getString(R.string.dashboard_model_current)
            weather != null -> getString(R.string.dashboard_model_stale)
            else -> getString(R.string.dashboard_model_offline)
        })
        view.text(R.id.dashboardTemperature, weather?.temperatureC?.let {
            getString(R.string.weather_temp_format, it)
        } ?: getString(R.string.dashboard_temperature_placeholder))
        view.text(R.id.dashboardCondition, if (weather == null && state.refreshing) {
            getString(R.string.dashboard_weather_waiting)
        } else {
            getString(EnvironmentPresentation.weatherDescription(weather?.weatherCode))
        })
        view.findViewById<ImageView>(R.id.dashboardWeatherIcon)
            .setImageResource(EnvironmentPresentation.weatherIcon(weather?.weatherCode))
        val humidity = weather?.humidityPercent?.let { getString(R.string.humidity_format, it) } ?: "—"
        val wind = weather?.windKmH?.let { getString(R.string.wind_format, it) } ?: "—"
        view.text(R.id.dashboardWeatherDetails, getString(R.string.weather_details_format, humidity, wind))
        view.text(R.id.dashboardWeatherTime, weather?.let {
            getString(if (weatherFresh) R.string.weather_time_format else R.string.feed_stale_time,
                CampusTime.dateTime(it.validAtMillis))
        } ?: getString(R.string.dashboard_weather_time_placeholder))

        val completedHour = weather?.completedHour
        val rainfall = completedHour?.precipitationMm
        view.text(R.id.dashboardRainfall, rainfall?.let { getString(R.string.rainfall_format, it) }
            ?: getString(R.string.rainfall_metric_value))
        view.text(R.id.dashboardRainfallTime, completedHour?.let {
            getString(R.string.rainfall_hour_format, CampusTime.hour(it.validAtMillis))
        } ?: getString(R.string.rainfall_metric_unit))
        view.text(R.id.dashboardRainfallStatus, when {
            weatherFresh -> getString(R.string.dashboard_rainfall_source)
            weather != null -> getString(R.string.dashboard_model_stale)
            state.refreshing -> getString(R.string.feed_updating)
            else -> getString(R.string.feed_request_failed)
        })
        renderRisk(view, rainfall, weatherFresh, weather != null)

        view.text(R.id.dashboardAqi, air?.usAqi?.let { getString(R.string.aqi_number_format, it) }
            ?: getString(R.string.air_metric_value))
        view.text(R.id.dashboardAirCategory, air?.usAqi?.let {
            getString(R.string.aqi_category_format, getString(EnvironmentPresentation.aqiCategory(it)))
        } ?: getString(R.string.air_metric_unit))
        val aqiColor = air?.usAqi?.takeIf { airFresh }?.let(EnvironmentPresentation::aqiColor)
            ?: R.color.muted
        view.findViewById<TextView>(R.id.dashboardAirCategory)
            .setTextColor(ContextCompat.getColor(requireContext(), aqiColor))
        view.text(R.id.dashboardAirTime, air?.let {
            getString(if (airFresh) R.string.model_time_short else R.string.feed_stale_time,
                CampusTime.dateTime(it.validAtMillis))
        } ?: getString(if (state.refreshing) R.string.feed_updating else R.string.feed_request_failed))
        view.text(R.id.dashboardPm25, air?.pm25?.let { getString(R.string.pollutant_format, it) }
            ?: getString(R.string.pm_empty))
        view.text(R.id.dashboardPm10, air?.pm10?.let { getString(R.string.pollutant_format, it) }
            ?: getString(R.string.pm_empty))

        renderHydrology(view, state)

        val forecast = weather?.forecast.orEmpty().filter { it.validAtMillis > now }
        renderForecast(view, forecast, weatherFresh)
        view.text(R.id.dashboardWarningStatus,
            EnvironmentPresentation.warningsStatus(requireContext(), state.warnings, state.refreshing))
        view.text(R.id.dashboardWarningDetails,
            EnvironmentPresentation.warningsDetails(requireContext(), state.warnings))
        view.text(R.id.dashboardLastFetch, getString(
            R.string.source_fetch_format,
            fetchTime(state.weather.fetchedAtMillis),
            fetchTime(state.airQuality.fetchedAtMillis),
            fetchTime(state.warnings.fetchedAtMillis),
            fetchTime(state.hydrology.fetchedAtMillis)
        ))
    }

    private fun renderHydrology(view: View, state: EnvironmentState) {
        val feed = state.hydrology
        view.text(R.id.dashboardRiverSummary,
            HydrologyPresentation.summary(requireContext(), feed, state.refreshing))
        val rows = view.findViewById<LinearLayout>(R.id.dashboardRiverRows)
        rows.removeAllViews()
        MonitoringSite.entries.forEach { site ->
            val reading = feed.data?.reading(site)
            val condition = HydrologyPresentation.condition(reading, feed.failed)
            val item = layoutInflater.inflate(R.layout.item_river_gauge, rows, false)
            item.text(R.id.gaugeName, site.stationName)
            item.text(R.id.gaugeDistance, if (site.rainfallOnly) getString(R.string.campus_rain_location)
                else getString(R.string.gauge_distance, HydrologyPresentation.distanceKm(site, reading)))
            item.text(R.id.gaugeValue, HydrologyPresentation.value(requireContext(), reading))
            item.text(R.id.gaugeTime, HydrologyPresentation.time(requireContext(), reading))
            val foreground = ContextCompat.getColor(requireContext(), HydrologyPresentation.color(condition))
            val background = ContextCompat.getColor(requireContext(), HydrologyPresentation.backgroundColor(condition))
            item.findViewById<ImageView>(R.id.gaugeIcon).apply {
                setImageResource(if (site.rainfallOnly) R.drawable.ic_rain else R.drawable.ic_waves)
                imageTintList = ColorStateList.valueOf(foreground)
                backgroundTintList = ColorStateList.valueOf(background)
            }
            item.findViewById<TextView>(R.id.gaugeStatus).apply {
                setText(HydrologyPresentation.status(condition))
                setTextColor(foreground)
                backgroundTintList = ColorStateList.valueOf(background)
            }
            item.setOnClickListener {
                findNavController().navigate(R.id.mapFragment, Bundle().apply {
                    putString("monitoringStation", site.stationId)
                })
            }
            rows.addView(item)
        }
    }

    private fun renderRisk(view: View, rainfall: Double?, weatherFresh: Boolean, hasWeather: Boolean) {
        // Reuse the existing threshold calculation only on the actual completed model hour.
        val level = rainfall?.takeIf { weatherFresh }?.let(rainRisk::calculateRisk)
        val riskLabels = mapOf(
            RiskLevel.LOW to (R.id.riskLow to R.string.risk_low),
            RiskLevel.MEDIUM to (R.id.riskModerate to R.string.risk_moderate),
            RiskLevel.HIGH to (R.id.riskHigh to R.string.risk_high),
            RiskLevel.SEVERE to (R.id.riskCritical to R.string.risk_critical)
        )
        view.text(R.id.dashboardRisk, getString(riskLabels[level]?.second ?: R.string.dashboard_risk_value))
        val (riskColor, riskBackground) = when (level) {
            RiskLevel.LOW -> R.color.green to R.color.green_soft
            RiskLevel.MEDIUM -> R.color.gold_dark to R.color.gold_soft
            RiskLevel.HIGH -> R.color.river_warning to R.color.orange_soft
            RiskLevel.SEVERE -> R.color.danger to R.color.danger_soft
            null -> R.color.muted to R.color.line
        }
        view.findViewById<TextView>(R.id.dashboardRisk).apply {
            setTextColor(ContextCompat.getColor(requireContext(), riskColor))
            backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(requireContext(), riskBackground))
        }
        riskLabels.forEach { (risk, display) ->
            val bar = view.findViewById<View>(display.first)
            bar.setBackgroundResource(if (risk == level) R.drawable.bg_active_risk else 0)
            bar.isSelected = risk == level
        }
        view.text(R.id.dashboardRiskDetail, getString(when {
            level != null -> R.string.risk_detail_hour
            hasWeather && !weatherFresh -> R.string.risk_detail_stale
            else -> R.string.dashboard_risk_detail_placeholder
        }))
    }

    private fun renderForecast(view: View, forecast: List<HourlyWeather>, fresh: Boolean) {
        val row = view.findViewById<LinearLayout>(R.id.dashboardForecastRow)
        view.findViewById<View>(R.id.dashboardForecastScroll).isVisible = forecast.isNotEmpty()
        val note = view.findViewById<TextView>(R.id.dashboardForecastEmpty)
        note.isVisible = forecast.isEmpty() || !fresh
        note.setText(if (forecast.isEmpty()) R.string.forecast_pending else R.string.forecast_stale)
        if (renderedForecast == forecast) return
        renderedForecast = forecast
        row.removeAllViews()
        forecast.forEach { hour ->
            val item = layoutInflater.inflate(R.layout.item_hourly_forecast, row, false)
            item.text(R.id.forecastHour, CampusTime.hour(hour.validAtMillis))
            item.findViewById<ImageView>(R.id.forecastIcon)
                .setImageResource(EnvironmentPresentation.weatherIcon(hour.weatherCode))
            item.text(R.id.forecastTemperature, hour.temperatureC?.let {
                getString(R.string.weather_temp_short_format, it)
            } ?: getString(R.string.forecast_temp_placeholder))
            item.text(R.id.forecastRain, hour.precipitationMm?.let {
                getString(R.string.hourly_rain_format, it)
            } ?: getString(R.string.forecast_rain_placeholder))
            item.text(R.id.forecastProbability, hour.rainProbability?.let {
                getString(R.string.forecast_chance_format, it)
            } ?: getString(R.string.forecast_probability_placeholder))
            row.addView(item)
        }
    }

    private fun fetchTime(millis: Long?): String =
        millis?.let(CampusTime::dateTime) ?: getString(R.string.source_fetch_unavailable)

    private fun View.text(id: Int, value: String) {
        findViewById<TextView>(id).text = value
    }
}
