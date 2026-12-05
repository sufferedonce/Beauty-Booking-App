package com.example.bookingapp.repository

import com.example.bookingapp.model.Business
import com.example.bookingapp.model.Service
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

class BusinessRepository {

    private val auth = FirebaseAuth.getInstance()
    private val db   = FirebaseFirestore.getInstance()

    val currentUid get() = auth.currentUser?.uid ?: ""

    /** Сохранить / обновить профиль бизнеса */
    suspend fun saveBusiness(business: Business): Result<String> {
        return try {
            val col = db.collection("businesses")
            val id  = business.id.ifBlank { col.document().id }
            col.document(id).set(business.copy(id = id, ownerId = currentUid)).await()
            Result.success(id)
        } catch (e: Exception) { Result.failure(e) }
    }

    /** Получить профиль бизнеса текущего владельца */
    suspend fun getMyBusiness(): Result<Business?> {
        return try {
            val snap = db.collection("businesses")
                .whereEqualTo("ownerId", currentUid)
                .limit(1)
                .get().await()
            val biz = snap.documents.firstOrNull()
                ?.toObject(Business::class.java)
            Result.success(biz)
        } catch (e: Exception) { Result.failure(e) }
    }

    /** Сохранить список фото (уже загруженных URL) */
    suspend fun updateBusinessPhotos(businessId: String, photos: List<String>): Result<Unit> = try {
        db.collection("businesses").document(businessId)
            .update("photos", photos).await()
        if (photos.isNotEmpty()) {
            db.collection("businesses").document(businessId)
                .update("photoUrl", photos[0]).await()
        }
        Result.success(Unit)
    } catch (e: Exception) { Result.failure(e) }

    /** Добавить услугу в подколлекцию businesses/{id}/services */
    suspend fun addService(businessId: String, service: Service): Result<Unit> {
        return try {
            val col = db.collection("businesses")
                .document(businessId)
                .collection("services")
            val id  = col.document().id
            col.document(id).set(service.copy(id = id)).await()
            // Обновляем список категорий услуг бизнеса
            syncServiceCategories(businessId)
            Result.success(Unit)
        } catch (e: Exception) { Result.failure(e) }
    }

    /** Обновить услугу */
    suspend fun updateService(businessId: String, service: Service): Result<Unit> {
        return try {
            db.collection("businesses")
                .document(businessId)
                .collection("services")
                .document(service.id)
                .set(service).await()
            syncServiceCategories(businessId)
            Result.success(Unit)
        } catch (e: Exception) { Result.failure(e) }
    }

    /** Пересчитывает и сохраняет serviceCategories бизнеса на основе его услуг */
    private suspend fun syncServiceCategories(businessId: String) {
        try {
            val snap = db.collection("businesses").document(businessId)
                .collection("services").get().await()
            val categories = snap.documents
                .mapNotNull { it.getString("serviceCategory") }
                .distinct()
            db.collection("businesses").document(businessId)
                .update("serviceCategories", categories).await()
        } catch (_: Exception) { }
    }

    /** Удалить услугу */
    suspend fun deleteService(businessId: String, serviceId: String): Result<Unit> {
        return try {
            db.collection("businesses")
                .document(businessId)
                .collection("services")
                .document(serviceId)
                .delete().await()
            Result.success(Unit)
        } catch (e: Exception) { Result.failure(e) }
    }

    /** Получить список услуг бизнеса */
    suspend fun getServices(businessId: String): Result<List<Service>> {
        return try {
            val snap = db.collection("businesses")
                .document(businessId)
                .collection("services")
                .get().await()
            val list = snap.toObjects(Service::class.java)
            Result.success(list)
        } catch (e: Exception) { Result.failure(e) }
    }

    /** Добавить мастера к бизнесу */
    suspend fun addMaster(master: com.example.bookingapp.model.Master): Result<Unit> {
        return try {
            val col = db.collection("masters")
            val id  = master.uid.ifBlank { col.document().id }
            col.document(id).set(master.copy(id = id, uid = id)).await()
            // Обновляем роль пользователя → "master", чтобы он видел интерфейс мастера
            if (id.isNotBlank()) {
                try {
                    db.collection("users").document(id)
                        .update("role", "master").await()
                } catch (_: Exception) { }
            }
            // Увеличиваем счётчик мастеров в документе бизнеса
            if (master.businessId.isNotBlank()) {
                db.collection("businesses").document(master.businessId)
                    .update("masterCount", FieldValue.increment(1)).await()
            }
            Result.success(Unit)
        } catch (e: Exception) { Result.failure(e) }
    }

    /** Удалить мастера */
    suspend fun removeMaster(masterId: String, businessId: String = ""): Result<Unit> {
        return try {
            db.collection("masters").document(masterId).delete().await()
            // Возвращаем роль пользователя → "client"
            try {
                db.collection("users").document(masterId)
                    .update("role", "client").await()
            } catch (_: Exception) { }
            // Уменьшаем счётчик мастеров в документе бизнеса
            if (businessId.isNotBlank()) {
                db.collection("businesses").document(businessId)
                    .update("masterCount", FieldValue.increment(-1)).await()
            }
            Result.success(Unit)
        } catch (e: Exception) { Result.failure(e) }
    }

    /** Обновить список услуг мастера */
    suspend fun updateMasterServices(masterId: String, serviceIds: List<String>): Result<Unit> {
        return try {
            db.collection("masters").document(masterId)
                .update("serviceIds", serviceIds).await()
            Result.success(Unit)
        } catch (e: Exception) { Result.failure(e) }
    }

    /** Обновить заблокированные даты мастера (выходные / отпуск) */
    suspend fun updateBlockedDates(masterId: String, dates: List<String>): Result<Unit> {
        return try {
            db.collection("masters").document(masterId)
                .update("blockedDates", dates).await()
            Result.success(Unit)
        } catch (e: Exception) { Result.failure(e) }
    }

    /** Получить мастеров бизнеса */
    suspend fun getMasters(businessId: String): Result<List<com.example.bookingapp.model.Master>> {
        return try {
            val snap = db.collection("masters")
                .whereEqualTo("businessId", businessId)
                .get().await()
            Result.success(snap.toObjects(com.example.bookingapp.model.Master::class.java))
        } catch (e: Exception) { Result.failure(e) }
    }

    /** Средний рейтинг бизнеса — считаем прямо из коллекции reviews */
    suspend fun getBusinessRating(businessId: String): Double {
        if (businessId.isBlank()) return 0.0
        return try {
            val snap = db.collection("reviews")
                .whereEqualTo("businessId", businessId)
                .get().await()
            val ratings = snap.documents.mapNotNull {
                (it.get("rating") as? Number)?.toDouble()
            }
            if (ratings.isEmpty()) 0.0 else ratings.average()
        } catch (_: Exception) { 0.0 }
    }

    /** Найти пользователя по email в коллекции users */
    suspend fun findUserByEmail(email: String): Result<com.example.bookingapp.model.User?> {
        return try {
            val snap = db.collection("users")
                .whereEqualTo("email", email.trim().lowercase())
                .limit(1)
                .get().await()
            val user = snap.documents.firstOrNull()
                ?.toObject(com.example.bookingapp.model.User::class.java)
            Result.success(user)
        } catch (e: Exception) { Result.failure(e) }
    }
}