package com.example.bookingapp.client

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.example.bookingapp.R
import com.example.bookingapp.databinding.ItemMasterBinding
import com.example.bookingapp.model.Master

class MasterAdapter(
    private val onClick: (Master) -> Unit
) : ListAdapter<Master, MasterAdapter.VH>(DIFF) {

    private var selectedId = ""

    fun setSelected(id: String) {
        selectedId = id
        notifyDataSetChanged()
    }

    inner class VH(val b: ItemMasterBinding)
        : RecyclerView.ViewHolder(b.root) {

        fun bind(master: Master) {
            b.tvName.text           = master.name
            b.tvSpecialization.text = master.specialization
            b.tvRating.text         = if (master.rating > 0)
                "★ ${master.rating}" else "Новый"

            if (master.photoUrl.isNotBlank()) {
                b.ivPhoto.load(master.photoUrl) {
                    crossfade(true)
                    placeholder(R.drawable.ic_person)
                    transformations(coil.transform.CircleCropTransformation())
                }
            } else {
                b.ivPhoto.setImageResource(R.drawable.ic_person)
            }

            // Выделение выбранного мастера
            val isSelected = master.uid == selectedId
            b.root.setCardBackgroundColor(
                if (isSelected)
                    b.root.context.getColor(com.example.bookingapp.R.color.primary_container_dark)
                else
                    b.root.context.getColor(com.example.bookingapp.R.color.dark_surface)
            )
            b.ivCheck.visibility = if (isSelected)
                android.view.View.VISIBLE else android.view.View.GONE

            b.root.setOnClickListener { onClick(master) }
        }
    }

    override fun onCreateViewHolder(p: ViewGroup, v: Int) =
        VH(ItemMasterBinding.inflate(
            LayoutInflater.from(p.context), p, false
        ))

    override fun onBindViewHolder(h: VH, pos: Int) = h.bind(getItem(pos))

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<Master>() {
            override fun areItemsTheSame(a: Master, b: Master) = a.uid == b.uid
            override fun areContentsTheSame(a: Master, b: Master) = a == b
        }
    }
}