package com.example.bookingapp.client

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.ImageView
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.example.bookingapp.R

/**
 * Адаптер для ViewPager2 внутри карточки бизнеса.
 * Показывает список фото — если пусто, показывает placeholder.
 */
class BannerPhotoAdapter(
    private val urls: List<String>
) : RecyclerView.Adapter<BannerPhotoAdapter.VH>() {

    class VH(val iv: ImageView) : RecyclerView.ViewHolder(iv)

    override fun getItemCount() = urls.size.coerceAtLeast(1)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val iv = ImageView(parent.context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        return VH(iv)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val url = urls.getOrNull(position)
        if (url.isNullOrBlank()) {
            holder.iv.setImageResource(R.drawable.ic_business_placeholder)
        } else {
            holder.iv.load(url) {
                crossfade(true)
                placeholder(R.drawable.ic_business_placeholder)
                error(R.drawable.ic_business_placeholder)
            }
        }
    }
}
