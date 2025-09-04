package com.example.shield.viewmodel

import android.app.Application
import android.content.Context
import android.content.Intent
import android.location.Location
import android.media.MediaPlayer
import android.os.Build
import android.telephony.SmsManager
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.example.shield.R
import com.example.shield.bluetooth.BluetoothManager

import com.example.shield.data.Contact
import com.example.shield.data.ContactRepository
import com.example.shield.data.UserProfileRepository
import com.example.shield.service.SOSService
import com.example.shield.service.SOSSoundManager
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.*
import java.util.concurrent.TimeUnit

class MainViewModel(application: Application) : AndroidViewModel(application) {
    
    private val contactRepository: ContactRepository
    private val bluetoothManager: BluetoothManager
    private val fusedLocationClient: FusedLocationProviderClient
    
    private val _bluetoothStatus = MutableLiveData<BluetoothStatus>()
    val bluetoothStatus: LiveData<BluetoothStatus> = _bluetoothStatus
    
    private val _sosState = MutableLiveData<SOSState>()
    val sosState: LiveData<SOSState> = _sosState
    
    private val _countdown = MutableLiveData<Int?>()
    val countdown: LiveData<Int?> = _countdown
    
    private var mediaPlayer: MediaPlayer? = null
    private var countdownJob: Job? = null
    
    init {
        contactRepository = ContactRepository()
        bluetoothManager = BluetoothManager(application)
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(application)
        
        setupBluetoothCallbacks()
        _sosState.value = SOSState.IDLE
        _bluetoothStatus.value = BluetoothStatus.DISCONNECTED
    }
    
    private fun setupBluetoothCallbacks() {
        bluetoothManager.onConnectionStatusChanged = { isConnected ->
            _bluetoothStatus.postValue(
                if (isConnected) BluetoothStatus.CONNECTED else BluetoothStatus.DISCONNECTED
            )
        }
        
        bluetoothManager.onSOSSignalReceived = {
            Log.d("MainViewModel", "SOS signal received from ESP32")
            triggerSOSFromESP32()
        }
    }
    
    fun connectToESP32() {
        if (!bluetoothManager.hasBluetoothPermissions()) {
            _bluetoothStatus.value = BluetoothStatus.PERMISSION_DENIED
            return
        }
        
        if (!bluetoothManager.isBluetoothEnabled()) {
            _bluetoothStatus.value = BluetoothStatus.BLUETOOTH_DISABLED
            return
        }
        
        _bluetoothStatus.value = BluetoothStatus.CONNECTING
        bluetoothManager.connectToESP32()
    }
    
    fun disconnectFromESP32() {
        bluetoothManager.disconnect()
    }
    
    fun triggerSOS() {
        if (_sosState.value == SOSState.IDLE) {
            startSOSCountdown()
        }
    }
    
    fun cancelSOS() {
        try {
            // Cancel countdown if running
            countdownJob?.cancel()
            countdownJob = null
            
            // Update state
            _sosState.value = SOSState.IDLE
            _countdown.value = null
            
            // Stop all sounds globally
            com.example.shield.service.GlobalSoundManager.stopAllSounds()
            
            // Stop alarm sound locally as backup
            stopAlarmSound()
            
            // Stop the SOS service
            SOSService.stopService(getApplication())
            
            Log.d("MainViewModel", "SOS cancelled successfully")
        } catch (e: Exception) {
            Log.e("MainViewModel", "Error cancelling SOS", e)
        }
    }
    
    private fun triggerSOSFromESP32() {
        // Trigger SOS immediately when signal comes from ESP32
        executeSOS()
    }
    
    private fun startSOSCountdown() {
        _sosState.value = SOSState.COUNTDOWN
        var countdownValue = 3 // Changed from 5 to 3 seconds
        
        countdownJob = viewModelScope.launch {
            while (countdownValue > 0) {
                _countdown.postValue(countdownValue)
                delay(1000)
                countdownValue--
            }
            
            if (_sosState.value == SOSState.COUNTDOWN) {
                executeSOS()
            }
        }
    }
    
    private fun executeSOS() {
        _sosState.value = SOSState.TRIGGERED
        _countdown.value = null
        
        viewModelScope.launch {
            try {
                // Get location
                val location = getCurrentLocation()
                
                // Get contacts
                val contacts = contactRepository.getAllContacts().getOrNull() ?: emptyList()
                
                // Send SMS to all contacts
                sendEmergencySMS(contacts, location)
                
                // Make call to primary contact
                val primaryContact = contactRepository.getPrimaryContact()
                primaryContact?.let { contact ->
                    makeEmergencyCall(contact.phoneNumber)
                }
                
                // Start SOS service (it will handle the sound)
                SOSService.startService(getApplication())
                
            } catch (e: Exception) {
                Log.e("MainViewModel", "Error executing SOS", e)
            }
        }
    }
    
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private suspend fun getCurrentLocation(): Location? {
        return withContext(Dispatchers.IO) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    if (getApplication<Application>().checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                        suspendCancellableCoroutine { continuation ->
                            val task = fusedLocationClient.lastLocation
                            task.addOnSuccessListener { location ->
                                continuation.resume(location) {}
                            }.addOnFailureListener { exception ->
                                continuation.resume(null) {}
                            }
                        }
                    } else {
                        null
                    }
                } else {
                    @Suppress("DEPRECATION")
                    suspendCancellableCoroutine { continuation ->
                        val task = fusedLocationClient.lastLocation
                        task.addOnSuccessListener { location ->
                            continuation.resume(location) {}
                        }.addOnFailureListener { exception ->
                            continuation.resume(null) {}
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e("MainViewModel", "Error getting location", e)
                null
            }
        }
    }
    
