package com.example.shield.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.util.Log
import com.example.shield.data.SOSSound
import com.example.shield.data.SOSSoundRepository
import kotlinx.coroutines.*
import java.io.File

class SOSSoundManager(private val context: Context) {
    private var mediaPlayer: MediaPlayer? = null
    private var currentSound: SOSSound? = null
    private var isPlaying = false
    private var soundRepository = SOSSoundRepository(context)
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    
    companion object {
        private const val TAG = "SOSSoundManager"
    }
    
    suspend fun playSOSSound(soundId: String): Boolean {
        return try {
            // Stop any currently playing sound
            stopSound()
            
            // Get sound from Firebase
            val soundResult = soundRepository.getSOSSound(soundId)
            if (soundResult.isFailure) {
                Log.e(TAG, "Failed to get sound: ${soundResult.exceptionOrNull()}")
                return false
            }
            
            val sound = soundResult.getOrNull() ?: return false
            currentSound = sound
            
            // Create and configure MediaPlayer
            mediaPlayer = MediaPlayer()
            
            if (sound.isCustom) {
                // Handle custom sounds stored locally
                val localFileResult = soundRepository.getLocalSoundFile(sound)
                if (localFileResult.isFailure) {
                    Log.e(TAG, "Failed to get local sound file: ${localFileResult.exceptionOrNull()}")
                    return false
                }
                
                val localFile = localFileResult.getOrNull() ?: return false
                mediaPlayer?.setDataSource(localFile.absolutePath)
            } else {
                // Handle default system sounds
                val soundUri = when (sound.id) {
                    "default_alarm_1" -> android.provider.Settings.System.DEFAULT_ALARM_ALERT_URI
                    "default_ringtone" -> android.provider.Settings.System.DEFAULT_RINGTONE_URI
                    "default_notification" -> android.provider.Settings.System.DEFAULT_NOTIFICATION_URI
                    else -> android.provider.Settings.System.DEFAULT_ALARM_ALERT_URI
                }
                mediaPlayer?.setDataSource(context, soundUri)
            }
            
            mediaPlayer?.apply {
                prepare()
                
                // Set audio attributes for alarm usage
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                }
                
                // Set volume to maximum
                setVolume(1.0f, 1.0f)
                
                // Enable looping
                isLooping = true
                
                // Set completion listener to restart if needed
                setOnCompletionListener {
                    if (isPlaying) {
                        Log.d(TAG, "Sound completed, restarting...")
                        start()
                    }
                }
                
                // Set error listener
                setOnErrorListener { mp, what, extra ->
                    Log.e(TAG, "MediaPlayer error: what=$what, extra=$extra")
                    // Try to restart
                    if (isPlaying) {
                        try {
                            mp.prepare()
                            mp.start()
                        } catch (e: Exception) {
                            Log.e(TAG, "Failed to restart after error", e)
                        }
                    }
                    true
                }
            }
            
            // Start playing
            mediaPlayer?.start()
            isPlaying = true
            
            Log.d(TAG, "Started playing SOS sound: ${sound.displayName}")
            true
            
        } catch (e: Exception) {
            Log.e(TAG, "Error playing SOS sound", e)
            false
        }
    }
    
    fun stopSound() {
        try {
            isPlaying = false
            
            mediaPlayer?.let { player ->
                try {
                    if (player.isPlaying) {
                        player.stop()
                    }
                    player.reset()
                    player.release()
                } catch (e: Exception) {
                    Log.e(TAG, "Error stopping MediaPlayer", e)
                }
            }
            mediaPlayer = null
            currentSound = null
            
            Log.d(TAG, "Stopped SOS sound")
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping sound", e)
        }
    }
    
    // Method specifically for stopping preview sounds
    fun stopPreview() {
        try {
            mediaPlayer?.let { player ->
                if (player.isPlaying) {
                    player.stop()
                }
                player.release()
            }
            mediaPlayer = null
            Log.d(TAG, "Stopped sound preview")
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping sound preview", e)
        }
    }
    
    fun isSoundPlaying(): Boolean {
        return isPlaying && mediaPlayer?.isPlaying == true
    }
    
    fun getCurrentSound(): SOSSound? {
        return currentSound
    }
    
    fun setVolume(volume: Float) {
        mediaPlayer?.setVolume(volume, volume)
    }
    
    fun getDuration(): Int {
        return mediaPlayer?.duration ?: 0
    }
    
    fun getCurrentPosition(): Int {
        return mediaPlayer?.currentPosition ?: 0
    }
    
    fun seekTo(position: Int) {
        mediaPlayer?.seekTo(position)
    }
    
    fun release() {
        stopSound()
        scope.cancel()
    }
    
    // Ensure sound plays even when device is in silent mode
    fun ensureAlarmAudioMode() {
        try {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            
            // Request audio focus for alarm
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val focusRequest = android.media.AudioFocusRequest.Builder(
                    android.media.AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
                ).setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                ).build()
                
                audioManager.requestAudioFocus(focusRequest)
            } else {
                @Suppress("DEPRECATION")
                audioManager.requestAudioFocus(
                    null,
                    AudioManager.STREAM_ALARM,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
                )
            }
            
            // Set stream volume to maximum for alarm stream
            val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM)
            audioManager.setStreamVolume(AudioManager.STREAM_ALARM, maxVolume, 0)
            
        } catch (e: Exception) {
            Log.e(TAG, "Error setting audio mode", e)
        }
    }
}
