package com.example.bookingapp.client

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.bookingapp.R
import com.example.bookingapp.databinding.ItemServiceBookingBinding
import com.example.bookingapp.model.Service

class ServiceBookingAdapter(
    private val onClick: (Service) -> Unit
) : ListAdapter<Service, ServiceBookingAdapter.VH>(Diff) {

    private var selectedId: String? = null

    fun setSelected(id: String) {
        val old = selectedId
        selectedId = id
        currentList.forEachIndexed { i, s ->
            if (s.id == old || s.id == id) notifyItemChanged(i)
        }
    }

    inner class VH(private val b: ItemServiceBookingBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(service: Service) {
            val isSelected = service.id == selectedId

            b.cardRoot.setBackgroundResource(
                if (isSelected) R.drawable.bg_booking_card_selected
                else R.drawable.bg_booking_card
            )

            b.tvServiceName.text = service.name
            b.tvDescription.text = service.description
            b.tvPrice.text       = "${service.price.toInt()} ₸"
            b.tvDuration.text    = "${service.durationMinutes} мин"

            b.root.setOnClickListener { onClick(service) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = VH(
        ItemServiceBookingBinding.inflate(LayoutInflater.from(parent.context), parent, false)
    )

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(getItem(position))

    companion object Diff : DiffUtil.ItemCallback<Service>() {
        override fun areItemsTheSame(a: Service, b: Service) = a.id == b.id
        override fun areContentsTheSame(a: Service, b: Service) = a == b
    }
}
