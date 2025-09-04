package com.example.shield.bluetooth

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.ActivityCompat
import kotlinx.coroutines.*
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.*

class BluetoothManager(private val context: Context) {
    
    private var bluetoothAdapter: BluetoothAdapter? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        null // Use BluetoothManager for API 31+
    } else {
        @Suppress("DEPRECATION")
        BluetoothAdapter.getDefaultAdapter()
    }
    private var bluetoothSocket: BluetoothSocket? = null
    private var inputStream: InputStream? = null
    private var outputStream: OutputStream? = null
    private var isConnected = false
    private var isListening = false
    
    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    
    // ESP32 service UUID (you may need to change this based on your ESP32 configuration)
    private val ESP32_UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    
    var onConnectionStatusChanged: ((Boolean) -> Unit)? = null
    var onSOSSignalReceived: (() -> Unit)? = null
    
    companion object {
        private const val TAG = "BluetoothManager"
        private const val ESP32_DEVICE_NAME = "ESP32" // Change this to match your ESP32 device name
    }
    
    fun isBluetoothSupported(): Boolean {
        return bluetoothAdapter != null
    }
    
    fun isBluetoothEnabled(): Boolean {
        return bluetoothAdapter?.isEnabled == true
    }
    
    fun hasBluetoothPermissions(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ActivityCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED &&
            ActivityCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED
        } else {
            ActivityCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH) == PackageManager.PERMISSION_GRANTED &&
            ActivityCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_ADMIN) == PackageManager.PERMISSION_GRANTED
        }
    }
    
    fun connectToESP32() {
        if (!hasBluetoothPermissions()) {
            Log.e(TAG, "Bluetooth permissions not granted")
            return
        }
        
        serviceScope.launch {
            try {
                // Find ESP32 device
                val esp32Device = findESP32Device()
                if (esp32Device == null) {
                    Log.e(TAG, "ESP32 device not found")
                    onConnectionStatusChanged?.invoke(false)
                    return@launch
                }
                
                // Connect to ESP32
                bluetoothSocket = esp32Device.createRfcommSocketToServiceRecord(ESP32_UUID)
                bluetoothSocket?.connect()
                
                // Get input and output streams
                inputStream = bluetoothSocket?.inputStream
                outputStream = bluetoothSocket?.outputStream
                
                isConnected = true
                onConnectionStatusChanged?.invoke(true)
                
                // Start listening for SOS signals
                startListeningForSOS()
                
                Log.d(TAG, "Connected to ESP32")
                
            } catch (e: IOException) {
                Log.e(TAG, "Failed to connect to ESP32", e)
                disconnect()
                onConnectionStatusChanged?.invoke(false)
            }
        }
    }
    
    private suspend fun findESP32Device(): BluetoothDevice? {
        return withContext(Dispatchers.IO) {
            try {
                if (ActivityCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                    return@withContext null
                }
                
                val pairedDevices = bluetoothAdapter?.bondedDevices
                pairedDevices?.forEach { device ->
                    if (device.name?.contains(ESP32_DEVICE_NAME, ignoreCase = true) == true) {
                        return@withContext device
                    }
                }
                null
            } catch (e: Exception) {
                Log.e(TAG, "Error finding ESP32 device", e)
                null
            }
        }
    }
    
    private fun startListeningForSOS() {
        if (isListening) return
        
        isListening = true
        serviceScope.launch {
            val buffer = ByteArray(1024)
            
            while (isConnected && isListening) {
                try {
                    val bytes = inputStream?.read(buffer)
                    if (bytes != null && bytes > 0) {
                        val message = String(buffer, 0, bytes)
                        Log.d(TAG, "Received message: $message")
                        
                        // Check if the message contains "SOS"
                        if (message.contains("SOS", ignoreCase = true)) {
                            Log.d(TAG, "SOS signal received from ESP32")
                            onSOSSignalReceived?.invoke()
                        }
                    }
                } catch (e: IOException) {
                    Log.e(TAG, "Error reading from ESP32", e)
                    break
                }
            }
        }
    }
    
    fun disconnect() {
        isConnected = false
        isListening = false
        
        try {
            inputStream?.close()
            outputStream?.close()
            bluetoothSocket?.close()
        } catch (e: IOException) {
            Log.e(TAG, "Error closing Bluetooth connection", e)
        }
        
        inputStream = null
        outputStream = null
        bluetoothSocket = null
        
        onConnectionStatusChanged?.invoke(false)
        Log.d(TAG, "Disconnected from ESP32")
    }
    
    fun getConnectionStatus(): Boolean {
        return isConnected
    }
    
    fun sendMessage(message: String) {
        if (!isConnected) {
            Log.e(TAG, "Not connected to ESP32")
            return
        }
        
        serviceScope.launch {
            try {
                outputStream?.write(message.toByteArray())
                Log.d(TAG, "Message sent to ESP32: $message")
            } catch (e: IOException) {
                Log.e(TAG, "Error sending message to ESP32", e)
                disconnect()
            }
        }
    }
    
    fun cleanup() {
        disconnect()
        serviceScope.cancel()
    }
} 