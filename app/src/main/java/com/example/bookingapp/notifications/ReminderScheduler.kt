package com.example.bookingapp.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.*
import com.example.bookingapp.R
import com.example.bookingapp.model.Appointment
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

object ReminderScheduler {

    private val timeFmt = SimpleDateFormat("HH:mm", Locale("ru"))
    private val dateFmt = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale("ru"))

    // ── Каналы уведомлений ─────────────────────────────────────────────────
    const val CHANNEL_REMINDERS = "appointment_reminders"
    const val CHANNEL_STATUS    = "appointment_status"
    const val CHANNEL_NEW_BOOK  = "new_booking"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            listOf(
                NotificationChannel(CHANNEL_REMINDERS, "Напоминания о записях",   NotificationManager.IMPORTANCE_HIGH)
                    .apply { description = "За час до приёма" },
                NotificationChannel(CHANNEL_STATUS,    "Статус записей",          NotificationManager.IMPORTANCE_DEFAULT)
                    .apply { description = "Подтверждение / отмена" },
                NotificationChannel(CHANNEL_NEW_BOOK,  "Новые записи (мастер)",   NotificationManager.IMPORTANCE_HIGH)
                    .apply { description = "Клиент записался к вам" }
            ).forEach { manager.createNotificationChannel(it) }
        }
    }

    // ── Напоминание клиенту за 1 час ──────────────────────────────────────
    fun schedule(context: Context, appointment: Appointment) {
        val appointmentDate = appointment.dateTime?.toDate() ?: return
        val delay = appointmentDate.time - TimeUnit.HOURS.toMillis(1) - Date().time
        if (delay <= 0) return

        val data = workDataOf(
            AppointmentReminderWorker.KEY_SERVICE_NAME to appointment.serviceName,
            AppointmentReminderWorker.KEY_MASTER_NAME  to appointment.masterName,
            AppointmentReminderWorker.KEY_TIME         to timeFmt.format(appointmentDate)
        )

        val request = OneTimeWorkRequestBuilder<AppointmentReminderWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(data)
            .addTag(appointment.id)
            .build()

        WorkManager.getInstance(context)
            .enqueueUniqueWork(appointment.id, ExistingWorkPolicy.REPLACE, request)
    }

    fun cancel(context: Context, appointmentId: String) {
        WorkManager.getInstance(context).cancelUniqueWork(appointmentId)
    }

    // ── Автоотмена через 24ч ──────────────────────────────────────────────
    fun scheduleAutoCancel(context: Context, appointmentId: String, serviceName: String) {
        val data = workDataOf(
            AutoCancelWorker.KEY_APPOINTMENT_ID to appointmentId,
            AutoCancelWorker.KEY_SERVICE_NAME   to serviceName
        )
        val request = OneTimeWorkRequestBuilder<AutoCancelWorker>()
            .setInitialDelay(24, TimeUnit.HOURS)
            .setInputData(data)
            .addTag(AutoCancelWorker.TAG_PREFIX + appointmentId)
            .build()

        WorkManager.getInstance(context)
            .enqueueUniqueWork(
                AutoCancelWorker.TAG_PREFIX + appointmentId,
                ExistingWorkPolicy.REPLACE,
                request
            )
    }

    fun cancelAutoCancel(context: Context, appointmentId: String) {
        WorkManager.getInstance(context)
            .cancelUniqueWork(AutoCancelWorker.TAG_PREFIX + appointmentId)
    }

    // ── Мгновенное уведомление (статус изменился) ─────────────────────────
    fun showInstantNotification(context: Context, title: String, body: String) {
        ensureChannels(context)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notification = NotificationCompat.Builder(context, CHANNEL_STATUS)
            .setSmallIcon(R.drawable.ic_calendar)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()
        manager.notify(System.currentTimeMillis().toInt(), notification)
    }

    // ── Уведомление мастеру: новая запись ─────────────────────────────────
    fun notifyMasterNewBooking(
        context:     Context,
        clientName:  String,
        serviceName: String,
        dateTime:    Date?
    ) {
        ensureChannels(context)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val timeStr = dateTime?.let { dateFmt.format(it) } ?: "—"
        val body = "Клиент: $clientName\nУслуга: $serviceName\nВремя: $timeStr"
        val notification = NotificationCompat.Builder(context, CHANNEL_NEW_BOOK)
            .setSmallIcon(R.drawable.ic_calendar)
            .setContentTitle("📅 Новая запись!")
            .setContentText("$clientName — $serviceName")
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        manager.notify(System.currentTimeMillis().toInt(), notification)
    }

    // ── Уведомление клиенту: статус изменился ─────────────────────────────
    fun notifyClientStatusChanged(
        context:     Context,
        serviceName: String,
        newStatus:   String
    ) {
        val (title, body) = when (newStatus) {
            "confirmed" -> "✅ Запись подтверждена" to "Мастер подтвердил вашу запись на «$serviceName»"
            "cancelled" -> "❌ Запись отменена"     to "К сожалению, запись «$serviceName» была отменена"
            "completed" -> "🎉 Запись завершена"    to "Ваша запись «$serviceName» отмечена как выполненная"
            else        -> return
        }
        showInstantNotification(context, title, body)
    }
}
