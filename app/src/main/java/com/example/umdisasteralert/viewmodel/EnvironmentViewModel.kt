package com.example.umdisasteralert.viewmodel

import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.umdisasteralert.data.model.AirQualitySnapshot
import com.example.umdisasteralert.data.model.HydrologySnapshot
import com.example.umdisasteralert.data.model.WeatherNotices
import com.example.umdisasteralert.data.model.WeatherSnapshot
import com.example.umdisasteralert.data.repository.EnvironmentalRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FeedState<T>(
    val data: T? = null,
    val fetchedAtMillis: Long? = null,
    val failed: Boolean = false
)

data class EnvironmentState(
    val weather: FeedState<WeatherSnapshot> = FeedState(),
    val airQuality: FeedState<AirQualitySnapshot> = FeedState(),
    val warnings: FeedState<WeatherNotices> = FeedState(),
    val hydrology: FeedState<HydrologySnapshot> = FeedState(),
    val refreshing: Boolean = false
)

class EnvironmentViewModel : ViewModel() {
    private val repository = EnvironmentalRepository()
    private val mutableState = MutableStateFlow(EnvironmentState())
    val state = mutableState.asStateFlow()

    private var refreshJob: Job? = null
    private var lastAttemptMillis: Long? = null
    private var lastHydrologyAttemptMillis: Long? = null

    fun refresh(force: Boolean = false): Boolean {
        val now = SystemClock.elapsedRealtime()
        if (refreshJob?.isActive == true) return false
        val previousAttempt = lastAttemptMillis
        val interval = if (force) 15_000L else REFRESH_INTERVAL_MILLIS
        if (previousAttempt != null && now - previousAttempt < interval) return false

        lastAttemptMillis = now
        val lastHydrology = lastHydrologyAttemptMillis
        val refreshHydrology = force || lastHydrology == null || mutableState.value.hydrology.failed ||
            now - lastHydrology >= HYDROLOGY_INTERVAL_MILLIS
        if (refreshHydrology) lastHydrologyAttemptMillis = now
        mutableState.update { it.copy(refreshing = true) }
        refreshJob = viewModelScope.launch {
            coroutineScope {
                launch {
                    val result = request(mutableState.value.weather, repository::getWeather)
                    mutableState.update { it.copy(weather = result) }
                }
                launch {
                    val result = request(mutableState.value.airQuality, repository::getAirQuality)
                    mutableState.update { it.copy(airQuality = result) }
                }
                launch {
                    val result = request(mutableState.value.warnings, repository::getWeatherNotices)
                    mutableState.update { it.copy(warnings = result) }
                }
                if (refreshHydrology) launch {
                    val result = request(mutableState.value.hydrology, repository::getHydrology)
                    mutableState.update { it.copy(hydrology = result) }
                }
            }
            mutableState.update { it.copy(refreshing = false) }
        }
        return true
    }

    private suspend fun <T> request(previous: FeedState<T>, fetch: suspend () -> T): FeedState<T> {
        return try {
            FeedState(data = fetch(), fetchedAtMillis = System.currentTimeMillis())
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (exception: Exception) {
            Log.w("AwasUMEnvironment", "Unable to refresh environmental feed", exception)
            previous.copy(failed = true)
        }
    }

    companion object {
        const val REFRESH_INTERVAL_MILLIS = 5 * 60 * 1_000L
        private const val HYDROLOGY_INTERVAL_MILLIS = 15 * 60 * 1_000L
    }
}
