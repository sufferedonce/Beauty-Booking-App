package com.example.bookingapp.auth

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.LinearLayout
import androidx.appcompat.app.AppCompatActivity
import androidx.transition.AutoTransition
import androidx.transition.TransitionManager
import com.bumptech.glide.Glide
import com.example.bookingapp.R
import com.example.bookingapp.databinding.ActivityWelcomeBinding

class WelcomeActivity : AppCompatActivity() {

    private lateinit var binding: ActivityWelcomeBinding
    private var expandedIndex = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityWelcomeBinding.inflate(layoutInflater)
        setContentView(binding.root)

        loadGifs()
        setupInitialState()
        setupClicks()
        startEntranceAnimation()
    }

    private fun loadGifs() {
        Glide.with(this)
            .asGif()
            .load(R.drawable.gif_client)
            .centerCrop()
            .into(binding.gifClient)

        Glide.with(this)
            .asGif()
            .load(R.drawable.gif_business)
            .centerCrop()
            .into(binding.gifBusiness)
    }

    private fun setupInitialState() {
        // Клиент открыт — weight=1, высота=0 (авто)
        setCardParams(binding.cardClient, weight = 1f, height = 0)
        // Бизнес закрыт — фиксированная высота заголовка
        setCardParams(binding.cardBusiness, weight = 0f, height = 72.dpToPx())

        binding.contentClient.visibility = View.VISIBLE
        binding.contentBusiness.visibility = View.GONE

        binding.arrowClient.rotation = 180f
        binding.arrowBusiness.rotation = 0f
    }

    private fun setupClicks() {
        binding.headerClient.setOnClickListener {
            if (expandedIndex != 0) expandCard(0)
        }
        binding.headerBusiness.setOnClickListener {
            if (expandedIndex != 1) expandCard(1)
        }
        binding.btnRegisterClient.setOnClickListener  { goToRegister("client") }
        binding.btnRegisterBusiness.setOnClickListener { goToRegister("admin") }

        binding.cardLogin.setOnClickListener {
            binding.cardLogin.animate()
                .scaleX(0.97f).scaleY(0.97f).setDuration(100)
                .withEndAction {
                    binding.cardLogin.animate()
                        .scaleX(1f).scaleY(1f).setDuration(100)
                        .withEndAction {
                            startActivity(Intent(this, LoginActivity::class.java))
                            overridePendingTransition(R.anim.slide_in_right, R.anim.fade_in)
                        }.start()
                }.start()
        }
    }

    private fun expandCard(index: Int) {
        expandedIndex = index

        val transition = AutoTransition().apply {
            duration = 450
            interpolator = AccelerateDecelerateInterpolator()
        }
        TransitionManager.beginDelayedTransition(binding.root as ViewGroup, transition)

        if (index == 0) {
            setCardParams(binding.cardClient,   weight = 1f, height = 0)
            setCardParams(binding.cardBusiness, weight = 0f, height = 72.dpToPx())
            binding.contentClient.visibility   = View.VISIBLE
            binding.contentBusiness.visibility = View.GONE
            binding.arrowClient.animate().rotation(180f).setDuration(300).start()
            binding.arrowBusiness.animate().rotation(0f).setDuration(300).start()
        } else {
            setCardParams(binding.cardClient,   weight = 0f, height = 72.dpToPx())
            setCardParams(binding.cardBusiness, weight = 1f, height = 0)
            binding.contentClient.visibility   = View.GONE
            binding.contentBusiness.visibility = View.VISIBLE
            binding.arrowClient.animate().rotation(0f).setDuration(300).start()
            binding.arrowBusiness.animate().rotation(180f).setDuration(300).start()
        }
    }

    private fun setCardParams(card: View, weight: Float, height: Int) {
        val params = card.layoutParams as LinearLayout.LayoutParams
        params.weight = weight
        params.height = if (height == 0) 0 else height
        card.layoutParams = params
    }

    private fun Int.dpToPx(): Int =
        (this * resources.displayMetrics.density).toInt()

    private fun startEntranceAnimation() {
        listOf(binding.cardClient, binding.cardBusiness, binding.cardLogin)
            .forEachIndexed { i, card ->
                card.translationY = 100f
                card.alpha = 0f
                card.animate()
                    .translationY(0f)
                    .alpha(1f)
                    .setDuration(600)
                    .setStartDelay((i * 150).toLong())
                    .setInterpolator(AccelerateDecelerateInterpolator())
                    .start()
            }
    }

    private fun goToRegister(role: String) {
        startActivity(Intent(this, RegisterActivity::class.java)
            .putExtra("role", role))
        overridePendingTransition(R.anim.slide_in_right, R.anim.fade_in)
    }
}