package com.example.bookingapp
import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import android.view.animation.AnimationUtils
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.bookingapp.auth.OnboardingActivity
import com.example.bookingapp.auth.WelcomeActivity
import com.example.bookingapp.databinding.ActivitySplashBinding
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
@SuppressLint("CustomSplashScreen")
class SplashActivity : AppCompatActivity() {
    private lateinit var binding: ActivitySplashBinding
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySplashBinding.inflate(layoutInflater)
        setContentView(binding.root)

        startAnimations()

        lifecycleScope.launch {
            delay(2000)   // 2 секунды сплэш
            navigateNext()
        }
    }
    private fun startAnimations() {
        val fadeSlideUp = AnimationUtils.loadAnimation(this, R.anim.fade_slide_up)
        binding.ivLogo.startAnimation(fadeSlideUp)
        val fadeIn = AnimationUtils.loadAnimation(this, R.anim.fade_in_delayed)
        binding.tvAppName.startAnimation(fadeIn)
        binding.tvTagline.startAnimation(fadeIn)
    }
    private fun navigateNext() {
        val prefs = getSharedPreferences("app_prefs", MODE_PRIVATE)
        val onboardingDone = prefs.getBoolean("onboarding_done", false)
        val currentUser   = FirebaseAuth.getInstance().currentUser
        val intent = when {
            currentUser != null  -> Intent(this, MainActivity::class.java)
            !onboardingDone       -> Intent(this, OnboardingActivity::class.java)
            else                  -> Intent(this, WelcomeActivity::class.java)
        }
        startActivity(intent)
        finish()
    }
}