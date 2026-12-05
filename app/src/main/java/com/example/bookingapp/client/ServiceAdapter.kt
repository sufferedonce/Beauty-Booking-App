package com.example.bookingapp.client

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.bookingapp.databinding.ItemServiceClientBinding
import com.example.bookingapp.model.Service

class ServiceClientAdapter(
    private val onClick: (Service) -> Unit
) : ListAdapter<Service, ServiceClientAdapter.VH>(DIFF) {

    private var selectedId = ""

    fun setSelected(id: String) {
        selectedId = id
        notifyDataSetChanged()
    }

    inner class VH(val b: ItemServiceClientBinding)
        : RecyclerView.ViewHolder(b.root) {

        fun bind(s: Service) {
            b.tvName.text     = s.name
            b.tvDesc.text     = s.description
            b.tvPrice.text    = "${s.price.toInt()} ₸"
            b.tvDuration.text = "${s.durationMinutes} мин"

            val isSelected = s.id == selectedId
            b.root.strokeWidth = if (isSelected) 2 else 0
            b.root.strokeColor =
                b.root.context.getColor(com.example.bookingapp.R.color.primary)

            b.root.setOnClickListener { onClick(s) }
        }
    }

    override fun onCreateViewHolder(p: ViewGroup, v: Int) =
        VH(ItemServiceClientBinding.inflate(
            LayoutInflater.from(p.context), p, false
        ))

    override fun onBindViewHolder(h: VH, pos: Int) = h.bind(getItem(pos))

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<Service>() {
            override fun areItemsTheSame(a: Service, b: Service) = a.id == b.id
            override fun areContentsTheSame(a: Service, b: Service) = a == b
        }
    }
}