package com.example.bookingapp.client

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.bookingapp.R
import com.example.bookingapp.databinding.ItemTimeSlotBinding

data class TimeSlot(
    val time:   String,
    val isBusy: Boolean,
    val isPast: Boolean = false   // прошедшие слоты сегодняшнего дня
)

class TimeSlotAdapter(
    private val onClick: (TimeSlot) -> Unit
) : RecyclerView.Adapter<TimeSlotAdapter.VH>() {

    private var slots: List<TimeSlot> = emptyList()
    private var selectedTime: String? = null

    fun submitSlots(list: List<TimeSlot>) {
        slots = list
        notifyDataSetChanged()
    }

    fun setSelected(time: String) {
        val old = selectedTime
        selectedTime = time
        slots.forEachIndexed { i, s ->
            if (s.time == old || s.time == time) notifyItemChanged(i)
        }
    }

    inner class VH(private val b: ItemTimeSlotBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(slot: TimeSlot) {
            b.tvSlot.text = slot.time

            when {
                slot.isPast -> {
                    // Прошедшее время — серый, нельзя выбрать
                    b.tvSlot.setBackgroundResource(R.drawable.bg_time_slot_busy)
                    b.tvSlot.setTextColor(0xFF4A4A6A.toInt())
                    b.tvSlot.isEnabled = false
                    b.tvSlot.alpha = 0.35f
                }
                slot.isBusy -> {
                    // Занятый слот
                    b.tvSlot.setBackgroundResource(R.drawable.bg_time_slot_busy)
                    b.tvSlot.setTextColor(0xFF2E2E45.toInt())
                    b.tvSlot.isEnabled = false
                    b.tvSlot.alpha = 0.55f
                }
                slot.time == selectedTime -> {
                    // Выбранный
                    b.tvSlot.setBackgroundResource(R.drawable.bg_time_slot_selected)
                    b.tvSlot.setTextColor(0xFFFFFFFF.toInt())
                    b.tvSlot.isEnabled = true
                    b.tvSlot.alpha = 1f
                }
                else -> {
                    // Доступный
                    b.tvSlot.setBackgroundResource(R.drawable.bg_time_slot_available)
                    b.tvSlot.setTextColor(0xFF94A3B8.toInt())
                    b.tvSlot.isEnabled = true
                    b.tvSlot.alpha = 1f
                }
            }

            b.tvSlot.setOnClickListener {
                if (!slot.isBusy && !slot.isPast) onClick(slot)
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = VH(
        ItemTimeSlotBinding.inflate(LayoutInflater.from(parent.context), parent, false)
    )

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(slots[position])
    override fun getItemCount() = slots.size
}
