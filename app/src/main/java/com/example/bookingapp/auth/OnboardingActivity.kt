package com.example.bookingapp.auth

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.viewpager2.widget.ViewPager2
import com.example.bookingapp.R
import com.example.bookingapp.databinding.ActivityOnboardingBinding
import com.example.bookingapp.model.OnboardingPage

class OnboardingActivity : AppCompatActivity() {

    private lateinit var binding: ActivityOnboardingBinding

    private val pages = listOf(
        OnboardingPage(
            title         = "Салоны красоты\nрядом с вами",
            description   = "Стрижки, окрашивание, маникюр, брови и макияж — найдите своего мастера за минуту.",
            gradientStart = "#312E81",
            gradientMid   = "#4F46E5",
            gradientEnd   = "#7C3AED",
            iconRes       = R.drawable.ic_onboard_1
        ),
        OnboardingPage(
            title         = "Запись онлайн —\nбез звонков",
            description   = "Выберите услугу, мастера и удобное время. Подтверждение придёт мгновенно.",
            gradientStart = "#0C4A6E",
            gradientMid   = "#0369A1",
            gradientEnd   = "#4F46E5",
            iconRes       = R.drawable.ic_onboard_2
        ),
        OnboardingPage(
            title         = "Всё под\nконтролем",
            description   = "Отслеживайте статус записи, получайте напоминания и оставляйте отзывы мастерам.",
            gradientStart = "#064E3B",
            gradientMid   = "#047857",
            gradientEnd   = "#0369A1",
            iconRes       = R.drawable.ic_onboard_3
        )
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityOnboardingBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupViewPager()
        setupButtons()
    }

    private fun setupViewPager() {
        val adapter = OnboardingAdapter(pages)
        binding.viewPager.adapter = adapter
        binding.dotsIndicator.attachTo(binding.viewPager)

        binding.viewPager.registerOnPageChangeCallback(
            object : ViewPager2.OnPageChangeCallback() {
                override fun onPageSelected(position: Int) {
                    updateButtons(position)
                }
            }
        )
    }

    private fun setupButtons() {
        binding.btnNext.setOnClickListener {
            val current = binding.viewPager.currentItem
            if (current < pages.size - 1) {
                binding.viewPager.currentItem = current + 1
            } else {
                finishOnboarding()
            }
        }

        binding.btnSkip.setOnClickListener {
            finishOnboarding()
        }
    }

    private fun updateButtons(position: Int) {
        val isLast = position == pages.size - 1
        binding.btnNext.text = if (isLast) "Начать" else "Далее"
        binding.btnSkip.visibility = if (isLast) View.INVISIBLE else View.VISIBLE
    }

    private fun finishOnboarding() {
        getSharedPreferences("app_prefs", MODE_PRIVATE)
            .edit().putBoolean("onboarding_done", true).apply()

        // Раньше было RoleSelectActivity — теперь WelcomeActivity
        startActivity(Intent(this, WelcomeActivity::class.java))
        finish()
    }
}