    private suspend fun sendEmergencySMS(contacts: List<Contact>, location: Location?) {
        if (contacts.isEmpty()) {
            Log.w("MainViewModel", "No contacts to send SMS to")
            return
        }
        val customMessage = getCustomMessage()
        val locationText = if (location != null) {
            "Location: https://maps.google.com/?q=${location.latitude},${location.longitude}"
        } else {
            "Location: Unavailable"
        }
        
        val fullMessage = "🚨 SOS ALERT! $customMessage\n\n$locationText\n\nSent from Shield SOS App"
        
        contacts.forEach { contact ->
            try {
                val smsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    getApplication<Application>().getSystemService(SmsManager::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    SmsManager.getDefault()
                }
                
                smsManager.sendTextMessage(
                    contact.phoneNumber,
                    null,
                    fullMessage,
                    null,
                    null
                )
                
                Log.d("MainViewModel", "SMS sent to ${contact.name}")
            } catch (e: Exception) {
                Log.e("MainViewModel", "Error sending SMS to ${contact.name}", e)
            }
        }
    }
    
    private suspend fun makeEmergencyCall(phoneNumber: String) {
        try {
            val intent = Intent(Intent.ACTION_CALL)
            intent.data = android.net.Uri.parse("tel:$phoneNumber")
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            getApplication<Application>().startActivity(intent)
            
            Log.d("MainViewModel", "Emergency call made to $phoneNumber")
        } catch (e: Exception) {
            Log.e("MainViewModel", "Error making emergency call", e)
        }
    }
    
    private fun playAlarmSound() {
        viewModelScope.launch {
            try {
                // Stop any existing sound
                stopAlarmSound()
                
                // Get the selected SOS sound from local preferences
                val sharedPrefs = getApplication<Application>().getSharedPreferences("sos_prefs", Context.MODE_PRIVATE)
                val selectedSoundId = sharedPrefs.getString("selected_sos_sound", "")
                
                if (!selectedSoundId.isNullOrEmpty()) {
                    // Use SOSSoundManager to play the selected sound
                    val soundManager = com.example.shield.service.SOSSoundManager(getApplication())
                    soundManager.ensureAlarmAudioMode()
                    
                    val playResult = soundManager.playSOSSound(selectedSoundId)
                    if (playResult) {
                        Log.d("MainViewModel", "Started playing selected SOS sound")
                    } else {
                        Log.e("MainViewModel", "Failed to play selected SOS sound, using fallback")
                        playFallbackSound()
                    }
                } else {
                    Log.w("MainViewModel", "No SOS sound selected, using fallback")
                    playFallbackSound()
                }
            } catch (e: Exception) {
                Log.e("MainViewModel", "Error playing alarm sound", e)
                playFallbackSound()
            }
        }
    }
    
    private fun playFallbackSound() {
        try {
            mediaPlayer?.release()
            mediaPlayer = MediaPlayer.create(getApplication(), android.provider.Settings.System.DEFAULT_RINGTONE_URI)
            mediaPlayer?.isLooping = true
            mediaPlayer?.start()
        } catch (e: Exception) {
            Log.e("MainViewModel", "Error playing fallback sound", e)
        }
    }
    
    private fun stopAlarmSound() {
        try {
            mediaPlayer?.let { player ->
                if (player.isPlaying) {
                    player.stop()
                }
                player.release()
            }
            mediaPlayer = null
            Log.d("MainViewModel", "Alarm sound stopped and MediaPlayer released")
        } catch (e: Exception) {
            Log.e("MainViewModel", "Error stopping alarm sound", e)
        }
    }
    
    private fun getCustomMessage(): String {
        val sharedPrefs = getApplication<Application>().getSharedPreferences("sos_prefs", Context.MODE_PRIVATE)
        return sharedPrefs.getString("custom_message", "Emergency! I need help immediately!") ?: "Emergency! I need help immediately!"
    }
    
    fun restoreSOSTriggeredState() {
        // Restore SOS state when app is resumed and service is running
        _sosState.value = SOSState.TRIGGERED
        Log.d("MainViewModel", "SOS state restored to TRIGGERED")
    }
    
    fun getBluetoothManager(): BluetoothManager {
        return bluetoothManager
    }
    
    override fun onCleared() {
        super.onCleared()
        countdownJob?.cancel()
        stopAlarmSound()
        bluetoothManager.cleanup()
    }
    
    enum class BluetoothStatus {
        CONNECTED,
        DISCONNECTED,
        CONNECTING,
        PERMISSION_DENIED,
        BLUETOOTH_DISABLED
    }
    
    enum class SOSState {
        IDLE,
        COUNTDOWN,
        TRIGGERED
    }
} 