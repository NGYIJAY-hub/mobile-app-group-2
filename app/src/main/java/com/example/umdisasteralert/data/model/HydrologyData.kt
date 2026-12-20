package com.example.umdisasteralert.data.model

/** Selected nearby public JPS stations. Coordinates were verified against the live JPS map feed. */
enum class MonitoringSite(
    val stationId: String,
    val shortName: String,
    val stationName: String,
    val latitude: Double,
    val longitude: Double,
    val rainfallOnly: Boolean = false
) {
    BUKIT_PUTRA("26413", "Bukit Putra", "Sg. Klang di Bukit Putra (F2)", 3.113333, 101.675860),
    ANG_SENG("26350", "Jalan Ang Seng", "Sg. Klang di Jalan Ang Seng (F2)", 3.121864, 101.678657),
    PENCHALA("27901", "Jalan 222", "Sg. Penchala di Jalan 222 (F2)", 3.096889, 101.634583),
    PETALING("26519", "Jambatan Petaling", "Sg. Klang di Jambatan Petaling (F2)", 3.080844, 101.663764),
    CAMPUS_RAIN("26384", "UM rain gauge", "Universiti Malaya (F2)", 3.127447, 101.650307, true)
}

enum class RiverSeverity { NORMAL, ALERT, WARNING, DANGER }

data class GaugeReading(
    val site: MonitoringSite,
    val latitude: Double = site.latitude,
    val longitude: Double = site.longitude,
    val value: Double? = null,
    val observedAtMillis: Long? = null,
    val online: Boolean = false,
    val severity: RiverSeverity? = null,
    val trend: String? = null
)

data class HydrologySnapshot(val gauges: List<GaugeReading>) {
    fun reading(site: MonitoringSite): GaugeReading? = gauges.firstOrNull { it.site == site }

    val rivers: List<GaugeReading>
        get() = gauges.filterNot { it.site.rainfallOnly }
}
