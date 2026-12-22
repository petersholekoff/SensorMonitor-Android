package com.stalker.sensorviewer.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.stalker.sensorviewer.data.SavedSensor
import com.stalker.sensorviewer.data.SensorApi
import com.stalker.sensorviewer.data.SensorData
import com.stalker.sensorviewer.data.TimeRange
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed class UiState {
    data object Loading : UiState()
    data class Ready(val data: SensorData) : UiState()
    data class Error(val message: String) : UiState()
}

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val store = SensorStore(app)
    private val api = SensorApi()
    private var fetchJob: Job? = null

    private val _sensors = MutableStateFlow(store.getSensors())
    val sensors: StateFlow<List<SavedSensor>> = _sensors

    private val _selected = MutableStateFlow(store.getSelected())
    val selected: StateFlow<String> = _selected

    private val _range = MutableStateFlow(store.getRange())
    val range: StateFlow<TimeRange> = _range

    private val _state = MutableStateFlow<UiState>(UiState.Loading)
    val state: StateFlow<UiState> = _state

    val selectedSensor: SavedSensor
        get() = _sensors.value.firstOrNull { it.number == _selected.value } ?: _sensors.value.first()

    init { refresh() }

    fun refresh() {
        fetchJob?.cancel()
        val node = selectedSensor.nodeId
        val r = _range.value
        _state.value = UiState.Loading
        fetchJob = viewModelScope.launch {
            try {
                val data = withContext(Dispatchers.IO) { api.fetch(node, r) }
                _state.value = UiState.Ready(data)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) return@launch
                _state.value = UiState.Error(e.message ?: "Network error")
            }
        }
    }

    fun selectSensor(number: String) {
        if (number == _selected.value) return
        store.setSelected(number)
        _selected.value = number
        refresh()
    }

    fun addSensor(numberRaw: String, nameRaw: String): String? {
        val number = numberRaw.trim()
        val name = nameRaw.trim()
        if (!number.matches(Regex("\\d+"))) return "Enter only the number (digits)"
        if (name.isEmpty()) return "Enter a sensor name"
        if (_sensors.value.any { it.number == number }) return "This number is already saved"
        val updated = _sensors.value + SavedSensor(number, name)
        store.saveSensors(updated)
        _sensors.value = updated
        store.setSelected(number)
        _selected.value = number
        refresh()
        return null
    }

    fun updateSensor(oldNumber: String, newNumberRaw: String, nameRaw: String): String? {
        val newNumber = newNumberRaw.trim()
        val name = nameRaw.trim()
        if (!newNumber.matches(Regex("\\d+"))) return "Enter only the number (digits)"
        if (name.isEmpty()) return "Enter a sensor name"
        if (newNumber != oldNumber && _sensors.value.any { it.number == newNumber }) {
            return "This number is already saved"
        }
        val updated = _sensors.value.map {
            if (it.number == oldNumber) SavedSensor(newNumber, name) else it
        }
        store.saveSensors(updated)
        _sensors.value = updated
        if (_selected.value == oldNumber && newNumber != oldNumber) {
            store.setSelected(newNumber)
            _selected.value = newNumber
        }
        refresh()
        return null
    }

    fun removeSensor(number: String) {
        val remaining = _sensors.value.filter { it.number != number }
        if (remaining.isEmpty()) return
        store.saveSensors(remaining)
        _sensors.value = remaining
        if (_selected.value == number) {
            val next = remaining.first().number
            store.setSelected(next)
            _selected.value = next
            refresh()
        }
    }

    fun setRange(r: TimeRange) {
        if (r == _range.value) return
        store.setRange(r)
        _range.value = r
        refresh()
    }
}
