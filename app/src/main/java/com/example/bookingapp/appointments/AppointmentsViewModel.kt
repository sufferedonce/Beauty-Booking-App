package com.example.bookingapp.appointments

import android.content.Context
import androidx.lifecycle.*
import com.example.bookingapp.model.Appointment
import com.example.bookingapp.notifications.ReminderScheduler
import com.example.bookingapp.repository.AppointmentRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.launch

class AppointmentsViewModel : ViewModel() {

    private val repo = AppointmentRepository()
    private val db   = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    private var statusListener: ListenerRegistration? = null

    // Кэш статусов — чтобы показывать уведомление только при изменении
    private val knownStatuses = mutableMapOf<String, String>()
    private var listenerStarted = false

    private val _upcomingAppointments = MutableLiveData<List<Appointment>>(emptyList())
    val upcomingAppointments: LiveData<List<Appointment>> = _upcomingAppointments

    private val _historyAppointments  = MutableLiveData<List<Appointment>>(emptyList())
    val historyAppointments: LiveData<List<Appointment>> = _historyAppointments

    private val _bizAppointments = MutableLiveData<List<Appointment>>(emptyList())
    val bizAppointments: LiveData<List<Appointment>> = _bizAppointments

    sealed class ActionState {
        object Idle    : ActionState()
        object Loading : ActionState()
        object Success : ActionState()
        data class Error(val msg: String) : ActionState()
    }

    private val _actionState = MutableLiveData<ActionState>(ActionState.Idle)
    val actionState: LiveData<ActionState> = _actionState

    // ── Realtime слушатель статусов записей клиента ────────────────────────
    fun startStatusListener(context: Context) {
        if (listenerStarted) return
        val uid = auth.currentUser?.uid ?: return
        listenerStarted = true

        statusListener = db.collection("appointments")
            .whereEqualTo("clientId", uid)
            .addSnapshotListener { snapshot, _ ->
                snapshot ?: return@addSnapshotListener
                for (doc in snapshot.documentChanges) {
                    val apptId  = doc.document.id
                    val status  = doc.document.getString("status") ?: continue
                    val service = doc.document.getString("serviceName") ?: "Запись"

                    val prevStatus = knownStatuses[apptId]
                    knownStatuses[apptId] = status

                    // Уведомляем только при реальном изменении (не при первой загрузке)
                    if (prevStatus != null && prevStatus != status) {
                        ReminderScheduler.notifyClientStatusChanged(context, service, status)
                    }
                }
                // Обновляем список предстоящих
                val all = snapshot.toObjects(Appointment::class.java)
                _upcomingAppointments.postValue(
                    all.filter { it.status == "pending" || it.status == "confirmed" }
                        .sortedBy { it.dateTime?.toDate() }
                )
            }
    }

    fun stopStatusListener() {
        statusListener?.remove()
        statusListener = null
        listenerStarted = false
    }

    override fun onCleared() {
        super.onCleared()
        stopStatusListener()
    }

    // ── Загрузка данных ────────────────────────────────────────────────────

    fun loadClientUpcoming() {
        viewModelScope.launch {
            val result = repo.getClientUpcoming()
            if (result.isSuccess) {
                _upcomingAppointments.value = result.getOrNull()!!
                // Инициализируем кэш статусов (без уведомления)
                result.getOrNull()!!.forEach { appt ->
                    if (!knownStatuses.containsKey(appt.id)) {
                        knownStatuses[appt.id] = appt.status
                    }
                }
            }
        }
    }

    fun loadClientHistory() {
        viewModelScope.launch {
            val result = repo.getClientHistory()
            if (result.isSuccess) _historyAppointments.value = result.getOrNull()!!
        }
    }

    fun loadBizAppointments(businessId: String) {
        viewModelScope.launch {
            val result = repo.getBusinessAppointments(businessId)
            if (result.isSuccess) _bizAppointments.value = result.getOrNull()!!
        }
    }

    fun cancelAppointment(appointmentId: String) = changeStatus(appointmentId, "cancelled")
    fun confirmAppointment(appointmentId: String) = changeStatus(appointmentId, "confirmed")
    fun rejectAppointment(appointmentId: String)  = changeStatus(appointmentId, "cancelled")

    fun submitReview(appointmentId: String, businessId: String, rating: Int, comment: String) {
        _actionState.value = ActionState.Loading
        viewModelScope.launch {
            val result = repo.submitReview(appointmentId, businessId, rating, comment)
            _actionState.value = if (result.isSuccess) ActionState.Success
            else ActionState.Error(result.exceptionOrNull()?.message ?: "Ошибка")
        }
    }

    private fun changeStatus(id: String, status: String) {
        _actionState.value = ActionState.Loading
        viewModelScope.launch {
            val result = repo.updateStatus(id, status)
            _actionState.value = if (result.isSuccess) ActionState.Success
            else ActionState.Error(result.exceptionOrNull()?.message ?: "Ошибка")
        }
    }

    fun resetActionState() { _actionState.value = ActionState.Idle }
}
