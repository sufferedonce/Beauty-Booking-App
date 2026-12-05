package com.example.bookingapp.admin

import android.os.Bundle
import android.view.*
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.bookingapp.databinding.FragmentAdminServicesBinding

class AdminServicesFragment : Fragment() {

    private var _binding: FragmentAdminServicesBinding? = null
    private val binding get() = _binding!!
    private val viewModel: AdminViewModel by viewModels()
    private lateinit var adapter: ServiceAdminAdapter

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAdminServicesBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupRecycler()
        observeData()
        viewModel.load()

        binding.fabAddService.setOnClickListener { openEditSheet(null) }
    }

    override fun onResume() {
        super.onResume()
        viewModel.loadServices()
    }

    private fun setupRecycler() {
        adapter = ServiceAdminAdapter(
            onEdit   = { service -> openEditSheet(service) },
            onDelete = { service ->
                AlertDialog.Builder(requireContext())
                    .setTitle("Удалить услугу?")
                    .setMessage("«${service.name}» будет удалена навсегда.")
                    .setPositiveButton("Удалить") { _, _ ->
                        viewModel.deleteService(service.id)
                    }
                    .setNegativeButton("Отмена", null)
                    .show()
            }
        )
        binding.rvServices.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = this@AdminServicesFragment.adapter
        }
    }

    private fun openEditSheet(service: com.example.bookingapp.model.Service?) {
        val sheet = ServiceEditBottomSheetFragment.newInstance(service)
        sheet.setOnSaveListener { updatedService ->
            viewModel.saveService(updatedService)
        }
        sheet.show(childFragmentManager, "service_edit")
    }

    private fun observeData() {
        // Дожидаемся загрузки бизнеса, потом загружаем услуги
        viewModel.business.observe(viewLifecycleOwner) { biz ->
            if (biz != null) viewModel.loadServices()
        }

        viewModel.services.observe(viewLifecycleOwner) { list ->
            adapter.submitList(list)
            binding.emptyState.visibility =
                if (list.isEmpty()) View.VISIBLE else View.GONE
            binding.rvServices.visibility =
                if (list.isEmpty()) View.GONE else View.VISIBLE
        }

        viewModel.uiState.observe(viewLifecycleOwner) { state ->
            binding.progressBar.visibility =
                if (state is AdminViewModel.UiState.Loading) View.VISIBLE else View.GONE
            when (state) {
                is AdminViewModel.UiState.Success -> {
                    Toast.makeText(requireContext(), "Сохранено ✓", Toast.LENGTH_SHORT).show()
                    viewModel.resetState()
                }
                is AdminViewModel.UiState.Error -> {
                    Toast.makeText(requireContext(), state.msg, Toast.LENGTH_SHORT).show()
                    viewModel.resetState()
                }
                else -> {}
            }
        }
    }

    override fun onDestroyView() { super.onDestroyView(); _binding = null }
}
