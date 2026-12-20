package com.example.umdisasteralert.utils

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object CampusTime {
    private val zone = TimeZone.getTimeZone("Asia/Kuala_Lumpur")

    fun dateTime(millis: Long): String = format(millis, "d MMM, HH:mm 'MYT'")

    fun hour(millis: Long): String = format(millis, "HH:mm")

    private fun format(millis: Long, pattern: String): String =
        SimpleDateFormat(pattern, Locale.getDefault()).apply {
            timeZone = zone
        }.format(Date(millis))
}
