package com.example.bookingapp.repository

import com.example.bookingapp.model.Message
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await

data class Chat(
    val id:              String    = "",
    val participants:    List<String> = emptyList(),
    val lastMessage:     String    = "",
    val lastMessageTime: Timestamp? = null,
    val otherUserName:   String    = "",  // заполняется на UI-уровне
    val otherPhotoUrl:   String    = ""   // заполняется на UI-уровне
)

class ChatRepository {

    private val auth = FirebaseAuth.getInstance()
    private val db   = FirebaseFirestore.getInstance()

    val currentUid get() = auth.currentUser?.uid ?: ""

    /**
     * Получить или создать чат между двумя пользователями.
     * chatId = отсортированное объединение двух uid, чтобы
     * одна и та же пара всегда давала один и тот же документ.
     */
    fun getChatId(uid1: String, uid2: String): String {
        return listOf(uid1, uid2).sorted().joinToString("_")
    }

    /** Убеждаемся что документ чата существует и содержит обоих участников */
    suspend fun ensureChatExists(chatId: String, uid1: String, uid2: String) {
        if (uid1.isBlank() || uid2.isBlank()) return
        val ref = db.collection("chats").document(chatId)
        val doc = ref.get().await()
        if (!doc.exists()) {
            // Создаём документ с обоими участниками
            ref.set(
                mapOf(
                    "id"              to chatId,
                    "participants"    to listOf(uid1, uid2),
                    "lastMessage"     to "",
                    "lastMessageTime" to Timestamp.now()
                )
            ).await()
        } else {
            // Документ есть — восстанавливаем участников если они сломались
            ref.update("participants", FieldValue.arrayUnion(uid1, uid2)).await()
        }
    }

    /** Отправить сообщение */
    suspend fun sendMessage(chatId: String, text: String): Result<Unit> {
        return try {
            val msgCol = db.collection("chats")
                .document(chatId)
                .collection("messages")
            val msgId  = msgCol.document().id
            val msg = Message(
                id        = msgId,
                senderId  = currentUid,
                text      = text.trim(),
                timestamp = Timestamp.now(),
                isRead    = false
            )
            msgCol.document(msgId).set(msg).await()

            // Обновляем только lastMessage/lastMessageTime — participants НЕ трогаем!
            // participants управляется исключительно через ensureChatExists()
            db.collection("chats").document(chatId).set(
                mapOf(
                    "lastMessage"     to text.trim(),
                    "lastMessageTime" to Timestamp.now()
                ),
                SetOptions.merge()
            ).await()
            Result.success(Unit)
        } catch (e: Exception) { Result.failure(e) }
    }

    /**
     * Подписка на сообщения в реальном времени (Firestore snapshot listener).
     * Возвращает ListenerRegistration — его нужно отменить в onStop/onDestroyView.
     */
    fun listenMessages(
        chatId: String,
        onUpdate: (List<Message>) -> Unit
    ): ListenerRegistration {
        return db.collection("chats")
            .document(chatId)
            .collection("messages")
            .orderBy("timestamp", Query.Direction.ASCENDING)
            .addSnapshotListener { snap, _ ->
                val msgs = snap?.toObjects(Message::class.java) ?: emptyList()
                onUpdate(msgs)
            }
    }

