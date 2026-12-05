package com.example.bookingapp.admin

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.Intent.ACTION_SEND
import android.content.Intent.EXTRA_STREAM
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.example.bookingapp.model.Business
import com.example.bookingapp.model.Master
import com.example.bookingapp.model.Service
import com.example.bookingapp.repository.AppointmentRepository
import com.example.bookingapp.repository.BusinessRepository
import com.example.bookingapp.utils.CloudinaryUploader
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Date

class AdminViewModel(application: Application) : AndroidViewModel(application) {

    private val appCtx: Context = application.applicationContext

    sealed class UiState {
        object Idle    : UiState()
        object Loading : UiState()
        object Success : UiState()
        data class Error(val msg: String) : UiState()
    }

    private val bizRepo  = BusinessRepository()
    private val aptRepo  = AppointmentRepository()

    private val _business        = MutableLiveData<Business?>()
    val business: LiveData<Business?> = _business

    private val _masters         = MutableLiveData<List<Master>>(emptyList())
    val masters: LiveData<List<Master>> = _masters

    private val _todayCount      = MutableLiveData(0)
    val todayCount: LiveData<Int> = _todayCount

    private val _pendingCount    = MutableLiveData(0)
    val pendingCount: LiveData<Int> = _pendingCount

    private val _weekRevenue     = MutableLiveData(0.0)
    val weekRevenue: LiveData<Double> = _weekRevenue

    private val _monthRevenue    = MutableLiveData(0.0)
    val monthRevenue: LiveData<Double> = _monthRevenue

    private val _completedCount  = MutableLiveData(0)
    val completedCount: LiveData<Int> = _completedCount

    private val _topService      = MutableLiveData("—")
    val topService: LiveData<String> = _topService

    private val _rating          = MutableLiveData("—")
    val rating: LiveData<String> = _rating

    /** Последние 7 дней: Pair(dayLabel, revenue). Индекс 0 = 6 дней назад, 6 = сегодня */
    private val _dailyRevenue    = MutableLiveData<List<Pair<String, Double>>>(emptyList())
    val dailyRevenue: LiveData<List<Pair<String, Double>>> = _dailyRevenue

    private val _uiState         = MutableLiveData<UiState>(UiState.Idle)
    val uiState: LiveData<UiState> = _uiState

    // ──────────────── Фото галереи ────────────────

    private val _photos = MutableLiveData<List<String>>(emptyList())
    val photos: LiveData<List<String>> = _photos

    // ──────────────── ────────────────

    private var businessId = ""

    fun load() {
        viewModelScope.launch {
            _uiState.value = UiState.Loading
            val bizResult = bizRepo.getMyBusiness()
            val biz = bizResult.getOrNull()
            _business.value = biz
            businessId = biz?.id ?: ""
            _photos.value = biz?.photos ?: emptyList()

            if (businessId.isNotBlank()) {
                loadMasters()
                loadStats()
                // Рейтинг читаем напрямую из reviews — надёжнее кешированного поля бизнеса
                val avg = bizRepo.getBusinessRating(businessId)
                _rating.value = if (avg > 0) String.format("%.1f", avg) else "—"
            } else {
                _rating.value = "—"
            }
            _uiState.value = UiState.Idle
        }
    }

    fun loadMasters() {
        viewModelScope.launch {
            val result = bizRepo.getMasters(businessId)
            _masters.value = result.getOrNull() ?: emptyList()
        }
    }

    private fun loadStats() {
        viewModelScope.launch {
            val appts = aptRepo.getBusinessAppointments(businessId).getOrNull() ?: emptyList()

            val now = Calendar.getInstance()

            // Today boundaries
            val todayStart = (now.clone() as Calendar).apply {
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
            }.time
            val todayEnd = (now.clone() as Calendar).apply {
                set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59); set(Calendar.SECOND, 59)
            }.time

            // Week start (7 days ago at 00:00)
            val weekStart = (now.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, -7)
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
            }.time

