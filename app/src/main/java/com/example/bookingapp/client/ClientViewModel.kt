package com.example.bookingapp.client

import android.app.Application
import android.net.Uri
import androidx.lifecycle.*
import com.example.bookingapp.model.Business
import com.example.bookingapp.model.Service
import com.example.bookingapp.model.User
import com.example.bookingapp.repository.AppointmentRepository
import com.example.bookingapp.repository.AuthRepository
import com.example.bookingapp.utils.CloudinaryUploader
import com.google.firebase.Timestamp
import kotlinx.coroutines.launch

class ClientViewModel(application: Application) : AndroidViewModel(application) {

    private val appCtx   = application.applicationContext
    private val repo     = AppointmentRepository()
    private val authRepo = AuthRepository()

    sealed class UiState {
        object Idle    : UiState()
        object Loading : UiState()
        object Success : UiState()
        data class Error(val msg: String) : UiState()
    }

    private val _profile = MutableLiveData<User?>()
    val profile: LiveData<User?> = _profile

    private val _uiState = MutableLiveData<UiState>(UiState.Idle)
    val uiState: LiveData<UiState> = _uiState

    fun loadProfile() {
        viewModelScope.launch {
            _profile.value = authRepo.getMyProfile().getOrNull()
        }
    }

    private val _stats = MutableLiveData(Pair(0, 0.0))
    val stats: LiveData<Pair<Int, Double>> = _stats

    fun loadStats() {
        viewModelScope.launch {
            _stats.value = authRepo.getClientStats()
        }
    }

    fun updateProfile(name: String, phone: String, photoUri: Uri? = null) {
        _uiState.value = UiState.Loading
        viewModelScope.launch {
            // Если выбрано новое фото — загружаем через Cloudinary
            var photoUrl = _profile.value?.photoUrl ?: ""
            if (photoUri != null) {
                val upload = CloudinaryUploader.upload(appCtx, photoUri)
                if (upload.isSuccess) photoUrl = upload.getOrNull()!!
            }
            val result = authRepo.updateProfile(name, phone, photoUrl)
            _uiState.value = if (result.isSuccess) {
                loadProfile()
                UiState.Success
            } else UiState.Error(result.exceptionOrNull()?.message ?: "Ошибка")
        }
    }

    fun resetState() { _uiState.value = UiState.Idle }

    private val _businesses = MutableLiveData<List<Business>>(emptyList())
    val businesses: LiveData<List<Business>> = _businesses

    private val _services = MutableLiveData<List<Service>>(emptyList())
    val services: LiveData<List<Service>> = _services

    sealed class BookingState {
        object Idle    : BookingState()
        object Loading : BookingState()
        object Success : BookingState()
        data class Error(val msg: String) : BookingState()
    }

    private val _bookingState = MutableLiveData<BookingState>(BookingState.Idle)
    val bookingState: LiveData<BookingState> = _bookingState

    /** Загрузить все бизнесы */
    fun loadBusinesses() {
        viewModelScope.launch {
            val result = repo.getAllBusinesses()
            if (result.isSuccess) _businesses.value = result.getOrNull()!!
        }
    }

    /** Загрузить услуги выбранного бизнеса */
    fun loadServices(businessId: String) {
        viewModelScope.launch {
            val result = repo.getServices(businessId)
            if (result.isSuccess) _services.value = result.getOrNull()!!
        }
    }

    /** Создать запись */
    fun createBooking(
        businessId: String,
        masterId: String,
        masterName: String,
        service: Service,
        dateTime: Timestamp
    ) {
        _bookingState.value = BookingState.Loading
        viewModelScope.launch {
            val result = repo.createAppointment(businessId, masterId, masterName, service, dateTime, "cash")
            _bookingState.value = if (result.isSuccess)
                BookingState.Success
            else
                BookingState.Error(result.exceptionOrNull()?.message ?: "Ошибка записи")
        }
    }

    fun resetBookingState() { _bookingState.value = BookingState.Idle }
}