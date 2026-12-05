package com.example.bookingapp.master

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.bookingapp.databinding.ItemScheduleSlotBinding

class ScheduleSlotAdapter(
    private val onToggle: (ScheduleSlot) -> Unit
) : ListAdapter<ScheduleSlot, ScheduleSlotAdapter.VH>(DiffCb()) {

    inner class VH(private val b: ItemScheduleSlotBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(slot: ScheduleSlot) {
            b.tvTime.text = slot.time
            when (slot.status) {
                SlotStatus.FREE -> {
                    b.tvTime.setTextColor(Color.parseColor("#55FFFFFF"))
                    b.groupBlocked.visibility = View.GONE
                    b.divLine.visibility      = View.VISIBLE
                    b.root.setBackgroundColor(Color.TRANSPARENT)
                    b.root.alpha = 1f
                    b.root.isClickable = true
                    b.root.setOnClickListener { onToggle(slot) }
                }
                SlotStatus.BLOCKED -> {
                    b.tvTime.setTextColor(Color.parseColor("#888888"))
                    b.groupBlocked.visibility = View.VISIBLE
                    b.divLine.visibility      = View.GONE
                    b.root.setBackgroundColor(Color.parseColor("#1A888888"))
                    b.root.alpha = 1f
                    b.root.isClickable = true
                    b.root.setOnClickListener { onToggle(slot) }
                }
                SlotStatus.BOOKED -> {
                    b.tvTime.setTextColor(Color.parseColor("#F59E0B"))
                    b.groupBlocked.visibility = View.GONE
                    b.divLine.visibility      = View.VISIBLE
                    b.root.alpha = 0.7f
                    b.root.isClickable = false
                    b.root.setOnClickListener(null)
                }
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val b = ItemScheduleSlotBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(b)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(getItem(position))

    class DiffCb : DiffUtil.ItemCallback<ScheduleSlot>() {
        override fun areItemsTheSame(a: ScheduleSlot, b: ScheduleSlot) = a.time == b.time
        override fun areContentsTheSame(a: ScheduleSlot, b: ScheduleSlot) = a == b
    }
}
