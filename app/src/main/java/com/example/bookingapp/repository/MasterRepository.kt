package com.example.bookingapp.repository

import com.example.bookingapp.model.Appointment
import com.example.bookingapp.model.Master
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.util.Calendar

class MasterRepository {

    private val auth = FirebaseAuth.getInstance()
    private val db   = FirebaseFirestore.getInstance()

    val currentUid get() = auth.currentUser?.uid ?: ""

    /** Получить профиль мастера (по uid) */
    suspend fun getMyProfile(): Result<Master?> {
        return try {
            val doc = db.collection("masters").document(currentUid).get().await()
            Result.success(doc.toObject(Master::class.java))
        } catch (e: Exception) { Result.failure(e) }
    }

    /** Сохранить профиль мастера */
    suspend fun saveProfile(master: Master): Result<Unit> {
        return try {
            db.collection("masters").document(currentUid)
                .set(master.copy(id = currentUid, uid = currentUid)).await()
            Result.success(Unit)
        } catch (e: Exception) { Result.failure(e) }
    }

    /** Все записи этого мастера (с именами клиентов) */
    suspend fun getAppointments(): Result<List<Appointment>> {
        return try {
            val snap = db.collection("appointments")
                .whereEqualTo("masterId", currentUid)
                .get().await()
            val list = snap.toObjects(Appointment::class.java)
                .sortedByDescending { it.dateTime?.seconds }

            // Для онлайн-записей без имени — подтягиваем из users
            val enriched = list.map { appt ->
                if (!appt.isOffline && appt.clientName.isBlank() && appt.clientId.isNotBlank()) {
                    val name = try {
                        db.collection("users").document(appt.clientId).get().await()
                            .getString("name") ?: appt.clientId.take(8)
                    } catch (_: Exception) { appt.clientId.take(8) }
                    appt.copy(clientName = name)
                } else appt
            }
            Result.success(enriched)
        } catch (e: Exception) { Result.failure(e) }
    }

    /** Записи на сегодня */
    suspend fun getTodayAppointments(): Result<List<Appointment>> {
        val all = getAppointments().getOrNull() ?: return Result.success(emptyList())
        val start = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
        }.time
        val end = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59)
        }.time
        val today = all.filter { apt ->
            apt.dateTime != null &&
            !apt.dateTime.toDate().before(start) &&
            !apt.dateTime.toDate().after(end)
        }
        return Result.success(today)
    }

    /** Добавить оффлайн-запись */
    suspend fun addOfflineAppointment(
        clientName: String,
        businessId: String,
        masterName: String,
        serviceName: String,
        price: Double,
        dateTime: Timestamp
    ): Result<Unit> {
        return try {
            val col = db.collection("appointments")
            val id  = col.document().id
            val appt = Appointment(
                id          = id,
                clientId    = "",
                clientName  = clientName,
                businessId  = businessId,
                masterId    = currentUid,
                masterName  = masterName,
                serviceName = serviceName,
                dateTime    = dateTime,
                status      = "confirmed",
                price       = price,
                isOffline   = true
            )
            col.document(id).set(appt).await()
            Result.success(Unit)
        } catch (e: Exception) { Result.failure(e) }
    }

    /** Рабочие часы бизнеса по его id → Pair(start "HH:mm", end "HH:mm") */
    suspend fun getBusinessWorkTime(businessId: String): Pair<String, String> {
        if (businessId.isBlank()) return Pair("08:00", "20:30")
        return try {
            val doc = db.collection("businesses").document(businessId).get().await()
            val start = doc.getString("workTimeStart") ?: "08:00"
            val end   = doc.getString("workTimeEnd")   ?: "20:30"
            Pair(start, end)
        } catch (_: Exception) { Pair("08:00", "20:30") }
    }

    /** Сохранить список заблокированных слотов ("yyyy-MM-dd HH:mm") */
    suspend fun updateBlockedSlots(blockedSlots: List<String>): Result<Unit> {
        return try {
            db.collection("masters").document(currentUid)
                .update("blockedSlots", blockedSlots).await()
            Result.success(Unit)
        } catch (e: Exception) { Result.failure(e) }
    }

    /** Обновить статус записи */
    suspend fun updateStatus(id: String, status: String): Result<Unit> {
        return try {
            db.collection("appointments").document(id)
                .update("status", status).await()
            Result.success(Unit)
        } catch (e: Exception) { Result.failure(e) }
    }
}
