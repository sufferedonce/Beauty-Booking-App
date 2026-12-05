package com.example.bookingapp.repository

import com.example.bookingapp.model.Business
import com.example.bookingapp.model.Master
import com.example.bookingapp.model.Review
import com.example.bookingapp.model.Service
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

class BusinessDetailRepository {

    private val db = FirebaseFirestore.getInstance()

    /** Профиль бизнеса */
    suspend fun getBusiness(id: String): Result<Business?> {
        return try {
            val doc = db.collection("businesses")
                .document(id).get().await()
            Result.success(doc.toObject(Business::class.java))
        } catch (e: Exception) { Result.failure(e) }
    }

    /** Мастера бизнеса */
    suspend fun getMasters(businessId: String): Result<List<Master>> {
        return try {
            val snap = db.collection("masters")
                .whereEqualTo("businessId", businessId)
                .get().await()
            Result.success(snap.toObjects(Master::class.java))
        } catch (e: Exception) { Result.failure(e) }
    }

    /** Отзывы бизнеса (последние 20, отсортированные по дате) */
    suspend fun getReviews(businessId: String): Result<List<Review>> = try {
        val snap = db.collection("reviews")
            .whereEqualTo("businessId", businessId)
            .get().await()
        val sorted = snap.toObjects(Review::class.java)
            .sortedByDescending { it.createdAt?.toDate() }
            .take(20)
        Result.success(sorted)
    } catch (e: Exception) { Result.failure(e) }

    /** Услуги бизнеса */
    suspend fun getServices(businessId: String): Result<List<Service>> {
        return try {
            val snap = db.collection("businesses")
                .document(businessId)
                .collection("services")
                .get().await()
            // Фильтруем активные в коде, а не через Firestore-запрос
            // (whereEqualTo требует индекс и может упасть молча)
            val all = snap.toObjects(Service::class.java)
            Result.success(all.filter { it.isActive })
        } catch (e: Exception) { Result.failure(e) }
    }
}