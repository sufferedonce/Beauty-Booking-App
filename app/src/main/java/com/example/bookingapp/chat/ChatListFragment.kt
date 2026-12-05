package com.example.bookingapp.chat

import android.content.Intent
import android.os.Bundle
import android.view.*
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.bookingapp.databinding.FragmentChatListBinding

class ChatListFragment : Fragment() {

    private var _binding: FragmentChatListBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ChatViewModel by viewModels()
    private lateinit var adapter: ChatListAdapter

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        _binding = FragmentChatListBinding.inflate(i, c, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupRecycler()
        viewModel.listenChats()
        observeData()
    }

    private fun setupRecycler() {
        adapter = ChatListAdapter(
            currentUid = viewModel.currentUid,
            onChatClick = { chat ->
                val otherUid = chat.participants.firstOrNull { it != viewModel.currentUid } ?: return@ChatListAdapter
                // Используем имя уже из обогащённого объекта — не делаем лишний запрос к Firestore
                val intent = Intent(requireContext(), ChatActivity::class.java).apply {
                    putExtra("chat_id",    chat.id)
                    putExtra("other_uid",  otherUid)
                    putExtra("other_name", chat.otherUserName)
                }
                startActivity(intent)
            }
        )
        binding.rvChats.layoutManager = LinearLayoutManager(requireContext())
        binding.rvChats.adapter = adapter
    }

    private fun observeData() {
        viewModel.chats.observe(viewLifecycleOwner) { list ->
            adapter.submitList(list)
            binding.tvEmpty.visibility =
                if (list.isEmpty()) View.VISIBLE else View.GONE
        }
    }

    override fun onDestroyView() { super.onDestroyView(); _binding = null }
}
