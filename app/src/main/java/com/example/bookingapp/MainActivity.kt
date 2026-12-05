package com.example.bookingapp
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import com.example.bookingapp.auth.WelcomeActivity
import com.example.bookingapp.databinding.ActivityMainBinding
import com.example.bookingapp.notifications.ReminderScheduler
import com.example.bookingapp.repository.AuthRepository
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.launch
class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding
    private val authRepo = AuthRepository()
    private val db = FirebaseFirestore.getInstance()
    private val firestoreListeners = mutableListOf<ListenerRegistration>()
    private val appStartTime = Timestamp.now()
    private val notifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (authRepo.currentUser == null) { goToWelcome(); return }

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        requestNotificationPermission()

        lifecycleScope.launch {
            val uid  = authRepo.currentUser!!.uid
            val role = authRepo.getUserRole(uid)
            setupNavigationForRole(role)
            saveFcmToken(uid)
            setupNotificationListeners(uid, role)
        }
    }
    private fun saveFcmToken(uid: String) {
        FirebaseMessaging.getInstance().token.addOnSuccessListener { token: String ->
            db.collection("users").document(uid)
                .update("fcmToken", token)
                .addOnFailureListener { /* поле может не существовать — создаём */ }
        }
    }
    private fun setupNotificationListeners(uid: String, role: String) {
        ReminderScheduler.ensureChannels(this)
        when (role) {
            "master" -> listenNewAppointmentsForMaster(uid)
            "admin"  -> listenNewAppointmentsForAdmin(uid)
            else     -> listenAppointmentStatusForClient(uid)
        }
    }
    private fun listenNewAppointmentsForMaster(masterUid: String) {
        val reg = db.collection("appointments")
            .whereEqualTo("masterId", masterUid)
            .whereEqualTo("status", "pending")
            .addSnapshotListener { snap, _ ->
                snap?.documentChanges?.forEach { change ->
                    if (change.type.name == "ADDED") {
                        val createdAt = change.document.getTimestamp("dateTime")
                            ?: change.document.getTimestamp("createdAt")
                        // Показываем только для новых записей после запуска приложения
                        if (createdAt != null && createdAt > appStartTime) {
                            val clientName  = change.document.getString("clientName") ?: "Клиент"
                            val serviceName = change.document.getString("serviceName") ?: "Услуга"
                            ReminderScheduler.notifyMasterNewBooking(
                                this, clientName, serviceName,
                                change.document.getTimestamp("dateTime")?.toDate()
                            )
                        }
                    }
                }
            }
        firestoreListeners.add(reg)
    }
    private fun listenNewAppointmentsForAdmin(ownerUid: String) {
        db.collection("businesses")
            .whereEqualTo("ownerId", ownerUid)
            .limit(1)
            .get()
            .addOnSuccessListener { snap ->
                val bizId = snap.documents.firstOrNull()?.id ?: return@addOnSuccessListener
                val reg = db.collection("appointments")
                    .whereEqualTo("businessId", bizId)
                    .whereEqualTo("status", "pending")
                    .addSnapshotListener { aSnap, _ ->
                        aSnap?.documentChanges?.forEach { change ->
                            if (change.type.name == "ADDED") {
                                val createdAt = change.document.getTimestamp("dateTime")
                                    ?: change.document.getTimestamp("createdAt")
                                if (createdAt != null && createdAt > appStartTime) {
                                    val clientName  = change.document.getString("clientName") ?: "Клиент"
                                    val serviceName = change.document.getString("serviceName") ?: "Услуга"
                                    ReminderScheduler.notifyMasterNewBooking(
                                        this, clientName, serviceName,
                                        change.document.getTimestamp("dateTime")?.toDate()
                                    )
                                }
                            }
                        }
                    }
                firestoreListeners.add(reg)
            }
    }
    private fun listenAppointmentStatusForClient(clientUid: String) {
        val reg = db.collection("appointments")
            .whereEqualTo("clientId", clientUid)
            .addSnapshotListener { snap, _ ->
                snap?.documentChanges?.forEach { change ->
                    if (change.type.name == "MODIFIED") {
                        val status = change.document.getString("status") ?: return@forEach
                        val service = change.document.getString("serviceName") ?: "Запись"
                        if (status == "confirmed" || status == "cancelled") {
                            ReminderScheduler.notifyClientStatusChanged(this, service, status)
                        }
                    }
                }
            }
        firestoreListeners.add(reg)
    }
    override fun onDestroy() {
        super.onDestroy()
        firestoreListeners.forEach { it.remove() }
        firestoreListeners.clear()
    }
    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
    private fun setupNavigationForRole(role: String) {
        val navHostFragment = supportFragmentManager
            .findFragmentById(R.id.nav_host_fragment) as NavHostFragment
        val navController = navHostFragment.navController
        val navInflater   = navController.navInflater
        val (navGraph, menuRes) = when (role) {
            "admin"  -> Pair(R.navigation.nav_admin,  R.menu.menu_admin)
            "master" -> Pair(R.navigation.nav_master, R.menu.menu_master)
            else     -> Pair(R.navigation.nav_client, R.menu.menu_client)
        }
        navController.graph = navInflater.inflate(navGraph)
        binding.bottomNav.menu.clear()
        binding.bottomNav.inflateMenu(menuRes)
        binding.bottomNav.setupWithNavController(navController)
        binding.bottomNav.visibility = View.VISIBLE
        setupLogout()
    }
    private fun setupLogout() {
    }
    fun logout() {
        authRepo.logout()
        goToWelcome()
    }
    private fun goToWelcome() {
        startActivity(Intent(this, WelcomeActivity::class.java))
        finishAffinity()
    }
}