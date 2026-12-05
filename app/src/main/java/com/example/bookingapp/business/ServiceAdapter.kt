package com.example.bookingapp.business

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.bookingapp.databinding.ItemServiceBinding
import com.example.bookingapp.model.Service

class ServiceAdapter(
    private val onEdit:   (Service) -> Unit,
    private val onDelete: (Service) -> Unit
) : ListAdapter<Service, ServiceAdapter.ViewHolder>(DIFF) {

    inner class ViewHolder(
        private val b: ItemServiceBinding
    ) : RecyclerView.ViewHolder(b.root) {

        fun bind(service: Service) {
            b.tvServiceName.text    = service.name
            b.tvServiceDesc.text    = service.description
            b.tvServicePrice.text   = "${service.price.toInt()} ₸"
            b.tvServiceDuration.text = "${service.durationMinutes} мин"

            b.btnEdit.setOnClickListener   { onEdit(service) }
            b.btnDelete.setOnClickListener { onDelete(service) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val b = ItemServiceBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(b)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) =
        holder.bind(getItem(position))

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<Service>() {
            override fun areItemsTheSame(a: Service, b: Service) = a.id == b.id
            override fun areContentsTheSame(a: Service, b: Service) = a == b
        }
    }
}