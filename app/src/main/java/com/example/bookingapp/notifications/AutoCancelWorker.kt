package com.example.bookingapp.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

class AutoCancelWorker(
    private val context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val appointmentId = inputData.getString(KEY_APPOINTMENT_ID) ?: return Result.success()
        val serviceName   = inputData.getString(KEY_SERVICE_NAME)   ?: "Запись"

        val db  = FirebaseFirestore.getInstance()
        val doc = db.collection("appointments").document(appointmentId).get().await()
        val status = doc.getString("status") ?: return Result.success()

        // Отменяем только если всё ещё pending (мастер не ответил)
        if (status == "pending") {
            db.collection("appointments").document(appointmentId)
                .update("status", "cancelled").await()
            notifyClient(appointmentId, serviceName)
        }

        return Result.success()
    }

    private fun notifyClient(appointmentId: String, serviceName: String) {
        ReminderScheduler.showInstantNotification(
            context,
            title = "❌ Запись отменена",
            body  = "«$serviceName» автоматически отменена — мастер не ответил в течение 24 часов. Вы можете записаться повторно."
        )
    }

    companion object {
        const val KEY_APPOINTMENT_ID  = "appointment_id"
        const val KEY_SERVICE_NAME    = "service_name"
        const val TAG_PREFIX          = "auto_cancel_"
    }
}
