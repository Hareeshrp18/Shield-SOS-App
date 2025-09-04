package com.example.shield.service

import android.app.*
import android.content.Context
import android.content.Intent
import android.location.Location
import android.os.Build
import android.os.IBinder
import android.telephony.SmsManager
import android.telephony.TelephonyManager
import androidx.core.app.NotificationCompat
import com.example.shield.MainActivity
import com.example.shield.R
import com.example.shield.data.Contact
import com.example.shield.data.ContactRepository
import com.example.shield.data.UserProfileRepository
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.*
import java.util.concurrent.TimeUnit

class SOSService : Service() {
    
    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var contactRepository: ContactRepository
    private lateinit var userProfileRepository: UserProfileRepository
    private lateinit var sosSoundManager: SOSSoundManager
    private lateinit var videoRecordingManager: VideoRecordingManager
    private var isSOSTriggered = false
    private var recordedVideoPath: String? = null
    
    companion object {
        private const val CHANNEL_ID = "sos_channel"
        private const val NOTIFICATION_ID = 1001
        private const val PASSWORD_NOTIFICATION_ID = 1002
        
        const val ACTION_TRIGGER_SOS = "TRIGGER_SOS"
        const val ACTION_CANCEL_SOS = "CANCEL_SOS"
        
        fun startService(context: Context) {
            val intent = Intent(context, SOSService::class.java).apply {
                action = ACTION_TRIGGER_SOS
            }
            
            // Use startForegroundService for Android O and above
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
            
            android.util.Log.d("SOSService", "Service start requested")
        }
        
        fun stopService(context: Context) {
            val intent = Intent(context, SOSService::class.java)
            context.stopService(intent)
            android.util.Log.d("SOSService", "Service stop requested")
        }
        
        fun isServiceRunning(context: Context): Boolean {
            val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val runningServices = manager.getRunningServices(Integer.MAX_VALUE)
            val isRunning = runningServices.any { it.service.className == SOSService::class.java.name }
            android.util.Log.d("SOSService", "Service running check: $isRunning")
            return isRunning
        }
        
        fun restartServiceIfNeeded(context: Context) {
            if (!isServiceRunning(context)) {
                android.util.Log.w("SOSService", "Service not running, restarting...")
                startService(context)
            }
        }
    }
    
    override fun onCreate() {
        super.onCreate()
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        contactRepository = ContactRepository()
        userProfileRepository = UserProfileRepository()
        sosSoundManager = SOSSoundManager(this)
        videoRecordingManager = VideoRecordingManager(this)
        createNotificationChannel()
    }
    
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        android.util.Log.d("SOSService", "onStartCommand called with action: ${intent?.action}")
        
        when (intent?.action) {
            ACTION_TRIGGER_SOS -> {
                if (!isSOSTriggered) {
                    android.util.Log.d("SOSService", "Triggering SOS")
                    triggerSOS()
                } else {
                    android.util.Log.d("SOSService", "SOS already triggered, ignoring")
                }
            }
            ACTION_CANCEL_SOS -> {
                // Check if password verification is required
                val password = intent.getStringExtra("password")
                if (password != null && verifyPassword(password)) {
                    android.util.Log.d("SOSService", "Password verified, cancelling SOS")
                    cancelSOS()
                } else {
                    // Password incorrect or missing - keep SOS playing
                    android.util.Log.w("SOSService", "Password verification failed, keeping SOS active")
                    showPasswordRequiredNotification()
                }
            }
            else -> {
                android.util.Log.w("SOSService", "Unknown action: ${intent?.action}")
            }
        }
        
