package com.example.bookingapp.model

data class Appointment(
    val id:              String    = "",
    val clientId:        String    = "",
    val clientName:      String    = "",
    val businessId:      String    = "",
    val masterId:        String    = "",
    val serviceId:       String    = "",
    val serviceName:     String    = "",
    val masterName:      String    = "",
    val dateTime:        com.google.firebase.Timestamp? = null,
    val status:          String    = "pending",
    val price:           Double    = 0.0,
    val durationMinutes: Int       = 60,
    val isReviewed:      Boolean   = false,
    val isOffline:       Boolean   = false
)