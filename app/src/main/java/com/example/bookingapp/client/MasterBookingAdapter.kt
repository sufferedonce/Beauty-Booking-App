package com.example.bookingapp.client

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.example.bookingapp.R
import com.example.bookingapp.databinding.ItemMasterBookingBinding
import com.example.bookingapp.model.Master

class MasterBookingAdapter(
    private val onClick: (Master) -> Unit
) : ListAdapter<Master, MasterBookingAdapter.VH>(Diff) {

    private var selectedId: String? = null

    fun setSelected(id: String) {
        val old = selectedId
        selectedId = id
        currentList.forEachIndexed { i, m ->
            if (m.uid == old || m.uid == id) notifyItemChanged(i)
        }
    }

    inner class VH(private val b: ItemMasterBookingBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(master: Master) {
            val isSelected = master.uid == selectedId

            b.cardRoot.setBackgroundResource(
                if (isSelected) R.drawable.bg_booking_card_selected
                else R.drawable.bg_booking_card
            )

            b.ivMasterPhoto.load(master.photoUrl.ifBlank { null }) {
                placeholder(R.drawable.ic_person)
                error(R.drawable.ic_person)
                crossfade(true)
            }

            b.tvMasterName.text     = master.name
            b.tvSpecialization.text = master.specialization
            b.tvDescription.text    = master.description

            b.tvRating.text = if (master.rating > 0)
                "★ ${"%.1f".format(master.rating)}"
            else "Новый"

            b.tvRating.setTextColor(
                if (master.rating > 0) 0xFFFFBB33.toInt() else 0xFF94A3B8.toInt()
            )

            b.tvReviewCount.text = if (master.reviewCount > 0)
                "${master.reviewCount} отзывов" else ""

            b.root.setOnClickListener { onClick(master) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = VH(
        ItemMasterBookingBinding.inflate(LayoutInflater.from(parent.context), parent, false)
    )

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(getItem(position))

    companion object Diff : DiffUtil.ItemCallback<Master>() {
        override fun areItemsTheSame(a: Master, b: Master) = a.uid == b.uid
        override fun areContentsTheSame(a: Master, b: Master) = a == b
    }
}
