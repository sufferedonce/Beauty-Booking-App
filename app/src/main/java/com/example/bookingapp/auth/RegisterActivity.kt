package com.example.bookingapp.auth

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import com.example.bookingapp.MainActivity
import com.example.bookingapp.R
import com.example.bookingapp.databinding.ActivityRegisterBinding

class RegisterActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRegisterBinding
    private val viewModel: AuthViewModel by viewModels()
    private var selectedRole = "client"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRegisterBinding.inflate(layoutInflater)
        setContentView(binding.root)

        selectedRole = intent.getStringExtra("role") ?: "client"

        setupRoleBadge()
        setupRoleFields()
        setupListeners()
        observeState()
        startEntranceAnimation()
    }

    private fun setupRoleBadge() {
        val (emoji, label) = when (selectedRole) {
            "admin"  -> Pair("💇", "Владелец салона")
            "master" -> Pair("✂️", "Мастер")
            else     -> Pair("👤", "Клиент")
        }
        binding.tvRoleEmoji.text = emoji
        binding.tvRoleLabel.text = label
    }

    private fun setupRoleFields() {
        when (selectedRole) {
            "client" -> {
                // Показываем поле телефона только для клиента
                binding.phoneContainer.visibility = View.VISIBLE
                binding.businessNameContainer.visibility = View.GONE
            }
            "admin" -> {
                // Показываем поле названия бизнеса
                binding.phoneContainer.visibility = View.GONE
                binding.businessNameContainer.visibility = View.VISIBLE
            }
            else -> {
                binding.phoneContainer.visibility = View.GONE
                binding.businessNameContainer.visibility = View.GONE
            }
        }
    }

    private fun startEntranceAnimation() {
        // Элементы появляются снизу вверх
        val views = listOf(
            binding.roleBadge,
            binding.root.getChildAt(0)
        )
        binding.root.apply {
            translationY = 60f
            alpha = 0f
            animate()
                .translationY(0f)
                .alpha(1f)
                .setDuration(500)
                .setInterpolator(AccelerateDecelerateInterpolator())
                .start()
        }
    }

    private fun setupListeners() {
        binding.ivBack.setOnClickListener { finish() }

        binding.btnRegister.setOnClickListener {
            val name     = binding.etName.text.toString().trim()
            val email    = binding.etEmail.text.toString().trim()
            val password = binding.etPassword.text.toString()
            val phone    = if (selectedRole == "client") {
                val code = binding.countryCodePicker.selectedCountryCodeWithPlus
                "$code${binding.etPhone.text.toString().trim()}"
            } else ""
            val bizName = if (selectedRole == "admin")
                binding.etBusinessName.text.toString().trim() else ""

            viewModel.register(
                name     = name,
                email    = email,
                password = password,
                role     = selectedRole,
                phone    = phone,
                bizName  = bizName
            )
        }

        binding.tvGoLogin.setOnClickListener {
            startActivity(Intent(this, LoginActivity::class.java))
            overridePendingTransition(R.anim.slide_in_right, R.anim.fade_in)
        }
    }

    private fun observeState() {
        viewModel.state.observe(this) { state ->
            when (state) {
                is AuthViewModel.AuthState.Loading -> {
                    binding.progressBar.visibility = View.VISIBLE
                    binding.btnRegister.isEnabled = false
                    binding.btnRegister.text = "Создаём аккаунт..."
                    binding.tvError.visibility = View.GONE
                }
                is AuthViewModel.AuthState.Success -> {
                    binding.progressBar.visibility = View.GONE
                    startActivity(Intent(this, MainActivity::class.java))
                    finishAffinity()
                }
                is AuthViewModel.AuthState.Error -> {
                    binding.progressBar.visibility = View.GONE
                    binding.btnRegister.isEnabled = true
                    binding.btnRegister.text = "Создать аккаунт"
                    binding.tvError.text = state.message
                    binding.tvError.visibility = View.VISIBLE
                    viewModel.resetState()
                }
                else -> {
                    binding.progressBar.visibility = View.GONE
                    binding.btnRegister.isEnabled = true
                }
            }
        }
    }
}