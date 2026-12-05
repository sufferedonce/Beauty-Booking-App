package com.example.bookingapp.client

import android.graphics.Color
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.bookingapp.databinding.ItemCategoryBinding
import com.example.bookingapp.model.Category

class CategoryAdapter(
    private val onClick: (Category) -> Unit
) : ListAdapter<Category, CategoryAdapter.VH>(DIFF) {

    private var selectedId = "all"

    fun setSelected(id: String) {
        selectedId = id
        notifyDataSetChanged()
    }

    inner class VH(val b: ItemCategoryBinding)
        : RecyclerView.ViewHolder(b.root) {

        fun bind(cat: Category) {
            b.tvEmoji.text = cat.emoji
            b.tvName.text  = cat.name

            val isSelected = cat.id == selectedId
            val accentColor = Color.parseColor(cat.color)

            if (isSelected) {
                // Выбранная — насыщенный фон категории
                b.root.setCardBackgroundColor(accentColor)
                b.root.strokeWidth = 0
                b.tvName.setTextColor(Color.WHITE)
                b.tvEmoji.setTextColor(Color.WHITE)
            } else {
                // Невыбранная — тёмный фон с цветным бордером
                b.root.setCardBackgroundColor(Color.argb(38,
                    Color.red(accentColor),
                    Color.green(accentColor),
                    Color.blue(accentColor)
                ))
                b.root.strokeWidth = 1
                b.root.strokeColor = Color.argb(100,
                    Color.red(accentColor),
                    Color.green(accentColor),
                    Color.blue(accentColor)
                )
                b.tvName.setTextColor(accentColor)
                b.tvEmoji.setTextColor(accentColor)
            }

            b.root.setOnClickListener { onClick(cat) }
        }
    }

    override fun onCreateViewHolder(p: ViewGroup, v: Int) =
        VH(ItemCategoryBinding.inflate(
            LayoutInflater.from(p.context), p, false
        ))

    override fun onBindViewHolder(h: VH, pos: Int) = h.bind(getItem(pos))

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<Category>() {
            override fun areItemsTheSame(a: Category, b: Category) = a.id == b.id
            override fun areContentsTheSame(a: Category, b: Category) = a == b
        }
    }
}