            // Month start (1st day of current month at 00:00)
            val monthStart = (now.clone() as Calendar).apply {
                set(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
            }.time

            _todayCount.value = appts.count { apt ->
                apt.dateTime != null &&
                !apt.dateTime.toDate().before(todayStart) &&
                !apt.dateTime.toDate().after(todayEnd)
            }

            _pendingCount.value = appts.count { it.status == "pending" }

            // Completed appointments this week
            val completedWeek = appts.filter { apt ->
                apt.status == "completed" &&
                apt.dateTime != null &&
                !apt.dateTime.toDate().before(weekStart)
            }
            _weekRevenue.value = completedWeek.sumOf { it.price }

            // Completed appointments this month
            val completedMonth = appts.filter { apt ->
                apt.status == "completed" &&
                apt.dateTime != null &&
                !apt.dateTime.toDate().before(monthStart)
            }
            _monthRevenue.value  = completedMonth.sumOf { it.price }
            _completedCount.value = completedMonth.size

            // Top service this month — most frequent serviceName among completed
            val topEntry = completedMonth
                .groupingBy { it.serviceName }
                .eachCount()
                .maxByOrNull { it.value }
            _topService.value = topEntry?.key?.takeIf { it.isNotBlank() } ?: "—"

            // Daily revenue for last 7 days
            val dayFmt   = java.text.SimpleDateFormat("EE", java.util.Locale("ru"))
            val dayLabels = (6 downTo 0).map { offset ->
                val cal = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -offset) }
                val label = dayFmt.format(cal.time).replaceFirstChar { it.uppercase() }
                        .take(2) // "Пн", "Вт", etc.
                val dayStart = (cal.clone() as Calendar).apply {
                    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
                }.time
                val dayEnd = (cal.clone() as Calendar).apply {
                    set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59); set(Calendar.SECOND, 59)
                }.time
                val revenue = appts
                    .filter { apt ->
                        apt.status == "completed" && apt.dateTime != null &&
                        !apt.dateTime.toDate().before(dayStart) &&
                        !apt.dateTime.toDate().after(dayEnd)
                    }
                    .sumOf { it.price }
                Pair(label, revenue)
            }
            _dailyRevenue.value = dayLabels
        }
    }

    fun addMaster(master: Master) {
        _uiState.value = UiState.Loading
        viewModelScope.launch {
            val result = bizRepo.addMaster(master.copy(businessId = businessId))
            _uiState.value = if (result.isSuccess) {
                loadMasters()
                UiState.Success
            } else UiState.Error(result.exceptionOrNull()?.message ?: "Ошибка")
        }
    }

    fun removeMaster(masterId: String) {
        viewModelScope.launch {
            bizRepo.removeMaster(masterId, businessId)
            loadMasters()
        }
    }

    fun assignMasterServices(masterId: String, serviceIds: List<String>) {
        viewModelScope.launch {
            bizRepo.updateMasterServices(masterId, serviceIds)
            loadMasters()
        }
    }

    fun updateBlockedDates(masterId: String, dates: List<String>) {
        viewModelScope.launch {
            val result = bizRepo.updateBlockedDates(masterId, dates)
            if (result.isSuccess) loadMasters()
            else _uiState.value = UiState.Error(result.exceptionOrNull()?.message ?: "Ошибка")
        }
    }

    // ──────────────── Логотип (аватарка бизнеса) ────────────────

    /** Загрузить логотип в Cloudinary и сохранить photoUrl в Firestore */
    fun uploadLogoAndSave(uri: Uri) {
        _uiState.value = UiState.Loading
        viewModelScope.launch {
            val result = CloudinaryUploader.upload(appCtx, uri)
            if (result.isSuccess) {
                val url = result.getOrThrow()
                val biz = _business.value ?: return@launch
                val updated = biz.copy(photoUrl = url)
                val saveResult = bizRepo.saveBusiness(updated)
                _uiState.value = if (saveResult.isSuccess) {
                    _business.value = updated
                    UiState.Success
                } else {
                    UiState.Error(saveResult.exceptionOrNull()?.message ?: "Ошибка сохранения")
                }
            } else {
                _uiState.value = UiState.Error(result.exceptionOrNull()?.message ?: "Ошибка загрузки фото")
            }
        }
    }

    /** Добавить новые фото галереи — загрузить в Cloudinary и сохранить */
    fun uploadGalleryPhotos(newUris: List<Uri>) {
        if (newUris.isEmpty() || businessId.isBlank()) return
        _uiState.value = UiState.Loading
        viewModelScope.launch {
            val uploaded = mutableListOf<String>()
            for (uri in newUris) {
                val r = CloudinaryUploader.upload(appCtx, uri)
                if (r.isSuccess) uploaded.add(r.getOrThrow())
            }
            if (uploaded.isEmpty()) {
                _uiState.value = UiState.Error("Не удалось загрузить фото")
                return@launch
            }
            val allPhotos = (_photos.value ?: emptyList()) + uploaded
            val saveResult = bizRepo.updateBusinessPhotos(businessId, allPhotos)
            _uiState.value = if (saveResult.isSuccess) {
                _photos.value = allPhotos
                UiState.Success
            } else {
                UiState.Error(saveResult.exceptionOrNull()?.message ?: "Ошибка сохранения")
            }
        }
    }

    /** Удалить фото галереи по индексу */
    fun removePhoto(index: Int) {
        val current = _photos.value?.toMutableList() ?: return
        if (index !in current.indices) return
        current.removeAt(index)
        _photos.value = current
        if (businessId.isBlank()) return
        viewModelScope.launch {
            bizRepo.updateBusinessPhotos(businessId, current)
        }
    }

    // ──────────────── Услуги ────────────────

    private val _services = MutableLiveData<List<Service>>(emptyList())
    val services: LiveData<List<Service>> = _services

    fun loadServices() {
        if (businessId.isBlank()) return
        viewModelScope.launch {
            val result = bizRepo.getServices(businessId)
            _services.value = result.getOrNull() ?: emptyList()
        }
    }

    fun saveService(service: Service) {
        if (businessId.isBlank()) return
        _uiState.value = UiState.Loading
        viewModelScope.launch {
            val result = if (service.id.isBlank()) {
                bizRepo.addService(businessId, service.copy(businessId = businessId))
            } else {
                bizRepo.updateService(businessId, service.copy(businessId = businessId))
            }
            _uiState.value = if (result.isSuccess) {
                loadServices()
                UiState.Success
            } else UiState.Error(result.exceptionOrNull()?.message ?: "Ошибка")
        }
    }

    fun deleteService(serviceId: String) {
        if (businessId.isBlank()) return
        viewModelScope.launch {
            bizRepo.deleteService(businessId, serviceId)
            loadServices()
        }
    }

    // ──────────────── Поиск пользователя ────────────────

    private val _foundUser = MutableLiveData<com.example.bookingapp.model.User?>()
    val foundUser: LiveData<com.example.bookingapp.model.User?> = _foundUser

    /** null = не начинали поиск, User = найден, специальный sentinel = не найден */
    private val _userSearchState = MutableLiveData<UserSearchState>(UserSearchState.Idle)
    val userSearchState: LiveData<UserSearchState> = _userSearchState

    sealed class UserSearchState {
        object Idle      : UserSearchState()
        object Searching : UserSearchState()
        object Found     : UserSearchState()
        object NotFound  : UserSearchState()
    }

    fun searchUserByEmail(email: String) {
        if (email.isBlank()) return
        _userSearchState.value = UserSearchState.Searching
        viewModelScope.launch {
            val result = bizRepo.findUserByEmail(email)
            val user = result.getOrNull()
            if (user != null) {
                _foundUser.value = user
                _userSearchState.value = UserSearchState.Found
            } else {
                _foundUser.value = null
                _userSearchState.value = UserSearchState.NotFound
            }
        }
    }

    fun resetUserSearch() {
        _foundUser.value = null
        _userSearchState.value = UserSearchState.Idle
    }

    fun getBusinessId() = businessId
    fun resetState() { _uiState.value = UiState.Idle }

    // ──────────────── PDF-отчёт по мастеру ────────────────

    private val _reportIntent = MutableLiveData<Intent?>()
    val reportIntent: LiveData<Intent?> = _reportIntent

    fun generateMasterReport(master: Master, context: Context) {
        viewModelScope.launch {
            _uiState.value = UiState.Loading
            try {
                val endDate   = Date()
                val startDate = Calendar.getInstance().apply {
                    add(Calendar.DAY_OF_MONTH, -30)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                }.time

                val allAppts = aptRepo.getMasterAppointments(master.uid).getOrNull() ?: emptyList()
                val filtered = allAppts.filter { apt ->
                    apt.dateTime != null &&
                    !apt.dateTime.toDate().before(startDate) &&
                    !apt.dateTime.toDate().after(endDate)
                }

                val bizName = _business.value?.name ?: "BookingApp"
                val generator = MasterReportGenerator(context, bizName)
                val file = generator.generate(master, filtered, startDate, endDate)

                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )

                val shareIntent = Intent(ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }

                _reportIntent.postValue(shareIntent)
                _uiState.postValue(UiState.Idle)
            } catch (e: Exception) {
                _uiState.postValue(UiState.Error("Ошибка генерации отчёта: ${e.message}"))
            }
        }
    }

    fun clearReportIntent() { _reportIntent.value = null }
}
