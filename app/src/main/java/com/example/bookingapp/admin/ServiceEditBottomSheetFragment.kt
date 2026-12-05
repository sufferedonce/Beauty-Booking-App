package com.example.bookingapp.admin

import android.os.Bundle
import android.view.*
import android.widget.Toast
import com.example.bookingapp.databinding.FragmentServiceEditSheetBinding
import com.example.bookingapp.model.Service
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

class ServiceEditBottomSheetFragment : BottomSheetDialogFragment() {

    private var _binding: FragmentServiceEditSheetBinding? = null
    private val binding get() = _binding!!

    private var onSave: ((Service) -> Unit)? = null

    fun setOnSaveListener(listener: (Service) -> Unit) {
        onSave = listener
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentServiceEditSheetBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val existingService = arguments?.getParcelable<Service>("service")
        if (existingService != null) {
            binding.tvSheetTitle.text = "Редактировать услугу"
            binding.etName.setText(existingService.name)
            binding.etDescription.setText(existingService.description)
            binding.etPrice.setText(existingService.price.toInt().toString())
            binding.etDuration.setText(existingService.durationMinutes.toString())
            // Восстанавливаем выбранную категорию
            val chipId = when (existingService.serviceCategory) {
                "nails"  -> binding.chipNails.id
                "brows"  -> binding.chipBrows.id
                "makeup" -> binding.chipMakeup.id
                "care"   -> binding.chipCare.id
                else     -> binding.chipHair.id
            }
            binding.chipGroupCategory.check(chipId)
        }

        binding.btnSave.setOnClickListener { save(existingService) }
    }

    private fun getSelectedCategory(): String = when (binding.chipGroupCategory.checkedChipId) {
        binding.chipNails.id  -> "nails"
        binding.chipBrows.id  -> "brows"
        binding.chipMakeup.id -> "makeup"
        binding.chipCare.id   -> "care"
        else                  -> "hair"
    }

    private fun save(existing: Service?) {
        val name     = binding.etName.text?.toString()?.trim() ?: ""
        val desc     = binding.etDescription.text?.toString()?.trim() ?: ""
        // Заменяем запятую на точку — на русской клавиатуре numberDecimal вводит «,»
        val priceStr = binding.etPrice.text?.toString()?.trim()?.replace(',', '.') ?: ""
        val durStr   = binding.etDuration.text?.toString()?.trim() ?: ""

        if (name.isBlank()) {
            binding.tilName.error = "Введите название"
            return
        }
        binding.tilName.error = null

        val price = priceStr.toDoubleOrNull()
        if (price == null || price < 0) {
            binding.tilPrice.error = "Введите корректную цену"
            return
        }
        binding.tilPrice.error = null
        val duration = durStr.toIntOrNull()?.takeIf { it > 0 } ?: 60

        val service = Service(
            id              = existing?.id ?: "",
            businessId      = existing?.businessId ?: "",
            name            = name,
            description     = desc,
            price           = price,
            durationMinutes = duration,
            isActive        = existing?.isActive ?: true,
            serviceCategory = getSelectedCategory()
        )
        onSave?.invoke(service)
        dismiss()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        fun newInstance(service: Service? = null) = ServiceEditBottomSheetFragment().apply {
            if (service != null) {
                arguments = Bundle().apply { putParcelable("service", service) }
            }
        }
    }
}
