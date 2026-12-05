package com.example.bookingapp.business

import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.example.bookingapp.R

/**
 * Горизонтальный список фото в панели владельца.
 * Показывает миниатюры (URL или Uri) + кнопку удаления.
 */
class BusinessPhotoAdapter(
    private val onRemove: (Int) -> Unit
) : RecyclerView.Adapter<BusinessPhotoAdapter.VH>() {

    // Можем хранить либо URL (загруженное), либо Uri (выбранное локально)
    private val items = mutableListOf<Any>()   // String (url) or Uri (local)

    fun setUrls(urls: List<String>) {
        items.clear()
        items.addAll(urls)
        notifyDataSetChanged()
    }

    fun addLocalUri(uri: Uri) {
        items.add(uri)
        notifyItemInserted(items.size - 1)
    }

    fun removeAt(index: Int) {
        if (index in items.indices) {
            items.removeAt(index)
            notifyItemRemoved(index)
        }
    }

    fun getUrls(): List<String> = items.filterIsInstance<String>()
    fun getLocalUris(): List<Uri> = items.filterIsInstance<Uri>()
    fun size() = items.size

    class VH(root: FrameLayout) : RecyclerView.ViewHolder(root) {
        val iv: ImageView  = root.findViewById(R.id.ivThumb)
        val del: ImageView = root.findViewById(R.id.ivDelete)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_business_photo_thumb, parent, false) as FrameLayout
        return VH(view)
    }

    override fun getItemCount() = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = items[position]
        when (item) {
            is String -> holder.iv.load(item) {
                crossfade(true)
                placeholder(R.drawable.ic_business_placeholder)
            }
            is Uri -> holder.iv.load(item) { crossfade(true) }
        }
        holder.del.setOnClickListener { onRemove(holder.bindingAdapterPosition) }
    }
}
