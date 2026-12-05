package com.example.bookingapp.appointments

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.bookingapp.R
import com.example.bookingapp.databinding.ItemAppointmentClientBinding
import com.example.bookingapp.model.Appointment
import java.text.SimpleDateFormat
import java.util.Locale

class ClientAppointmentAdapter(
    private val onCancel: (Appointment) -> Unit,
    private val onReview: (Appointment) -> Unit,
    private val onRepeat: (Appointment) -> Unit = {}
) : ListAdapter<Appointment, ClientAppointmentAdapter.VH>(DIFF) {

    private val fmt = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("ru"))

    inner class VH(val b: ItemAppointmentClientBinding) : RecyclerView.ViewHolder(b.root) {

        fun bind(appt: Appointment) {
            val ctx = b.root.context

            b.tvServiceName.text = appt.serviceName
            b.tvMasterName.text  = "Мастер: ${appt.masterName}"
            b.tvDateTime.text    = appt.dateTime?.toDate()?.let { fmt.format(it) } ?: "—"
            b.tvPrice.text       = "${appt.price.toInt()} ₸"

            // Status chip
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

            // Кнопка отмены — только pending/confirmed, не менее чем за 2 часа
            val isActiveSt = appt.status == "pending" || appt.status == "confirmed"
            val twoHoursMs = 2 * 60 * 60 * 1000L
            val canCancel  = isActiveSt &&
                appt.dateTime != null &&
                appt.dateTime.toDate().time - System.currentTimeMillis() > twoHoursMs

            b.btnCancel.visibility = if (canCancel) View.VISIBLE else View.GONE
            b.btnCancel.setOnClickListener { onCancel(appt) }

            // Плашка "отмена недоступна" — активная запись, но дедлайн прошёл
            val pastDeadline = isActiveSt && !canCancel
            b.layoutCancelDeadline.visibility = if (pastDeadline) View.VISIBLE else View.GONE

            // Кнопка отзыва — только completed + ещё не оставлен
            b.btnReview.visibility = if (appt.status == "completed" && !appt.isReviewed)
                View.VISIBLE else View.GONE
            b.btnReview.setOnClickListener { onReview(appt) }

            // Кнопка "Повторить" — для completed или cancelled
            b.btnRepeat.visibility = if (appt.status == "completed" || appt.status == "cancelled")
                View.VISIBLE else View.GONE
            b.btnRepeat.setOnClickListener { onRepeat(appt) }
        }
    }

    override fun onCreateViewHolder(p: ViewGroup, v: Int) =
        VH(ItemAppointmentClientBinding.inflate(LayoutInflater.from(p.context), p, false))

    override fun onBindViewHolder(h: VH, pos: Int) = h.bind(getItem(pos))

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<Appointment>() {
            override fun areItemsTheSame(a: Appointment, b: Appointment) = a.id == b.id
            override fun areContentsTheSame(a: Appointment, b: Appointment) = a == b
        }
    }
}
