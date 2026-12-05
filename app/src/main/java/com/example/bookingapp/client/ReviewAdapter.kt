package com.example.bookingapp.client

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.bookingapp.R
import com.example.bookingapp.databinding.ItemReviewBinding
import com.example.bookingapp.model.Review
import java.text.SimpleDateFormat
import java.util.Locale

class ReviewAdapter : ListAdapter<Review, ReviewAdapter.VH>(DIFF) {

    private val dateFmt = SimpleDateFormat("d MMM yyyy", Locale("ru"))

    inner class VH(val b: ItemReviewBinding) : RecyclerView.ViewHolder(b.root) {

        fun bind(review: Review) {
            val ctx = b.root.context
            val activeColor   = ContextCompat.getColor(ctx, R.color.status_pending)   // amber
            val inactiveColor = ContextCompat.getColor(ctx, R.color.dark_stroke)

            // Stars
            val stars = listOf(b.star1, b.star2, b.star3, b.star4, b.star5)
            stars.forEachIndexed { i, star ->
                star.setTextColor(if (i < review.rating) activeColor else inactiveColor)
            }

            // Client name
            b.tvClientName.text = review.clientName.ifBlank { "Клиент" }

            // Date
            b.tvDate.text = review.createdAt?.toDate()?.let { dateFmt.format(it) } ?: ""

            // Comment
            if (review.comment.isBlank()) {
                b.tvComment.visibility = View.GONE
            } else {
                b.tvComment.visibility = View.VISIBLE
                b.tvComment.text = review.comment
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(ItemReviewBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) =
        holder.bind(getItem(position))

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<Review>() {
            override fun areItemsTheSame(a: Review, b: Review) = a.id == b.id
            override fun areContentsTheSame(a: Review, b: Review) = a == b
        }
    }
}
