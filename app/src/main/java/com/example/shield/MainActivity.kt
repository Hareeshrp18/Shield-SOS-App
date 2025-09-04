package com.example.shield

import android.Manifest
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.animation.Animation
import android.view.animation.ScaleAnimation
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import com.example.shield.databinding.ActivityMainBinding
import com.example.shield.receiver.PowerButtonReceiver
import com.example.shield.service.SOSService
import com.example.shield.viewmodel.MainViewModel
import com.google.android.material.snackbar.Snackbar

class MainActivity : AppCompatActivity() {
    
    private lateinit var binding: ActivityMainBinding
    private lateinit var viewModel: MainViewModel
    private lateinit var powerButtonReceiver: PowerButtonReceiver
    
    private val requiredPermissions = mutableListOf(
        Manifest.permission.SEND_SMS,
        Manifest.permission.CALL_PHONE,
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION,
        Manifest.permission.CAMERA,
        Manifest.permission.RECORD_AUDIO,
        Manifest.permission.WRITE_EXTERNAL_STORAGE
    ).apply {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add(Manifest.permission.BLUETOOTH_CONNECT)
            add(Manifest.permission.BLUETOOTH_SCAN)
        } else {
            add(Manifest.permission.BLUETOOTH)
            add(Manifest.permission.BLUETOOTH_ADMIN)
        }
        
