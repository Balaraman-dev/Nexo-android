package com.example.nexo

import android.bluetooth.BluetoothAdapter
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.nexo.bluetooth.BluetoothService
import com.example.nexo.bluetooth.ConnectionState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.Locale

class MainViewModel(private val bluetoothService: BluetoothService) : ViewModel() {

    val connectionState: StateFlow<ConnectionState> = bluetoothService.connectionState
    val connectedDeviceName: StateFlow<String?> = bluetoothService.connectedDeviceName

    private val _selectedWeight = MutableStateFlow<String?>(null)
    val selectedWeight: StateFlow<String?> = _selectedWeight

    private val _lastSentWeight = MutableStateFlow<String?>(null)
    val lastSentWeight: StateFlow<String?> = _lastSentWeight

    private val _transmissionStatus = MutableStateFlow<String?>(null)
    val transmissionStatus: StateFlow<String?> = _transmissionStatus

    init {
        startListening()
        
        viewModelScope.launch {
            connectionState.collect { state ->
                if (state == ConnectionState.ERROR || state == ConnectionState.DISCONNECTED) {
                    delay(1500)
                    startListening()
                }
            }
        }
    }

    private fun startListening() {
        viewModelScope.launch {
            bluetoothService.startServer()
        }
    }

    fun selectWeight(weight: String) {
        // Format to 3 decimal places as seen in the machine's UI (5.000)
        // This ensures "0" becomes "0.000" and "5" becomes "5.000"
        val formattedWeight = try {
            String.format(Locale.US, "%.3f", weight.toDouble())
        } catch (e: Exception) {
            weight
        }
        
        _selectedWeight.value = weight
        _lastSentWeight.value = weight
        
        viewModelScope.launch {
            bluetoothService.setWeight(formattedWeight)
            _transmissionStatus.value = "Sent Successfully"
        }
    }

    fun disconnect() {
        bluetoothService.disconnect()
    }
}
