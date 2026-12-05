package com.example.bookingapp.business

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.bookingapp.databinding.ActivityServiceListBinding
import com.example.bookingapp.model.Service

class ServiceListActivity : AppCompatActivity() {

    private lateinit var binding: ActivityServiceListBinding
    private val viewModel: BusinessViewModel by viewModels()
    private lateinit var adapter: ServiceAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityServiceListBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.ivBack.setOnClickListener { finish() }

        setupRecycler()
        viewModel.loadMyBusiness()
        observeData()

        binding.fabAddService.setOnClickListener {
            openAddService(null)
        }
    }

    private fun setupRecycler() {
        adapter = ServiceAdapter(
            onEdit   = { service -> openAddService(service) },
            onDelete = { service -> confirmDelete(service) }
        )
        binding.rvServices.layoutManager = LinearLayoutManager(this)
        binding.rvServices.adapter = adapter
    }

    private fun observeData() {
        viewModel.services.observe(this) { list ->
            adapter.submitList(list)
            binding.tvEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
        }
    }

    private fun openAddService(service: Service?) {
        val intent = Intent(this, AddServiceActivity::class.java)
        service?.let {
            intent.putExtra("service_id",       it.id)
            intent.putExtra("service_name",     it.name)
            intent.putExtra("service_desc",     it.description)
            intent.putExtra("service_price",    it.price)
            intent.putExtra("service_dur",      it.durationMinutes)
            intent.putExtra("service_category", it.serviceCategory)
        }
        startActivity(intent)
    }

    private fun confirmDelete(service: Service) {
        AlertDialog.Builder(this)
            .setTitle("Удалить услугу?")
            .setMessage(service.name)
            .setPositiveButton("Удалить") { _, _ -> viewModel.deleteService(service.id) }
            .setNegativeButton("Отмена", null)
            .show()
    }
}
