package com.example.bookingapp.admin

import android.app.TimePickerDialog
import android.content.Intent
import android.os.Bundle
import android.view.*
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import coil.load
import com.example.bookingapp.R
import com.example.bookingapp.auth.LoginActivity
import com.example.bookingapp.business.BusinessPhotoAdapter
import com.example.bookingapp.databinding.FragmentAdminProfileBinding
import com.example.bookingapp.repository.BusinessRepository
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

class AdminProfileFragment : Fragment() {

    private var _binding: FragmentAdminProfileBinding? = null
    private val binding get() = _binding!!
    private val viewModel: AdminViewModel by viewModels()

    private lateinit var photoAdapter: BusinessPhotoAdapter

    // Выбор логотипа — одно фото
    private val pickLogo = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        uri ?: return@registerForActivityResult
        binding.ivLogo.load(uri) { crossfade(true) }
        viewModel.uploadLogoAndSave(uri)
    }

    // Выбор фото галереи — несколько фото
    private val pickGallery = registerForActivityResult(
        ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        if (uris.isNullOrEmpty()) return@registerForActivityResult
        // Сразу показываем локально
        uris.forEach { photoAdapter.addLocalUri(it) }
        updateGalleryCounter()
        // Загружаем в Cloudinary и сохраняем
        viewModel.uploadGalleryPhotos(uris)
    }

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        _binding = FragmentAdminProfileBinding.inflate(i, c, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupPhotoRecycler()
        observeData()
        viewModel.load()

        binding.btnSave.setOnClickListener { saveProfile() }
        binding.btnLogout.setOnClickListener { logout() }

        // Логотип — клик по аватарке или по кнопке
        binding.ivLogo.setOnClickListener { pickLogo.launch("image/*") }
        binding.btnChangeLogo.setOnClickListener { pickLogo.launch("image/*") }

        // Галерея — добавить фото
        binding.btnAddPhoto.setOnClickListener {
            val remaining = 5 - (photoAdapter.size())
            if (remaining <= 0) {
                Toast.makeText(requireContext(), "Максимум 5 фото", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            pickGallery.launch("image/*")
        }

        // Услуги — переход к управлению
        viewModel.loadServices()
        binding.cardServices.setOnClickListener {
            findNavController().navigate(R.id.action_adminProfile_to_services)
        }

        // Time pickers
        binding.etWorkStart.setOnClickListener {
            showTimePicker(binding.etWorkStart.text.toString().ifBlank { "09:00" }) { time ->
                binding.etWorkStart.setText(time)
            }
        }
        binding.etWorkEnd.setOnClickListener {
            showTimePicker(binding.etWorkEnd.text.toString().ifBlank { "20:00" }) { time ->
                binding.etWorkEnd.setText(time)
            }
        }
    }

    private fun setupPhotoRecycler() {
        photoAdapter = BusinessPhotoAdapter { index ->
            viewModel.removePhoto(index)
        }
        binding.rvPhotos.layoutManager =
            LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
        binding.rvPhotos.adapter = photoAdapter
    }

    private fun showTimePicker(current: String, onPicked: (String) -> Unit) {
        val parts = current.split(":").mapNotNull { it.toIntOrNull() }
        val hour  = parts.getOrNull(0) ?: 9
        val min   = parts.getOrNull(1) ?: 0
        TimePickerDialog(requireContext(), { _, h, m ->
            onPicked(String.format("%02d:%02d", h, m))
        }, hour, min, true).show()
    }

    private fun observeData() {
        viewModel.business.observe(viewLifecycleOwner) { biz ->
            biz ?: return@observe
            binding.etBusinessName.setText(biz.name)
            binding.etDescription.setText(biz.description)
            binding.etAddress.setText(biz.address)
            binding.etPhone.setText(biz.phone)
            binding.etWorkStart.setText(biz.workTimeStart)
            binding.etWorkEnd.setText(biz.workTimeEnd)

            // Логотип
            if (biz.photoUrl.isNotBlank()) {
                binding.ivLogo.load(biz.photoUrl) { crossfade(true) }
            }

            // Map workDays: 1=Пн, 2=Вт, 3=Ср, 4=Чт, 5=Пт, 6=Сб, 7=Вс
            binding.cbMon.isChecked = 1 in biz.workDays
            binding.cbTue.isChecked = 2 in biz.workDays
            binding.cbWed.isChecked = 3 in biz.workDays
            binding.cbThu.isChecked = 4 in biz.workDays
            binding.cbFri.isChecked = 5 in biz.workDays
            binding.cbSat.isChecked = 6 in biz.workDays
            binding.cbSun.isChecked = 7 in biz.workDays
        }

        viewModel.photos.observe(viewLifecycleOwner) { urls ->
            photoAdapter.setUrls(urls)
            updateGalleryCounter()
        }

        viewModel.services.observe(viewLifecycleOwner) { list ->
            val count = list.size
            binding.tvServicesCount.text = when (count) {
                0    -> "Нет услуг — нажмите чтобы добавить"
                1    -> "1 услуга"
                in 2..4 -> "$count услуги"
                else -> "$count услуг"
            }
        }

        viewModel.uiState.observe(viewLifecycleOwner) { state ->
            val loading = state is AdminViewModel.UiState.Loading
            binding.progressBar.visibility = if (loading) View.VISIBLE else View.GONE
            binding.btnSave.isEnabled = !loading
            when (state) {
                is AdminViewModel.UiState.Success -> {
                    Toast.makeText(requireContext(), "Сохранено ✓", Toast.LENGTH_SHORT).show()
                    viewModel.resetState()
                }
                is AdminViewModel.UiState.Error -> {
                    Toast.makeText(requireContext(), state.msg, Toast.LENGTH_SHORT).show()
                    viewModel.resetState()
                }
                else -> {}
            }
        }
    }

    private fun updateGalleryCounter() {
        val count = photoAdapter.size()
        binding.tvPhotoCount.text = "$count / 5"
        binding.tvNoPhotos.visibility = if (count == 0) View.VISIBLE else View.GONE
        binding.rvPhotos.visibility   = if (count > 0)  View.VISIBLE else View.GONE
    }

    private fun saveProfile() {
        val name        = binding.etBusinessName.text?.toString()?.trim() ?: ""
        val description = binding.etDescription.text?.toString()?.trim() ?: ""
        val address     = binding.etAddress.text?.toString()?.trim() ?: ""
        val phone       = binding.etPhone.text?.toString()?.trim() ?: ""
        val workStart   = binding.etWorkStart.text?.toString()?.trim()?.ifBlank { "09:00" } ?: "09:00"
        val workEnd     = binding.etWorkEnd.text?.toString()?.trim()?.ifBlank { "20:00" } ?: "20:00"

        val workDays = mutableListOf<Int>().apply {
            if (binding.cbMon.isChecked) add(1)
            if (binding.cbTue.isChecked) add(2)
            if (binding.cbWed.isChecked) add(3)
            if (binding.cbThu.isChecked) add(4)
            if (binding.cbFri.isChecked) add(5)
            if (binding.cbSat.isChecked) add(6)
            if (binding.cbSun.isChecked) add(7)
        }

        if (name.isBlank()) {
            binding.etBusinessName.error = "Введите название"
            return
        }
        if (workDays.isEmpty()) {
            Toast.makeText(requireContext(), "Выберите хотя бы один рабочий день", Toast.LENGTH_SHORT).show()
            return
        }

        val biz = viewModel.business.value ?: return
        val updated = biz.copy(
            name          = name,
            description   = description,
            address       = address,
            phone         = phone,
            workTimeStart = workStart,
            workTimeEnd   = workEnd,
            workDays      = workDays,
            // Сохраняем актуальные фото из ViewModel (могли обновиться)
            photos        = viewModel.photos.value?.takeIf { it.isNotEmpty() } ?: biz.photos
        )

        binding.progressBar.visibility = View.VISIBLE
        binding.btnSave.isEnabled = false

        viewLifecycleOwner.lifecycleScope.launch {
            val bizRepo = BusinessRepository()
            val result = bizRepo.saveBusiness(updated)
            binding.progressBar.visibility = View.GONE
            binding.btnSave.isEnabled = true
            if (result.isSuccess) {
                Toast.makeText(requireContext(), "Сохранено ✓", Toast.LENGTH_SHORT).show()
                viewModel.load()
            } else {
                Toast.makeText(
                    requireContext(),
                    result.exceptionOrNull()?.message ?: "Ошибка",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun logout() {
        FirebaseAuth.getInstance().signOut()
        startActivity(Intent(requireContext(), LoginActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
    }

    override fun onDestroyView() { super.onDestroyView(); _binding = null }
}
