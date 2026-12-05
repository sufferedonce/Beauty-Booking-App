package com.example.bookingapp.repository

import com.example.bookingapp.model.Appointment
import com.example.bookingapp.model.Business
import com.example.bookingapp.model.Service
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

class AppointmentRepository {

    private val auth = FirebaseAuth.getInstance()
    private val db   = FirebaseFirestore.getInstance()

    val currentUid get() = auth.currentUser?.uid ?: ""

    suspend fun getAllBusinesses(): Result<List<Business>> = try {
        val snap = db.collection("businesses").get().await()
        Result.success(snap.toObjects(Business::class.java))
    } catch (e: Exception) { Result.failure(e) }

    suspend fun getServices(businessId: String): Result<List<Service>> = try {
        val snap = db.collection("businesses").document(businessId)
            .collection("services").whereEqualTo("isActive", true).get().await()
        Result.success(snap.toObjects(Service::class.java))
    } catch (e: Exception) { Result.failure(e) }

    suspend fun createAppointment(
        businessId: String, masterId: String, masterName: String,
        service: Service, dateTime: Timestamp, paymentMethod: String
    ): Result<String> = try {
        // Получаем имя текущего клиента
        val clientName = try {
            db.collection("users").document(currentUid).get().await()
                .getString("name") ?: ""
        } catch (_: Exception) { "" }

        // Проверяем: включено ли автоподтверждение у мастера
        val autoConfirm = try {
            db.collection("masters").document(masterId).get().await()
                .getBoolean("autoConfirm") ?: false
        } catch (_: Exception) { false }

        val initialStatus = if (autoConfirm) "confirmed" else "pending"

        val col = db.collection("appointments")
        val id  = col.document().id
        col.document(id).set(
            Appointment(
                id              = id,
                clientId        = currentUid,
                clientName      = clientName,
                businessId      = businessId,
                masterId        = masterId,
                masterName      = masterName,
                serviceId       = service.id,
                serviceName     = service.name,
                dateTime        = dateTime,
                status          = initialStatus,
                price           = service.price,
                durationMinutes = service.durationMinutes
            )
        ).await()
        Result.success(id)
    } catch (e: Exception) { Result.failure(e) }

    /** Записи клиента — все */
    suspend fun getClientAppointments(): Result<List<Appointment>> = try {
        val snap = db.collection("appointments")
            .whereEqualTo("clientId", currentUid)
            .get().await()
        // Сортируем в коде — orderBy + whereEqualTo требует составной индекс Firestore
        val sorted = snap.toObjects(Appointment::class.java)
            .sortedByDescending { it.dateTime?.toDate() }
        Result.success(sorted)
    } catch (e: Exception) {
        android.util.Log.e("AppointmentRepo", "getClientAppointments failed: ${e.message}")
        Result.failure(e)
    }

    /** Предстоящие записи клиента (pending + confirmed) */
    suspend fun getClientUpcoming(): Result<List<Appointment>> = try {
        val all = getClientAppointments().getOrNull() ?: emptyList()
        Result.success(all.filter { it.status == "pending" || it.status == "confirmed" })
    } catch (e: Exception) { Result.failure(e) }

    /** История записей клиента (completed + cancelled) */
    suspend fun getClientHistory(): Result<List<Appointment>> = try {
        val all = getClientAppointments().getOrNull() ?: emptyList()
        Result.success(all.filter { it.status == "completed" || it.status == "cancelled" })
    } catch (e: Exception) { Result.failure(e) }

    suspend fun getBusinessAppointments(businessId: String): Result<List<Appointment>> = try {
        val snap = db.collection("appointments")
            .whereEqualTo("businessId", businessId)
            .get().await()
        val sorted = snap.toObjects(Appointment::class.java)
            .sortedByDescending { it.dateTime?.toDate() }
        Result.success(sorted)
    } catch (e: Exception) { Result.failure(e) }

