package com.example.bookingapp.client

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.bookingapp.model.Business
import com.example.bookingapp.model.Master
import com.example.bookingapp.model.Review
import com.example.bookingapp.model.Service
import com.example.bookingapp.repository.BusinessDetailRepository
import kotlinx.coroutines.launch

class BusinessDetailViewModel : ViewModel() {

    private val repo = BusinessDetailRepository()

    private val _business  = MutableLiveData<Business?>(null)
    private val _masters   = MutableLiveData<List<Master>>(emptyList())
    private val _services  = MutableLiveData<List<Service>>(emptyList())
    private val _reviews   = MutableLiveData<List<Review>>(emptyList())
    private val _isLoading = MutableLiveData<Boolean>(false)

    val business:  LiveData<Business?>     = _business
    val masters:   LiveData<List<Master>>  = _masters
    val services:  LiveData<List<Service>> = _services
    val reviews:   LiveData<List<Review>>  = _reviews
    val isLoading: LiveData<Boolean>       = _isLoading

    fun load(businessId: String) {
        _isLoading.value = true
        viewModelScope.launch {
            val bizResult      = repo.getBusiness(businessId)
            val mastersResult  = repo.getMasters(businessId)
            val servicesResult = repo.getServices(businessId)
            val reviewsResult  = repo.getReviews(businessId)

            if (bizResult.isSuccess)
                _business.value = bizResult.getOrNull()

            if (mastersResult.isSuccess)
                _masters.value = mastersResult.getOrNull()!!

            if (servicesResult.isSuccess)
                _services.value = servicesResult.getOrNull()!!

            if (reviewsResult.isSuccess)
                _reviews.value = reviewsResult.getOrNull()!!

            _isLoading.value = false
        }
    }
}