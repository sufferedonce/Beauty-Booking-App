package com.example.bookingapp.master

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.bookingapp.R
import com.example.bookingapp.databinding.ItemAppointmentMasterBinding
import com.example.bookingapp.databinding.ItemScheduleSlotBinding
import com.example.bookingapp.model.Appointment
import java.text.SimpleDateFormat
import java.util.Locale

class ScheduleAdapter(
    private val onToggle:     (String) -> Unit,        // time — toggle block/free
    private val onConfirm:    (Appointment) -> Unit,
    private val onReject:     (Appointment) -> Unit,
    private val onComplete:   (Appointment) -> Unit,
    private val onReschedule: (Appointment) -> Unit = {}
) : ListAdapter<ScheduleItem, RecyclerView.ViewHolder>(DiffCb()) {

    private val fmt = SimpleDateFormat("HH:mm", Locale("ru"))

    companion object {
        private const val TYPE_SLOT   = 0
        private const val TYPE_BOOKED = 1
    }

    override fun getItemViewType(position: Int) = when (getItem(position)) {
        is ScheduleItem.Slot   -> TYPE_SLOT
        is ScheduleItem.Booked -> TYPE_BOOKED
    }

    // ─── ViewHolders ────────────────────────────────────────────────────────

    inner class SlotVH(private val b: ItemScheduleSlotBinding) :
        RecyclerView.ViewHolder(b.root) {

        fun bind(item: ScheduleItem.Slot) {
            b.tvTime.text = item.time
            when {
                item.isPast -> {
                    // Прошедшие слоты — серые, нельзя нажимать
                    b.tvTime.setTextColor(Color.parseColor("#33FFFFFF"))
                    b.groupBlocked.visibility = View.GONE
                    b.divLine.visibility      = View.VISIBLE
                    b.root.setBackgroundColor(Color.TRANSPARENT)
                    b.root.alpha = 0.35f
                    b.root.setOnClickListener(null)
                }
                item.blocked -> {
                    b.root.alpha = 1f
                    b.tvTime.setTextColor(Color.parseColor("#888888"))
                    b.groupBlocked.visibility = View.VISIBLE
                    b.divLine.visibility      = View.GONE
                    b.root.setBackgroundColor(Color.parseColor("#1A888888"))
                    b.root.setOnClickListener { onToggle(item.time) }
                }
                else -> {
                    b.root.alpha = 1f
                    b.tvTime.setTextColor(Color.parseColor("#55FFFFFF"))
                    b.groupBlocked.visibility = View.GONE
                    b.divLine.visibility      = View.VISIBLE
                    b.root.setBackgroundColor(Color.TRANSPARENT)
                    b.root.setOnClickListener { onToggle(item.time) }
                }
            }
        }
    }

    inner class BookedVH(private val b: ItemAppointmentMasterBinding) :
        RecyclerView.ViewHolder(b.root) {

        fun bind(item: ScheduleItem.Booked) {
            val appt = item.appointment
            val ctx  = b.root.context

            b.tvServiceName.text = appt.serviceName
            b.tvDateTime.text    = appt.dateTime?.toDate()?.let { fmt.format(it) } ?: item.time
            b.tvPrice.text       = "${appt.price.toInt()} ₸"
            b.tvClientName.text  = "Клиент: ${appt.clientName.ifBlank { "—" }}"
            b.tvOfflineBadge.visibility = if (appt.isOffline) View.VISIBLE else View.GONE

            when (appt.status) {
                "confirmed" -> {
                    b.tvStatus.text = "Подтверждено"
                    b.tvStatus.setTextColor(ContextCompat.getColor(ctx, R.color.status_confirmed))
                    b.tvStatus.background = ContextCompat.getDrawable(ctx, R.drawable.bg_status_confirmed)
                }
                "cancelled" -> {
                    b.tvStatus.text = "Отменено"
                    b.tvStatus.setTextColor(ContextCompat.getColor(ctx, R.color.status_cancelled))
                    b.tvStatus.background = ContextCompat.getDrawable(ctx, R.drawable.bg_status_cancelled)
                }
                "completed" -> {
                    b.tvStatus.text = "Завершено"
                    b.tvStatus.setTextColor(ContextCompat.getColor(ctx, R.color.primary))
                    b.tvStatus.background = ContextCompat.getDrawable(ctx, R.drawable.bg_primary_chip)
                }
                else -> {
                    b.tvStatus.text = "Ожидает"
                    b.tvStatus.setTextColor(ContextCompat.getColor(ctx, R.color.status_pending))
                    b.tvStatus.background = ContextCompat.getDrawable(ctx, R.drawable.bg_status_pending)
                }
            }

            val isPending   = appt.status == "pending"
            val isConfirmed = appt.status == "confirmed"
            val isActive    = isPending || isConfirmed

            b.btnReschedule.visibility        = if (isActive)    View.VISIBLE else View.GONE
            b.layoutPendingButtons.visibility = if (isPending)   View.VISIBLE else View.GONE
            b.btnComplete.visibility          = if (isConfirmed) View.VISIBLE else View.GONE

            b.btnConfirm.setOnClickListener    { onConfirm(appt)    }
            b.btnReject.setOnClickListener     { onReject(appt)     }
            b.btnComplete.setOnClickListener   { onComplete(appt)   }
            b.btnReschedule.setOnClickListener { onReschedule(appt) }
        }
    }

    // ─── Adapter overrides ──────────────────────────────────────────────────

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            TYPE_BOOKED -> BookedVH(
                ItemAppointmentMasterBinding.inflate(inflater, parent, false)
            )
            else -> SlotVH(
                ItemScheduleSlotBinding.inflate(inflater, parent, false)
            )
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val item = getItem(position)) {
            is ScheduleItem.Slot   -> (holder as SlotVH).bind(item)
            is ScheduleItem.Booked -> (holder as BookedVH).bind(item)
        }
    }

    class DiffCb : DiffUtil.ItemCallback<ScheduleItem>() {
        override fun areItemsTheSame(a: ScheduleItem, b: ScheduleItem): Boolean {
            return when {
                a is ScheduleItem.Slot   && b is ScheduleItem.Slot   -> a.time == b.time
                a is ScheduleItem.Booked && b is ScheduleItem.Booked -> a.appointment.id == b.appointment.id
                else -> false
            }
        }
        override fun areContentsTheSame(a: ScheduleItem, b: ScheduleItem) = a == b
    }
}
