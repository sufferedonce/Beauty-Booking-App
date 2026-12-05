package com.example.bookingapp.repository

import com.example.bookingapp.model.Business
import com.google.firebase.firestore.FieldValue
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

class ClientRepository {

    private val auth = FirebaseAuth.getInstance()
    private val db   = FirebaseFirestore.getInstance()

    /** Имя текущего пользователя из Firestore */
    suspend fun getCurrentUserName(): String {
        return try {
            val uid = auth.currentUser?.uid ?: return "Пользователь"
            db.collection("users")
                .document(uid)
                .get().await()
                .getString("name") ?: "Пользователь"
        } catch (e: Exception) { "Пользователь" }
    }

    /** Все бизнесы */
    suspend fun getAllBusinesses(): Result<List<Business>> {
        return try {
            val snap = db.collection("businesses").get().await()
            Result.success(snap.toObjects(Business::class.java))
        } catch (e: Exception) { Result.failure(e) }
    }

    /** Получить список избранных id бизнесов */
    suspend fun getFavorites(): List<String> {
        return try {
            val uid = auth.currentUser?.uid ?: return emptyList()
            @Suppress("UNCHECKED_CAST")
            db.collection("users").document(uid).get().await()
                .get("favorites") as? List<String> ?: emptyList()
        } catch (_: Exception) { emptyList() }
    }

    /** Добавить / убрать из избранного */
    suspend fun toggleFavorite(businessId: String, add: Boolean) {
        try {
            val uid = auth.currentUser?.uid ?: return
            val ref = db.collection("users").document(uid)
            if (add) ref.update("favorites", FieldValue.arrayUnion(businessId)).await()
            else     ref.update("favorites", FieldValue.arrayRemove(businessId)).await()
        } catch (_: Exception) { }
    }
}