    /** Получить список чатов текущего пользователя в реальном времени.
     *  Сортировка выполняется в памяти — избегаем составного индекса Firestore
     *  (whereArrayContains + orderBy требует индекс, без него запрос падает молча). */
    fun listenChats(onUpdate: (List<Chat>) -> Unit): ListenerRegistration {
        return db.collection("chats")
            .whereArrayContains("participants", currentUid)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    android.util.Log.e("ChatRepo", "listenChats error: ${error.message}")
                    return@addSnapshotListener
                }
                val chats = (snap?.toObjects(Chat::class.java) ?: emptyList())
                    .sortedByDescending { it.lastMessageTime?.toDate() }
                onUpdate(chats)
            }
    }

    /** Пометить сообщения как прочитанные */
    suspend fun markAsRead(chatId: String) {
        if (chatId.isBlank()) return
        try {
            // Только по isRead=false — без whereNotEqualTo (требует составной индекс)
            val unread = db.collection("chats")
                .document(chatId)
                .collection("messages")
                .whereEqualTo("isRead", false)
                .get().await()

            // Фильтруем чужие сообщения в коде
            val toMark = unread.documents.filter { it.getString("senderId") != currentUid }

            val batch = db.batch()
            toMark.forEach { doc -> batch.update(doc.reference, "isRead", true) }
            if (toMark.isNotEmpty()) batch.commit().await()
        } catch (e: Exception) {
            // Не критично — не блокируем работу чата
        }
    }

    /**
     * Имя и фото для отображения в списке чатов.
     * Порядок: бизнес (если uid — владелец) → users → masters
     * Возвращает Pair(displayName, photoUrl)
     */
    suspend fun getDisplayNameAndPhoto(uid: String): Pair<String, String> {
        if (uid.isBlank()) return Pair("Пользователь", "")
        return try {
            // 1. Проверяем является ли uid владельцем бизнеса
            val bizSnap = db.collection("businesses")
                .whereEqualTo("ownerId", uid)
                .limit(1)
                .get().await()
            val bizDoc = bizSnap.documents.firstOrNull()
            if (bizDoc != null) {
                val name  = bizDoc.getString("name")     ?: "Бизнес"
                val photo = bizDoc.getString("photoUrl") ?: ""
                return Pair(name, photo)
            }
            // 2. Проверяем users (клиент)
            val userSnap  = db.collection("users").document(uid).get().await()
            val userName  = userSnap.getString("name")     ?: ""
            val userPhoto = userSnap.getString("photoUrl") ?: ""
            if (userName.isNotBlank()) return Pair(userName, userPhoto)
            // 3. Проверяем masters
            val masterSnap  = db.collection("masters").document(uid).get().await()
            val masterName  = masterSnap.getString("name")     ?: "Пользователь"
            val masterPhoto = masterSnap.getString("photoUrl") ?: ""
            Pair(masterName, masterPhoto)
        } catch (e: Exception) { Pair("Пользователь", "") }
    }

    /** Имя пользователя по uid */
    suspend fun getUserName(uid: String): String {
        return try {
            db.collection("users").document(uid)
                .get().await()
                .getString("name") ?: "Пользователь"
        } catch (e: Exception) { "Пользователь" }
    }

    /** Телефон собеседника по uid — проверяем users, затем masters */
    suspend fun getUserPhone(uid: String): String {
        if (uid.isBlank()) return ""
        return try {
            val userPhone = db.collection("users").document(uid)
                .get().await().getString("phone") ?: ""
            if (userPhone.isNotBlank()) return userPhone
            db.collection("masters").document(uid)
                .get().await().getString("phone") ?: ""
        } catch (e: Exception) { "" }
    }

    /**
     * Фото собеседника по uid:
     * 1. photoUrl из users
     * 2. photoUrl из masters
     * 3. photoUrl бизнеса (логотип), если есть businessId в мастере
     */
    suspend fun getUserPhotoUrl(uid: String): String {
        if (uid.isBlank()) return ""
        return try {
            val userSnap  = db.collection("users").document(uid).get().await()
            val userPhoto = userSnap.getString("photoUrl") ?: ""
            if (userPhoto.isNotBlank()) return userPhoto

            val masterSnap  = db.collection("masters").document(uid).get().await()
            val masterPhoto = masterSnap.getString("photoUrl") ?: ""
            if (masterPhoto.isNotBlank()) return masterPhoto

            val businessId = masterSnap.getString("businessId") ?: ""
            if (businessId.isNotBlank()) {
                db.collection("businesses").document(businessId)
                    .get().await().getString("photoUrl") ?: ""
            } else ""
        } catch (e: Exception) { "" }
    }
}