package com.example.bookingapp.model

data class Review(
    val id:            String     = "",
    val appointmentId: String     = "",
    val businessId:    String     = "",
    val clientId:      String     = "",
    val clientName:    String     = "",
    val rating:        Int        = 0,
    val comment:       String     = "",
    val createdAt:     com.google.firebase.Timestamp? = null
)
