package com.example.bookingapp.admin

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.example.bookingapp.R
import com.example.bookingapp.databinding.ItemMasterAdminBinding
import com.example.bookingapp.model.Master

class MasterAdminAdapter(
    private val onRemove:         (Master) -> Unit,
    private val onAssignServices: (Master) -> Unit = {},
    private val onDaysOff:        (Master) -> Unit = {},
    private val onReport:         (Master) -> Unit = {}
) : ListAdapter<Master, MasterAdminAdapter.VH>(DIFF) {

    inner class VH(val b: ItemMasterAdminBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(master: Master) {
            b.tvName.text = master.name
            if (master.photoUrl.isNotBlank()) {
                b.ivAvatar.load(master.photoUrl) { placeholder(R.drawable.ic_person) }
            }
            b.btnRemove.setOnClickListener   { onRemove(master) }
            b.btnServices.setOnClickListener { onAssignServices(master) }
            b.btnDaysOff.setOnClickListener  { onDaysOff(master) }
            b.btnReport.setOnClickListener   { onReport(master) }

            // Показываем сколько услуг и выходных дней
            val svcCount = master.serviceIds.size
            val offCount = master.blockedDates.size
            b.tvSpecialization.text = buildString {
                append(master.specialization)
                if (svcCount > 0) append("  •  $svcCount усл.")
                if (offCount > 0) append("  •  $offCount вых.")
            }
        }
    }

    override fun onCreateViewHolder(p: ViewGroup, v: Int) =
        VH(ItemMasterAdminBinding.inflate(LayoutInflater.from(p.context), p, false))

    override fun onBindViewHolder(h: VH, pos: Int) = h.bind(getItem(pos))

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<Master>() {
            override fun areItemsTheSame(a: Master, b: Master) = a.id == b.id
            override fun areContentsTheSame(a: Master, b: Master) = a == b
        }
    }
}
