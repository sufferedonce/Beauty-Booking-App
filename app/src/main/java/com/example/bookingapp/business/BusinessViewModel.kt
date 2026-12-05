package com.example.bookingapp.business

import android.app.Application
import android.net.Uri
import androidx.lifecycle.*
import com.example.bookingapp.model.Business
import com.example.bookingapp.model.Service
import com.example.bookingapp.repository.BusinessRepository
import com.example.bookingapp.utils.CloudinaryUploader
import kotlinx.coroutines.launch

class BusinessViewModel(application: Application) : AndroidViewModel(application) {

    private val repo   = BusinessRepository()
    private val appCtx = application.applicationContext

    private val _business = MutableLiveData<Business?>()
    val business: LiveData<Business?> = _business

    private val _services = MutableLiveData<List<Service>>(emptyList())
    val services: LiveData<List<Service>> = _services

    sealed class UiState {
        object Idle    : UiState()
        object Loading : UiState()
        object Success : UiState()
        data class Error(val msg: String) : UiState()
    }

    private val _uiState = MutableLiveData<UiState>(UiState.Idle)
    val uiState: LiveData<UiState> = _uiState

    /** Загрузить профиль бизнеса владельца */
    fun loadMyBusiness() {
        viewModelScope.launch {
            _uiState.value = UiState.Loading
            val result = repo.getMyBusiness()
            if (result.isSuccess) {
                _business.value = result.getOrNull()
                result.getOrNull()?.id?.let { loadServices(it) }
                _uiState.value = UiState.Success
            } else {
                _uiState.value = UiState.Error(
                    result.exceptionOrNull()?.message ?: "Ошибка загрузки"
                )
            }
        }
    }

    /** Сохранить профиль бизнеса (с опциональной загрузкой главного фото) */
    fun saveBusiness(business: Business, photoUri: Uri? = null) {
        viewModelScope.launch {
            _uiState.value = UiState.Loading
            var photoUrl = business.photoUrl

            if (photoUri != null) {
                val upload = CloudinaryUploader.upload(appCtx, photoUri)
                if (upload.isSuccess) {
                    photoUrl = upload.getOrNull()!!
                } else {
                    _uiState.value = UiState.Error("Ошибка загрузки фото")
                    return@launch
                }
            }

            val result = repo.saveBusiness(business.copy(photoUrl = photoUrl))
            if (result.isSuccess) {
                loadMyBusiness()
            } else {
                _uiState.value = UiState.Error(
                    result.exceptionOrNull()?.message ?: "Ошибка сохранения"
                )
            }
        }
    }

    fun loadServices(businessId: String) {
        viewModelScope.launch {
            val result = repo.getServices(businessId)
            if (result.isSuccess) _services.value = result.getOrNull()!!
        }
    }

    fun saveService(service: Service) {
        val bizId = _business.value?.id ?: return
        viewModelScope.launch {
            _uiState.value = UiState.Loading
            val result = if (service.id.isBlank())
                repo.addService(bizId, service)
            else
                repo.updateService(bizId, service)

            if (result.isSuccess) {
                loadServices(bizId)
                _uiState.value = UiState.Success
            } else {
                _uiState.value = UiState.Error(
                    result.exceptionOrNull()?.message ?: "Ошибка"
                )
            }
        }
    }

    fun deleteService(serviceId: String) {
        val bizId = _business.value?.id ?: return
        viewModelScope.launch {
            repo.deleteService(bizId, serviceId)
            loadServices(bizId)
        }
    }

    // ── Галерея фото ──────────────────────────────────────────────────────────

    private val _photos = MutableLiveData<List<String>>(emptyList())
    val photos: LiveData<List<String>> = _photos

    fun initPhotos() {
        _photos.value = _business.value?.photos ?: emptyList()
    }

    /** Загрузить новые фото через Cloudinary и сохранить URLs в Firestore */
    fun uploadPhotos(newUris: List<Uri>) {
        val bizId    = _business.value?.id ?: return
        val existing = _photos.value ?: emptyList()
        viewModelScope.launch {
            _uiState.value = UiState.Loading
            try {
                val uploaded = newUris.map { uri ->
                    CloudinaryUploader.upload(appCtx, uri).getOrThrow()
                }
                val allPhotos = (existing + uploaded).take(5)
                repo.updateBusinessPhotos(bizId, allPhotos)
                _photos.postValue(allPhotos)
                _uiState.postValue(UiState.Success)
            } catch (e: Exception) {
                _uiState.postValue(UiState.Error(e.message ?: "Ошибка загрузки"))
            }
        }
    }

    /** Удалить одно фото по индексу */
    fun removePhoto(index: Int) {
        val bizId   = _business.value?.id ?: return
        val current = _photos.value?.toMutableList() ?: return
        if (index !in current.indices) return
        current.removeAt(index)
        _photos.value = current
        viewModelScope.launch {
            repo.updateBusinessPhotos(bizId, current)
        }
    }

    fun resetState() { _uiState.value = UiState.Idle }
}
