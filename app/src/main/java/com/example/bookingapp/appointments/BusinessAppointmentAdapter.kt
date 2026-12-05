package com.example.bookingapp.appointments

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import com.example.bookingapp.R
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.bookingapp.databinding.ItemAppointmentBizBinding
import com.example.bookingapp.model.Appointment
import java.text.SimpleDateFormat
import java.util.Locale

class BusinessAppointmentAdapter(
    private val onConfirm: (Appointment) -> Unit,
    private val onReject:  (Appointment) -> Unit,
    private val onChat:    (Appointment) -> Unit = {}
) : ListAdapter<Appointment, BusinessAppointmentAdapter.VH>(DIFF) {

    private val fmt = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("ru"))

    inner class VH(val b: ItemAppointmentBizBinding)
        : RecyclerView.ViewHolder(b.root) {

        fun bind(appt: Appointment) {
            b.tvServiceName.text = appt.serviceName
            b.tvDateTime.text    = appt.dateTime?.toDate()?.let { fmt.format(it) } ?: "—"
            b.tvPrice.text       = "${appt.price.toInt()} ₸"

            // Показываем имя клиента, если есть — иначе короткий ID
            b.tvClientId.text = if (appt.clientName.isNotBlank())
                appt.clientName
            else
                "Клиент: ${appt.clientId.take(8)}..."

            val ctx = b.root.context
            when (appt.status) {
                "confirmed" -> {
                    b.tvStatus.text = "Подтверждено"
                    b.tvStatus.setTextColor(ContextCompat.getColor(ctx, R.color.status_confirmed))
                }
                "cancelled" -> {
                    b.tvStatus.text = "Отменено"
                    b.tvStatus.setTextColor(ContextCompat.getColor(ctx, R.color.status_cancelled))
                }
                else -> {
                    b.tvStatus.text = "Ожидает"
                    b.tvStatus.setTextColor(ContextCompat.getColor(ctx, R.color.status_pending))
                }
            }

            // Кнопки действий — только для pending
            val isPending = appt.status == "pending"
            b.btnConfirm.visibility = if (isPending) View.VISIBLE else View.GONE
            b.btnReject.visibility  = if (isPending) View.VISIBLE else View.GONE

            b.btnConfirm.setOnClickListener { onConfirm(appt) }
            b.btnReject.setOnClickListener  { onReject(appt) }

            // Кнопка чата — доступна всегда если есть clientId
            b.btnChat.visibility = if (appt.clientId.isNotBlank()) View.VISIBLE else View.GONE
            b.btnChat.setOnClickListener { onChat(appt) }
        }
    }

    override fun onCreateViewHolder(p: ViewGroup, v: Int) =
        VH(ItemAppointmentBizBinding.inflate(
            LayoutInflater.from(p.context), p, false
        ))

    override fun onBindViewHolder(h: VH, pos: Int) = h.bind(getItem(pos))

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<Appointment>() {
            override fun areItemsTheSame(a: Appointment, b: Appointment) = a.id == b.id
            override fun areContentsTheSame(a: Appointment, b: Appointment) = a == b
        }
    }
}
