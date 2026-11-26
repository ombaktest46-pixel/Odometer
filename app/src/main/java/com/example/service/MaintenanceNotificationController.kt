package com.example.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.R
import com.example.data.TripRepository
import com.example.model.MaintenanceStatus

class MaintenanceNotificationController(
    context: Context,
    private val repository: TripRepository
) {
    private val appContext = context.applicationContext
    private val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private val state = appContext.getSharedPreferences("maintenance_notification_state", Context.MODE_PRIVATE)

    suspend fun evaluate(currentOdometerKm: Double) {
        ensureChannel()
        repository.maintenanceSummariesOnce(currentOdometerKm).forEach { summary ->
            val key = "status_${summary.type.name}"
            val previous = state.getInt(key, MaintenanceStatus.GREEN.ordinal)
            val current = summary.status.ordinal
            if (current > previous && summary.status != MaintenanceStatus.GREEN) {
                manager.notify(
                    2_100 + summary.type.ordinal,
                    NotificationCompat.Builder(appContext, CHANNEL_ID)
                        .setSmallIcon(R.drawable.ic_moto_notification)
                        .setContentTitle("${summary.type.label}: ${summary.status.name.lowercase().replaceFirstChar { it.uppercase() }}")
                        .setContentText("${summary.distanceSinceServiceKm.toInt()} km sejak perawatan • sisa ${summary.remainingKm.toInt()} km")
                        .setStyle(NotificationCompat.BigTextStyle().bigText("Pengingat berbasis jarak/waktu, bukan sensor kondisi fisik. Periksa buku manual kendaraan dan lakukan perawatan bila diperlukan."))
                        .setAutoCancel(true)
                        .setOnlyAlertOnce(true)
                        .build()
                )
            }
            state.edit().putInt(key, current).apply()
        }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Pengingat Maintenance", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Notifikasi threshold kilometer dan waktu perawatan MOTO ODO"
                }
            )
        }
    }

    companion object {
        private const val CHANNEL_ID = "moto_odo_maintenance"
    }
}