    suspend fun getMasterAppointments(masterId: String): Result<List<Appointment>> = try {
        val snap = db.collection("appointments")
            .whereEqualTo("masterId", masterId)
            .get().await()
        val sorted = snap.toObjects(Appointment::class.java)
            .sortedBy { it.dateTime?.toDate() }
        Result.success(sorted)
    } catch (e: Exception) { Result.failure(e) }

    suspend fun addOfflineAppointment(appointment: Appointment): Result<Unit> = try {
        val col = db.collection("appointments")
        val id  = col.document().id
        col.document(id).set(appointment.copy(id = id)).await()
        Result.success(Unit)
    } catch (e: Exception) { Result.failure(e) }

    /**
     * Возвращает список слотов (HH:mm), которые НЕЛЬЗЯ выбрать для новой услуги
     * длительностью [newServiceDuration] минут.
     *
     * Алгоритм: слот S заблокирован, если новая запись [S, S+newD]
     * пересекается с существующей [T, T+D]:  S < T+D  AND  S+newD > T
     */
    suspend fun getBusySlots(
        masterId: String,
        date: java.util.Calendar,
        newServiceDuration: Int = 60
    ): Result<List<String>> {
        return try {
        // Проверяем, заблокирована ли эта дата у мастера (выходной / отпуск)
        val dateKey = "%04d-%02d-%02d".format(
            date.get(java.util.Calendar.YEAR),
            date.get(java.util.Calendar.MONTH) + 1,
            date.get(java.util.Calendar.DAY_OF_MONTH)
        )
        val masterDoc = db.collection("masters").document(masterId).get().await()
        @Suppress("UNCHECKED_CAST")
        val blockedDates = (masterDoc.get("blockedDates") as? List<String>) ?: emptyList()
        @Suppress("UNCHECKED_CAST")
        val masterBlockedSlots = (masterDoc.get("blockedSlots") as? List<String>) ?: emptyList()
        if (dateKey in blockedDates) {
            // Весь день заблокирован — возвращаем все возможные слоты как занятые
            val allSlots = (0..47).map { i -> "%02d:%02d".format(i / 2, if (i % 2 == 0) 0 else 30) }
            return Result.success(allSlots)
        }
        // Слоты, вручную заблокированные мастером на эту дату ("yyyy-MM-dd HH:mm")
        val manualBlocked = masterBlockedSlots
            .filter { it.startsWith(dateKey) }
            .mapNotNull { it.substringAfter(" ", "").takeIf { t -> t.isNotBlank() } }

        val snap = db.collection("appointments")
            .whereEqualTo("masterId", masterId)
            .get().await()

        val startOfDay = (date.clone() as java.util.Calendar).apply {
            set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0);      set(java.util.Calendar.MILLISECOND, 0)
        }
        val endOfDay = (date.clone() as java.util.Calendar).apply {
            set(java.util.Calendar.HOUR_OF_DAY, 23); set(java.util.Calendar.MINUTE, 59)
        }

        // Активные записи на этот день
        val existing = snap.toObjects(Appointment::class.java)
            .filter { apt ->
                apt.status != "cancelled" && apt.status != "completed" &&
                apt.dateTime != null &&
                !apt.dateTime.toDate().before(startOfDay.time) &&
                !apt.dateTime.toDate().after(endOfDay.time)
            }

        // Строим список занятых интервалов [startMs, endMs]
        val intervals = existing.map { apt ->
            val startMs = apt.dateTime!!.toDate().time
            val endMs   = startMs + apt.durationMinutes * 60_000L
            Pair(startMs, endMs)
        }

        // Все возможные 30-минутные слоты дня (00:00–23:30)
        val allSlotsMs = mutableListOf<Long>()
        val slotCal = startOfDay.clone() as java.util.Calendar
        while (slotCal.before(endOfDay)) {
            allSlotsMs.add(slotCal.timeInMillis)
            slotCal.add(java.util.Calendar.MINUTE, 30)
        }

        val newDurationMs = newServiceDuration * 60_000L

        // Слот S заблокирован, если [S, S+newD] пересекает любой [T, T+D]
        val blocked = allSlotsMs.filter { slotMs ->
            val slotEnd = slotMs + newDurationMs
            intervals.any { (t, tEnd) -> slotMs < tEnd && slotEnd > t }
        }.map { ms ->
            val c = java.util.Calendar.getInstance().also { it.timeInMillis = ms }
            "%02d:%02d".format(
                c.get(java.util.Calendar.HOUR_OF_DAY),
                c.get(java.util.Calendar.MINUTE)
            )
        }

        // Объединяем: занятые записями + вручную заблокированные мастером
        Result.success((blocked + manualBlocked).distinct())
        } catch (e: Exception) { Result.failure(e) }
    }

    suspend fun updateStatus(appointmentId: String, status: String): Result<Unit> = try {
        db.collection("appointments").document(appointmentId)
            .update("status", status).await()
        Result.success(Unit)
    } catch (e: Exception) { Result.failure(e) }

    suspend fun updateDateTime(appointmentId: String, newDateTime: Timestamp): Result<Unit> = try {
        db.collection("appointments").document(appointmentId)
            .update("dateTime", newDateTime).await()
        Result.success(Unit)
    } catch (e: Exception) { Result.failure(e) }

    /** Клиент отправляет отзыв */
    suspend fun submitReview(
        appointmentId: String,
        businessId:    String,
        rating:        Int,
        comment:       String
    ): Result<Unit> = try {
        val batch = db.batch()

        // Помечаем запись как проверенную
        batch.update(
            db.collection("appointments").document(appointmentId),
            mapOf("isReviewed" to true)
        )

        // Получаем имя клиента и masterId из записи
        val apptDoc  = db.collection("appointments").document(appointmentId).get().await()
        val clientName = apptDoc.getString("clientName") ?: ""
        val masterId   = apptDoc.getString("masterId")   ?: ""

        // Сохраняем отзыв (включаем masterId для рейтинга мастера)
        val reviewRef = db.collection("reviews").document()
        batch.set(reviewRef, mapOf(
            "id"            to reviewRef.id,
            "appointmentId" to appointmentId,
            "businessId"    to businessId,
            "masterId"      to masterId,
            "clientId"      to currentUid,
            "clientName"    to clientName,
            "rating"        to rating,
            "comment"       to comment,
            "createdAt"     to Timestamp.now()
        ))

        batch.commit().await()

        // Пересчитываем рейтинг бизнеса и мастера
        recalculateBusinessRating(businessId)
        if (masterId.isNotBlank()) recalculateMasterRating(masterId)

        Result.success(Unit)
    } catch (e: Exception) { Result.failure(e) }

    private suspend fun recalculateBusinessRating(businessId: String) {
        try {
            val snap = db.collection("reviews")
                .whereEqualTo("businessId", businessId).get().await()
            val ratings = snap.documents.mapNotNull { (it.get("rating") as? Number)?.toDouble() }
            if (ratings.isEmpty()) return
            val avg = Math.round(ratings.average() * 10.0) / 10.0
            db.collection("businesses").document(businessId)
                .update(mapOf("rating" to avg, "reviewCount" to ratings.size)).await()
        } catch (_: Exception) { }
    }

    private suspend fun recalculateMasterRating(masterId: String) {
        try {
            val snap = db.collection("reviews")
                .whereEqualTo("masterId", masterId).get().await()
            val ratings = snap.documents.mapNotNull { (it.get("rating") as? Number)?.toDouble() }
            if (ratings.isEmpty()) return
            val avg = Math.round(ratings.average() * 10.0) / 10.0
            db.collection("masters").document(masterId)
                .update(mapOf("rating" to avg, "reviewCount" to ratings.size)).await()
        } catch (_: Exception) { }
    }
}
