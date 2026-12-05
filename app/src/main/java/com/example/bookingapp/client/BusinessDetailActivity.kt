package com.example.bookingapp.client

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import coil.load
import com.example.bookingapp.R
import com.example.bookingapp.chat.ChatActivity
import com.example.bookingapp.databinding.ActivityBusinessDetailBinding
import com.example.bookingapp.model.Master
import com.example.bookingapp.model.Service
import com.google.android.material.chip.Chip

class BusinessDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityBusinessDetailBinding
    private val viewModel: BusinessDetailViewModel by viewModels()

    private lateinit var businessId: String
    private lateinit var businessOwnerId: String

    private lateinit var masterAdapter: MasterAdapter
    private lateinit var serviceAdapter: ServiceClientAdapter
    private lateinit var reviewAdapter: ReviewAdapter

    private var selectedMaster: Master? = null
    private var selectedService: Service? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityBusinessDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        businessId      = intent.getStringExtra("business_id")       ?: ""
        businessOwnerId = intent.getStringExtra("business_owner_id") ?: ""

        setupToolbar()
        setupMasterList()
        setupServiceList()
        setupReviewList()
        setupButtons()
        observeData()

        viewModel.load(businessId)
    }

    private fun setupToolbar() {
        binding.ivBack.setOnClickListener { finish() }
    }

    private fun setupMasterList() {
        masterAdapter = MasterAdapter { master ->
            selectedMaster = master
            masterAdapter.setSelected(master.uid)
            updateBookButton()
        }
        binding.rvMasters.apply {
            layoutManager = LinearLayoutManager(
                this@BusinessDetailActivity,
                LinearLayoutManager.HORIZONTAL,
                false
            )
            adapter = masterAdapter
        }
    }

    private fun setupServiceList() {
        serviceAdapter = ServiceClientAdapter { service ->
            selectedService = service
            serviceAdapter.setSelected(service.id)
            updateBookButton()
        }
        binding.rvServices.apply {
            layoutManager = LinearLayoutManager(this@BusinessDetailActivity)
            adapter = serviceAdapter
        }
    }

    private fun setupReviewList() {
        reviewAdapter = ReviewAdapter()
        binding.rvReviews.apply {
            layoutManager = LinearLayoutManager(this@BusinessDetailActivity)
            adapter = reviewAdapter
            isNestedScrollingEnabled = false
        }
    }

    private fun setupButtons() {
        binding.btnBook.isEnabled = false
        binding.btnBook.alpha = 0.5f
        // Кнопка записаться — мастер и услуга выбираются внутри BookingActivity
        binding.btnBook.isEnabled = true
        binding.btnBook.alpha = 1f
        binding.btnBook.text = "Записаться"
        binding.btnBook.setOnClickListener {
            startActivity(
                Intent(this, BookingActivity::class.java).apply {
                    putExtra("business_id", businessId)
                }
            )
        }

        // Кнопка чат с бизнесом
        binding.btnChat.setOnClickListener {
            val currentUid = com.google.firebase.auth.FirebaseAuth.getInstance()
                .currentUser?.uid ?: ""
            if (currentUid.isBlank() || businessOwnerId.isBlank()) {
                android.widget.Toast.makeText(
                    this, "Сначала загрузите данные бизнеса", android.widget.Toast.LENGTH_SHORT
                ).show()
                return@setOnClickListener
            }
            // chatId = sorted UIDs joined by "_" (та же формула что в ChatRepository)
            val chatId = listOf(currentUid, businessOwnerId).sorted().joinToString("_")
            startActivity(
                Intent(this, ChatActivity::class.java).apply {
                    putExtra("chat_id",    chatId)
                    putExtra("other_uid",  businessOwnerId)
                    putExtra("other_name", binding.tvBusinessName.text.toString())
                }
            )
        }
    }

    private fun updateBookButton() {
        // Selection logic moved to BookingActivity
    }

    private fun observeData() {
        viewModel.business.observe(this) { biz ->
            biz ?: return@observe
            binding.tvBusinessName.text    = biz.name
            binding.tvBusinessAddress.text = biz.address
            binding.tvRating.text          = if (biz.rating > 0) "★ ${biz.rating}" else "Новый"
            binding.tvWorkTime.text        = "${biz.workTimeStart} — ${biz.workTimeEnd}"
            businessOwnerId                = biz.ownerId

            // Чипы категорий услуг салона
            binding.chipGroupCategories.removeAllViews()
            val categoryLabel = mapOf(
                "hair"   to "✂️ Волосы",
                "nails"  to "💅 Ногти",
                "brows"  to "👁️ Брови",
                "makeup" to "💋 Макияж",
                "care"   to "🌿 Уход"
            )
            biz.serviceCategories.forEach { cat ->
                val label = categoryLabel[cat] ?: return@forEach
                val chip = Chip(this).apply {
                    text = label
                    isEnabled   = false
                    isClickable = false
                    setChipBackgroundColorResource(R.color.primary_container_dark)
                    setTextColor(getColor(R.color.primary_light))
                }
                binding.chipGroupCategories.addView(chip)
            }

            if (biz.photoUrl.isNotBlank()) {
                binding.ivCover.load(biz.photoUrl) { crossfade(true) }
            }
        }

        viewModel.masters.observe(this) { list ->
            masterAdapter.submitList(list)
            binding.tvNoMasters.visibility =
                if (list.isEmpty()) View.VISIBLE else View.GONE

        }

        viewModel.services.observe(this) { list ->
            serviceAdapter.submitList(list)
        }

        viewModel.isLoading.observe(this) { loading ->
            binding.progressBar.visibility =
                if (loading) View.VISIBLE else View.GONE
        }

        viewModel.reviews.observe(this) { list ->
            reviewAdapter.submitList(list)
            val hasReviews = list.isNotEmpty()
            binding.tvNoReviews.visibility = if (hasReviews) View.GONE else View.VISIBLE
            binding.rvReviews.visibility   = if (hasReviews) View.VISIBLE else View.GONE
            if (hasReviews) {
                val avg = list.map { it.rating }.average()
                val rounded = Math.round(avg * 10.0) / 10.0
                binding.tvReviewSummary.text = "$rounded (${list.size})"
            } else {
                binding.tvReviewSummary.text = "—"
            }
        }
    }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }
}