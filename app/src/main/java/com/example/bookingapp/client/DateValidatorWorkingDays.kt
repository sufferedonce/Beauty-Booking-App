package com.example.bookingapp.client

import android.os.Parcel
import android.os.Parcelable
import com.google.android.material.datepicker.CalendarConstraints
import java.util.Calendar
import java.util.TimeZone

/**
 * Валидатор для MaterialDatePicker.
 * Разрешает выбирать только дни из [workDays].
 * Формат workDays: 1=Пн, 2=Вт, 3=Ср, 4=Чт, 5=Пт, 6=Сб, 7=Вс
 */
class DateValidatorWorkingDays(
    private val workDays: List<Int>
) : CalendarConstraints.DateValidator {

    override fun isValid(dateUtcMs: Long): Boolean {
        if (workDays.isEmpty()) return true
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        cal.timeInMillis = dateUtcMs
        // Calendar.DAY_OF_WEEK: 1=Вс, 2=Пн, ..., 7=Сб — конвертируем в наш формат
        val ourDay = when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY    -> 1
            Calendar.TUESDAY   -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY  -> 4
            Calendar.FRIDAY    -> 5
            Calendar.SATURDAY  -> 6
            Calendar.SUNDAY    -> 7
            else               -> -1
        }
        return ourDay in workDays
    }

    // Parcelable — требуется MaterialDatePicker
    override fun describeContents() = 0

    override fun writeToParcel(dest: Parcel, flags: Int) {
        dest.writeIntArray(workDays.toIntArray())
    }

    companion object CREATOR : Parcelable.Creator<DateValidatorWorkingDays> {
        override fun createFromParcel(parcel: Parcel): DateValidatorWorkingDays {
            val arr = parcel.createIntArray() ?: intArrayOf()
            return DateValidatorWorkingDays(arr.toList())
        }
        override fun newArray(size: Int): Array<DateValidatorWorkingDays?> = arrayOfNulls(size)
    }
}
