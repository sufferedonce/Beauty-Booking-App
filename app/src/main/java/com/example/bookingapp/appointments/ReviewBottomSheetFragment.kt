package com.example.bookingapp.appointments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import com.example.bookingapp.R
import com.example.bookingapp.databinding.FragmentReviewBottomSheetBinding
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

class ReviewBottomSheetFragment : BottomSheetDialogFragment() {

    private var _binding: FragmentReviewBottomSheetBinding? = null
    private val binding get() = _binding!!

    private var selectedRating = 0
    private var onSubmit: ((rating: Int, comment: String) -> Unit)? = null

    fun setOnSubmitListener(listener: (rating: Int, comment: String) -> Unit) {
        onSubmit = listener
    }

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        _binding = FragmentReviewBottomSheetBinding.inflate(i, c, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val serviceName = arguments?.getString("service_name") ?: ""
        val masterName  = arguments?.getString("master_name")  ?: ""
        binding.tvReviewServiceName.text = "$serviceName • $masterName"

        setupStars()

        binding.btnSubmitReview.setOnClickListener {
            if (selectedRating == 0) {
                Toast.makeText(requireContext(), "Выберите оценку", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val comment = binding.etComment.text.toString().trim()
            onSubmit?.invoke(selectedRating, comment)
            dismiss()
        }
    }

    private fun setupStars() {
        val stars = listOf(binding.star1, binding.star2, binding.star3, binding.star4, binding.star5)

        val ratingLabels = listOf("Ужасно", "Плохо", "Нормально", "Хорошо", "Отлично!")

        stars.forEachIndexed { index, star ->
            star.setOnClickListener {
                selectedRating = index + 1
                updateStars(stars, selectedRating)
                binding.tvRatingLabel.text = ratingLabels[index]
                binding.tvRatingLabel.setTextColor(
                    requireContext().getColor(R.color.primary)
                )
                binding.btnSubmitReview.isEnabled = true
                binding.btnSubmitReview.alpha = 1f
            }
        }
    }

    private fun updateStars(stars: List<TextView>, rating: Int) {
        val activeColor   = requireContext().getColor(R.color.status_pending)  // amber
        val inactiveColor = requireContext().getColor(R.color.dark_stroke)
        stars.forEachIndexed { i, star ->
            star.setTextColor(if (i < rating) activeColor else inactiveColor)
        }
    }

    override fun onDestroyView() { super.onDestroyView(); _binding = null }

    companion object {
        fun newInstance(serviceName: String, masterName: String) =
            ReviewBottomSheetFragment().apply {
                arguments = Bundle().apply {
                    putString("service_name", serviceName)
                    putString("master_name",  masterName)
                }
            }
    }
}
