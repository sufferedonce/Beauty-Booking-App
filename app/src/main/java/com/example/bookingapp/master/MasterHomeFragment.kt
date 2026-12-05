package com.example.bookingapp.master

import android.app.AlertDialog
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Bundle
import android.view.*
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.bookingapp.databinding.DialogAddOfflineBinding
import com.example.bookingapp.databinding.FragmentMasterHomeBinding
import com.example.bookingapp.model.Appointment
import com.example.bookingapp.notifications.ReminderScheduler
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class MasterHomeFragment : Fragment() {

    private var _binding: FragmentMasterHomeBinding? = null
    private val binding get() = _binding!!
    private val viewModel: MasterViewModel by viewModels()
    private lateinit var adapter: ScheduleAdapter

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        _binding = FragmentMasterHomeBinding.inflate(i, c, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupRecycler()
        observeData()

        viewModel.loadProfile()
        viewModel.loadSchedule()

        // Навигация по дням
        binding.btnPrevDay.setOnClickListener { viewModel.shiftScheduleDay(-1) }
        binding.btnNextDay.setOnClickListener { viewModel.shiftScheduleDay(+1) }

        binding.fabAddOffline.setOnClickListener { showAddOfflineDialog() }
    }

    override fun onResume() {
        super.onResume()
        viewModel.loadSchedule()
    }

    private fun setupRecycler() {
        adapter = ScheduleAdapter(
            onToggle   = { time -> viewModel.toggleScheduleSlot(time) },
            onConfirm  = { appt ->
                viewModel.updateStatus(appt.id, "confirmed")
                ReminderScheduler.cancelAutoCancel(requireContext(), appt.id)
                notifyStatusChange(appt, "confirmed")
            },
            onReject   = { appt ->
                viewModel.updateStatus(appt.id, "cancelled")
                ReminderScheduler.cancelAutoCancel(requireContext(), appt.id)
                notifyStatusChange(appt, "cancelled")
            },
            onComplete = { appt ->
                viewModel.updateStatus(appt.id, "completed")
                ReminderScheduler.cancel(requireContext(), appt.id)
            },
            onReschedule = { appt -> showReschedulePicker(appt) }
        )
        binding.rvAppointments.layoutManager = LinearLayoutManager(requireContext())
        binding.rvAppointments.adapter = adapter
    }

    private fun observeData() {
        viewModel.scheduleDateLabel.observe(viewLifecycleOwner) { label ->
            binding.tvScheduleDate.text = label
        }

        viewModel.scheduleBookedCount.observe(viewLifecycleOwner) { count ->
            if (count > 0) {
                binding.tvTodayCount.visibility = View.VISIBLE
                binding.tvTodayCount.text = "$count"
            } else {
                binding.tvTodayCount.visibility = View.GONE
            }
        }

        viewModel.scheduleItems.observe(viewLifecycleOwner) { items ->
            adapter.submitList(items)
        }

        viewModel.uiState.observe(viewLifecycleOwner) { state ->
            when (state) {
                is MasterViewModel.UiState.Success -> {
                    Toast.makeText(requireContext(), "Сохранено ✓", Toast.LENGTH_SHORT).show()
                    viewModel.resetState()
                    viewModel.loadSchedule()
                }
                is MasterViewModel.UiState.Error -> {
                    Toast.makeText(requireContext(), state.msg, Toast.LENGTH_SHORT).show()
                    viewModel.resetState()
                }
                else -> {}
            }
        }
    }

    // ── Перенести запись ────────────────────────────────────────────────────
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

                        // Перепланируем напоминание клиенту на новое время
                        ReminderScheduler.cancel(requireContext(), appt.id)
                        ReminderScheduler.schedule(
                            requireContext(),
                            appt.copy(dateTime = newTs)
                        )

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

    // ── Уведомление клиенту (локальное на устройстве) ──────────────────────
    private fun notifyStatusChange(appt: Appointment, newStatus: String) {
        val title = when (newStatus) {
            "confirmed" -> "✅ Запись подтверждена"
            "cancelled" -> "❌ Запись отклонена"
            else        -> return
        }
        val body = "${appt.serviceName} — ${appt.clientName.ifBlank { "Клиент" }}"
        ReminderScheduler.showInstantNotification(requireContext(), title, body)
    }

    // ── Оффлайн-запись ──────────────────────────────────────────────────────
    private fun showAddOfflineDialog() {
        val dialogBinding = DialogAddOfflineBinding.inflate(layoutInflater)
        val dialog = AlertDialog.Builder(requireContext())
            .setView(dialogBinding.root)
            .create()

        dialogBinding.btnCancel.setOnClickListener { dialog.dismiss() }
        dialogBinding.btnSave.setOnClickListener {
            val clientName  = dialogBinding.etClientName.text?.toString()?.trim() ?: ""
            val serviceName = dialogBinding.etServiceName.text?.toString()?.trim() ?: ""
            val priceText   = dialogBinding.etPrice.text?.toString()?.trim() ?: ""
            val dateTimeStr = dialogBinding.etDateTime.text?.toString()?.trim() ?: ""

            if (clientName.isBlank() || serviceName.isBlank() || priceText.isBlank() || dateTimeStr.isBlank()) {
                Toast.makeText(requireContext(), "Заполните все поля", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val price = priceText.replace(',', '.').toDoubleOrNull() ?: run {
                Toast.makeText(requireContext(), "Некорректная цена", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val fmt  = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale("ru"))
            val date = try { fmt.parse(dateTimeStr) } catch (e: Exception) { null }
            if (date == null) {
                Toast.makeText(requireContext(), "Формат: дд.мм.гггг чч:мм", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val profile    = viewModel.profile.value
            val businessId = profile?.businessId ?: ""
            val masterName = profile?.name ?: ""

            viewModel.addOfflineAppointment(
                clientName, businessId, masterName,
                serviceName, price, Timestamp(date)
            )
            dialog.dismiss()
        }

        dialog.show()
    }

    override fun onDestroyView() { super.onDestroyView(); _binding = null }
}
