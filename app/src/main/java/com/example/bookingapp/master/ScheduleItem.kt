package com.example.bookingapp.master

import com.example.bookingapp.model.Appointment

sealed class ScheduleItem {
    /** Свободный или заблокированный слот */
    data class Slot(val time: String, val blocked: Boolean, val isPast: Boolean = false) : ScheduleItem()
    /** Запись клиента */
    data class Booked(val time: String, val appointment: Appointment) : ScheduleItem()
}
