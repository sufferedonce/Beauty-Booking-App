package com.example.bookingapp.master

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.example.bookingapp.model.Appointment
import com.example.bookingapp.model.Master
import com.example.bookingapp.repository.AppointmentRepository
import com.example.bookingapp.repository.MasterRepository
import com.example.bookingapp.utils.CloudinaryUploader
import com.google.firebase.Timestamp
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class MasterViewModel(application: Application) : AndroidViewModel(application) {

    private val appCtx = application.applicationContext

    sealed class UiState {
        object Idle    : UiState()
        object Loading : UiState()
        object Success : UiState()
        data class Error(val msg: String) : UiState()
    }

    private val repo    = MasterRepository()
    private val aptRepo = AppointmentRepository()

    private val _profile           = MutableLiveData<Master?>()
    val profile: LiveData<Master?> = _profile

    private val _todayAppointments = MutableLiveData<List<Appointment>>(emptyList())
    val todayAppointments: LiveData<List<Appointment>> = _todayAppointments

    private val _allAppointments   = MutableLiveData<List<Appointment>>(emptyList())
    val allAppointments: LiveData<List<Appointment>> = _allAppointments

    private val _uiState           = MutableLiveData<UiState>(UiState.Idle)
    val uiState: LiveData<UiState> = _uiState

    val currentUid = repo.currentUid

    fun loadProfile() {
        viewModelScope.launch {
            val result = repo.getMyProfile()
            _profile.value = result.getOrNull()
        }
    }

    fun saveProfile(master: Master) {
        _uiState.value = UiState.Loading
        viewModelScope.launch {
            val result = repo.saveProfile(master)
            if (result.isSuccess) {
                _profile.value = master          // кешируем, чтобы не сбрасывать UI
                _uiState.value = UiState.Success
            } else {
                _uiState.value = UiState.Error(result.exceptionOrNull()?.message ?: "Ошибка")
            }
        }
    }

    /** Загрузить фото профиля через Cloudinary и сохранить URL в профиль мастера */
    fun uploadPhotoAndSave(uri: Uri) {
        val existing = _profile.value ?: return
        _uiState.value = UiState.Loading
        viewModelScope.launch {
            val upload = CloudinaryUploader.upload(appCtx, uri)
            if (upload.isFailure) {
                _uiState.value = UiState.Error(
                    upload.exceptionOrNull()?.message ?: "Ошибка загрузки фото"
                )
                return@launch
            }
            val updated = existing.copy(photoUrl = upload.getOrNull()!!)
            val save    = repo.saveProfile(updated)
            if (save.isSuccess) {
                _profile.value = updated
                _uiState.value = UiState.Success
            } else {
                _uiState.value = UiState.Error(
                    save.exceptionOrNull()?.message ?: "Ошибка сохранения"
                )
            }
        }
    }

    fun loadTodayAppointments() {
        viewModelScope.launch {
            val result = repo.getTodayAppointments()
            _todayAppointments.value = result.getOrNull() ?: emptyList()
        }
    }

    fun loadAllAppointments() {
        viewModelScope.launch {
            val list = repo.getAppointments().getOrNull() ?: emptyList()
            // Авто-отмена: pending-записи, время которых уже прошло
            val now = java.util.Date()
            list.filter { it.status == "pending" && it.dateTime?.toDate()?.before(now) == true }
                .forEach { repo.updateStatus(it.id, "cancelled") }
            // Перезагружаем после отмены, чтобы статусы были актуальны
            val fresh = repo.getAppointments().getOrNull() ?: emptyList()
            _allAppointments.value = fresh
        }
    }

    fun addOfflineAppointment(
        clientName: String, businessId: String, masterName: String,
        serviceName: String, price: Double, dateTime: Timestamp
    ) {
        _uiState.value = UiState.Loading
        viewModelScope.launch {
            val result = repo.addOfflineAppointment(
                clientName, businessId, masterName, serviceName, price, dateTime
            )
            if (result.isSuccess) {
                loadTodayAppointments()
                _uiState.value = UiState.Success
            } else {
                _uiState.value = UiState.Error(result.exceptionOrNull()?.message ?: "Ошибка")
            }
        }
    }

    fun updateStatus(id: String, status: String) {
        viewModelScope.launch {
            repo.updateStatus(id, status)
            loadAllAppointments()
            loadTodayAppointments()
        }
    }

    fun reschedule(appointmentId: String, newTimestamp: Timestamp) {
        viewModelScope.launch {
            val result = aptRepo.updateDateTime(appointmentId, newTimestamp)
            if (result.isSuccess) {
                loadAllAppointments()
                loadSchedule()
                _uiState.value = UiState.Success
            } else {
                _uiState.value = UiState.Error(result.exceptionOrNull()?.message ?: "Ошибка переноса")
            }
        }
    }

    fun resetState() { _uiState.value = UiState.Idle }

    // ─── Расписание (интегрированный вид) ───────────────────────────────────

    private val _scheduleItems      = MutableLiveData<List<ScheduleItem>>(emptyList())
    val scheduleItems: LiveData<List<ScheduleItem>> = _scheduleItems

    private val _scheduleDateLabel  = MutableLiveData("Сегодня")
    val scheduleDateLabel: LiveData<String> = _scheduleDateLabel

    private val _scheduleBookedCount = MutableLiveData(0)
    val scheduleBookedCount: LiveData<Int> = _scheduleBookedCount

    private val scheduleDate = Calendar.getInstance()
    private val labelFmt     = SimpleDateFormat("d MMM, EEE", Locale("ru"))

    fun shiftScheduleDay(delta: Int) {
        scheduleDate.add(Calendar.DAY_OF_MONTH, delta)
        refreshScheduleDateLabel()
        loadSchedule()
    }

    private fun refreshScheduleDateLabel() {
        val today = Calendar.getInstance()
        _scheduleDateLabel.value = when {
            isSameDay(scheduleDate, today) -> "Сегодня"
            else -> labelFmt.format(scheduleDate.time).replaceFirstChar { it.uppercase() }
        }
    }

    private fun isSameDay(a: Calendar, b: Calendar) =
        a.get(Calendar.YEAR)         == b.get(Calendar.YEAR) &&
        a.get(Calendar.DAY_OF_YEAR)  == b.get(Calendar.DAY_OF_YEAR)

    fun loadSchedule() {
        refreshScheduleDateLabel()
        val date = scheduleDate.clone() as Calendar
        viewModelScope.launch {
            val prof = _profile.value
                ?: repo.getMyProfile().getOrNull()?.also { _profile.value = it }
                ?: return@launch

            val dateKey = "%04d-%02d-%02d".format(
                date.get(Calendar.YEAR),
                date.get(Calendar.MONTH) + 1,
                date.get(Calendar.DAY_OF_MONTH)
            )
            val startOfDay = (date.clone() as Calendar).apply {
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }
            val endOfDay = (date.clone() as Calendar).apply {
                set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59)
            }

            val allAppts = repo.getAppointments().getOrNull() ?: emptyList()

            val dayAppts = allAppts.filter { apt ->
                apt.status != "cancelled" && apt.status != "completed" &&
                apt.dateTime != null &&
                !apt.dateTime.toDate().before(startOfDay.time) &&
                !apt.dateTime.toDate().after(endOfDay.time)
            }
            val blockedKeys = prof.blockedSlots.toSet()
            val aptCal = Calendar.getInstance()

            // Рабочие часы берём из настроек бизнеса
            val (workStart, workEnd) = repo.getBusinessWorkTime(prof.businessId)
            val startIdx = timeToSlotIndex(workStart, default = 16) // 08:00
            val endIdx   = timeToSlotIndex(workEnd,   default = 41) // 20:30

            // Текущее время в индексе слота (для серых прошедших слотов)
            val today = Calendar.getInstance()
            val isToday = isSameDay(date, today)
            val nowIdx  = today.get(Calendar.HOUR_OF_DAY) * 2 +
                          if (today.get(Calendar.MINUTE) >= 30) 1 else 0

            val items: List<ScheduleItem> = (startIdx..endIdx).map { i ->
                val h = i / 2; val m = if (i % 2 == 0) 0 else 30
                val time = "%02d:%02d".format(h, m)
                val appt = dayAppts.firstOrNull { apt ->
                    aptCal.time = apt.dateTime!!.toDate()
                    "%02d:%02d".format(
                        aptCal.get(Calendar.HOUR_OF_DAY),
                        aptCal.get(Calendar.MINUTE)
                    ) == time
                }
                val isPast = isToday && i < nowIdx
                when {
                    appt != null                    -> ScheduleItem.Booked(time, appt)
                    "$dateKey $time" in blockedKeys -> ScheduleItem.Slot(time, blocked = true,  isPast = isPast)
                    else                            -> ScheduleItem.Slot(time, blocked = false, isPast = isPast)
                }
            }

            _scheduleItems.value = items
            _scheduleBookedCount.value = dayAppts.size
        }
    }

    /** Переключить слот: свободный → закрыт, закрыт → свободный */
    fun toggleScheduleSlot(time: String) {
        val list = _scheduleItems.value?.toMutableList() ?: return
        val idx  = list.indexOfFirst { it is ScheduleItem.Slot && (it as ScheduleItem.Slot).time == time }
        if (idx == -1) return
        val slot = list[idx] as ScheduleItem.Slot
        list[idx] = slot.copy(blocked = !slot.blocked)
        _scheduleItems.value = list.toList()
        persistSchedule()
    }

    /** "HH:mm" → индекс слота (каждый слот = 30 мин, 0 = 00:00) */
    private fun timeToSlotIndex(time: String, default: Int): Int = try {
        val (h, m) = time.split(":").map { it.toInt() }
        h * 2 + if (m >= 30) 1 else 0
    } catch (_: Exception) { default }

    private fun persistSchedule() {
        val prof    = _profile.value ?: return
        val date    = scheduleDate.clone() as Calendar
        val dateKey = "%04d-%02d-%02d".format(
            date.get(Calendar.YEAR), date.get(Calendar.MONTH) + 1, date.get(Calendar.DAY_OF_MONTH)
        )
        viewModelScope.launch {
            val otherDays    = prof.blockedSlots.filter { !it.startsWith(dateKey) }
            val todayBlocked = (_scheduleItems.value ?: emptyList())
                .filterIsInstance<ScheduleItem.Slot>()
                .filter { it.blocked }
                .map { "$dateKey ${it.time}" }
            val combined = otherDays + todayBlocked
            repo.updateBlockedSlots(combined)
            _profile.value = prof.copy(blockedSlots = combined)
        }
    }
}
