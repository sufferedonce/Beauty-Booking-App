package com.example.bookingapp.notifications

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/**
 * Обрабатывает FCM-токены и входящие push-сообщения.
 * Токен сохраняется в Firestore — когда подключите Firebase Blaze,
 * Cloud Functions смогут слать реальные push через этот токен.
 */
class MyFirebaseMessagingService : FirebaseMessagingService() {

    /** Вызывается при обновлении FCM-токена — сохраняем в Firestore */
    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        FirebaseFirestore.getInstance()
            .collection("users").document(uid)
            .update("fcmToken", token)
            .addOnFailureListener { /* не критично */ }
    }

    /** Входящее FCM-сообщение (data payload или notification) */
    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val title = message.notification?.title
            ?: message.data["title"] ?: return
        val body  = message.notification?.body
            ?: message.data["body"]  ?: return
        ReminderScheduler.showInstantNotification(applicationContext, title, body)
    }
}
