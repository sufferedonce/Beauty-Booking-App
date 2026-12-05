package com.example.bookingapp.client

import android.content.Intent
import android.os.Bundle
import android.view.*
import androidx.appcompat.widget.SearchView
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.bookingapp.databinding.FragmentBusinessListBinding
import com.example.bookingapp.model.Business

class BusinessListFragment : Fragment() {

    private var _binding: FragmentBusinessListBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ClientViewModel by viewModels()
    private lateinit var adapter: BusinessAdapter

    private var allBusinesses: List<Business> = emptyList()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentBusinessListBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupRecycler()
        setupSearch()
        viewModel.loadBusinesses()
        observeData()
    }

    private fun setupRecycler() {
        adapter = BusinessAdapter(
            onClick = { business ->
                val intent = Intent(requireContext(), BusinessDetailActivity::class.java).apply {
                    putExtra("business_id",   business.id)
                    putExtra("business_name", business.name)
                }
                startActivity(intent)
            }
        )
        binding.rvBusinesses.layoutManager = LinearLayoutManager(requireContext())
        binding.rvBusinesses.adapter = adapter
    }

    private fun setupSearch() {
        binding.searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?) = false
            override fun onQueryTextChange(newText: String?): Boolean {
                val filtered = allBusinesses.filter {
                    it.name.contains(newText ?: "", ignoreCase = true) ||
                    it.address.contains(newText ?: "", ignoreCase = true)
                }
                adapter.submitList(filtered)
                return true
            }
        })
    }

    private fun observeData() {
        viewModel.businesses.observe(viewLifecycleOwner) { list ->
            allBusinesses = list
            adapter.submitList(list)
            binding.tvEmpty.visibility =
                if (list.isEmpty()) View.VISIBLE else View.GONE
        }
    }

    override fun onDestroyView() { super.onDestroyView(); _binding = null }
}