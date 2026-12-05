package com.example.bookingapp.master

enum class SlotStatus { FREE, BLOCKED, BOOKED }

data class ScheduleSlot(
    val time: String,           // "HH:mm"
    val status: SlotStatus,
    val info: String = ""       // для BOOKED: "Имя клиента — Услуга"
)
