package com.example.bookingapp.client

import androidx.lifecycle.*
import com.example.bookingapp.model.Business
import com.example.bookingapp.repository.ClientRepository
import kotlinx.coroutines.launch

class ClientHomeViewModel : ViewModel() {

    private val repo = ClientRepository()

    private var allBusinesses: List<Business> = emptyList()

    private val _businesses  = MutableLiveData<List<Business>>(emptyList())
    val businesses: LiveData<List<Business>> = _businesses

    private val _favorites   = MutableLiveData<List<String>>(emptyList())
    val favorites: LiveData<List<String>> = _favorites

    private val _isLoading   = MutableLiveData(false)
    val isLoading: LiveData<Boolean> = _isLoading

    private val _greeting    = MutableLiveData("")
    val greeting: LiveData<String> = _greeting

    enum class SortOrder { DEFAULT, RATING_DESC, NAME_ASC, POPULAR }

    private var currentCategory = "all"
    private var currentQuery    = ""
    private var currentSort     = SortOrder.DEFAULT

    private val _sortOrder  = MutableLiveData(SortOrder.DEFAULT)
    val sortOrder: LiveData<SortOrder> = _sortOrder

    init {
        loadUserName()
    }

    private fun loadUserName() {
        viewModelScope.launch {
            _greeting.value = repo.getCurrentUserName()
        }
    }

    fun loadBusinesses() {
        _isLoading.value = true
        viewModelScope.launch {
            val result = repo.getAllBusinesses()
            if (result.isSuccess) {
                allBusinesses = result.getOrNull()!!
                applyFilters()
            }
            // Загружаем избранное параллельно
            _favorites.value = repo.getFavorites()
            _isLoading.value = false
        }
    }

    fun filterByCategory(categoryId: String) {
        currentCategory = categoryId
        applyFilters()
    }

    fun search(query: String) {
        currentQuery = query
        applyFilters()
    }

    fun sortBy(order: SortOrder) {
        currentSort  = order
        _sortOrder.value = order
        applyFilters()
    }

    fun toggleFavorite(businessId: String, add: Boolean) {
        viewModelScope.launch {
            repo.toggleFavorite(businessId, add)
            // Обновляем LiveData
            val current = _favorites.value?.toMutableList() ?: mutableListOf()
            if (add) current.add(businessId) else current.remove(businessId)
            _favorites.value = current
        }
    }

    private fun applyFilters() {
        var filtered = allBusinesses

        if (currentCategory == "favorites") {
            val favIds = _favorites.value ?: emptyList()
            filtered = filtered.filter { it.id in favIds }
        } else if (currentCategory != "all") {
            filtered = filtered.filter { it.serviceCategories.contains(currentCategory) }
        }

        if (currentQuery.isNotBlank()) {
            filtered = filtered.filter {
                it.name.contains(currentQuery, ignoreCase = true) ||
                it.address.contains(currentQuery, ignoreCase = true)
            }
        }

        filtered = when (currentSort) {
            SortOrder.RATING_DESC -> filtered.sortedByDescending { it.rating }
            SortOrder.NAME_ASC    -> filtered.sortedBy { it.name.lowercase() }
            SortOrder.POPULAR     -> filtered.sortedByDescending { it.reviewCount }
            SortOrder.DEFAULT     -> filtered
        }

        _businesses.value = filtered
    }
}
