package com.example.bookingapp.client

import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.example.bookingapp.R
import com.example.bookingapp.databinding.ItemBusinessCardBinding
import com.example.bookingapp.model.Business
import com.google.android.material.chip.Chip

class BusinessAdapter(
    private val onClick:         (Business) -> Unit,
    private val onFavoriteClick: (Business, Boolean) -> Unit = { _, _ -> }
) : ListAdapter<Business, BusinessAdapter.VH>(DIFF) {

    private var favorites: Set<String> = emptySet()

    fun setFavorites(ids: List<String>) {
        favorites = ids.toSet()
        notifyDataSetChanged()
    }

    // ── ViewHolder ────────────────────────────────────────────────────────────
    inner class VH(val b: ItemBusinessCardBinding) : RecyclerView.ViewHolder(b.root) {

        private val handler  = Handler(Looper.getMainLooper())
        private var runnable: Runnable? = null
        private var pageCount = 0

        private val pageListener = object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                updateDots(position)
            }
        }

        fun bind(biz: Business) {
            b.tvName.text    = biz.name
            b.tvAddress.text = biz.address
            b.tvRating.text  = if (biz.rating > 0) "★ ${String.format("%.1f", biz.rating)}" else "Новый"
            b.tvMasters.text = if (biz.masterCount > 0) "${biz.masterCount} мастеров" else ""

            // Собираем список фото: сначала photos[], затем одиночный photoUrl как запасной
            val photos = biz.photos.filter { it.isNotBlank() }.ifEmpty {
                if (biz.photoUrl.isNotBlank()) listOf(biz.photoUrl) else emptyList()
            }
            pageCount = photos.size

            // ViewPager2
            b.vpPhotos.unregisterOnPageChangeCallback(pageListener)
            b.vpPhotos.adapter = BannerPhotoAdapter(photos)
            b.vpPhotos.setCurrentItem(0, false)
            b.vpPhotos.registerOnPageChangeCallback(pageListener)

            // Точки
            buildDots(photos.size)
            updateDots(0)

            // Автопрокрутка
            stopAutoScroll()
            if (photos.size > 1) startAutoScroll()

            // Чипы категорий
            b.chipGroupServices.removeAllViews()
            val categoryLabel = mapOf(
                "hair"   to "✂️ Волосы",
                "nails"  to "💅 Ногти",
                "brows"  to "👁️ Брови",
                "makeup" to "💋 Макияж",
                "care"   to "🌿 Уход"
            )
            biz.serviceCategories.take(3).forEach { cat ->
                val label = categoryLabel[cat] ?: return@forEach
                val chip = Chip(b.root.context).apply {
                    text        = label
                    textSize    = 10f
                    isEnabled   = false
                    isClickable = false
                    setChipBackgroundColorResource(R.color.primary_container_dark)
                    setTextColor(b.root.context.getColor(R.color.primary_light))
                    chipMinHeight    = 28f.dpToPx(b.root.context)
                    chipStartPadding = 6f.dpToPx(b.root.context)
                    chipEndPadding   = 6f.dpToPx(b.root.context)
                }
                b.chipGroupServices.addView(chip)
            }

            // Сердечко
            val isFav = biz.id in favorites
            b.ivFavorite.setImageResource(
                if (isFav) R.drawable.ic_heart_filled else R.drawable.ic_heart_outline
            )
            b.ivFavorite.setOnClickListener {
                val newState = biz.id !in favorites
                favorites = if (newState) favorites + biz.id else favorites - biz.id
                b.ivFavorite.setImageResource(
                    if (newState) R.drawable.ic_heart_filled else R.drawable.ic_heart_outline
                )
                b.ivFavorite.animate().scaleX(1.3f).scaleY(1.3f).setDuration(120)
                    .withEndAction {
                        b.ivFavorite.animate().scaleX(1f).scaleY(1f).setDuration(100).start()
                    }.start()
                onFavoriteClick(biz, newState)
            }

            b.root.setOnClickListener { onClick(biz) }
        }

        // Строим точки-индикаторы
        private fun buildDots(count: Int) {
            b.dotsLayout.removeAllViews()
            if (count <= 1) return
            repeat(count) {
                val dot = ImageView(b.root.context).apply {
                    setImageResource(R.drawable.dot_inactive)
                    val size = dpToPx(b.root.context, 8)
                    val margin = dpToPx(b.root.context, 3)
                    layoutParams = LinearLayout.LayoutParams(size, size).also { lp ->
                        lp.setMargins(margin, 0, margin, 0)
                    }
                }
                b.dotsLayout.addView(dot)
            }
        }

        // Обновляем активную точку
        fun updateDots(position: Int) {
            val count = b.dotsLayout.childCount
            for (i in 0 until count) {
                val dot = b.dotsLayout.getChildAt(i) as? ImageView ?: continue
                dot.setImageResource(
                    if (i == position) R.drawable.dot_active else R.drawable.dot_inactive
                )
                val size = dpToPx(b.root.context, if (i == position) 8 else 6)
                dot.layoutParams = LinearLayout.LayoutParams(size, size).also { lp ->
                    lp.setMargins(dpToPx(b.root.context, 3), 0, dpToPx(b.root.context, 3), 0)
                }
            }
        }

        // Автопрокрутка: каждые 3 секунды
        fun startAutoScroll() {
            runnable = object : Runnable {
                override fun run() {
                    if (pageCount <= 1) return
                    val next = (b.vpPhotos.currentItem + 1) % pageCount
                    b.vpPhotos.setCurrentItem(next, true)
                    handler.postDelayed(this, 3_000L)
                }
            }
            handler.postDelayed(runnable!!, 3_000L)
        }

        fun stopAutoScroll() {
            runnable?.let { handler.removeCallbacks(it) }
            runnable = null
        }
    }

    // ── Adapter overrides ──────────────────────────────────────────────────────
    override fun onCreateViewHolder(p: ViewGroup, v: Int) =
        VH(ItemBusinessCardBinding.inflate(LayoutInflater.from(p.context), p, false))

    override fun onBindViewHolder(h: VH, pos: Int) = h.bind(getItem(pos))

    // Останавливаем автопрокрутку когда viewholder уходит с экрана
    override fun onViewRecycled(holder: VH) {
        super.onViewRecycled(holder)
        holder.stopAutoScroll()
        holder.b.vpPhotos.adapter = null
    }

    override fun onViewDetachedFromWindow(holder: VH) {
        super.onViewDetachedFromWindow(holder)
        holder.stopAutoScroll()
    }

    override fun onViewAttachedToWindow(holder: VH) {
        super.onViewAttachedToWindow(holder)
        val item = try { getItem(holder.bindingAdapterPosition) } catch (e: Exception) { null }
        if (item != null) {
            val photos = item.photos.filter { it.isNotBlank() }.ifEmpty {
                if (item.photoUrl.isNotBlank()) listOf(item.photoUrl) else emptyList()
            }
            if (photos.size > 1) holder.startAutoScroll()
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<Business>() {
            override fun areItemsTheSame(a: Business, b: Business) = a.id == b.id
            override fun areContentsTheSame(a: Business, b: Business) = a == b
        }
    }
}

private fun Float.dpToPx(context: android.content.Context): Float =
    this * context.resources.displayMetrics.density

private fun dpToPx(context: android.content.Context, dp: Int): Int =
    TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, dp.toFloat(), context.resources.displayMetrics
    ).toInt()
