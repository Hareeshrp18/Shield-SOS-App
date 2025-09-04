package com.example.shield.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.util.Log
import com.example.shield.service.SOSService

class PowerButtonReceiver : BroadcastReceiver() {
    
    companion object {
        private const val TAG = "PowerButtonReceiver"
        private const val DOUBLE_PRESS_TIME_WINDOW = 500L // 500ms window for double press
        private var lastPressTime = 0L
        private var pressCount = 0
        private var onDoublePressDetected: (() -> Unit)? = null
    }
    
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_SCREEN_OFF -> {
                handlePowerButtonPress()
            }
            Intent.ACTION_SCREEN_ON -> {
                // Screen on event can also indicate power button press
                handlePowerButtonPress()
            }
        }
    }
    
    private fun handlePowerButtonPress() {
        val currentTime = SystemClock.elapsedRealtime()
        
        if (currentTime - lastPressTime < DOUBLE_PRESS_TIME_WINDOW) {
            // Second press within time window
            pressCount++
            if (pressCount >= 2) {
                Log.d(TAG, "Double power button press detected - triggering SOS")
                onDoublePressDetected?.invoke()
                resetPressCount()
            }
        } else {
            // First press or press outside time window
            pressCount = 1
        }
        
        lastPressTime = currentTime
    }
    
    fun setOnDoublePressListener(listener: () -> Unit) {
        onDoublePressDetected = listener
    }
    
    private fun resetPressCount() {
        pressCount = 0
        lastPressTime = 0L
    }
    
    fun reset() {
        resetPressCount()
        onDoublePressDetected = null
    }
} 