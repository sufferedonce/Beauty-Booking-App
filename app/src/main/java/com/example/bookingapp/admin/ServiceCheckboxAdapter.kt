package com.example.bookingapp.admin

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.bookingapp.databinding.ItemServiceCheckboxBinding
import com.example.bookingapp.model.Service

class ServiceCheckboxAdapter(
    private val onToggle: (serviceId: String, checked: Boolean) -> Unit
) : RecyclerView.Adapter<ServiceCheckboxAdapter.VH>() {

    private val items    = mutableListOf<Service>()
    private val selected = mutableSetOf<String>()

    fun setData(services: List<Service>, selectedIds: List<String>) {
        items.clear()
        items.addAll(services)
        selected.clear()
        selected.addAll(selectedIds)
        notifyDataSetChanged()
    }

    fun getSelectedIds(): List<String> = selected.toList()

    inner class VH(val b: ItemServiceCheckboxBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(service: Service) {
            b.tvServiceName.text = service.name
            b.tvServiceInfo.text = "⏱ ${service.durationMinutes} мин"
            b.tvPrice.text       = "${service.price.toInt()} ₸"

            // Устанавливаем без лишнего срабатывания listener'а
            b.cbService.setOnCheckedChangeListener(null)
            b.cbService.isChecked = service.id in selected

            b.cbService.setOnCheckedChangeListener { _, isChecked ->
                if (isChecked) selected.add(service.id) else selected.remove(service.id)
                onToggle(service.id, isChecked)
            }

            // Нажатие на строку тоже тоглит чекбокс
            b.root.setOnClickListener { b.cbService.toggle() }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(ItemServiceCheckboxBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(items[position])
    override fun getItemCount() = items.size
}