        // Add storage permissions based on API level
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.READ_MEDIA_VIDEO)
        } else {
            add(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }
    
    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.entries.all { it.value }
        if (allGranted) {
            setupBluetooth()
        } else {
            showPermissionDeniedDialog()
        }
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        viewModel = ViewModelProvider(this)[MainViewModel::class.java]
        powerButtonReceiver = PowerButtonReceiver()
        
        setupUI()
        setupObservers()
        checkPermissions()
        setupPowerButtonDetection()
        
        // Check if SOS service is running from intent
        handleSOSIntent(intent)
    }
    
    private fun setupUI() {
        // SOS Button
        binding.btnSOS.setOnClickListener {
            if (hasRequiredPermissions()) {
                viewModel.triggerSOS()
            } else {
                requestPermissions()
            }
        }
        
        // Stop SOS Button
        binding.btnStopSOS.setOnClickListener {
            showPasswordDialog()
        }
        
        // Settings Button
        binding.btnSettings.setOnClickListener {
            val intent = Intent(this, SettingsActivity::class.java)
            startActivity(intent)
        }
        
        // Bluetooth Connect Button
        binding.btnBluetoothConnect.setOnClickListener {
            if (hasRequiredPermissions()) {
                if (viewModel.getBluetoothManager().getConnectionStatus()) {
                    viewModel.disconnectFromESP32()
                } else {
                    viewModel.connectToESP32()
                }
            } else {
                requestPermissions()
            }
        }
    }
    
    private fun setupObservers() {
        // Bluetooth Status Observer
        viewModel.bluetoothStatus.observe(this) { status ->
            updateBluetoothUI(status)
        }
        
        // SOS State Observer
        viewModel.sosState.observe(this) { state ->
            updateSOSUI(state)
        }
        
        // Countdown Observer
        viewModel.countdown.observe(this) { countdown ->
            if (countdown != null) {
                binding.tvCountdown.text = getString(R.string.sos_countdown, countdown)
                binding.tvCountdown.visibility = View.VISIBLE
            } else {
                binding.tvCountdown.visibility = View.GONE
            }
        }
    }
    
    private fun updateBluetoothUI(status: MainViewModel.BluetoothStatus) {
        when (status) {
            MainViewModel.BluetoothStatus.CONNECTED -> {
                binding.ivBluetoothStatus.setImageResource(R.drawable.ic_bluetooth_connected)
                binding.ivBluetoothStatus.setColorFilter(
                    ContextCompat.getColor(this, R.color.bluetooth_connected)
                )
                binding.tvBluetoothStatus.text = getString(R.string.bluetooth_connected)
                binding.btnBluetoothConnect.text = getString(R.string.bluetooth_disconnect)
                binding.tvStatus.text = "Connected to ESP32"
            }
            MainViewModel.BluetoothStatus.DISCONNECTED -> {
                binding.ivBluetoothStatus.setImageResource(R.drawable.ic_bluetooth_disconnected)
                binding.ivBluetoothStatus.setColorFilter(
                    ContextCompat.getColor(this, R.color.bluetooth_disconnected)
                )
                binding.tvBluetoothStatus.text = getString(R.string.bluetooth_disconnected)
                binding.btnBluetoothConnect.text = getString(R.string.bluetooth_connect)
                binding.tvStatus.text = "Ready"
            }
            MainViewModel.BluetoothStatus.CONNECTING -> {
                binding.ivBluetoothStatus.setImageResource(R.drawable.ic_bluetooth_disconnected)
                binding.ivBluetoothStatus.setColorFilter(
                    ContextCompat.getColor(this, R.color.bluetooth_connecting)
                )
                binding.tvBluetoothStatus.text = getString(R.string.bluetooth_connecting)
                binding.btnBluetoothConnect.text = getString(R.string.bluetooth_connecting)
                binding.tvStatus.text = "Connecting to ESP32..."
            }
            MainViewModel.BluetoothStatus.PERMISSION_DENIED -> {
                binding.tvBluetoothStatus.text = "Permission Denied"
                binding.tvStatus.text = "Bluetooth permission required"
                showSnackbar("Bluetooth permission required")
            }
            MainViewModel.BluetoothStatus.BLUETOOTH_DISABLED -> {
                binding.tvBluetoothStatus.text = "Bluetooth Disabled"
                binding.tvStatus.text = "Please enable Bluetooth"
                showSnackbar("Please enable Bluetooth")
            }
        }
    }
    
    private fun updateSOSUI(state: MainViewModel.SOSState) {
        when (state) {
            MainViewModel.SOSState.IDLE -> {
                binding.btnSOS.isEnabled = true
                binding.btnStopSOS.visibility = View.GONE
                binding.tvStatus.text = "Ready"
                stopPulseAnimation()
            }
            MainViewModel.SOSState.COUNTDOWN -> {
                binding.btnSOS.isEnabled = false
                binding.btnStopSOS.visibility = View.VISIBLE // Show stop button immediately
                binding.tvStatus.text = "SOS will trigger in 3 seconds..."
                startPulseAnimation()
            }
            MainViewModel.SOSState.TRIGGERED -> {
                binding.btnSOS.isEnabled = false
                binding.btnStopSOS.visibility = View.VISIBLE
                binding.tvStatus.text = "SOS ALERT TRIGGERED!"
                startPulseAnimation()
                showSnackbar(getString(R.string.sos_triggered))
            }
        }
    }
    
    private fun startPulseAnimation() {
        val pulseView = binding.pulseCircle
        pulseView.visibility = View.VISIBLE
        
        val scaleAnimation = ScaleAnimation(
            1f, 1.5f, 1f, 1.5f,
            Animation.RELATIVE_TO_SELF, 0.5f,
            Animation.RELATIVE_TO_SELF, 0.5f
        ).apply {
            duration = 1000
            repeatCount = Animation.INFINITE
            repeatMode = Animation.REVERSE
        }
        
        val alphaAnimation = ObjectAnimator.ofFloat(pulseView, "alpha", 1f, 0f).apply {
            duration = 1000
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
        }
        
        pulseView.startAnimation(scaleAnimation)
        alphaAnimation.start()
    }
    
    private fun stopPulseAnimation() {
        binding.pulseCircle.visibility = View.INVISIBLE
        binding.pulseCircle.clearAnimation()
    }
    
    private fun checkPermissions() {
        if (!hasRequiredPermissions()) {
            requestPermissions()
        } else {
            setupBluetooth()
        }
    }
    
    private fun hasRequiredPermissions(): Boolean {
        return requiredPermissions.all {
            ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
        }
    }
    
    private fun requestPermissions() {
        permissionLauncher.launch(requiredPermissions.toTypedArray())
    }
    
    private fun setupBluetooth() {
        if (hasRequiredPermissions()) {
            // Bluetooth setup is handled by the ViewModel
        }
    }
    
    private fun setupPowerButtonDetection() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        
        // Set up the power button listener
        powerButtonReceiver.setOnDoublePressListener {
            if (hasRequiredPermissions()) {
                viewModel.triggerSOS()
            } else {
                requestPermissions()
            }
        }
        
        registerReceiver(powerButtonReceiver, filter)
    }
    
    private fun showPermissionDeniedDialog() {
        AlertDialog.Builder(this)
            .setTitle(R.string.permission_required)
            .setMessage("All permissions are required for the SOS app to function properly. Please grant all permissions in Settings.")
            .setPositiveButton("Settings") { _, _ ->
                // Open app settings
                val intent = Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                intent.data = android.net.Uri.fromParts("package", packageName, null)
                startActivity(intent)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
    
    private fun showSnackbar(message: String) {
        Snackbar.make(binding.root, message, Snackbar.LENGTH_LONG).show()
    }
    
    private fun handleSOSIntent(intent: Intent?) {
        // Check if the app was opened from SOS notification
        if (intent?.action == "STOP_SOS_FROM_NOTIFICATION") {
            // Show password dialog instead of directly stopping
            showPasswordDialog()
        }
    }
    
    private fun showPasswordDialog() {
        val dialogBinding = layoutInflater.inflate(R.layout.dialog_password_verification, null)
        
        val dialog = AlertDialog.Builder(this)
            .setView(dialogBinding)
            .setCancelable(false)
            .create()
        
        // Use the custom buttons from the layout
        val etPassword = dialogBinding.findViewById<EditText>(R.id.etPassword)
        val btnCancel = dialogBinding.findViewById<Button>(R.id.btnCancel)
        val btnStop = dialogBinding.findViewById<Button>(R.id.btnStop)
        
        btnCancel.setOnClickListener {
            dialog.dismiss()
            // Do nothing, keep SOS playing
        }
        
        btnStop.setOnClickListener {
            val password = etPassword.text.toString()
            
            if (verifyPassword(password)) {
                // Password correct - stop SOS
                try {
                    android.util.Log.d("MainActivity", "Password verified, stopping all SOS components")
                    
                    // Stop all sounds globally first
                    com.example.shield.service.GlobalSoundManager.stopAllSounds()
                    
                    // Stop the SOS service
                    SOSService.stopService(this@MainActivity)
                    
                    // Stop the ViewModel's SOS process
                    viewModel.cancelSOS()
                    
                    // Update UI
                    binding.btnStopSOS.visibility = View.GONE
                    binding.btnSOS.isEnabled = true
                    
                    // Dismiss dialog
                    dialog.dismiss()
                    
                    // Show success message
                    showSnackbar("SOS alarm stopped successfully")
                    
                    android.util.Log.d("MainActivity", "All SOS components stopped successfully")
                } catch (e: Exception) {
                    android.util.Log.e("MainActivity", "Error stopping SOS", e)
                }
            } else {
                // Password incorrect - keep SOS playing
                etPassword.error = "Incorrect password"
                etPassword.text.clear()
                etPassword.requestFocus()
                // Don't dismiss dialog, let user try again
            }
        }
        
        dialog.show()
    }
    
    private fun verifyPassword(password: String): Boolean {
        val sharedPrefs = getSharedPreferences("sos_settings", MODE_PRIVATE)
        val savedPassword = sharedPrefs.getString("sos_stop_password", "1234") ?: "1234"
        
        // Debug logging
        android.util.Log.d("MainActivity", "Entered password: '$password'")
        android.util.Log.d("MainActivity", "Saved password: '$savedPassword'")
        android.util.Log.d("MainActivity", "Password length entered: ${password.length}")
        android.util.Log.d("MainActivity", "Password length saved: ${savedPassword.length}")
        android.util.Log.d("MainActivity", "Password match: ${password == savedPassword}")
        
        return password == savedPassword
    }
    
    override fun onResume() {
        super.onResume()
        // Reset power button receiver
        powerButtonReceiver.reset()
        // Re-setup power button detection
        setupPowerButtonDetection()
        
        // Check if SOS service is running and update UI accordingly
        if (SOSService.isServiceRunning(this)) {
            // If service is running but ViewModel state is IDLE, update it
            if (viewModel.sosState.value == MainViewModel.SOSState.IDLE) {
                // Service is running, so SOS must be triggered
                viewModel.restoreSOSTriggeredState()
            }
            binding.btnStopSOS.visibility = View.VISIBLE
            binding.btnSOS.isEnabled = false
        } else {
            binding.btnStopSOS.visibility = View.GONE
            binding.btnSOS.isEnabled = true
        }
    }
    
    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        handleSOSIntent(intent)
    }
    

    
    override fun onPause() {
        super.onPause()
        // SOS should continue running even when app is paused
        val sosState = viewModel.sosState.value
        if (sosState == MainViewModel.SOSState.COUNTDOWN || sosState == MainViewModel.SOSState.TRIGGERED) {
            android.util.Log.d("MainActivity", "App paused but SOS continues running")
        }
    }
    
    override fun onStop() {
        super.onStop()
        // SOS should continue running even when app is stopped
        val sosState = viewModel.sosState.value
        if (sosState == MainViewModel.SOSState.COUNTDOWN || sosState == MainViewModel.SOSState.TRIGGERED) {
            android.util.Log.d("MainActivity", "App stopped but SOS continues running")
        }
    }
    
    override fun onDestroy() {
        super.onDestroy()
        try {
            unregisterReceiver(powerButtonReceiver)
        } catch (e: Exception) {
            // Receiver might not be registered
        }
        
        // Only stop SOS service if SOS is not active
        val sosState = viewModel.sosState.value
        if (sosState == MainViewModel.SOSState.IDLE) {
            SOSService.stopService(this)
        } else {
            android.util.Log.d("MainActivity", "App destroyed but SOS service continues running")
        }
    }
    
    @SuppressLint("GestureBackNavigation")
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        // Allow SOS to continue running in background
        val sosState = viewModel.sosState.value
        if (sosState == MainViewModel.SOSState.COUNTDOWN || sosState == MainViewModel.SOSState.TRIGGERED) {
            // Move app to background but keep SOS running
            moveTaskToBack(true)
            showSnackbar("SOS continues running in background")
        } else {
            super.onBackPressed()
        }
    }
}