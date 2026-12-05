package com.example.bookingapp.client

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.bookingapp.model.Master
import com.example.bookingapp.model.Service
import com.example.bookingapp.repository.AppointmentRepository
import com.example.bookingapp.repository.BusinessDetailRepository
import com.example.bookingapp.repository.ChatRepository
import com.google.firebase.Timestamp
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class BookingViewModel : ViewModel() {

    sealed class Event {
        data class BookingSuccess(
            val serviceName:   String,
            val masterName:    String,
            val dateTime:      String,
            val price:         Double,
            val chatId:        String,
            val masterUid:     String,
            val appointmentId: String,
            val dateTimeMs:    Long
        ) : Event()
        data class Error(val msg: String) : Event()
    }

    private val appointmentRepo = AppointmentRepository()
    private val detailRepo      = BusinessDetailRepository()
    private val chatRepo        = ChatRepository()

    private val fmt = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("ru"))

    // Step 1 — masters
    private val _masters    = MutableLiveData<List<Master>>(emptyList())
    val masters: LiveData<List<Master>> = _masters

    private val _selectedMaster = MutableLiveData<Master?>()
    val selectedMaster: LiveData<Master?> = _selectedMaster

    // Step 2 — services
    private val _allServices     = mutableListOf<Service>()
    private val _services        = MutableLiveData<List<Service>>(emptyList())
    val services: LiveData<List<Service>> = _services
    private var currentServiceCategory = "all"

    private val _selectedService = MutableLiveData<Service?>()
    val selectedService: LiveData<Service?> = _selectedService

    // Step 3 — time slots
    private val _timeSlots     = MutableLiveData<List<TimeSlot>>(emptyList())
    val timeSlots: LiveData<List<TimeSlot>> = _timeSlots

    private val _selectedTime  = MutableLiveData<String?>()
    val selectedTime: LiveData<String?> = _selectedTime

    val selectedDate: Calendar = Calendar.getInstance()

    private var workTimeStart = "09:00"
    private var workTimeEnd   = "20:00"

    private val _workDays = MutableLiveData<List<Int>>(listOf(1,2,3,4,5,6,7))
    val workDays: LiveData<List<Int>> = _workDays

    val masterLabel: String = "Мастер"

    private val _isLoading = MutableLiveData(false)
    val isLoading: LiveData<Boolean> = _isLoading

    private val _event = MutableLiveData<Event?>()
    val event: LiveData<Event?> = _event

    // ─── Load ────────────────────────────────────────────────────────────────

    fun load(businessId: String) {
        viewModelScope.launch {
            _isLoading.value = true
            val bizResult     = detailRepo.getBusiness(businessId)
            val masterResult  = detailRepo.getMasters(businessId)
            val serviceResult = detailRepo.getServices(businessId)

            bizResult.getOrNull()?.let { biz ->
                workTimeStart = biz.workTimeStart
                workTimeEnd   = biz.workTimeEnd
                _workDays.value = biz.workDays.ifEmpty { listOf(1,2,3,4,5,6,7) }
            }

            val masterList = masterResult.getOrNull() ?: emptyList()
            _masters.value = masterList

            if (serviceResult.isSuccess) {
                val services = serviceResult.getOrDefault(emptyList())
                _allServices.clear()
                _allServices.addAll(services)
            } else {
                // Если загрузка упала — пробуем загрузить без подколлекции напрямую
                android.util.Log.e("BookingVM", "Services load failed: ${serviceResult.exceptionOrNull()?.message}")
            }
            // Обновляем список услуг в любом случае
            applyServiceFilter()

            _isLoading.value = false
        }
    }

    // ─── Step 1 ──────────────────────────────────────────────────────────────

    fun selectMaster(master: Master) {
        _selectedMaster.value  = master
        _selectedService.value = null
        _selectedTime.value    = null
        currentServiceCategory = "all"
        applyServiceFilter()
    }

    fun filterServices(category: String) {
        currentServiceCategory = category
        applyServiceFilter()
    }

    private fun applyServiceFilter() {
        val master = _selectedMaster.value
        // Фильтруем по мастеру
        val byMaster = when {
            master == null                -> _allServices.toList()
            master.serviceIds.isEmpty()   -> _allServices.toList()
            else -> {
                val matched = _allServices.filter { it.id in master.serviceIds }
                // Если услуги мастера ещё не загрузились — показываем все
                if (matched.isEmpty()) _allServices.toList() else matched
            }
        }
        // Затем по выбранной категории
        _services.value = if (currentServiceCategory == "all") byMaster
                          else byMaster.filter { it.serviceCategory == currentServiceCategory }
    }

    // ─── Step 2 ──────────────────────────────────────────────────────────────

    fun selectService(service: Service) {
        _selectedService.value = service
        _selectedTime.value    = null
    }

    // ─── Step 3 ──────────────────────────────────────────────────────────────

    fun onDateSelected(year: Int, month: Int, day: Int) {
        selectedDate.set(year, month, day)
        _selectedTime.value = null

        // Проверяем что день рабочий (дополнительная проверка на случай обхода UI)
        val dayOfWeek = selectedDate.get(Calendar.DAY_OF_WEEK)
        val ourDay = when (dayOfWeek) {
            Calendar.MONDAY    -> 1
            Calendar.TUESDAY   -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY  -> 4
            Calendar.FRIDAY    -> 5
            Calendar.SATURDAY  -> 6
            Calendar.SUNDAY    -> 7
            else               -> -1
        }
        val days = _workDays.value ?: emptyList()
        if (days.isNotEmpty() && ourDay !in days) {
            // Нерабочий день — очищаем слоты
            _timeSlots.value = emptyList()
            return
        }

        loadBusySlots()
    }

    fun loadBusySlots() {
        val masterId = _selectedMaster.value?.uid ?: return
        val duration = _selectedService.value?.durationMinutes ?: 60
        viewModelScope.launch {
            _isLoading.value = true
            val busyResult = appointmentRepo.getBusySlots(masterId, selectedDate, duration)
            val busySet    = busyResult.getOrNull()?.toSet() ?: emptySet()

            // Определяем прошедшие слоты: только если выбранная дата — сегодня
            val now = Calendar.getInstance()
            val isToday = selectedDate.get(Calendar.YEAR)       == now.get(Calendar.YEAR) &&
                          selectedDate.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR)
            // Добавляем 30 мин буфер — нельзя записаться если до слота < 30 мин
            val nowMinutes = if (isToday)
                now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE) + 30
            else -1

            val (eh, em) = workTimeEnd.split(":").map { it.toInt() }
            val workEndMin = eh * 60 + em

            _timeSlots.value = generateSlots(workTimeStart, workTimeEnd)
                .filter { slot ->
                    // Убираем слоты, где услуга вылезает за конец рабочего дня
                    val (sh, sm) = slot.split(":").map { it.toInt() }
                    (sh * 60 + sm + duration) <= workEndMin
                }
                .map { slot ->
                    val (sh, sm) = slot.split(":").map { it.toInt() }
                    val slotMin  = sh * 60 + sm
                    TimeSlot(
                        time   = slot,
                        isBusy = slot in busySet,
                        isPast = isToday && slotMin < nowMinutes
                    )
                }
            _isLoading.value = false
        }
    }

    fun selectTime(time: String) { _selectedTime.value = time }

    // ─── Confirm ─────────────────────────────────────────────────────────────

    fun confirm(businessId: String) {
        val master  = _selectedMaster.value  ?: return
        val service = _selectedService.value ?: return
        val time    = _selectedTime.value    ?: return

        val cal = selectedDate.clone() as Calendar
        val (h, m) = time.split(":").map { it.toInt() }
        cal.set(Calendar.HOUR_OF_DAY, h)
        cal.set(Calendar.MINUTE, m)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)

        _isLoading.value = true
        viewModelScope.launch {
            val result = appointmentRepo.createAppointment(
                businessId    = businessId,
                masterId      = master.uid,
                masterName    = master.name,
                service       = service,
                dateTime      = Timestamp(cal.time),
                paymentMethod = "cash"
            )

            val appointmentId = result.getOrNull()
            if (appointmentId == null) {
                _isLoading.value = false
                _event.value = Event.Error(result.exceptionOrNull()?.message ?: "Ошибка записи")
                return@launch
            }

            val chatId = chatRepo.getChatId(appointmentRepo.currentUid, master.uid)
            try { chatRepo.ensureChatExists(chatId, appointmentRepo.currentUid, master.uid) }
            catch (_: Exception) { }

            _isLoading.value = false
            _event.value = Event.BookingSuccess(
                serviceName   = service.name,
                masterName    = master.name,
                dateTime      = fmt.format(cal.time),
                price         = service.price,
                chatId        = chatId,
                masterUid     = master.uid,
                appointmentId = appointmentId,
                dateTimeMs    = cal.timeInMillis
            )
        }
    }

    fun consumeEvent() { _event.value = null }

    // ─── Helpers ─────────────────────────────────────────────────────────────

    private fun generateSlots(start: String, end: String, stepMin: Int = 30): List<String> {
        val (sh, sm) = start.split(":").map { it.toInt() }
        val (eh, em) = end.split(":").map { it.toInt() }
        var cur = sh * 60 + sm
        val endMin = eh * 60 + em
        val list = mutableListOf<String>()
        while (cur < endMin) {
            list.add("%02d:%02d".format(cur / 60, cur % 60))
            cur += stepMin
        }
        return list
    }
}
