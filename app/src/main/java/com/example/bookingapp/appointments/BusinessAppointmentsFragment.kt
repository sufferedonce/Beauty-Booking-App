package com.example.bookingapp.appointments

import android.content.Intent
import android.os.Bundle
import android.view.*
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.bookingapp.chat.ChatActivity
import com.example.bookingapp.databinding.FragmentBusinessAppointmentsBinding
import com.example.bookingapp.repository.BusinessRepository
import com.example.bookingapp.repository.ChatRepository
import kotlinx.coroutines.launch

class BusinessAppointmentsFragment : Fragment() {

    private var _binding: FragmentBusinessAppointmentsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: AppointmentsViewModel by viewModels()
    private val bizRepo  = BusinessRepository()
    private val chatRepo = ChatRepository()
    private lateinit var adapter: BusinessAppointmentAdapter

    private var businessId    = ""
    private var businessOwnerUid = ""

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        _binding = FragmentBusinessAppointmentsBinding.inflate(i, c, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        businessOwnerUid = chatRepo.currentUid
        setupRecycler()
        observeData()
        loadBusinessIdThenAppointments()
    }

    override fun onResume() {
        super.onResume()
        if (businessId.isNotBlank()) viewModel.loadBizAppointments(businessId)
    }

    private fun loadBusinessIdThenAppointments() {
        viewLifecycleOwner.lifecycleScope.launch {
            val result = bizRepo.getMyBusiness()
            if (result.isSuccess && result.getOrNull() != null) {
                businessId = result.getOrNull()!!.id
                viewModel.loadBizAppointments(businessId)
            } else {
                Toast.makeText(requireContext(),
                    "Сначала создайте профиль бизнеса", Toast.LENGTH_LONG).show()
                binding.tvEmpty.visibility = View.VISIBLE
            }
        }
    }

    private fun setupRecycler() {
        adapter = BusinessAppointmentAdapter(
            onConfirm = { appt ->
                viewModel.confirmAppointment(appt.id)
            },
            onReject = { appt ->
                viewModel.rejectAppointment(appt.id)
            },
            onChat = { appt ->
                openChatWithClient(appt.clientId, appt.clientName)
            }
        )
        binding.rvAppointments.layoutManager = LinearLayoutManager(requireContext())
        binding.rvAppointments.adapter = adapter
    }

    /** Открыть или создать чат владельца с клиентом */
    private fun openChatWithClient(clientId: String, clientName: String) {
        if (clientId.isBlank() || businessOwnerUid.isBlank()) {
            Toast.makeText(requireContext(), "Не удалось открыть чат", Toast.LENGTH_SHORT).show()
            return
        }
        viewLifecycleOwner.lifecycleScope.launch {
            // Создаём документ чата если его нет (или восстанавливаем участников)
            val chatId = chatRepo.getChatId(businessOwnerUid, clientId)
            chatRepo.ensureChatExists(chatId, businessOwnerUid, clientId)

            val displayName = clientName.ifBlank {
                // Пробуем загрузить имя клиента из Firestore
                chatRepo.getUserName(clientId)
            }

            startActivity(
                Intent(requireContext(), ChatActivity::class.java).apply {
                    putExtra("chat_id",    chatId)
                    putExtra("other_uid",  clientId)
                    putExtra("other_name", displayName)
                }
            )
        }
    }

    private fun observeData() {
        viewModel.bizAppointments.observe(viewLifecycleOwner) { list ->
            adapter.submitList(list)
            binding.tvEmpty.visibility =
                if (list.isEmpty()) View.VISIBLE else View.GONE
        }

        viewModel.actionState.observe(viewLifecycleOwner) { state ->
            when (state) {
                is AppointmentsViewModel.ActionState.Success -> {
                    Toast.makeText(requireContext(),
                        "Статус обновлён", Toast.LENGTH_SHORT).show()
                    viewModel.loadBizAppointments(businessId)
                    viewModel.resetActionState()
                }
                is AppointmentsViewModel.ActionState.Error -> {
                    Toast.makeText(requireContext(), state.msg, Toast.LENGTH_SHORT).show()
                    viewModel.resetActionState()
                }
                else -> {}
            }
        }
    }

    override fun onDestroyView() { super.onDestroyView(); _binding = null }
}
