package com.example.bookingapp.master

import android.content.Intent
import android.os.Bundle
import android.view.*
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import coil.load
import com.example.bookingapp.auth.LoginActivity
import com.example.bookingapp.databinding.FragmentMasterProfileBinding
import com.example.bookingapp.model.Master
import com.google.firebase.auth.FirebaseAuth

class MasterProfileFragment : Fragment() {

    private var _binding: FragmentMasterProfileBinding? = null
    private val binding get() = _binding!!
    private val viewModel: MasterViewModel by viewModels()

    /** Флаг защиты от петли: обновление UI из LiveData не должно триггерить автосохранение */
    private var suppressSwitchListener = false

    /** Выбор фото из галереи */
    private val pickPhoto = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        uri ?: return@registerForActivityResult
        binding.ivAvatar.load(uri) { crossfade(true) }   // показываем сразу локально
        viewModel.uploadPhotoAndSave(uri)                 // загружаем в Cloudinary + Firestore
    }

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        _binding = FragmentMasterProfileBinding.inflate(i, c, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        // Загружаем только если профиль ещё не в кеше ViewModel
        if (viewModel.profile.value == null) viewModel.loadProfile()
        observeProfile()
        setupSwitchAutoSave()
        binding.btnSave.setOnClickListener { saveProfile() }
        binding.btnLogout.setOnClickListener { logout() }
        observeState()
        // Нажатие на аватар → выбор фото из галереи
        binding.ivAvatar.setOnClickListener { pickPhoto.launch("image/*") }
    }

    private fun observeProfile() {
        viewModel.profile.observe(viewLifecycleOwner) { master ->
            master ?: return@observe
            binding.etName.setText(master.name)
            binding.etSpecialization.setText(master.specialization)
            binding.etDescription.setText(master.description)
            binding.etBusinessId.setText(master.businessId)
            binding.etPhone.setText(master.phone)
            suppressSwitchListener = true
            binding.switchAutoConfirm.isChecked = master.autoConfirm
            suppressSwitchListener = false
            // Загружаем фото профиля если есть
            if (master.photoUrl.isNotBlank()) {
                binding.ivAvatar.load(master.photoUrl) { crossfade(true) }
            }
        }
    }

    /** Автосохранение переключателя — без нажатия «Сохранить» */
    private fun setupSwitchAutoSave() {
        binding.switchAutoConfirm.setOnCheckedChangeListener { _, isChecked ->
            if (suppressSwitchListener) return@setOnCheckedChangeListener
            val existing = viewModel.profile.value ?: return@setOnCheckedChangeListener
            if (existing.autoConfirm == isChecked) return@setOnCheckedChangeListener
            viewModel.saveProfile(buildMaster(existing, autoConfirmOverride = isChecked))
        }
    }

    private fun saveProfile() {
        val name = binding.etName.text?.toString()?.trim() ?: ""
        if (name.isBlank()) { binding.etName.error = "Введите имя"; return }
        val existing = viewModel.profile.value
        viewModel.saveProfile(buildMaster(existing, autoConfirmOverride = null))
    }

    /** Собирает объект Master из текущего состояния формы */
    private fun buildMaster(existing: Master?, autoConfirmOverride: Boolean?): Master {
        val uid = viewModel.currentUid ?: ""
        return Master(
            id             = existing?.id ?: uid,
            uid            = uid,
            name           = binding.etName.text?.toString()?.trim() ?: "",
            specialization = binding.etSpecialization.text?.toString()?.trim() ?: "",
            description    = binding.etDescription.text?.toString()?.trim() ?: "",
            businessId     = binding.etBusinessId.text?.toString()?.trim() ?: "",
            phone          = binding.etPhone.text?.toString()?.trim() ?: "",
            photoUrl       = existing?.photoUrl ?: "",
            blockedDates   = existing?.blockedDates ?: emptyList(),
            blockedSlots   = existing?.blockedSlots ?: emptyList(),
            autoConfirm    = autoConfirmOverride ?: binding.switchAutoConfirm.isChecked,
            rating         = existing?.rating ?: 0.0,
            reviewCount    = existing?.reviewCount ?: 0
        )
    }

    private fun observeState() {
        viewModel.uiState.observe(viewLifecycleOwner) { state ->
            val loading = state is MasterViewModel.UiState.Loading
            binding.progressBar.visibility = if (loading) View.VISIBLE else View.GONE
            binding.btnSave.isEnabled = !loading
            when (state) {
                is MasterViewModel.UiState.Success -> {
                    Toast.makeText(requireContext(), "Сохранено", Toast.LENGTH_SHORT).show()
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

    private fun logout() {
        FirebaseAuth.getInstance().signOut()
        startActivity(Intent(requireContext(), LoginActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
    }

    override fun onDestroyView() { super.onDestroyView(); _binding = null }
}
