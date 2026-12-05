package com.example.bookingapp.master

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Bundle
import android.view.*
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.bookingapp.databinding.FragmentMasterAppointmentsBinding
import com.example.bookingapp.model.Appointment
import com.example.bookingapp.notifications.ReminderScheduler
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class MasterAppointmentsFragment : Fragment() {

    private var _binding: FragmentMasterAppointmentsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: MasterViewModel by viewModels()
    private lateinit var adapter: MasterAppointmentAdapter

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        _binding = FragmentMasterAppointmentsBinding.inflate(i, c, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupRecycler()
        observeData()
        viewModel.loadAllAppointments()
    }

    override fun onResume() {
        super.onResume()
        viewModel.loadAllAppointments()
    }

    private fun setupRecycler() {
        adapter = MasterAppointmentAdapter(
            onConfirm  = { appt ->
                viewModel.updateStatus(appt.id, "confirmed")
                ReminderScheduler.cancelAutoCancel(requireContext(), appt.id)
            },
            onReject   = { appt ->
                viewModel.updateStatus(appt.id, "cancelled")
                ReminderScheduler.cancelAutoCancel(requireContext(), appt.id)
            },
            onComplete    = { viewModel.updateStatus(it.id, "completed") },
            onReschedule  = { appt -> showReschedulePicker(appt) }
        )
        binding.rvAppointments.layoutManager = LinearLayoutManager(requireContext())
        binding.rvAppointments.adapter = adapter
    }

    private fun observeData() {
        viewModel.allAppointments.observe(viewLifecycleOwner) { list ->
            adapter.submitList(list)
            val hasItems = list.isNotEmpty()
            binding.rvAppointments.visibility = if (hasItems) View.VISIBLE else View.GONE
            binding.tvEmpty.visibility        = if (hasItems) View.GONE   else View.VISIBLE
        }

        viewModel.uiState.observe(viewLifecycleOwner) { state ->
            when (state) {
                is MasterViewModel.UiState.Success -> {
                    Toast.makeText(requireContext(), "Сохранено ✓", Toast.LENGTH_SHORT).show()
                    viewModel.resetState()
                }
                is MasterViewModel.UiState.Error -> {
                    Toast.makeText(requireContext(), state.msg, Toast.LENGTH_SHORT).show()
                    viewModel.resetState()
                }
                else -> {}
            }
        }
    }

    private fun showReschedulePicker(appt: Appointment) {
        val cal = Calendar.getInstance()
        appt.dateTime?.toDate()?.let { cal.time = it }

        DatePickerDialog(
            requireContext(),
            { _, year, month, day ->
                TimePickerDialog(
                    requireContext(),
                    { _, hour, minute ->
                        val newCal = Calendar.getInstance().apply {
                            set(Calendar.YEAR,         year)
                            set(Calendar.MONTH,        month)
                            set(Calendar.DAY_OF_MONTH, day)
                            set(Calendar.HOUR_OF_DAY,  hour)
                            set(Calendar.MINUTE,       minute)
                            set(Calendar.SECOND,       0)
                        }
                        val newTs = Timestamp(newCal.time)
                        viewModel.reschedule(appt.id, newTs)

                        val fmt = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale("ru"))
                        Toast.makeText(
                            requireContext(),
                            "Запись перенесена на ${fmt.format(newCal.time)}",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    cal.get(Calendar.HOUR_OF_DAY),
                    cal.get(Calendar.MINUTE),
                    true
                ).show()
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    override fun onDestroyView() { super.onDestroyView(); _binding = null }
}
