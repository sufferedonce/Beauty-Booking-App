package com.example.bookingapp.admin

import android.graphics.Color
import android.os.Bundle
import android.view.*
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import com.example.bookingapp.databinding.FragmentAdminDashboardBinding
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.BarData
import com.github.mikephil.charting.data.BarDataSet
import com.github.mikephil.charting.data.BarEntry
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter

class AdminDashboardFragment : Fragment() {

    private var _binding: FragmentAdminDashboardBinding? = null
    private val binding get() = _binding!!
    private val viewModel: AdminViewModel by viewModels()

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        _binding = FragmentAdminDashboardBinding.inflate(i, c, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupChart()
        observeData()
        viewModel.load()
    }

    override fun onResume() {
        super.onResume()
        viewModel.load()
    }

    private fun setupChart() {
        binding.barChart.apply {
            description.isEnabled = false
            legend.isEnabled      = false
            setDrawGridBackground(false)
            setDrawBorders(false)
            setTouchEnabled(false)
            setBackgroundColor(Color.TRANSPARENT)
            setNoDataText("Нет данных")
            setNoDataTextColor(Color.parseColor("#475569"))

            xAxis.apply {
                position         = XAxis.XAxisPosition.BOTTOM
                setDrawGridLines(false)
                textColor        = Color.parseColor("#94A3B8")
                textSize         = 10f
                granularity      = 1f
                setDrawAxisLine(false)
            }
            axisLeft.apply {
                setDrawGridLines(true)
                gridColor        = Color.parseColor("#1F1F30")
                textColor        = Color.parseColor("#94A3B8")
                textSize         = 9f
                setDrawAxisLine(false)
                axisMinimum      = 0f
            }
            axisRight.isEnabled = false
        }
    }

    private fun observeData() {
        viewModel.business.observe(viewLifecycleOwner) { biz ->
            binding.tvBusinessName.text = biz?.name ?: "Бизнес не настроен"
        }
        viewModel.todayCount.observe(viewLifecycleOwner) { count ->
            binding.tvTodayCount.text = count.toString()
        }
        viewModel.pendingCount.observe(viewLifecycleOwner) { count ->
            binding.tvPendingCount.text = count.toString()
        }
        viewModel.weekRevenue.observe(viewLifecycleOwner) { amount ->
            binding.tvWeekRevenue.text = formatAmount(amount)
        }
        viewModel.monthRevenue.observe(viewLifecycleOwner) { amount ->
            binding.tvMonthRevenue.text = formatAmount(amount)
        }
        viewModel.completedCount.observe(viewLifecycleOwner) { count ->
            binding.tvCompletedCount.text = count.toString()
        }
        viewModel.topService.observe(viewLifecycleOwner) { name ->
            binding.tvTopService.text = name
        }
        viewModel.rating.observe(viewLifecycleOwner) { r ->
            binding.tvRating.text = if (r == "—") "Нет оценок" else "$r / 5.0"
        }
        viewModel.masters.observe(viewLifecycleOwner) { list ->
            binding.tvMastersCount.text = list.size.toString()
        }
        viewModel.uiState.observe(viewLifecycleOwner) { state ->
            binding.progressBar.visibility =
                if (state is AdminViewModel.UiState.Loading) View.VISIBLE else View.GONE
        }

        viewModel.dailyRevenue.observe(viewLifecycleOwner) { days ->
            if (days.isEmpty()) return@observe
            renderChart(days)
        }
    }

    private fun renderChart(days: List<Pair<String, Double>>) {
        val entries = days.mapIndexed { i, (_, revenue) ->
            BarEntry(i.toFloat(), revenue.toFloat())
        }
        val labels = days.map { it.first }

        val dataSet = BarDataSet(entries, "Выручка").apply {
            color               = Color.parseColor("#6366F1")
            highLightColor      = Color.parseColor("#818CF8")
            setDrawValues(true)
            valueTextColor      = Color.parseColor("#94A3B8")
            valueTextSize       = 8f
            valueFormatter      = object : com.github.mikephil.charting.formatter.ValueFormatter() {
                override fun getFormattedValue(value: Float): String =
                    if (value == 0f) "" else formatAmount(value.toDouble())
            }
        }

        binding.barChart.apply {
            data = BarData(dataSet).apply { barWidth = 0.6f }
            xAxis.valueFormatter    = IndexAxisValueFormatter(labels)
            xAxis.labelCount        = labels.size
            axisLeft.axisMaximum    = (days.maxOfOrNull { it.second }?.toFloat() ?: 100f) * 1.2f
            animateY(600)
            invalidate()
        }
    }

    private fun formatAmount(amount: Double): String {
        return if (amount >= 1_000_000) {
            String.format("%.1fM", amount / 1_000_000)
        } else if (amount >= 1_000) {
            String.format("%.0fK", amount / 1_000)
        } else {
            amount.toInt().toString()
        }
    }

    override fun onDestroyView() { super.onDestroyView(); _binding = null }
}
