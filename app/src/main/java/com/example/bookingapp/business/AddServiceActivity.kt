package com.example.bookingapp.business

import android.os.Bundle
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import com.example.bookingapp.R
import com.example.bookingapp.databinding.ActivityAddServiceBinding
import com.example.bookingapp.model.Service

class AddServiceActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAddServiceBinding
    private val viewModel: BusinessViewModel by viewModels()

    private var editServiceId = ""   // пустая строка = режим добавления

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAddServiceBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.ivBack.setOnClickListener { finish() }

        prefillIfEdit()
        setupListeners()
        observeState()
    }

    private fun prefillIfEdit() {
        editServiceId = intent.getStringExtra("service_id") ?: ""
        if (editServiceId.isNotBlank()) {
            binding.tvTitle.text = "Редактировать услугу"
            binding.etServiceName.setText(intent.getStringExtra("service_name"))
            binding.etServiceDesc.setText(intent.getStringExtra("service_desc"))
            binding.etPrice.setText(intent.getDoubleExtra("service_price", 0.0).toString())
            binding.etDuration.setText(intent.getIntExtra("service_dur", 60).toString())
            // Восстанавливаем категорию
            val chipId = when (intent.getStringExtra("service_category") ?: "hair") {
                "nails"  -> R.id.chipNails
                "brows"  -> R.id.chipBrows
                "makeup" -> R.id.chipMakeup
                "care"   -> R.id.chipCare
                else     -> R.id.chipHair
            }
            binding.chipGroupCategory.check(chipId)
        } else {
            binding.tvTitle.text = "Новая услуга"
        }
    }

    private fun selectedCategory(): String = when (binding.chipGroupCategory.checkedChipId) {
        R.id.chipNails  -> "nails"
        R.id.chipBrows  -> "brows"
        R.id.chipMakeup -> "makeup"
        R.id.chipCare   -> "care"
        else            -> "hair"
    }

    private fun setupListeners() {
        binding.btnSaveService.setOnClickListener {
            val name     = binding.etServiceName.text.toString().trim()
            val desc     = binding.etServiceDesc.text.toString().trim()
            val price    = binding.etPrice.text.toString().replace(',', '.').toDoubleOrNull() ?: 0.0
            val duration = binding.etDuration.text.toString().toIntOrNull() ?: 60

            if (name.isBlank()) {
                binding.etServiceName.error = "Введите название"
                return@setOnClickListener
            }

            val service = Service(
                id              = editServiceId,
                name            = name,
                description     = desc,
                price           = price,
                durationMinutes = duration,
                isActive        = true,
                serviceCategory = selectedCategory()
            )
            viewModel.saveService(service)
        }
    }

    private fun observeState() {
        viewModel.uiState.observe(this) { state ->
            when (state) {
                is BusinessViewModel.UiState.Success -> {
                    Toast.makeText(this, "Услуга сохранена ✓", Toast.LENGTH_SHORT).show()
                    finish()
                }
                is BusinessViewModel.UiState.Error -> {
                    Toast.makeText(this, state.msg, Toast.LENGTH_SHORT).show()
                    viewModel.resetState()
                }
                else -> {}
            }
        }
    }
}
