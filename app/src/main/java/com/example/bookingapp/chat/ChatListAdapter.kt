package com.example.bookingapp.chat

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.example.bookingapp.databinding.ItemChatBinding
import com.example.bookingapp.repository.Chat
import java.text.SimpleDateFormat
import java.util.Locale

class ChatListAdapter(
    private val currentUid: String,
    private val onChatClick: (Chat) -> Unit
) : ListAdapter<Chat, ChatListAdapter.VH>(DIFF) {

    private val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())

    inner class VH(val b: ItemChatBinding)
        : RecyclerView.ViewHolder(b.root) {

        fun bind(chat: Chat) {
            val name = chat.otherUserName.ifBlank {
                val otherId = chat.participants.firstOrNull { it != currentUid } ?: ""
                otherId.take(8) + "..."
            }

            b.tvName.text        = name
            b.tvLastMessage.text = chat.lastMessage.ifBlank { "Нет сообщений" }
            b.tvTime.text        = chat.lastMessageTime?.toDate()
                ?.let { fmt.format(it) } ?: ""

            // Инициал всегда готов как fallback
            b.tvInitial.text = name.firstOrNull()?.uppercaseChar()?.toString() ?: "?"

            // Загружаем фото если есть
            if (chat.otherPhotoUrl.isNotBlank()) {
                b.ivAvatar.visibility = View.VISIBLE
                b.tvInitial.visibility = View.INVISIBLE
                b.ivAvatar.load(chat.otherPhotoUrl) {
                    crossfade(true)
                    error(null)   // при ошибке скрываем и показываем инициал
                    listener(
                        onError = { _, _ ->
                            b.ivAvatar.visibility = View.GONE
                            b.tvInitial.visibility = View.VISIBLE
                        }
                    )
                }
            } else {
                b.ivAvatar.visibility = View.GONE
                b.tvInitial.visibility = View.VISIBLE
            }

            b.root.setOnClickListener { onChatClick(chat) }
        }
    }

    override fun onCreateViewHolder(p: ViewGroup, v: Int) =
        VH(ItemChatBinding.inflate(LayoutInflater.from(p.context), p, false))

    override fun onBindViewHolder(h: VH, pos: Int) = h.bind(getItem(pos))

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<Chat>() {
            override fun areItemsTheSame(a: Chat, b: Chat) = a.id == b.id
            override fun areContentsTheSame(a: Chat, b: Chat) = a == b
        }
    }
}
