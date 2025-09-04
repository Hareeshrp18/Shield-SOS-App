package com.example.shield.service

import android.content.Context
import android.util.Log
import kotlinx.coroutines.*

/**
 * Global singleton to manage all SOS sounds across the app
 * Ensures only one sound plays at a time and all sounds can be stopped centrally
 */
object GlobalSoundManager {
    private const val TAG = "GlobalSoundManager"
    private var currentSoundManager: SOSSoundManager? = null
    private var isPlaying = false
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    
    suspend fun startSOSSound(context: Context, soundId: String): Boolean {
        return try {
            // Stop any existing sound first
            stopAllSounds()
            
            // Create new sound manager
            currentSoundManager = SOSSoundManager(context).apply {
                ensureAlarmAudioMode()
            }
            
            // Play the sound
            val result = currentSoundManager?.playSOSSound(soundId) ?: false
            if (result) {
                isPlaying = true
                Log.d(TAG, "Started playing SOS sound globally: $soundId")
            } else {
                Log.e(TAG, "Failed to start SOS sound: $soundId")
            }
            result
        } catch (e: Exception) {
            Log.e(TAG, "Error starting SOS sound", e)
            false
        }
    }
    
    fun startSOSSoundAsync(context: Context, soundId: String, callback: (Boolean) -> Unit = {}) {
        scope.launch {
            val result = startSOSSound(context, soundId)
            callback(result)
        }
    }
    
    fun stopAllSounds() {
        try {
            if (isPlaying) {
                currentSoundManager?.stopSound()
                currentSoundManager?.release()
                currentSoundManager = null
                isPlaying = false
                Log.d(TAG, "Stopped all SOS sounds globally")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping sounds", e)
        }
    }
    
    fun isCurrentlyPlaying(): Boolean = isPlaying
    
    fun cleanup() {
        stopAllSounds()
        scope.cancel()
    }
}