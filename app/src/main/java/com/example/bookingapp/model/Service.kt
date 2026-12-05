package com.example.bookingapp.model

import android.os.Parcelable
import com.google.firebase.firestore.DocumentId
import kotlinx.parcelize.Parcelize

@Parcelize
data class Service(
    @DocumentId
    val id:              String  = "",
    val businessId:      String  = "",
    val name:            String  = "",
    val description:     String  = "",
    val price:           Double  = 0.0,
    val durationMinutes: Int     = 60,
    val isActive:        Boolean = true,
    // hair | nails | brows | makeup | care
    val serviceCategory: String  = "hair"
) : Parcelable