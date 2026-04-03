package com.smartwater.tracker.ui.dashboard

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartwater.tracker.data.model.*
import com.smartwater.tracker.data.repository.IoTRealtimeListener
import com.smartwater.tracker.data.repository.WaterRepository
import kotlinx.coroutines.launch

sealed class UiState<out T> {
    object Loading : UiState<Nothing>()
    data class Success<T>(val data: T) : UiState<T>()
    data class Error(val message: String) : UiState<Nothing>()
}

class DashboardViewModel : ViewModel() {

    private val repository = WaterRepository()
    private var iotListener: IoTRealtimeListener? = null

    private val _summary = MutableLiveData<UiState<UsageSummary>>()
    val summary: LiveData<UiState<UsageSummary>> = _summary

    private val _weeklyData = MutableLiveData<UiState<List<DailyUsage>>>()
    val weeklyData: LiveData<UiState<List<DailyUsage>>> = _weeklyData

    private val _monthlyData = MutableLiveData<UiState<List<MonthlyUsage>>>()
    val monthlyData: LiveData<UiState<List<MonthlyUsage>>> = _monthlyData

    private val _addReadingState = MutableLiveData<UiState<MeterReading>>()
    val addReadingState: LiveData<UiState<MeterReading>> = _addReadingState

    private val _devices = MutableLiveData<UiState<List<IoTDevice>>>()
    val devices: LiveData<UiState<List<IoTDevice>>> = _devices

    private val _readings = MutableLiveData<UiState<List<MeterReading>>>()
    val readings: LiveData<UiState<List<MeterReading>>> = _readings

    init {
        loadDashboard()
    }

    fun loadDashboard() {
        loadSummary()
        loadWeeklyData()
        loadMonthlyData()
        loadDevices()
        loadReadings()
    }

    private fun loadSummary() {
        _summary.value = UiState.Loading
        viewModelScope.launch {
            repository.getUsageSummary().fold(
                onSuccess = { _summary.value = UiState.Success(it) },
                onFailure = { _summary.value = UiState.Error(it.message ?: "Unknown error") }
            )
        }
    }

    private fun loadWeeklyData() {
        _weeklyData.value = UiState.Loading
        viewModelScope.launch {
            repository.getDailyUsageForWeek().fold(
                onSuccess = { _weeklyData.value = UiState.Success(it) },
                onFailure = { _weeklyData.value = UiState.Error(it.message ?: "Unknown error") }
            )
        }
    }

    private fun loadMonthlyData() {
        _monthlyData.value = UiState.Loading
        viewModelScope.launch {
            repository.getMonthlyUsage().fold(
                onSuccess = { _monthlyData.value = UiState.Success(it) },
                onFailure = { _monthlyData.value = UiState.Error(it.message ?: "Unknown error") }
            )
        }
    }

    private fun loadDevices() {
        viewModelScope.launch {
            repository.getIoTDevices().fold(
                onSuccess = { devices ->
                    _devices.value = UiState.Success(devices)
                    setupRealtimeListener(devices)
                },
                onFailure = { _devices.value = UiState.Error(it.message ?: "Unknown error") }
            )
        }
    }

    private fun loadReadings() {
        _readings.value = UiState.Loading
        viewModelScope.launch {
            repository.getRecentReadings().fold(
                onSuccess = { _readings.value = UiState.Success(it) },
                onFailure = { _readings.value = UiState.Error(it.message ?: "Unknown error") }
            )
        }
    }

    private fun setupRealtimeListener(devices: List<IoTDevice>) {
        if (iotListener == null) {
            iotListener = IoTRealtimeListener(
                onNewReading = { deviceId, reading, _ ->
                    // Auto-add reading to Firestore if flow is significant or periodically
                    // For this simple version, we could auto-save to Firestore
                    viewModelScope.launch {
                        repository.addIoTReading(reading, deviceId).onSuccess {
                            loadDashboard() // Refresh charts
                        }
                    }
                },
                onDeviceStatusChange = { updatedDevice ->
                    updateDeviceInList(updatedDevice)
                }
            )
        }
        
        devices.forEach { device ->
            iotListener?.startListening(device.id)
        }
    }

    private fun updateDeviceInList(updatedDevice: IoTDevice) {
        val currentState = _devices.value
        if (currentState is UiState.Success) {
            val updatedList = currentState.data.map {
                if (it.id == updatedDevice.id) updatedDevice else it
            }
            _devices.postValue(UiState.Success(updatedList))
        }
    }

    fun addMeterReading(reading: Double, notes: String, unit: String) {
        _addReadingState.value = UiState.Loading
        viewModelScope.launch {
            repository.addMeterReading(reading, notes, unit).fold(
                onSuccess = {
                    _addReadingState.value = UiState.Success(it)
                    loadDashboard() // Refresh
                },
                onFailure = {
                    _addReadingState.value = UiState.Error(it.message ?: "Failed to save reading")
                }
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        iotListener?.stopAll()
    }
}
