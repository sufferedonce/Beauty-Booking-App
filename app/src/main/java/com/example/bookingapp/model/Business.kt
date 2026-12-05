package com.example.bookingapp.model

data class Business(
    val id:               String       = "",
    val ownerId:          String       = "",
    val name:             String       = "",
    val description:      String       = "",
    val address:          String       = "",
    val phone:            String       = "",
    val photoUrl:         String       = "",    // главное фото (обратная совместимость)
    val photos:          List<String> = emptyList(), // галерея фото (до 5 штук)
    val workTimeStart:    String       = "09:00",
    val workTimeEnd:      String       = "20:00",
    val workDays:         List<Int>    = listOf(1,2,3,4,5,6), // 1=Пн..7=Вс
    // Категории услуг которые предоставляет салон: hair, nails, brows, makeup, care
    val serviceCategories: List<String> = emptyList(),
    val rating:           Double       = 0.0,
    val reviewCount:      Int          = 0,
    val masterCount:      Int          = 0
)
