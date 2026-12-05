package com.example.bookingapp.client

import android.content.Intent
import android.os.Bundle
import android.view.animation.DecelerateInterpolator
import androidx.appcompat.app.AppCompatActivity
import com.example.bookingapp.chat.ChatActivity
import com.example.bookingapp.databinding.ActivityBookingSuccessBinding
import com.example.bookingapp.model.Appointment
import com.example.bookingapp.notifications.ReminderScheduler
import com.google.firebase.Timestamp

class BookingSuccessActivity : AppCompatActivity() {

    private lateinit var binding: ActivityBookingSuccessBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityBookingSuccessBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val serviceName    = intent.getStringExtra("service_name")   ?: ""
        val masterName     = intent.getStringExtra("master_name")    ?: ""
        val dateTime       = intent.getStringExtra("date_time")      ?: ""
        val price          = intent.getDoubleExtra("price", 0.0)
        val chatId         = intent.getStringExtra("chat_id")        ?: ""
        val masterUid      = intent.getStringExtra("master_uid")     ?: ""
        val appointmentId  = intent.getStringExtra("appointment_id") ?: ""
        val dateTimeMs     = intent.getLongExtra("date_time_ms", 0L)

        binding.tvServiceName.text = serviceName
        binding.tvMasterName.text  = masterName
        binding.tvDateTime.text    = dateTime
        binding.tvPrice.text       = "${price.toInt()} ₸"

        val clientName = com.google.firebase.auth.FirebaseAuth.getInstance()
            .currentUser?.displayName ?: "Клиент"

        if (appointmentId.isNotBlank() && dateTimeMs > 0) {
            val fakeAppointment = Appointment(
                id          = appointmentId,
                serviceName = serviceName,
                masterName  = masterName,
                dateTime    = Timestamp(java.util.Date(dateTimeMs))
            )
            // Напоминание клиенту за 1 час до
            ReminderScheduler.schedule(this, fakeAppointment)
            // Автоотмена если мастер не ответит за 24 часа
            ReminderScheduler.scheduleAutoCancel(this, appointmentId, serviceName)
            // Уведомление мастеру — новая запись (если мастер открыт на этом устройстве)
            ReminderScheduler.notifyMasterNewBooking(
                this,
                clientName  = clientName,
                serviceName = serviceName,
                dateTime    = java.util.Date(dateTimeMs)
            )
        }

        playEntranceAnimation()
        setupButtons(chatId, masterUid, masterName)
    }

    private fun playEntranceAnimation() {
        val interp = DecelerateInterpolator()

        // Check circle — scale up
        binding.successCircle.animate()
            .scaleX(1f).scaleY(1f)
            .setDuration(400)
            .setInterpolator(interp)
            .start()

        // Title + subtitle
        binding.tvSuccessTitle.animate()
            .alpha(1f).translationY(0f)
            .setStartDelay(300).setDuration(350)
            .setInterpolator(interp).start()

        binding.tvSuccessSubtitle.animate()
            .alpha(1f)
            .setStartDelay(400).setDuration(300)
            .setInterpolator(interp).start()

        // Card
        binding.cardDetails.animate()
            .alpha(1f).translationY(0f)
            .setStartDelay(500).setDuration(350)
            .setInterpolator(interp).start()

        // Buttons
        binding.btnOpenChat.animate()
            .alpha(1f)
            .setStartDelay(650).setDuration(300)
            .setInterpolator(interp).start()

        binding.btnHome.animate()
            .alpha(1f)
            .setStartDelay(720).setDuration(300)
            .setInterpolator(interp).start()
    }

    private fun setupButtons(chatId: String, masterUid: String, masterName: String) {
        binding.btnOpenChat.setOnClickListener {
            startActivity(
                Intent(this, ChatActivity::class.java).apply {
                    putExtra("chat_id",    chatId)
                    putExtra("other_uid",  masterUid)
                    putExtra("other_name", masterName)
                }
            )
            finish()  // закрываем только эту активити, MainActivity остаётся
        }

        binding.btnHome.setOnClickListener {
            finish()  // возвращаемся на главный экран
        }
    }
}
