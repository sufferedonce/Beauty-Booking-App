package com.example.bookingapp.chat

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.bookingapp.databinding.ItemMessageMineBinding
import com.example.bookingapp.databinding.ItemMessageOtherBinding
import com.example.bookingapp.model.Message
import java.text.SimpleDateFormat
import java.util.Locale

class MessageAdapter(
    private val currentUid: String
) : ListAdapter<Message, RecyclerView.ViewHolder>(DIFF) {

    companion object {
        private const val VIEW_MINE  = 1
        private const val VIEW_OTHER = 2
        private val DIFF = object : DiffUtil.ItemCallback<Message>() {
            override fun areItemsTheSame(a: Message, b: Message) = a.id == b.id
            override fun areContentsTheSame(a: Message, b: Message) = a == b
        }
    }

    private val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())

    override fun getItemViewType(position: Int) =
        if (getItem(position).senderId == currentUid) VIEW_MINE else VIEW_OTHER

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == VIEW_MINE)
            MineVH(ItemMessageMineBinding.inflate(inflater, parent, false))
        else
            OtherVH(ItemMessageOtherBinding.inflate(inflater, parent, false))
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val msg = getItem(position)
        when (holder) {
            is MineVH  -> holder.bind(msg)
            is OtherVH -> holder.bind(msg)
        }
    }

    inner class MineVH(val b: ItemMessageMineBinding)
        : RecyclerView.ViewHolder(b.root) {
        fun bind(msg: Message) {
            b.tvText.text = msg.text
            b.tvTime.text = msg.timestamp?.toDate()?.let { fmt.format(it) } ?: ""
            b.tvRead.text = if (msg.isRead) "✓✓" else "✓"
        }
    }

    inner class OtherVH(val b: ItemMessageOtherBinding)
        : RecyclerView.ViewHolder(b.root) {
        fun bind(msg: Message) {
            b.tvText.text = msg.text
            b.tvTime.text = msg.timestamp?.toDate()?.let { fmt.format(it) } ?: ""
        }
    }
}