package com.example.bookingapp.master

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.bookingapp.R
import com.example.bookingapp.databinding.ItemAppointmentMasterBinding
import com.example.bookingapp.model.Appointment
import java.text.SimpleDateFormat
import java.util.Locale

class MasterAppointmentAdapter(
    private val onConfirm:    (Appointment) -> Unit,
    private val onReject:     (Appointment) -> Unit,
    private val onComplete:   (Appointment) -> Unit,
    private val onReschedule: (Appointment) -> Unit = {}
) : ListAdapter<Appointment, MasterAppointmentAdapter.VH>(DIFF) {

    private val fmt = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("ru"))

    inner class VH(val b: ItemAppointmentMasterBinding) : RecyclerView.ViewHolder(b.root) {

        fun bind(appt: Appointment) {
            val ctx = b.root.context

            b.tvServiceName.text = appt.serviceName
            b.tvDateTime.text    = appt.dateTime?.toDate()?.let { fmt.format(it) } ?: "—"
            b.tvPrice.text       = "${appt.price.toInt()} ₸"

            b.tvClientName.text = "Клиент: ${appt.clientName.ifBlank { "—" }}"
            b.tvOfflineBadge.visibility = if (appt.isOffline) View.VISIBLE else View.GONE

            // Status chip + accent bar
            when (appt.status) {
                "confirmed" -> {
                    b.tvStatus.text = "Подтверждено"
                    b.tvStatus.setTextColor(ContextCompat.getColor(ctx, R.color.status_confirmed))
                    b.tvStatus.background = ContextCompat.getDrawable(ctx, R.drawable.bg_status_confirmed)
                    b.statusBar.setBackgroundColor(ContextCompat.getColor(ctx, R.color.status_confirmed))
                }
                "cancelled" -> {
                    b.tvStatus.text = "Отменено"
                    b.tvStatus.setTextColor(ContextCompat.getColor(ctx, R.color.status_cancelled))
                    b.tvStatus.background = ContextCompat.getDrawable(ctx, R.drawable.bg_status_cancelled)
                    b.statusBar.setBackgroundColor(ContextCompat.getColor(ctx, R.color.status_cancelled))
                }
                "completed" -> {
                    b.tvStatus.text = "Завершено"
                    b.tvStatus.setTextColor(ContextCompat.getColor(ctx, R.color.primary))
                    b.tvStatus.background = ContextCompat.getDrawable(ctx, R.drawable.bg_primary_chip)
                    b.statusBar.setBackgroundColor(ContextCompat.getColor(ctx, R.color.primary))
                }
                else -> {
                    b.tvStatus.text = "Ожидает"
                    b.tvStatus.setTextColor(ContextCompat.getColor(ctx, R.color.status_pending))
                    b.tvStatus.background = ContextCompat.getDrawable(ctx, R.drawable.bg_status_pending)
                    b.statusBar.setBackgroundColor(ContextCompat.getColor(ctx, R.color.status_pending))
                }
            }

            // Кнопки по статусу
            val isPending    = appt.status == "pending"
            val isConfirmed  = appt.status == "confirmed"
            val isActive     = isPending || isConfirmed

            b.btnReschedule.visibility      = if (isActive)    View.VISIBLE else View.GONE
            b.layoutPendingButtons.visibility = if (isPending)  View.VISIBLE else View.GONE
            b.btnComplete.visibility          = if (isConfirmed) View.VISIBLE else View.GONE

            b.btnConfirm.setOnClickListener    { onConfirm(appt)    }
            b.btnReject.setOnClickListener     { onReject(appt)     }
            b.btnComplete.setOnClickListener   { onComplete(appt)   }
            b.btnReschedule.setOnClickListener { onReschedule(appt) }
        }
    }

    override fun onCreateViewHolder(p: ViewGroup, v: Int) =
        VH(ItemAppointmentMasterBinding.inflate(LayoutInflater.from(p.context), p, false))

    override fun onBindViewHolder(h: VH, pos: Int) = h.bind(getItem(pos))

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<Appointment>() {
            override fun areItemsTheSame(a: Appointment, b: Appointment) = a.id == b.id
            override fun areContentsTheSame(a: Appointment, b: Appointment) = a == b
        }
    }
}
