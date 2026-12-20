package com.example.umdisasteralert

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.umdisasteralert.data.model.MonitoringSite
import com.example.umdisasteralert.data.repository.HydrologyParser
import com.example.umdisasteralert.utils.GaugeCondition
import com.example.umdisasteralert.utils.HydrologyPresentation
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HydrologyDataTest {
    @Test
    fun currentRiverReadingsUsePublishedLevelSeverityAndTime() {
        val data = HydrologyParser.parse(JSONArray("""
            [
              {
                "station_id":"26413",
                "station_type":"RF,WL",
                "latitude":"3.113333",
                "longitude":"101.67586",
                "clean_water_level":"18.82",
                "wl_severity_level":"Alert",
                "wl_date_time":"21/12/2026 04:15",
                "trend":"Rising",
                "station_status":"ON",
                "wl1_status":"ON",
                "wl2_status":"OFF"
              },
              {
                "station_id":"26350",
                "station_type":"RF,WL",
                "clean_water_level":"19.26",
                "wl_severity_level":"Normal",
                "wl_date_time":"21/12/2026 04:15",
                "station_status":"ON",
                "wl1_status":"OFF",
                "wl2_status":"OFF"
              },
              {
                "station_id":"27901",
                "station_type":"RF,WL",
                "clean_water_level":"-9999",
                "wl_severity_level":"Normal",
                "wl_date_time":"21/12/2026 04:15",
                "station_status":"ON",
                "wl1_status":"ON",
                "wl2_status":"ON"
              },
              {
                "station_id":"26384",
                "station_type":"RF",
                "cum_hourly":"0",
                "rf_date_time":"21/12/2026 04:15",
                "station_status":"ON",
                "rf_status":"ON"
              }
            ]
        """.trimIndent()))

        val bukit = requireNotNull(data.reading(MonitoringSite.BUKIT_PUTRA))
        val now = requireNotNull(bukit.observedAtMillis) + 10 * 60_000L
        assertEquals(18.82, bukit.value)
        assertEquals(3.113333, bukit.latitude, 0.000001)
        assertEquals(GaugeCondition.ALERT, HydrologyPresentation.condition(bukit, false, now))
        assertEquals(GaugeCondition.STALE, HydrologyPresentation.condition(bukit, false, now + 60 * 60_000L))
        assertEquals(GaugeCondition.STALE, HydrologyPresentation.condition(bukit, true, now))

        assertEquals(GaugeCondition.OFFLINE,
            HydrologyPresentation.condition(data.reading(MonitoringSite.ANG_SENG), false, now))
        assertNull(data.reading(MonitoringSite.PENCHALA)?.value)
        assertEquals(GaugeCondition.UNAVAILABLE,
            HydrologyPresentation.condition(data.reading(MonitoringSite.PENCHALA), false, now))
        assertNull(data.reading(MonitoringSite.PETALING)?.value)

        val rainfall = requireNotNull(data.reading(MonitoringSite.CAMPUS_RAIN))
        assertEquals(0.0, rainfall.value)
        assertEquals(GaugeCondition.RAIN, HydrologyPresentation.condition(rainfall, false, now))
        assertEquals(4, data.rivers.size)
    }
}