        // Return START_STICKY to ensure service restarts if killed
        // This ensures SOS continues even if the system kills the service
        return START_STICKY
    }
    
    override fun onBind(intent: Intent?): IBinder? = null
    
    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "SOS Emergency Service",
                NotificationManager.IMPORTANCE_HIGH // High importance for SOS
            ).apply {
                description = "Emergency SOS service for critical alerts"
                setShowBadge(true)
                enableLights(true)
                lightColor = android.graphics.Color.RED
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 1000, 500, 1000) // SOS pattern
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setAllowBubbles(true)
            }
            val notificationManager = getSystemService(NotificationManager::class.java)
            notificationManager.createNotificationChannel(channel)
            android.util.Log.d("SOSService", "Notification channel created")
        }
    }
    
    private fun startForegroundService() {
        // Create notification channel for Android O and above
        createNotificationChannel()
        
        val notificationIntent = Intent(this, MainActivity::class.java).apply {
            action = "STOP_SOS_FROM_NOTIFICATION"
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this, 0, notificationIntent,
            PendingIntent.FLAG_IMMUTABLE
        )
        
        // Create a high-priority, ongoing notification that cannot be dismissed
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("🚨 SOS ALARM ACTIVE")
            .setContentText("Emergency alarm is playing - Tap to stop")
            .setSmallIcon(R.drawable.ic_settings)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_MAX) // Maximum priority
            .setCategory(NotificationCompat.CATEGORY_ALARM) // Mark as alarm
            .setOngoing(true) // Cannot be swiped away
            .setAutoCancel(false) // Don't auto-cancel
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC) // Show on lock screen
            .setFullScreenIntent(pendingIntent, true) // Show as heads-up notification
            .build()
        
        // Start foreground service with the notification
        startForeground(NOTIFICATION_ID, notification)
        
        android.util.Log.d("SOSService", "Foreground service started with notification")
    }
    
    private fun triggerSOS() {
        isSOSTriggered = true
        startForegroundService()
        
        serviceScope.launch {
            try {
                // Start video recording immediately
                recordedVideoPath = videoRecordingManager.startRecording()
                if (recordedVideoPath != null) {
                    android.util.Log.d("SOSService", "Video recording started: $recordedVideoPath")
                } else {
                    android.util.Log.w("SOSService", "Failed to start video recording")
                }
                
                // Get location
                val location = getCurrentLocation()
                
                // Get contacts
                val contactsResult = contactRepository.getAllContacts()
                val contacts = if (contactsResult.isSuccess) {
                    contactsResult.getOrNull() ?: emptyList()
                } else {
                    emptyList()
                }
                
                if (contacts.isNotEmpty()) {
                    // Send SMS to all contacts
                    sendEmergencySMS(contacts, location)
                    
                    // Make call to primary contact
                    val primaryContact = contactRepository.getPrimaryContact()
                    primaryContact?.let { contact ->
                        makeEmergencyCall(contact.phoneNumber)
                    }
                } else {
                    // Show notification that no contacts are available
                    showNoContactsNotification()
                }
                
                // Play alarm sound using Firebase-based sound manager
                playAlarmSound()
                
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
    
    @OptIn(ExperimentalCoroutinesApi::class)
    private suspend fun getCurrentLocation(): Location? {
        return withContext(Dispatchers.IO) {
            try {
                if (checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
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
            } catch (e: Exception) {
                null
            }
        }
    }
    
    private suspend fun sendEmergencySMS(contacts: List<Contact>, location: Location?) {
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
                    this.getSystemService(SmsManager::class.java)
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
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
    
    private suspend fun makeEmergencyCall(phoneNumber: String) {
        try {
            val intent = Intent(Intent.ACTION_CALL)
            intent.data = android.net.Uri.parse("tel:$phoneNumber")
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
    
    private suspend fun playAlarmSound() {
        try {
            // Get the selected SOS sound from local preferences
            val sharedPrefs = getSharedPreferences("sos_prefs", Context.MODE_PRIVATE)
            val selectedSoundId = sharedPrefs.getString("selected_sos_sound", "")
            
            if (!selectedSoundId.isNullOrEmpty()) {
                // Use GlobalSoundManager to ensure only one sound plays
                val playResult = GlobalSoundManager.startSOSSound(this, selectedSoundId)
                if (playResult) {
                    android.util.Log.d("SOSService", "Started playing selected SOS sound")
                    updateNotification("🚨 SOS ALARM PLAYING", "Emergency alarm is playing - Tap STOP to end")
                } else {
                    android.util.Log.e("SOSService", "Failed to play selected SOS sound")
                    showFallbackNotification()
                }
            } else {
                android.util.Log.w("SOSService", "No SOS sound selected, showing fallback notification")
                showFallbackNotification()
            }
            
        } catch (e: Exception) {
            android.util.Log.e("SOSService", "Error playing alarm sound", e)
            showFallbackNotification()
        }
    }
    
    private fun showFallbackNotification() {
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("🚨 SOS ALARM ACTIVE")
            .setContentText("Emergency alert active - No sound configured")
            .setSmallIcon(R.drawable.ic_settings)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setOngoing(true)
            .build()
        
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(NOTIFICATION_ID, notification)
    }
    
    private suspend fun getCustomMessage(): String {
        return try {
            val preferencesResult = userProfileRepository.getSOSPreferences()
            if (preferencesResult.isSuccess) {
                val (_, customMessage) = preferencesResult.getOrNull() ?: Pair("", "")
                customMessage
            } else {
                "Emergency! I need help immediately!"
            }
        } catch (e: Exception) {
            "Emergency! I need help immediately!"
        }
    }
    
    private fun showNoContactsNotification() {
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.no_contacts_sos_title))
            .setContentText(getString(R.string.no_contacts_sos_message))
            .setSmallIcon(R.drawable.ic_settings)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        
        val notificationManager = getSystemService(NotificationManager::class.java)
        notificationManager.notify(NOTIFICATION_ID + 1, notification)
    }
    
    private fun updateNotification(title: String, content: String) {
        val notificationIntent = Intent(this, MainActivity::class.java).apply {
            action = "STOP_SOS_FROM_NOTIFICATION"
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this, 0, notificationIntent,
            PendingIntent.FLAG_IMMUTABLE
        )
        
        // Create Stop button action
        val stopIntent = Intent(this, SOSService::class.java).apply {
            action = ACTION_CANCEL_SOS
        }
        val stopPendingIntent = PendingIntent.getService(
            this, 0, stopIntent,
            PendingIntent.FLAG_IMMUTABLE
        )
        
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(content)
            .setSmallIcon(R.drawable.ic_settings)
            .setContentIntent(pendingIntent)
            .addAction(R.drawable.ic_stop, "STOP ALARM", stopPendingIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setOngoing(true)
            .build()
        
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(NOTIFICATION_ID, notification)
    }
    
    private fun verifyPassword(password: String): Boolean {
        // For now, using a simple hardcoded password "1234"
        // In a production app, this should be stored securely
        return password == "1234"
    }
    
    private fun showPasswordRequiredNotification() {
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Password Required")
            .setContentText("Enter password to stop SOS alarm")
            .setSmallIcon(R.drawable.ic_settings)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(PASSWORD_NOTIFICATION_ID, notification)
    }
    
    private fun cancelSOS() {
        isSOSTriggered = false
        
        // Stop video recording
        videoRecordingManager.stopRecording()
        val finalVideoPath = videoRecordingManager.getRecordedVideoPath()
        if (finalVideoPath != null) {
            android.util.Log.d("SOSService", "Video recording saved: $finalVideoPath")
            // Store video path for later use (e.g., sharing with contacts)
            recordedVideoPath = finalVideoPath
        }
        
        // Stop all sounds globally
        GlobalSoundManager.stopAllSounds()
        
        // Also stop the local sound manager as backup
        sosSoundManager.stopSound()
        
        // Stop the foreground service
        stopForeground(true)
        
        // Stop the service
        stopSelf()
    }
    
    override fun onDestroy() {
        android.util.Log.d("SOSService", "Service being destroyed")
        
        try {
            // Stop video recording if still active
            if (videoRecordingManager.isCurrentlyRecording()) {
                videoRecordingManager.stopRecording()
                val finalVideoPath = videoRecordingManager.getRecordedVideoPath()
                if (finalVideoPath != null) {
                    android.util.Log.d("SOSService", "Video recording saved on service destroy: $finalVideoPath")
                    recordedVideoPath = finalVideoPath
                }
            }
            
            // Stop all sounds globally
            GlobalSoundManager.stopAllSounds()
            
            // Stop any playing sounds locally as backup
            sosSoundManager.stopSound()
            
            // Clean up resources
            sosSoundManager.release()
            
            // Cancel any ongoing notifications
            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.cancelAll()
            
            android.util.Log.d("SOSService", "Service cleanup completed")
        } catch (e: Exception) {
            android.util.Log.e("SOSService", "Error during service cleanup", e)
        }
        
        super.onDestroy()
        
        // Cancel any ongoing coroutines
        serviceScope.cancel()
    }
} 