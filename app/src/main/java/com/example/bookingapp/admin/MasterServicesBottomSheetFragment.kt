package com.example.bookingapp.admin

import android.os.Bundle
import android.view.*
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.bookingapp.databinding.FragmentMasterServicesSheetBinding
import com.example.bookingapp.model.Master
import com.example.bookingapp.model.Service
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

class MasterServicesBottomSheetFragment : BottomSheetDialogFragment() {

    private var _binding: FragmentMasterServicesSheetBinding? = null
    private val binding get() = _binding!!

    private lateinit var adapter: ServiceCheckboxAdapter
    private var onSave: ((masterId: String, serviceIds: List<String>) -> Unit)? = null

    fun setOnSaveListener(l: (masterId: String, serviceIds: List<String>) -> Unit) {
        onSave = l
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentMasterServicesSheetBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val master   = arguments?.getParcelable<Master>("master") ?: return
        val services = arguments?.getParcelableArrayList<Service>("services") ?: return

        binding.tvMasterName.text = "Мастер: ${master.name}"

        adapter = ServiceCheckboxAdapter { _, _ ->
            val count = adapter.getSelectedIds().size
            binding.tvSelectedCount.text =
                if (count == 0) "Все услуги" else "$count выбрано"
        }

        binding.rvServices.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = this@MasterServicesBottomSheetFragment.adapter
        }

        adapter.setData(services, master.serviceIds)
        // Обновляем счётчик сразу
        val initCount = master.serviceIds.size
        binding.tvSelectedCount.text =
            if (initCount == 0) "Все услуги" else "$initCount выбрано"

        binding.btnSave.setOnClickListener {
            onSave?.invoke(master.uid, adapter.getSelectedIds())
            dismiss()
        }
    }

    override fun onDestroyView() { super.onDestroyView(); _binding = null }

    companion object {
        fun newInstance(master: Master, services: List<Service>) =
            MasterServicesBottomSheetFragment().apply {
                arguments = Bundle().apply {
                    putParcelable("master", master)
                    putParcelableArrayList("services", ArrayList(services))
                }
            }
    }
}
