package com.example.bookingapp.model

data class User(
    val uid: String = "",
    val name: String = "",
    val email: String = "",
    val phone: String = "",
    val role: String = "client",
    val photoUrl: String = "",
    val favorites: List<String> = emptyList(),
    val createdAt: com.google.firebase.Timestamp? = null
)
