package com.example.bookingapp.business

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import coil.load
import com.example.bookingapp.model.Business
import com.example.bookingapp.databinding.ActivityBusinessProfileBinding

class BusinessProfileActivity : AppCompatActivity() {

    private lateinit var binding: ActivityBusinessProfileBinding
    private val viewModel: BusinessViewModel by viewModels()

    private var selectedMainPhotoUri: Uri? = null
    private lateinit var photoAdapter: BusinessPhotoAdapter

    // Выбор ОДНОГО главного фото
    private val pickMainPhoto = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            selectedMainPhotoUri = it
            binding.ivBusinessPhoto.load(it) { crossfade(true) }
        }
    }

    // Выбор НЕСКОЛЬКИХ фото для галереи
    private val pickGalleryPhotos = registerForActivityResult(
        ActivityResultContracts.GetMultipleContents()
    ) { uris: List<Uri> ->
        if (uris.isEmpty()) return@registerForActivityResult
        val currentCount = photoAdapter.size()
        val canAdd = 5 - currentCount
        if (canAdd <= 0) {
            Toast.makeText(this, "Максимум 5 фото", Toast.LENGTH_SHORT).show()
            return@registerForActivityResult
        }
        val toAdd = uris.take(canAdd)
        // Сразу показываем локально
        toAdd.forEach { photoAdapter.addLocalUri(it) }
        updatePhotoCountLabel()
        updatePhotoListVisibility()
        // Загружаем в Firebase
        viewModel.uploadPhotos(toAdd)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityBusinessProfileBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupPhotoRecycler()
        setupListeners()
        observeData()

        viewModel.loadMyBusiness()
    }

    // ── Галерея ───────────────────────────────────────────────────────────────

    private fun setupPhotoRecycler() {
        photoAdapter = BusinessPhotoAdapter(onRemove = { index ->
            viewModel.removePhoto(index)
            photoAdapter.removeAt(index)
            updatePhotoCountLabel()
            updatePhotoListVisibility()
        })
        binding.rvPhotos.apply {
            layoutManager = LinearLayoutManager(
                this@BusinessProfileActivity, LinearLayoutManager.HORIZONTAL, false
            )
            adapter = photoAdapter
        }
    }

    private fun updatePhotoCountLabel() {
        binding.tvPhotoCount.text = "${photoAdapter.size()} / 5 фото добавлено"
    }

    private fun updatePhotoListVisibility() {
        val hasPhotos = photoAdapter.size() > 0
        binding.rvPhotos.visibility  = if (hasPhotos) View.VISIBLE else View.GONE
        binding.tvNoPhotos.visibility = if (hasPhotos) View.GONE   else View.VISIBLE
    }

    // ── Listeners ─────────────────────────────────────────────────────────────

    private fun setupListeners() {
        binding.ivBack.setOnClickListener { finish() }

        binding.ivBusinessPhoto.setOnClickListener { pickMainPhoto.launch("image/*") }
        binding.btnChangePhoto.setOnClickListener  { pickMainPhoto.launch("image/*") }

        binding.btnAddPhoto.setOnClickListener {
            if (photoAdapter.size() >= 5) {
                Toast.makeText(this, "Максимум 5 фото", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            pickGalleryPhotos.launch("image/*")
        }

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
                photos            = viewModel.photos.value?.takeIf { it.isNotEmpty() }
                                      ?: existing?.photos ?: emptyList(),
                serviceCategories = existing?.serviceCategories ?: emptyList()
            )
            viewModel.saveBusiness(business, selectedMainPhotoUri)
        }

        binding.btnManageServices.setOnClickListener {
            startActivity(Intent(this, ServiceListActivity::class.java))
        }
    }

    // ── Observers ─────────────────────────────────────────────────────────────

    private fun observeData() {
        viewModel.business.observe(this) { biz ->
            biz ?: return@observe
            binding.etBusinessName.setText(biz.name)
            binding.etDescription.setText(biz.description)
            binding.etAddress.setText(biz.address)
            binding.etPhone.setText(biz.phone)
            if (biz.photoUrl.isNotBlank()) {
                binding.ivBusinessPhoto.load(biz.photoUrl) { crossfade(true) }
            }
            // Инициализируем галерею только один раз при загрузке
            viewModel.initPhotos()
        }

        viewModel.photos.observe(this) { urls ->
            // Обновляем только URL-ы (уже загруженные), локальные Uri остаются в адаптере
            photoAdapter.setUrls(urls)
            updatePhotoCountLabel()
            updatePhotoListVisibility()
        }

        viewModel.uiState.observe(this) { state ->
            when (state) {
                is BusinessViewModel.UiState.Loading -> {
                    binding.progressBar.visibility    = View.VISIBLE
                    binding.btnSaveBusiness.isEnabled = false
                    binding.btnAddPhoto.isEnabled     = false
                }
                is BusinessViewModel.UiState.Success -> {
                    binding.progressBar.visibility    = View.GONE
                    binding.btnSaveBusiness.isEnabled = true
                    binding.btnAddPhoto.isEnabled     = true
                    Toast.makeText(this, "Сохранено ✓", Toast.LENGTH_SHORT).show()
                    viewModel.resetState()
                }
                is BusinessViewModel.UiState.Error -> {
                    binding.progressBar.visibility    = View.GONE
                    binding.btnSaveBusiness.isEnabled = true
                    binding.btnAddPhoto.isEnabled     = true
                    Toast.makeText(this, state.msg, Toast.LENGTH_SHORT).show()
                    viewModel.resetState()
                }
                else -> {
                    binding.progressBar.visibility    = View.GONE
                    binding.btnSaveBusiness.isEnabled = true
                    binding.btnAddPhoto.isEnabled     = true
                }
            }
        }
    }
}
