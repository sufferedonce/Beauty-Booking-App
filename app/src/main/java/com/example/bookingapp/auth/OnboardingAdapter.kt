package com.example.bookingapp.auth

import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import androidx.recyclerview.widget.RecyclerView
import com.example.bookingapp.databinding.FragmentOnboardingBinding
import android.graphics.Color
import com.example.bookingapp.model.OnboardingPage

class OnboardingAdapter(
    private val pages: List<OnboardingPage>
) : RecyclerView.Adapter<OnboardingAdapter.VH>() {

    inner class VH(val b: FragmentOnboardingBinding)
        : RecyclerView.ViewHolder(b.root) {

        fun bind(page: OnboardingPage) {
            b.tvTitle.text       = page.title
            b.tvDescription.text = page.description
            b.ivIllustration.setImageResource(page.iconRes)

            // Градиентный фон страницы
            val gradient = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(
                    Color.parseColor(page.gradientStart),
                    Color.parseColor(page.gradientMid),
                    Color.parseColor(page.gradientEnd)
                )
            )
            b.root.background = gradient

            // Entrance animation: illustration falls in from top + fades in
            b.ivIllustration.alpha = 0f
            b.ivIllustration.translationY = -60f
            b.ivIllustration.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(700)
                .setInterpolator(DecelerateInterpolator(1.5f))
                .start()

            // Text fades in slightly after
            b.tvTitle.alpha = 0f
            b.tvTitle.translationY = 30f
            b.tvTitle.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(600)
                .setStartDelay(150)
                .setInterpolator(DecelerateInterpolator())
                .start()

            b.tvDescription.alpha = 0f
            b.tvDescription.translationY = 24f
            b.tvDescription.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(600)
                .setStartDelay(280)
                .setInterpolator(DecelerateInterpolator())
                .start()

            // Glow pulses gently
            b.vGlow.alpha = 0f
            b.vGlow.scaleX = 0.6f
            b.vGlow.scaleY = 0.6f
            b.vGlow.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(800)
                .setInterpolator(DecelerateInterpolator(2f))
                .start()
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val b = FragmentOnboardingBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return VH(b)
    }

    override fun getItemCount() = pages.size

    override fun onBindViewHolder(holder: VH, position: Int) =
        holder.bind(pages[position])
}
