package com.example.bookingapp.admin

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.bookingapp.databinding.ItemServiceAdminBinding
import com.example.bookingapp.model.Service

class ServiceAdminAdapter(
    private val onEdit:   (Service) -> Unit,
    private val onDelete: (Service) -> Unit
) : ListAdapter<Service, ServiceAdminAdapter.VH>(DIFF) {

    inner class VH(val b: ItemServiceAdminBinding) : RecyclerView.ViewHolder(b.root) {

        fun bind(service: Service) {
            b.tvServiceName.text  = service.name
            b.tvDescription.text  = service.description.ifBlank { "Без описания" }
            b.tvPrice.text        = "${service.price.toInt()} ₸"
            b.tvDuration.text     = "⏱ ${service.durationMinutes} мин"

            b.tvActive.text = if (service.isActive) "Активна" else "Скрыта"

            b.btnEdit.setOnClickListener   { onEdit(service) }
            b.btnDelete.setOnClickListener { onDelete(service) }
        }
    }

    override fun onCreateViewHolder(p: ViewGroup, v: Int) =
        VH(ItemServiceAdminBinding.inflate(LayoutInflater.from(p.context), p, false))

    override fun onBindViewHolder(h: VH, pos: Int) = h.bind(getItem(pos))

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<Service>() {
            override fun areItemsTheSame(a: Service, b: Service) = a.id == b.id
            override fun areContentsTheSame(a: Service, b: Service) = a == b
        }
    }
}
