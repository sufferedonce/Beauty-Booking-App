package com.example.bookingapp.admin

import android.content.Intent
import android.os.Bundle
import android.view.*
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.bookingapp.databinding.DialogAddMasterBinding
import com.example.bookingapp.databinding.FragmentAdminMastersBinding
import com.example.bookingapp.model.Master

class AdminMastersFragment : Fragment() {

    private var _binding: FragmentAdminMastersBinding? = null
    private val binding get() = _binding!!
    private val viewModel: AdminViewModel by viewModels()
    private lateinit var adapter: MasterAdminAdapter

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        _binding = FragmentAdminMastersBinding.inflate(i, c, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupRecycler()
        observeData()
        viewModel.load()
        binding.fabAddMaster.setOnClickListener { showAddMasterDialog() }
    }

    override fun onResume() {
        super.onResume()
        viewModel.loadMasters()
    }

    private fun setupRecycler() {
        adapter = MasterAdminAdapter(
            onRemove = { master ->
                AlertDialog.Builder(requireContext())
                    .setTitle("Удалить мастера?")
                    .setMessage(master.name)
                    .setPositiveButton("Удалить") { _, _ -> viewModel.removeMaster(master.id) }
                    .setNegativeButton("Отмена", null)
                    .show()
            },
            onAssignServices = { master ->
                val services = viewModel.services.value ?: emptyList()
                if (services.isEmpty()) {
                    android.widget.Toast.makeText(
                        requireContext(),
                        "Сначала добавьте услуги в разделе «Услуги»",
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                    return@MasterAdminAdapter
                }
                val sheet = MasterServicesBottomSheetFragment.newInstance(master, services)
                sheet.setOnSaveListener { masterId, serviceIds ->
                    viewModel.assignMasterServices(masterId, serviceIds)
                    android.widget.Toast.makeText(
                        requireContext(), "Услуги обновлены ✓", android.widget.Toast.LENGTH_SHORT
                    ).show()
                }
                sheet.show(childFragmentManager, "master_services")
            },
            onDaysOff = { master ->
                val sheet = MasterDaysOffBottomSheetFragment.newInstance(master)
                sheet.setOnSaveListener { masterId, dates ->
                    viewModel.updateBlockedDates(masterId, dates)
                    val msg = if (dates.isEmpty()) "Выходные сброшены"
                              else "Выходные дни обновлены ✓"
                    Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                }
                sheet.show(childFragmentManager, "master_days_off")
            },
            onReport = { master ->
                Toast.makeText(requireContext(), "Генерация отчёта…", Toast.LENGTH_SHORT).show()
                viewModel.generateMasterReport(master, requireContext().applicationContext)
            }
        )
        binding.rvMasters.layoutManager = LinearLayoutManager(requireContext())
        binding.rvMasters.adapter = adapter
    }

    private fun observeData() {
        // Когда бизнес загружен — подгружаем услуги для назначения мастерам
        viewModel.business.observe(viewLifecycleOwner) { biz ->
            if (biz != null) viewModel.loadServices()
        }

        viewModel.masters.observe(viewLifecycleOwner) { list ->
            adapter.submitList(list)
            binding.tvEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
        }

        viewModel.uiState.observe(viewLifecycleOwner) { state ->
            when (state) {
                is AdminViewModel.UiState.Success -> {
                    Toast.makeText(requireContext(), "Готово", Toast.LENGTH_SHORT).show()
                    viewModel.resetState()
                }
                is AdminViewModel.UiState.Error -> {
                    Toast.makeText(requireContext(), state.msg, Toast.LENGTH_SHORT).show()
                    viewModel.resetState()
                }
                else -> {}
            }
        }

        viewModel.reportIntent.observe(viewLifecycleOwner) { intent ->
            if (intent != null) {
                startActivity(Intent.createChooser(intent, "Поделиться отчётом"))
                viewModel.clearReportIntent()
            }
        }
    }

    private fun showAddMasterDialog() {
        val dialogBinding = DialogAddMasterBinding.inflate(layoutInflater)
        val dialog = AlertDialog.Builder(requireContext())
            .setView(dialogBinding.root)
            .create()

        viewModel.resetUserSearch()

        // Наблюдаем результат поиска пока диалог открыт
        viewModel.userSearchState.observe(viewLifecycleOwner) { state ->
            when (state) {
                is AdminViewModel.UserSearchState.Searching -> {
                    dialogBinding.btnSearch.isEnabled = false
                    dialogBinding.btnSearch.text = "..."
                    dialogBinding.cardFoundUser.visibility = View.GONE
                    dialogBinding.tvNotFound.visibility = View.GONE
                }
                is AdminViewModel.UserSearchState.Found -> {
                    dialogBinding.btnSearch.isEnabled = true
                    dialogBinding.btnSearch.text = "Найти"
                    dialogBinding.cardFoundUser.visibility = View.VISIBLE
                    dialogBinding.tvNotFound.visibility = View.GONE
                    val user = viewModel.foundUser.value
                    dialogBinding.tvFoundName.text = user?.name?.ifBlank { "Без имени" } ?: "Без имени"
                    dialogBinding.tvFoundEmail.text = user?.email ?: ""
                    // Автоподстановка имени
                    if (dialogBinding.etName.text.isNullOrBlank() && user?.name?.isNotBlank() == true) {
                        dialogBinding.etName.setText(user.name)
                    }
                }
                is AdminViewModel.UserSearchState.NotFound -> {
                    dialogBinding.btnSearch.isEnabled = true
                    dialogBinding.btnSearch.text = "Найти"
                    dialogBinding.cardFoundUser.visibility = View.GONE
                    dialogBinding.tvNotFound.visibility = View.VISIBLE
                }
                else -> {
                    dialogBinding.btnSearch.isEnabled = true
                    dialogBinding.btnSearch.text = "Найти"
                }
            }
        }

        dialogBinding.btnSearch.setOnClickListener {
            val email = dialogBinding.etSearchEmail.text?.toString()?.trim() ?: ""
            if (email.isBlank()) {
                Toast.makeText(requireContext(), "Введите email", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            viewModel.searchUserByEmail(email)
        }

        dialogBinding.btnCancel.setOnClickListener {
            viewModel.resetUserSearch()
            dialog.dismiss()
        }

        dialogBinding.btnAdd.setOnClickListener {
            val foundUser = viewModel.foundUser.value
            if (foundUser == null) {
                Toast.makeText(requireContext(), "Сначала найдите пользователя по email", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val name = dialogBinding.etName.text?.toString()?.trim() ?: ""
            if (name.isBlank()) {
                Toast.makeText(requireContext(), "Введите имя мастера", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val description = dialogBinding.etDescription.text?.toString()?.trim() ?: ""
            val specialization = when (dialogBinding.chipGroupSpec.checkedChipId) {
                dialogBinding.chipNailMaster.id -> "Мастер маникюра"
                dialogBinding.chipBrowist.id    -> "Бровист"
                dialogBinding.chipMakeuper.id   -> "Визажист"
                dialogBinding.chipCareMaster.id -> "Мастер по уходу"
                else                            -> "Стилист"
            }

            val master = Master(
                id             = foundUser.uid,
                uid            = foundUser.uid,
                name           = name,
                specialization = specialization,
                description    = description,
                businessId     = viewModel.getBusinessId()
            )
            viewModel.addMaster(master)
            viewModel.resetUserSearch()
            dialog.dismiss()
        }

        dialog.show()
    }

    override fun onDestroyView() { super.onDestroyView(); _binding = null }
}
