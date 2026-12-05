package com.example.bookingapp.business

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import coil.load
import com.example.bookingapp.model.Business
import com.example.bookingapp.databinding.FragmentBusinessProfileBinding

class BusinessProfileFragment : Fragment() {

    private var _binding: FragmentBusinessProfileBinding? = null
    private val binding get() = _binding!!
    private val viewModel: BusinessViewModel by viewModels()
    private var selectedPhotoUri: Uri? = null

    private val pickImage = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            selectedPhotoUri = it
            binding.ivBusinessPhoto.load(it) { crossfade(true) }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentBusinessProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        viewModel.loadMyBusiness()
        setupListeners()
        observeData()
    }

    // ─── Listeners ────────────────────────────────────────────────────────────

    private fun setupListeners() {
        binding.ivBusinessPhoto.setOnClickListener { pickImage.launch("image/*") }
        binding.btnChangePhoto.setOnClickListener  { pickImage.launch("image/*") }

        binding.btnSaveBusiness.setOnClickListener {
            val name        = binding.etBusinessName.text.toString().trim()
            val description = binding.etDescription.text.toString().trim()
            val address     = binding.etAddress.text.toString().trim()
            val phone       = binding.etPhone.text.toString().trim()

            if (name.isBlank()) {
                binding.etBusinessName.error = "Введите название"
                return@setOnClickListener
            }

            val existing = viewModel.business.value
            val business = Business(
                id                = existing?.id ?: "",
                name              = name,
                description       = description,
                address           = address,
                phone             = phone,
                photoUrl          = existing?.photoUrl ?: "",
                serviceCategories = existing?.serviceCategories ?: emptyList()
            )
            viewModel.saveBusiness(business, selectedPhotoUri)
        }

        binding.btnManageServices.setOnClickListener {
            startActivity(Intent(requireContext(), ServiceListActivity::class.java))
        }
    }

    // ─── Observers ────────────────────────────────────────────────────────────

    private fun observeData() {
        viewModel.business.observe(viewLifecycleOwner) { biz ->
            biz ?: return@observe
            binding.etBusinessName.setText(biz.name)
            binding.etDescription.setText(biz.description)
            binding.etAddress.setText(biz.address)
            binding.etPhone.setText(biz.phone)
            if (biz.photoUrl.isNotBlank()) {
                binding.ivBusinessPhoto.load(biz.photoUrl) { crossfade(true) }
            }
        }

        viewModel.uiState.observe(viewLifecycleOwner) { state ->
            when (state) {
                is BusinessViewModel.UiState.Loading -> {
                    binding.progressBar.visibility    = View.VISIBLE
                    binding.btnSaveBusiness.isEnabled = false
                }
                is BusinessViewModel.UiState.Success -> {
                    binding.progressBar.visibility    = View.GONE
                    binding.btnSaveBusiness.isEnabled = true
                    Toast.makeText(requireContext(), "Профиль сохранён ✓", Toast.LENGTH_SHORT).show()
                    viewModel.resetState()
                }
                is BusinessViewModel.UiState.Error -> {
                    binding.progressBar.visibility    = View.GONE
                    binding.btnSaveBusiness.isEnabled = true
                    Toast.makeText(requireContext(), state.msg, Toast.LENGTH_SHORT).show()
                    viewModel.resetState()
                }
                else -> {
                    binding.progressBar.visibility    = View.GONE
                    binding.btnSaveBusiness.isEnabled = true
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
