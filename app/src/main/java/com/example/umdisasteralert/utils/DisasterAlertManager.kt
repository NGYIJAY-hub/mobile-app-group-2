package com.example.umdisasteralert.utils

import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.appcompat.app.AlertDialog
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.navigation.NavController
import com.example.umdisasteralert.MainActivity
import com.example.umdisasteralert.R
import com.example.umdisasteralert.data.model.HydrologySnapshot
import com.example.umdisasteralert.data.model.RiverSeverity

object DisasterAlertManager {
    const val CHANNEL_ID = "disaster_alerts"
    private const val NOTIFICATION_ID = 1001

    private var lastNotifiedKey: String? = null
    private var isDialogShowing = false

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = context.getString(R.string.notification_channel_name)
            val descriptionText = context.getString(R.string.notification_channel_desc)
            val importance = NotificationManager.IMPORTANCE_HIGH
            val channel = NotificationChannel(CHANNEL_ID, name, importance).apply {
                description = descriptionText
                enableVibration(true)
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    fun sendDisasterNotification(
        context: Context,
        disasterType: String,
        location: String,
        details: String,
        stationId: String? = null
    ) {
        val key = "$disasterType:$location"
        if (lastNotifiedKey == key) return
        lastNotifiedKey = key

        createNotificationChannel(context)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("disaster_popup", true)
            putExtra("disaster_type", disasterType)
            putExtra("disaster_location", location)
            putExtra("disaster_details", details)
            if (stationId != null) putExtra("monitoringStation", stationId)
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_warning)
            .setContentTitle("⚠️ Alert: $disasterType")
            .setContentText("$disasterType at $location")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("$disasterType is active at $location.\n$details\nTap to view details and safety instructions.")
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, builder.build())
        } catch (_: SecurityException) {
            return
        }
    }

    fun checkAndTriggerAlerts(context: Context, snapshot: HydrologySnapshot?) {
        if (snapshot == null) return
        val prefs = context.getSharedPreferences("alert_preferences", Context.MODE_PRIVATE)
        val elevatedReading = snapshot.rivers.firstOrNull {
            val key = if (it.site.rainfallOnly) "heavy_rain" else "flooding"
            prefs.getBoolean(key, true) &&
                (it.severity == RiverSeverity.DANGER || it.severity == RiverSeverity.WARNING || it.severity == RiverSeverity.ALERT)
        }
        if (elevatedReading != null) {
            val severityLabel = elevatedReading.severity?.name ?: "ELEVATED"
            val disasterType = if (elevatedReading.site.rainfallOnly) "Heavy Rainfall Hazard" else "River Flood Warning ($severityLabel Stage)"
            val location = elevatedReading.site.stationName
            val details = "Water level at $location is ${elevatedReading.value} m."
            sendDisasterNotification(context, disasterType, location, details, elevatedReading.site.stationId)
        }
    }

    fun showEmergencyDialog(
        activity: Activity,
        disasterType: String,
        location: String,
        details: String,
        navController: NavController?
    ) {
        if (isDialogShowing) return
        isDialogShowing = true

        AlertDialog.Builder(activity)
            .setTitle(R.string.disaster_popup_title)
            .setMessage(activity.getString(R.string.disaster_popup_body, disasterType, location, details))
            .setCancelable(false)
            .setPositiveButton(R.string.action_view_map) { _, _ ->
                isDialogShowing = false
                navController?.navigate(R.id.mapFragment)
            }
            .setNegativeButton(R.string.action_safety_guide) { _, _ ->
                isDialogShowing = false
                navController?.navigate(R.id.safetyFragment)
            }
            .setNeutralButton(R.string.dialog_close) { _, _ ->
                isDialogShowing = false
            }
            .show()
    }
}
