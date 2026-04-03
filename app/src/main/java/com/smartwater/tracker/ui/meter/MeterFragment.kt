package com.smartwater.tracker.ui.meter

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import com.smartwater.tracker.databinding.FragmentMeterBinding
import com.smartwater.tracker.ui.dashboard.DashboardViewModel
import com.smartwater.tracker.ui.dashboard.UiState

class MeterFragment : Fragment() {

    private var _binding: FragmentMeterBinding? = null
    private val binding get() = _binding!!
    private val viewModel: DashboardViewModel by activityViewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentMeterBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupSpinner()
        setupSubmitButton()
        observeViewModel()
    }

    private fun setupSpinner() {
        val units = arrayOf("Liters (L)", "Cubic Meters (m3)")
        val adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_item, units)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        binding.spinnerUnit.adapter = adapter
    }

    private fun setupSubmitButton() {
        binding.btnSubmitReading.setOnClickListener {
            val readingStr = binding.etMeterReading.text.toString().trim()
            val notes = binding.etNotes.text.toString().trim()
            val unitIndex = binding.spinnerUnit.selectedItemPosition
            val unit = if (unitIndex == 0) "liters" else "m3"

            if (readingStr.isEmpty()) {
                binding.etMeterReading.error = "Please enter meter reading"
                return@setOnClickListener
            }

            val reading = readingStr.toDoubleOrNull()
            if (reading == null || reading < 0) {
                binding.etMeterReading.error = "Invalid reading value"
                return@setOnClickListener
            }

            viewModel.addMeterReading(reading, notes, unit)
        }

        binding.btnClear.setOnClickListener {
            binding.etMeterReading.text?.clear()
            binding.etNotes.text?.clear()
        }
    }

    private fun observeViewModel() {
        viewModel.addReadingState.observe(viewLifecycleOwner) { state ->
            when (state) {
                is UiState.Loading -> {
                    binding.progressBar.visibility = View.VISIBLE
                    binding.btnSubmitReading.isEnabled = false
                }
                is UiState.Success -> {
                    binding.progressBar.visibility = View.GONE
                    binding.btnSubmitReading.isEnabled = true
                    binding.etMeterReading.text?.clear()
                    binding.etNotes.text?.clear()
                    showSuccessCard(state.data.reading, state.data.consumption, state.data.unit)
                    Toast.makeText(context, "Reading saved successfully.", Toast.LENGTH_SHORT).show()
                }
                is UiState.Error -> {
                    binding.progressBar.visibility = View.GONE
                    binding.btnSubmitReading.isEnabled = true
                    Toast.makeText(context, "Error: ${state.message}", Toast.LENGTH_LONG).show()
                }
            }
        }

        viewModel.summary.observe(viewLifecycleOwner) { state ->
            if (state is UiState.Success) {
                binding.tvLastReading.text = "Last reading: ${state.data.lastReading} L | ${state.data.lastReadingDate}"
            }
        }
    }

    private fun showSuccessCard(reading: Double, consumption: Double, unit: String) {
        binding.cardSuccess.visibility = View.VISIBLE
        binding.tvSuccessReading.text = "Meter Reading: $reading $unit"
        binding.tvSuccessConsumption.text = "Usage since last entry: $consumption $unit"

        binding.cardSuccess.postDelayed({
            binding.cardSuccess.visibility = View.GONE
        }, 4000)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
