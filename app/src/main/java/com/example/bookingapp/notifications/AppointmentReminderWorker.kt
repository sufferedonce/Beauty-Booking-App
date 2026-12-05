package com.example.bookingapp.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.example.bookingapp.R

class AppointmentReminderWorker(
    private val context: Context,
    params: WorkerParameters
) : Worker(context, params) {

    override fun doWork(): Result {
        val serviceName = inputData.getString(KEY_SERVICE_NAME) ?: "Запись"
        val masterName  = inputData.getString(KEY_MASTER_NAME)  ?: ""
        val timeStr     = inputData.getString(KEY_TIME)          ?: ""

        showNotification(serviceName, masterName, timeStr)
        return Result.success()
    }

    private fun showNotification(serviceName: String, masterName: String, time: String) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                ReminderScheduler.CHANNEL_REMINDERS,
                "Напоминания о записях",
                NotificationManager.IMPORTANCE_HIGH
            ).apply { description = "Уведомления за час до приёма" }
            manager.createNotificationChannel(channel)
        }

        val body = buildString {
            append("Сегодня в $time")
            if (masterName.isNotBlank()) append(" · $masterName")
        }

        val notification = NotificationCompat.Builder(context, ReminderScheduler.CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_calendar)
            .setContentTitle("⏰ Напоминание: $serviceName")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        manager.notify(System.currentTimeMillis().toInt(), notification)
    }

    companion object {
        const val KEY_SERVICE_NAME = "service_name"
        const val KEY_MASTER_NAME  = "master_name"
        const val KEY_TIME         = "time"
    }
}
