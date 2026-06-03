package com.example.nexo.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import android.util.Log
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.IOException
import java.io.OutputStream
import java.nio.charset.Charset
import java.util.UUID

enum class ConnectionState {
    DISCONNECTED, CONNECTING, CONNECTED, ERROR
}

class BluetoothService(private val bluetoothAdapter: BluetoothAdapter?) {

    private val _connectionState = MutableStateFlow(ConnectionState.DISCONNECTED)
    val connectionState: StateFlow<ConnectionState> = _connectionState

    private val _connectedDeviceName = MutableStateFlow<String?>(null)
    val connectedDeviceName: StateFlow<String?> = _connectedDeviceName

    private var socket: BluetoothSocket? = null
    private var outputStream: OutputStream? = null
    private var serverSocket: BluetoothServerSocket? = null
    
    private var continuousJob: Job? = null
    private var currentWeight: String? = null

    private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    private val NAME = "NexoScannerApp"

    @SuppressLint("MissingPermission")
    suspend fun startServer() {
        _connectionState.value = ConnectionState.CONNECTING
        withContext(Dispatchers.IO) {
            try {
                serverSocket?.close()
                serverSocket = bluetoothAdapter?.listenUsingRfcommWithServiceRecord(NAME, SPP_UUID)
                Log.d("BluetoothService", "Server listening...")
                
                val acceptedSocket = serverSocket?.accept()
                serverSocket?.close() 
                
                socket = acceptedSocket
                outputStream = socket?.outputStream
                _connectedDeviceName.value = socket?.remoteDevice?.name ?: socket?.remoteDevice?.address
                _connectionState.value = ConnectionState.CONNECTED
                
                startContinuousStream()
            } catch (e: IOException) {
                Log.e("BluetoothService", "Server error", e)
                _connectionState.value = ConnectionState.ERROR
                close()
            }
        }
    }

    private fun startContinuousStream() {
        continuousJob?.cancel()
        continuousJob = CoroutineScope(Dispatchers.IO).launch {
            while (isActive && _connectionState.value == ConnectionState.CONNECTED) {
                currentWeight?.let { weight ->
                    val stx = "\u0002"
                    val etx = "\u0003"
                    
                    val protocols = listOf(
                        "WT:$weight\r\n",           
                        "$weight\r\n",              
                        "${stx}WT:$weight$etx",     
                        "$stx$weight$etx",          
                        "ST,GS,  $weight kg\r\n",   
                        "W$weight\r\n",             
                        "+$weight\r\n"              
                    )
                    
                    for (p in protocols) {
                        sendRaw(p)
                        delay(30)
                    }
                }
                delay(400)
            }
        }
    }

    fun setWeight(weight: String) {
        currentWeight = weight
    }

    fun sendData(data: String): Boolean {
        // Compatibility method
        setWeight(data.replace("WT:", ""))
        return true
    }

    private fun sendRaw(data: String): Boolean {
        return try {
            outputStream?.write(data.toByteArray(Charset.forName("US-ASCII")))
            outputStream?.flush()
            true
        } catch (e: IOException) {
            Log.e("BluetoothService", "Send raw failed", e)
            _connectionState.value = ConnectionState.ERROR
            false
        }
    }

    fun disconnect() {
        close()
        _connectionState.value = ConnectionState.DISCONNECTED
        _connectedDeviceName.value = null
    }

    private fun close() {
        continuousJob?.cancel()
        try {
            outputStream?.close()
            socket?.close()
            serverSocket?.close()
        } catch (e: IOException) {
            Log.e("BluetoothService", "Close error", e)
        }
        outputStream = null
        socket = null
        serverSocket = null
    }
}
