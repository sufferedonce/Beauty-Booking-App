package com.example.bookingapp.client

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.*
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import coil.load
import com.example.bookingapp.auth.LoginActivity
import com.example.bookingapp.databinding.FragmentClientProfileBinding
import com.google.firebase.auth.FirebaseAuth

class ClientProfileFragment : Fragment() {

    private var _binding: FragmentClientProfileBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ClientViewModel by viewModels()

    private var selectedPhotoUri: Uri? = null

    private val photoPicker = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        uri ?: return@registerForActivityResult
        selectedPhotoUri = uri
        binding.ivAvatar.load(uri) { crossfade(true) }
    }

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        _binding = FragmentClientProfileBinding.inflate(i, c, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        loadProfile()
        viewModel.loadStats()

        binding.btnChangePhoto.setOnClickListener { photoPicker.launch("image/*") }
        binding.ivAvatar.setOnClickListener { photoPicker.launch("image/*") }
        binding.btnSave.setOnClickListener { saveProfile() }
        binding.btnLogout.setOnClickListener { logout() }
        observeState()
    }

    private fun loadProfile() {
        val user = FirebaseAuth.getInstance().currentUser ?: return
        binding.etEmail.setText(user.email)
        viewModel.loadProfile()
        viewModel.profile.observe(viewLifecycleOwner) { u ->
            u ?: return@observe
            binding.etName.setText(u.name)
            binding.etPhone.setText(u.phone)
            binding.tvProfileName.text = u.name.ifBlank { "Профиль" }
            if (u.photoUrl.isNotBlank()) {
                binding.ivAvatar.load(u.photoUrl) { crossfade(true) }
            }
        }
    }

    private fun observeState() {
        viewModel.stats.observe(viewLifecycleOwner) { (visits, spent) ->
            binding.tvVisitCount.text  = visits.toString()
            binding.tvTotalSpent.text  = formatAmount(spent)
        }

        viewModel.uiState.observe(viewLifecycleOwner) { state ->
            val loading = state is ClientViewModel.UiState.Loading
            binding.progressBar.visibility = if (loading) View.VISIBLE else View.GONE
            binding.btnSave.isEnabled = !loading
            when (state) {
                is ClientViewModel.UiState.Success -> {
                    Toast.makeText(requireContext(), "Сохранено ✓", Toast.LENGTH_SHORT).show()
                    viewModel.resetState()
                    // Обновляем имя в заголовке
                    binding.tvProfileName.text =
                        binding.etName.text?.toString()?.trim() ?: "Профиль"
                }
                is ClientViewModel.UiState.Error -> {
                    Toast.makeText(requireContext(), state.msg, Toast.LENGTH_SHORT).show()
                    viewModel.resetState()
                }
                else -> {}
            }
        }
    }

    private fun saveProfile() {
        val name  = binding.etName.text?.toString()?.trim() ?: ""
        val phone = binding.etPhone.text?.toString()?.trim() ?: ""
        if (name.isBlank()) {
            binding.etName.error = "Введите имя"
            return
        }
        viewModel.updateProfile(name, phone, selectedPhotoUri)
    }

    private fun formatAmount(amount: Double) = when {
        amount >= 1_000_000 -> String.format("%.1fM", amount / 1_000_000)
        amount >= 1_000     -> String.format("%.0fK", amount / 1_000)
        else                -> amount.toInt().toString()
    }

    private fun logout() {
        FirebaseAuth.getInstance().signOut()
        startActivity(Intent(requireContext(), LoginActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
    }

    override fun onDestroyView() { super.onDestroyView(); _binding = null }
}
