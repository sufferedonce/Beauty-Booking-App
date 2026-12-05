package com.example.bookingapp.client

import android.os.Bundle
import android.view.*
import com.example.bookingapp.databinding.FragmentSortFilterSheetBinding
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

class SortFilterBottomSheetFragment : BottomSheetDialogFragment() {

    private var _binding: FragmentSortFilterSheetBinding? = null
    private val binding get() = _binding!!

    private var currentSort = ClientHomeViewModel.SortOrder.DEFAULT
    private var onApply: ((ClientHomeViewModel.SortOrder) -> Unit)? = null

    fun setCurrentSort(sort: ClientHomeViewModel.SortOrder) { currentSort = sort }
    fun setOnApplyListener(listener: (ClientHomeViewModel.SortOrder) -> Unit) { onApply = listener }

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        _binding = FragmentSortFilterSheetBinding.inflate(i, c, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Restore current selection
        val checkedId = when (currentSort) {
            ClientHomeViewModel.SortOrder.DEFAULT     -> binding.rbDefault.id
            ClientHomeViewModel.SortOrder.RATING_DESC -> binding.rbRating.id
            ClientHomeViewModel.SortOrder.NAME_ASC    -> binding.rbName.id
            ClientHomeViewModel.SortOrder.POPULAR     -> binding.rbPopular.id
        }
        binding.rgSort.check(checkedId)

        binding.btnApply.setOnClickListener {
            val selected = when (binding.rgSort.checkedRadioButtonId) {
                binding.rbRating.id  -> ClientHomeViewModel.SortOrder.RATING_DESC
                binding.rbName.id    -> ClientHomeViewModel.SortOrder.NAME_ASC
                binding.rbPopular.id -> ClientHomeViewModel.SortOrder.POPULAR
                else                 -> ClientHomeViewModel.SortOrder.DEFAULT
            }
            onApply?.invoke(selected)
            dismiss()
        }
    }

    override fun onDestroyView() { super.onDestroyView(); _binding = null }

    companion object {
        fun newInstance() = SortFilterBottomSheetFragment()
    }
}
