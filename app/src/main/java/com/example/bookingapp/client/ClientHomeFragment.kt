package com.example.bookingapp.client

import android.content.Intent
import android.os.Bundle
import android.view.*
import androidx.appcompat.widget.SearchView
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.bookingapp.databinding.FragmentClientHomeBinding
import com.example.bookingapp.model.Category

class ClientHomeFragment : Fragment() {

    private var _binding: FragmentClientHomeBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ClientHomeViewModel by viewModels()

    private lateinit var categoryAdapter: CategoryAdapter
    private lateinit var businessAdapter: BusinessAdapter

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentClientHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupCategories()
        setupBusinessList()
        setupSearch()
        setupSort()
        observeData()
        viewModel.loadBusinesses()
    }

    private fun setupCategories() {
        val categories = listOf(
            Category("all",       "Все",        "✨", "#6366F1"),
            Category("hair",      "Волосы",     "✂️", "#EC4899"),
            Category("nails",     "Ногти",      "💅", "#F59E0B"),
            Category("brows",     "Брови",      "👁️", "#8B5CF6"),
            Category("makeup",    "Макияж",     "💋", "#EF4444"),
            Category("care",      "Уход",       "🌿", "#10B981"),
            Category("favorites", "Избранные",  "❤️", "#64748B")
        )

        categoryAdapter = CategoryAdapter { category ->
            viewModel.filterByCategory(category.id)
            categoryAdapter.setSelected(category.id)
        }

        binding.rvCategories.apply {
            layoutManager = LinearLayoutManager(
                requireContext(), LinearLayoutManager.HORIZONTAL, false
            )
            adapter = categoryAdapter
        }
        categoryAdapter.submitList(categories)
    }

    private fun setupBusinessList() {
        businessAdapter = BusinessAdapter(
            onClick = { business ->
                startActivity(
                    Intent(requireContext(), BusinessDetailActivity::class.java).apply {
                        putExtra("business_id",    business.id)
                        putExtra("business_name",  business.name)
                        putExtra("business_owner_id", business.ownerId)
                    }
                )
            },
            onFavoriteClick = { business, add ->
                viewModel.toggleFavorite(business.id, add)
            }
        )

        binding.rvBusinesses.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = businessAdapter
        }
    }

    private fun setupSort() {
        binding.btnSort.setOnClickListener {
            val sheet = SortFilterBottomSheetFragment.newInstance()
            sheet.setCurrentSort(viewModel.sortOrder.value ?: ClientHomeViewModel.SortOrder.DEFAULT)
            sheet.setOnApplyListener { order ->
                viewModel.sortBy(order)
                // Обновляем заголовок секции
                binding.tvSectionTitle.text = when (order) {
                    ClientHomeViewModel.SortOrder.RATING_DESC -> "По рейтингу"
                    ClientHomeViewModel.SortOrder.NAME_ASC    -> "По названию"
                    ClientHomeViewModel.SortOrder.POPULAR     -> "Популярные"
                    ClientHomeViewModel.SortOrder.DEFAULT     -> "Популярные"
                }
            }
            sheet.show(childFragmentManager, "sort_filter")
        }
    }

    private fun setupSearch() {
        binding.searchView.setOnQueryTextListener(
            object : SearchView.OnQueryTextListener {
                override fun onQueryTextSubmit(query: String?) = false
                override fun onQueryTextChange(text: String?): Boolean {
                    viewModel.search(text ?: "")
                    return true
                }
            }
        )
    }

    private fun observeData() {
        viewModel.businesses.observe(viewLifecycleOwner) { list ->
            businessAdapter.submitList(list)
            binding.tvEmpty.visibility =
                if (list.isEmpty()) View.VISIBLE else View.GONE
            binding.rvBusinesses.visibility =
                if (list.isEmpty()) View.GONE else View.VISIBLE
        }

        viewModel.favorites.observe(viewLifecycleOwner) { favIds ->
            businessAdapter.setFavorites(favIds)
        }

        viewModel.isLoading.observe(viewLifecycleOwner) { loading ->
            binding.shimmerLayout.visibility =
                if (loading) View.VISIBLE else View.GONE
            binding.rvBusinesses.visibility =
                if (loading) View.GONE else View.VISIBLE
        }

        viewModel.greeting.observe(viewLifecycleOwner) { name ->
            binding.tvGreeting.text = "Привет, $name 👋"
        }
    }

    override fun onDestroyView() { super.onDestroyView(); _binding = null }
}
