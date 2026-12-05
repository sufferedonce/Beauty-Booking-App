package com.example.bookingapp.appointments

import android.content.Intent
import android.os.Bundle
import android.view.*
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.bookingapp.client.BusinessDetailActivity
import com.example.bookingapp.databinding.FragmentClientAppointmentsBinding
import com.example.bookingapp.notifications.ReminderScheduler
import com.google.android.material.tabs.TabLayout

class ClientAppointmentsFragment : Fragment() {

    private var _binding: FragmentClientAppointmentsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: AppointmentsViewModel by viewModels()
    private lateinit var adapter: ClientAppointmentAdapter

    private var currentTab = 0   // 0 = Предстоящие, 1 = История

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        _binding = FragmentClientAppointmentsBinding.inflate(i, c, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupRecycler()
        setupTabs()
        observeData()
        loadCurrentTab()
        // Realtime-слушатель: уведомляет когда мастер меняет статус
        viewModel.startStatusListener(requireContext().applicationContext)
    }

    override fun onResume() {
        super.onResume()
        loadCurrentTab()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        viewModel.stopStatusListener()
        _binding = null
    }

    private fun setupRecycler() {
        adapter = ClientAppointmentAdapter(
            onCancel = { appointment ->
                AlertDialog.Builder(requireContext())
                    .setTitle("Отменить запись?")
                    .setMessage(appointment.serviceName)
                    .setPositiveButton("Да") { _, _ ->
                        viewModel.cancelAppointment(appointment.id)
                        // Отменяем напоминание
                        ReminderScheduler.cancel(requireContext(), appointment.id)
                    }
                    .setNegativeButton("Нет", null)
                    .show()
            },
            onReview = { appointment ->
                val sheet = ReviewBottomSheetFragment.newInstance(
                    appointment.serviceName, appointment.masterName
                )
                sheet.setOnSubmitListener { rating, comment ->
                    viewModel.submitReview(
                        appointment.id,
                        appointment.businessId,
                        rating,
                        comment
                    )
                }
                sheet.show(childFragmentManager, "review")
            },
            onRepeat = { appointment ->
                startActivity(
                    Intent(requireContext(), BusinessDetailActivity::class.java).apply {
                        putExtra("business_id",       appointment.businessId)
                        putExtra("business_owner_id", "")   // будет загружен внутри активити
                    }
                )
            }
        )
        binding.rvAppointments.layoutManager = LinearLayoutManager(requireContext())
        binding.rvAppointments.adapter = adapter
    }

    private fun setupTabs() {
        binding.tabLayout.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) {
                currentTab = tab.position
                loadCurrentTab()
            }
            override fun onTabUnselected(tab: TabLayout.Tab) {}
            override fun onTabReselected(tab: TabLayout.Tab) {}
        })
    }

    private fun loadCurrentTab() {
        if (currentTab == 0) viewModel.loadClientUpcoming()
        else viewModel.loadClientHistory()
    }

    private fun observeData() {
        viewModel.upcomingAppointments.observe(viewLifecycleOwner) { list ->
            if (currentTab == 0) showList(list)
        }

        viewModel.historyAppointments.observe(viewLifecycleOwner) { list ->
            if (currentTab == 1) showList(list)
        }

        viewModel.actionState.observe(viewLifecycleOwner) { state ->
            when (state) {
                is AppointmentsViewModel.ActionState.Success -> {
                    Toast.makeText(requireContext(), "Готово ✓", Toast.LENGTH_SHORT).show()
                    viewModel.resetActionState()
                    loadCurrentTab()
                }
                is AppointmentsViewModel.ActionState.Error -> {
                    Toast.makeText(requireContext(), state.msg, Toast.LENGTH_SHORT).show()
                    viewModel.resetActionState()
                }
                else -> {}
            }
        }
    }

    private fun showList(list: List<*>) {
        @Suppress("UNCHECKED_CAST")
        adapter.submitList(list as List<com.example.bookingapp.model.Appointment>)
        val isEmpty = list.isEmpty()
        binding.emptyState.visibility = if (isEmpty) View.VISIBLE else View.GONE
        binding.rvAppointments.visibility = if (isEmpty) View.GONE else View.VISIBLE
        binding.tvEmpty.text = if (currentTab == 0) "Предстоящих записей нет"
        else "История пуста"
        binding.tvEmptyEmoji.text = if (currentTab == 0) "📋" else "🗂️"
    }

}
