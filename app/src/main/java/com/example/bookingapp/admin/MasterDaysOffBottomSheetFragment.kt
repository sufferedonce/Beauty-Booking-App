package com.example.bookingapp.admin

import android.os.Bundle
import android.view.*
import com.example.bookingapp.databinding.FragmentMasterDaysOffSheetBinding
import com.example.bookingapp.model.Master
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.chip.Chip
import com.google.android.material.datepicker.CalendarConstraints
import com.google.android.material.datepicker.DateValidatorPointForward
import com.google.android.material.datepicker.MaterialDatePicker
import java.text.SimpleDateFormat
import java.util.*

class MasterDaysOffBottomSheetFragment : BottomSheetDialogFragment() {

    private var _binding: FragmentMasterDaysOffSheetBinding? = null
    private val binding get() = _binding!!

    private val blockedDates = mutableListOf<String>() // "yyyy-MM-dd"
    private val displayFmt = SimpleDateFormat("d MMM yyyy", Locale("ru"))
    private val storageFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    private var onSaveListener: ((masterId: String, dates: List<String>) -> Unit)? = null

    fun setOnSaveListener(listener: (masterId: String, dates: List<String>) -> Unit) {
        onSaveListener = listener
    }

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        _binding = FragmentMasterDaysOffSheetBinding.inflate(i, c, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val master = arguments?.getParcelable<Master>("master") ?: return

        binding.tvMasterName.text = master.name

        // Заполняем уже заблокированные даты
        blockedDates.addAll(master.blockedDates)
        rebuildChips()

        binding.btnAddDate.setOnClickListener { openDatePicker() }

        binding.btnSave.setOnClickListener {
            onSaveListener?.invoke(master.id, blockedDates.toList())
            dismiss()
        }
    }

    private fun openDatePicker() {
        val constraints = CalendarConstraints.Builder()
            .setStart(MaterialDatePicker.todayInUtcMilliseconds())
            .setValidator(DateValidatorPointForward.now())
            .build()

        val picker = MaterialDatePicker.Builder.datePicker()
            .setTitleText("Выберите выходной день")
            .setCalendarConstraints(constraints)
            .build()

        picker.addOnPositiveButtonClickListener { utcMs ->
            // Конвертируем UTC ms в локальную дату
            val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
            cal.timeInMillis = utcMs
            val localCal = Calendar.getInstance().apply {
                set(Calendar.YEAR,  cal.get(Calendar.YEAR))
                set(Calendar.MONTH, cal.get(Calendar.MONTH))
                set(Calendar.DAY_OF_MONTH, cal.get(Calendar.DAY_OF_MONTH))
            }
            val dateKey = storageFmt.format(localCal.time)
            if (dateKey !in blockedDates) {
                blockedDates.add(dateKey)
                blockedDates.sort()
                rebuildChips()
            }
        }

        picker.show(parentFragmentManager, "days_off_picker")
    }

    private fun rebuildChips() {
        binding.chipGroupDates.removeAllViews()
        if (blockedDates.isEmpty()) {
            binding.tvNoDates.visibility = View.VISIBLE
        } else {
            binding.tvNoDates.visibility = View.GONE
            for (dateKey in blockedDates) {
                val chip = Chip(requireContext()).apply {
                    try {
                        val date = storageFmt.parse(dateKey)
                        text = if (date != null) displayFmt.format(date) else dateKey
                    } catch (_: Exception) { text = dateKey }
                    isCloseIconVisible = true
                    setChipBackgroundColorResource(com.example.bookingapp.R.color.primary_container_dark)
                    setTextColor(resources.getColor(com.example.bookingapp.R.color.text_primary, null))
                    setCloseIconTintResource(com.example.bookingapp.R.color.text_secondary)
                    setOnCloseIconClickListener {
                        blockedDates.remove(dateKey)
                        rebuildChips()
                    }
                }
                binding.chipGroupDates.addView(chip)
            }
        }
    }

    override fun onDestroyView() { super.onDestroyView(); _binding = null }

    companion object {
        fun newInstance(master: Master) = MasterDaysOffBottomSheetFragment().apply {
            arguments = Bundle().apply { putParcelable("master", master) }
        }
    }
}
