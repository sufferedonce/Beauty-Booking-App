package com.example.bookingapp.master

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.os.bundleOf
import androidx.fragment.app.setFragmentResult
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.bookingapp.databinding.FragmentScheduleBlockSheetBinding
import com.example.bookingapp.repository.AppointmentRepository
import com.example.bookingapp.repository.MasterRepository
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class ScheduleBlockBottomSheet : BottomSheetDialogFragment() {

    companion object {
        const val REQUEST_KEY = "schedule_block_result"
        fun newInstance() = ScheduleBlockBottomSheet()
    }

    private var _binding: FragmentScheduleBlockSheetBinding? = null
    private val binding get() = _binding!!

    private val masterRepo = MasterRepository()
    private val apptRepo   = AppointmentRepository()

    private var masterProfile: com.example.bookingapp.model.Master? = null
    private val slots      = mutableListOf<ScheduleSlot>()
    private lateinit var adapter: ScheduleSlotAdapter

    private val displayDate = Calendar.getInstance()
    private val dateFmt     = SimpleDateFormat("d MMM, EEE", Locale("ru"))

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentScheduleBlockSheetBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Разворачиваем на всю высоту
        (dialog as? BottomSheetDialog)?.let { d ->
            d.behavior.state        = BottomSheetBehavior.STATE_EXPANDED
            d.behavior.skipCollapsed = true
        }

        // RecyclerView
        adapter = ScheduleSlotAdapter { slot -> onToggleSlot(slot) }
        binding.rvSlots.layoutManager = LinearLayoutManager(requireContext())
        binding.rvSlots.adapter = adapter

        // Навигация по датам
        binding.btnPrevDay.setOnClickListener {
            displayDate.add(Calendar.DAY_OF_MONTH, -1)
            updateDateLabel()
            loadSlots()
        }
        binding.btnNextDay.setOnClickListener {
            displayDate.add(Calendar.DAY_OF_MONTH, 1)
            updateDateLabel()
            loadSlots()
        }

        binding.btnSave.setOnClickListener { saveAndDismiss() }

        updateDateLabel()
        lifecycleScope.launch {
            masterProfile = masterRepo.getMyProfile().getOrNull()
            if (masterProfile == null) {
                Toast.makeText(requireContext(), "Не удалось загрузить профиль", Toast.LENGTH_SHORT).show()
                dismiss()
                return@launch
            }
            loadSlots()
        }
    }

    private fun loadSlots() {
        lifecycleScope.launch {
            val profile = masterProfile ?: return@launch

            val dateKey = dateKey()
            val startOfDay = (displayDate.clone() as Calendar).apply {
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0);      set(Calendar.MILLISECOND, 0)
            }
            val endOfDay = (displayDate.clone() as Calendar).apply {
                set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59)
            }

            // Все записи мастера на эту дату
            val allAppts = apptRepo.getMasterAppointments(profile.uid).getOrNull() ?: emptyList()
            val dayAppts = allAppts.filter { apt ->
                apt.status != "cancelled" && apt.status != "completed" &&
                apt.dateTime != null &&
                !apt.dateTime.toDate().before(startOfDay.time) &&
                !apt.dateTime.toDate().after(endOfDay.time)
            }

            val blockedKeys = profile.blockedSlots.toSet()

            // Генерируем слоты с 08:00 до 21:00 (шаг 30 мин)
            val generated = (16..41).map { i ->
                val h = i / 2
                val m = if (i % 2 == 0) 0 else 30
                val time = "%02d:%02d".format(h, m)
                val blockedKey = "$dateKey $time"

                // Проверяем, есть ли запись на это время
                val appt = dayAppts.firstOrNull { apt ->
                    val c = Calendar.getInstance()
                    c.time = apt.dateTime!!.toDate()   // c.time — свойство Calendar, не val time выше
                    "%02d:%02d".format(c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE)) == time
                }

                when {
                    appt != null -> ScheduleSlot(
                        time   = time,
                        status = SlotStatus.BOOKED,
                        info   = "${appt.clientName.ifBlank { "Клиент" }} — ${appt.serviceName}"
                    )
                    blockedKey in blockedKeys -> ScheduleSlot(time, SlotStatus.BLOCKED)
                    else                      -> ScheduleSlot(time, SlotStatus.FREE)
                }
            }

            slots.clear()
            slots.addAll(generated)
            adapter.submitList(slots.toList())
        }
    }

    private fun onToggleSlot(slot: ScheduleSlot) {
        if (slot.status == SlotStatus.BOOKED) return
        val idx = slots.indexOfFirst { it.time == slot.time }
        if (idx == -1) return
        val newStatus = if (slot.status == SlotStatus.FREE) SlotStatus.BLOCKED else SlotStatus.FREE
        slots[idx] = slot.copy(status = newStatus)
        adapter.submitList(slots.toList())
    }

    private fun saveAndDismiss() {
        val profile = masterProfile ?: run { dismiss(); return }
        val dateKey = dateKey()

        lifecycleScope.launch {
            // Оставляем заблокированные слоты других дат без изменений
            val otherDays    = profile.blockedSlots.filter { !it.startsWith(dateKey) }
            val todayBlocked = slots.filter { it.status == SlotStatus.BLOCKED }
                                    .map { "$dateKey ${it.time}" }
            val combined = otherDays + todayBlocked

            val result = masterRepo.updateBlockedSlots(combined)
            if (result.isSuccess) {
                masterProfile = profile.copy(blockedSlots = combined)
                setFragmentResult(REQUEST_KEY, bundleOf())
                dismiss()
            } else {
                Toast.makeText(
                    requireContext(),
                    "Ошибка: ${result.exceptionOrNull()?.message}",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun dateKey() = "%04d-%02d-%02d".format(
        displayDate.get(Calendar.YEAR),
        displayDate.get(Calendar.MONTH) + 1,
        displayDate.get(Calendar.DAY_OF_MONTH)
    )

    private fun updateDateLabel() {
        binding.tvDate.text = dateFmt.format(displayDate.time)
            .replaceFirstChar { it.uppercase() }
    }

    override fun onDestroyView() { super.onDestroyView(); _binding = null }
}

