package com.smartwater.tracker.ui.dashboard

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import com.github.mikephil.charting.animation.Easing
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.BarData
import com.github.mikephil.charting.data.BarDataSet
import com.github.mikephil.charting.data.BarEntry
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter
import com.github.mikephil.charting.formatter.ValueFormatter
import com.smartwater.tracker.R
import com.smartwater.tracker.data.model.DailyUsage
import com.smartwater.tracker.data.model.IoTDevice
import com.smartwater.tracker.data.model.MonthlyUsage
import com.smartwater.tracker.data.model.UsageStatus
import com.smartwater.tracker.data.model.UsageSummary
import com.smartwater.tracker.databinding.FragmentDashboardBinding
import java.text.DecimalFormat

class DashboardFragment : Fragment() {

    private var _binding: FragmentDashboardBinding? = null
    private val binding get() = _binding!!
    private val viewModel: DashboardViewModel by activityViewModels()
    private val fmt = DecimalFormat("#,##0.0")

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentDashboardBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupCharts()
        observeViewModel()
        setupSwipeRefresh()
    }

    private fun setupCharts() {
        setupWeeklyBarChart()
        setupMonthlyBarChart()
    }

    private fun setupWeeklyBarChart() {
        binding.chartWeekly.apply {
            description.isEnabled = false
            legend.isEnabled = false
            setDrawGridBackground(false)
            setNoDataText("Loading weekly data...")
            setNoDataTextColor(Color.GRAY)
            animateY(1000, Easing.EaseInOutQuad)

            xAxis.apply {
                position = XAxis.XAxisPosition.BOTTOM
                setDrawGridLines(false)
                granularity = 1f
                textColor = ContextCompat.getColor(requireContext(), R.color.text_secondary)
                textSize = 11f
            }
            axisLeft.apply {
                setDrawGridLines(true)
                gridColor = Color.parseColor("#E8EDF2")
                textColor = ContextCompat.getColor(requireContext(), R.color.text_secondary)
                textSize = 10f
                axisMinimum = 0f
            }
            axisRight.isEnabled = false
            setExtraBottomOffset(8f)
        }
    }

    private fun setupMonthlyBarChart() {
        binding.chartMonthly.apply {
            description.isEnabled = false
            legend.isEnabled = false
            setDrawGridBackground(false)
            setNoDataText("Loading monthly data...")
            animateY(1200, Easing.EaseInOutQuad)

            xAxis.apply {
                position = XAxis.XAxisPosition.BOTTOM
                setDrawGridLines(false)
                granularity = 1f
                textColor = ContextCompat.getColor(requireContext(), R.color.text_secondary)
                textSize = 10f
                labelRotationAngle = -30f
            }
            axisLeft.apply {
                setDrawGridLines(true)
                gridColor = Color.parseColor("#E8EDF2")
                textColor = ContextCompat.getColor(requireContext(), R.color.text_secondary)
                textSize = 10f
                axisMinimum = 0f
            }
            axisRight.isEnabled = false
        }
    }

    private fun observeViewModel() {
        viewModel.summary.observe(viewLifecycleOwner) { state ->
            when (state) {
                is UiState.Loading -> showSummaryLoading(true)
                is UiState.Success -> {
                    showSummaryLoading(false)
                    updateSummaryCards(state.data)
                }
                is UiState.Error -> {
                    showSummaryLoading(false)
                    Toast.makeText(context, state.message, Toast.LENGTH_SHORT).show()
                }
            }
        }

        viewModel.weeklyData.observe(viewLifecycleOwner) { state ->
            when (state) {
                is UiState.Loading -> Unit
                is UiState.Success -> updateWeeklyChart(state.data)
                is UiState.Error -> Toast.makeText(context, state.message, Toast.LENGTH_SHORT).show()
            }
        }

        viewModel.monthlyData.observe(viewLifecycleOwner) { state ->
            when (state) {
                is UiState.Loading -> Unit
                is UiState.Success -> updateMonthlyChart(state.data)
                is UiState.Error -> Toast.makeText(context, state.message, Toast.LENGTH_SHORT).show()
            }
        }

        viewModel.devices.observe(viewLifecycleOwner) { state ->
            when (state) {
                is UiState.Success -> updateDeviceStatus(state.data)
                else -> Unit
            }
        }
    }

    private fun updateSummaryCards(summary: UsageSummary) {
        binding.apply {
            tvTodayUsage.text = "${fmt.format(summary.todayUsage)} L"
            tvWeekUsage.text = "${fmt.format(summary.weekUsage)} L"
            tvMonthUsage.text = "${fmt.format(summary.monthUsage)} L"
            tvAvgDaily.text = "${fmt.format(summary.avgDailyUsage)} L/day"
            tvLastReading.text = if (summary.lastReading > 0) fmt.format(summary.lastReading) else "-"
            tvLastReadingDate.text = summary.lastReadingDate.ifEmpty { "No readings yet" }

            val (statusText, statusColor) = when (summary.usageStatus) {
                UsageStatus.LOW -> "Low Usage" to R.color.status_low
                UsageStatus.NORMAL -> "Normal" to R.color.status_normal
                UsageStatus.HIGH -> "High Usage" to R.color.status_high
                UsageStatus.CRITICAL -> "Critical" to R.color.status_critical
            }
            tvUsageStatus.text = statusText
            tvUsageStatus.setTextColor(ContextCompat.getColor(requireContext(), statusColor))

            val progress = ((summary.monthUsage / 10000.0) * 100).toInt().coerceIn(0, 100)
            progressMonthly.progress = progress
            tvMonthProgress.text = "$progress% of monthly budget"
        }
    }

    private fun updateWeeklyChart(data: List<DailyUsage>) {
        val entries = data.mapIndexed { index, usage -> BarEntry(index.toFloat(), usage.totalLiters.toFloat()) }
        val labels = data.map { it.dayLabel }

        val dataSet = BarDataSet(entries, "Daily Usage (L)").apply {
            val colors = data.map { usage ->
                when {
                    usage.totalLiters > 3000 -> Color.parseColor("#EF4444")
                    usage.totalLiters > 1500 -> Color.parseColor("#F59E0B")
                    usage.totalLiters > 0 -> Color.parseColor("#06B6D4")
                    else -> Color.parseColor("#CBD5E1")
                }
            }
            setColors(colors)
            valueTextColor = Color.parseColor("#64748B")
            valueTextSize = 9f
            valueFormatter = object : ValueFormatter() {
                override fun getBarLabel(barEntry: BarEntry): String {
                    return if (barEntry.y > 0) "${barEntry.y.toInt()}L" else ""
                }
            }
        }

        binding.chartWeekly.apply {
            this.data = BarData(dataSet).apply { barWidth = 0.6f }
            xAxis.valueFormatter = IndexAxisValueFormatter(labels)
            xAxis.labelCount = labels.size
            invalidate()
            animateY(800)
        }
    }

    private fun updateMonthlyChart(data: List<MonthlyUsage>) {
        val entries = data.mapIndexed { index, usage -> BarEntry(index.toFloat(), usage.totalLiters.toFloat()) }
        val labels = data.map { it.monthLabel.substring(0, minOf(3, it.monthLabel.length)) }

        val gradient = intArrayOf(
            Color.parseColor("#0EA5E9"),
            Color.parseColor("#06B6D4"),
            Color.parseColor("#0891B2"),
            Color.parseColor("#0E7490"),
            Color.parseColor("#155E75"),
            Color.parseColor("#164E63")
        )

        val dataSet = BarDataSet(entries, "Monthly Usage (L)").apply {
            colors = gradient.toMutableList()
            valueTextColor = Color.parseColor("#64748B")
            valueTextSize = 9f
            valueFormatter = object : ValueFormatter() {
                override fun getBarLabel(barEntry: BarEntry): String {
                    return if (barEntry.y > 0) "${(barEntry.y / 1000).toInt()}kL" else ""
                }
            }
        }

        binding.chartMonthly.apply {
            this.data = BarData(dataSet).apply { barWidth = 0.65f }
            xAxis.valueFormatter = IndexAxisValueFormatter(labels)
            xAxis.labelCount = labels.size
            invalidate()
            animateY(1000)
        }
    }

    private fun updateDeviceStatus(devices: List<IoTDevice>) {
        val online = devices.count { it.isOnline }
        binding.tvDeviceStatus.text = if (devices.isEmpty()) {
            "No IoT devices registered"
        } else {
            "$online/${devices.size} devices online"
        }
        binding.indicatorDevice.setBackgroundResource(
            if (online > 0) R.drawable.indicator_online else R.drawable.indicator_offline
        )
    }

    private fun showSummaryLoading(show: Boolean) {
        binding.shimmerLayout.visibility = if (show) View.VISIBLE else View.GONE
        binding.contentLayout.visibility = if (show) View.GONE else View.VISIBLE
    }

    private fun setupSwipeRefresh() {
        binding.swipeRefresh.setOnRefreshListener {
            viewModel.loadDashboard()
            binding.swipeRefresh.isRefreshing = false
        }
        binding.swipeRefresh.setColorSchemeResources(R.color.primary, R.color.accent)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
