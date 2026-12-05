package com.example.bookingapp.model

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

@Parcelize
data class Master(
    val id:             String       = "",
    val uid:            String       = "",
    val businessId:     String       = "",
    val name:           String       = "",
    val email:          String       = "",
    val specialization: String       = "",
    val description:    String       = "",
    val photoUrl:       String       = "",
    val serviceIds:     List<String> = emptyList(),
    val blockedDates:   List<String> = emptyList(), // "yyyy-MM-dd" (целый день)
    val blockedSlots:   List<String> = emptyList(), // "yyyy-MM-dd HH:mm" (конкретный слот)
    val phone:          String       = "",
    val rating:         Double       = 0.0,
    val reviewCount:    Int          = 0,
    val autoConfirm:    Boolean      = false        // автоподтверждение входящих записей
) : Parcelable
