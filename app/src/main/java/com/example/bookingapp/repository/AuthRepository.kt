package com.example.bookingapp.repository

import com.example.bookingapp.model.User
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

class AuthRepository {

    private val auth = FirebaseAuth.getInstance()
    private val db   = FirebaseFirestore.getInstance()

    val currentUser: FirebaseUser?
        get() = auth.currentUser

    /** Регистрация нового пользователя */
    suspend fun register(
        name: String,
        email: String,
        password: String,
        role: String,
        phone: String = "",
        bizName: String = ""
    ): Result<FirebaseUser> {
        return try {
            val result = auth
                .createUserWithEmailAndPassword(email, password)
                .await()
            val firebaseUser = result.user!!

            val user = User(
                uid      = firebaseUser.uid,
                name     = name,
                email    = email,
                phone    = phone,
                role     = role
            )
            db.collection("users")
                .document(firebaseUser.uid)
                .set(user)
                .await()

            // Если бизнес — создаём черновик профиля бизнеса
            if (role == "admin" && bizName.isNotBlank()) {
                val business = mapOf(
                    "ownerId"           to firebaseUser.uid,
                    "name"              to bizName,
                    "rating"            to 0.0,
                    "masterCount"       to 0,
                    "serviceCategories" to emptyList<String>()
                )
                db.collection("businesses")
                    .document()
                    .set(business)
                    .await()
            }

            Result.success(firebaseUser)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** Вход по email и паролю */
    suspend fun login(
        email: String,
        password: String
    ): Result<FirebaseUser> {
        return try {
            val result = auth
                .signInWithEmailAndPassword(email, password)
                .await()
            Result.success(result.user!!)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** Получить роль пользователя из Firestore */
    suspend fun getUserRole(uid: String): String {
        return try {
            val role = db.collection("users")
                .document(uid)
                .get()
                .await()
                .getString("role") ?: "client"

            // Запасная проверка: если роль "client" — смотрим, есть ли документ в masters
            if (role == "client") {
                val isMaster = db.collection("masters").document(uid).get().await().exists()
                if (isMaster) {
                    // Исправляем поле role в users, чтобы в следующий раз не делать лишний запрос
                    try { db.collection("users").document(uid).update("role", "master").await() }
                    catch (_: Exception) {}
                    return "master"
                }
            }

            role
        } catch (e: Exception) {
            "client"
        }
    }

    /** Получить профиль текущего пользователя */
    suspend fun getMyProfile(): Result<User?> {
        return try {
            val uid = currentUser?.uid ?: return Result.success(null)
            val doc = db.collection("users").document(uid).get().await()
            Result.success(doc.toObject(User::class.java))
        } catch (e: Exception) { Result.failure(e) }
    }

    /** Обновить имя, телефон и (опционально) фото */
    suspend fun updateProfile(name: String, phone: String, photoUrl: String = ""): Result<Unit> {
        return try {
            val uid = currentUser?.uid ?: return Result.failure(Exception("Не авторизован"))
            val updates = mutableMapOf<String, Any>("name" to name, "phone" to phone)
            if (photoUrl.isNotBlank()) updates["photoUrl"] = photoUrl
            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: Exception) { Result.failure(e) }
    }

    /** Загрузить статистику клиента (визиты, потраченная сумма) */
    suspend fun getClientStats(): Pair<Int, Double> {
        return try {
            val uid = currentUser?.uid ?: return Pair(0, 0.0)
            val snap = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                .collection("appointments")
                .whereEqualTo("clientId", uid)
                .whereEqualTo("status", "completed")
                .get().await()
            val visits = snap.size()
            val spent  = snap.documents.sumOf { it.getDouble("price") ?: 0.0 }
            Pair(visits, spent)
        } catch (e: Exception) { Pair(0, 0.0) }
    }

    /** Выход */
    fun logout() = auth.signOut()
}