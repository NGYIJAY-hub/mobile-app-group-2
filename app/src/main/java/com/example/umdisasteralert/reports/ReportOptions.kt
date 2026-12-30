package com.example.umdisasteralert.reports

import com.example.umdisasteralert.R

internal enum class ReportCategory(val label: Int) {
    FLOODING(R.string.report_category_flooding),
    BLOCKED_DRAIN(R.string.report_category_drain),
    HAZE(R.string.report_category_haze),
    HEAVY_RAIN(R.string.report_category_rain),
    LITTER(R.string.report_category_litter),
    OTHER(R.string.report_category_other);

    companion object {
        fun labelFor(value: String): Int {

            val category = when (value.trim().uppercase()) {
                "FLOOD" -> "FLOODING"
                else -> value.trim().uppercase()
            }

            return entries.firstOrNull {
                it.name == category
            }?.label ?: OTHER.label
        }
    }
}

internal enum class ReportStatus(val label: Int) {
    PENDING(R.string.status_pending),
    VERIFIED(R.string.status_verified),
    REJECTED(R.string.status_rejected),
    RESOLVED(R.string.status_resolved);

    companion object {
        fun labelFor(value: String): Int = entries.firstOrNull { it.name == value }?.label
            ?: R.string.status_unknown
    }
}
