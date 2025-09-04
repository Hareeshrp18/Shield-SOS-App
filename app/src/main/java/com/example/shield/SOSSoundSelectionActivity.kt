package com.example.shield

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.shield.adapter.SOSSoundAdapter
import com.example.shield.data.SOSSound
import com.example.shield.data.SOSSoundRepository
import com.example.shield.data.UserProfileRepository
import com.example.shield.databinding.ActivitySosSoundSelectionBinding
import kotlinx.coroutines.launch

class SOSSoundSelectionActivity : AppCompatActivity() {
    private lateinit var binding: ActivitySosSoundSelectionBinding
    private lateinit var soundAdapter: SOSSoundAdapter
    private lateinit var soundRepository: SOSSoundRepository
    private lateinit var userProfileRepository: UserProfileRepository
    private var selectedSoundId: String = ""
    private var sounds: List<SOSSound> = emptyList()
    
    private val pickAudioLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let { uri ->
                uploadCustomSound(uri)
            }
        }
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySosSoundSelectionBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        soundRepository = SOSSoundRepository(this)
        userProfileRepository = UserProfileRepository()
        
        setupUI()
        loadSounds()
        loadCurrentSelection()
    }
    
    private fun setupUI() {
        // Setup RecyclerView
        soundAdapter = SOSSoundAdapter(
            onPreviewClick = { sound -> previewSound(sound) },
            onSoundSelected = { sound -> selectedSoundId = sound.id }
        )
        
        binding.rvSOSSounds.apply {
            layoutManager = LinearLayoutManager(this@SOSSoundSelectionActivity)
            adapter = soundAdapter
        }
        
        // Setup buttons
        binding.btnUploadSound.setOnClickListener {
            pickAudioFile()
        }
        
        binding.btnSoundSave.setOnClickListener {
            saveSoundSelection()
        }
        
        binding.btnSoundCancel.setOnClickListener {
            finish()
        }
        
        // Setup toolbar
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = getString(R.string.change_sos_sound)
    }
    
    private fun loadSounds() {
        lifecycleScope.launch {
            try {
                binding.progressBar.visibility = View.VISIBLE
                
                val result = soundRepository.getSOSSounds()
                if (result.isSuccess) {
                    sounds = result.getOrNull() ?: emptyList()
                    soundAdapter.submitList(sounds)
                    
                    if (sounds.isEmpty()) {
                        binding.tvNoSounds.visibility = View.VISIBLE
                        binding.rvSOSSounds.visibility = View.GONE
                        binding.btnUploadSound.text = getString(R.string.upload_custom_sound)
                    } else {
                        binding.tvNoSounds.visibility = View.GONE
                        binding.rvSOSSounds.visibility = View.VISIBLE
                    }
                } else {
                    Toast.makeText(
                        this@SOSSoundSelectionActivity,
                        "Failed to load sounds: ${result.exceptionOrNull()?.message}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            } catch (e: Exception) {
                Toast.makeText(
                    this@SOSSoundSelectionActivity,
                    "Error loading sounds: ${e.message}",
                    Toast.LENGTH_SHORT
                ).show()
            } finally {
                binding.progressBar.visibility = View.GONE
            }
        }
    }
    
    private fun loadCurrentSelection() {
        try {
            val sharedPrefs = getSharedPreferences("sos_prefs", MODE_PRIVATE)
            val soundId = sharedPrefs.getString("selected_sos_sound", "") ?: ""
            selectedSoundId = soundId
            if (soundId.isNotEmpty()) {
                soundAdapter.setSelectedSound(soundId)
            }
        } catch (e: Exception) {
            // Ignore errors for current selection
        }
    }
    
    private fun pickAudioFile() {
        val intent = Intent(Intent.ACTION_PICK, MediaStore.Audio.Media.EXTERNAL_CONTENT_URI).apply {
            type = "audio/*"
        }
        pickAudioLauncher.launch(intent)
    }
    
    private fun uploadCustomSound(uri: Uri) {
        lifecycleScope.launch {
            try {
                binding.uploadProgress.visibility = View.VISIBLE
                binding.btnUploadSound.isEnabled = false
                
                // Get file name from URI
                val fileName = getFileName(uri) ?: "custom_sound.mp3"
                val displayName = fileName.substringBeforeLast(".")
                
                val result = soundRepository.uploadCustomSound(
                    uri = uri,
                    displayName = displayName,
                    onProgress = { progress ->
                        binding.uploadProgress.progress = progress
                    }
                )
                
                if (result.isSuccess) {
                    val sound = result.getOrNull()
                    Toast.makeText(
                        this@SOSSoundSelectionActivity,
                        getString(R.string.custom_sound_uploaded),
                        Toast.LENGTH_SHORT
                    ).show()
                    
                    // Refresh sounds list
                    loadSounds()
                    
                    // Select the newly uploaded sound
                    sound?.let {
                        selectedSoundId = it.id
                        soundAdapter.setSelectedSound(it.id)
                    }
                } else {
                    Toast.makeText(
                        this@SOSSoundSelectionActivity,
                        getString(R.string.custom_sound_upload_failed),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            } catch (e: Exception) {
                Toast.makeText(
                    this@SOSSoundSelectionActivity,
                    "Upload failed: ${e.message}",
                    Toast.LENGTH_SHORT
                ).show()
            } finally {
                binding.uploadProgress.visibility = View.GONE
                binding.btnUploadSound.isEnabled = true
            }
        }
    }
    
    private fun getFileName(uri: Uri): String? {
        return try {
            contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                cursor.moveToFirst()
                cursor.getString(nameIndex)
            }
        } catch (e: Exception) {
            null
        }
    }
    
    private fun previewSound(sound: SOSSound) {
        // For now, just show a toast. In a real app, you might want to play a preview
        Toast.makeText(
            this@SOSSoundSelectionActivity,
            "Previewing: ${sound.displayName}",
            Toast.LENGTH_SHORT
        ).show()
    }
    
    private fun saveSoundSelection() {
        if (selectedSoundId.isEmpty()) {
            Toast.makeText(
                this@SOSSoundSelectionActivity,
                getString(R.string.please_select_sound_first),
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        
        try {
            val sharedPrefs = getSharedPreferences("sos_prefs", MODE_PRIVATE)
            sharedPrefs.edit().putString("selected_sos_sound", selectedSoundId).apply()
            
            Toast.makeText(
                this@SOSSoundSelectionActivity,
                getString(R.string.sound_selection_saved),
                Toast.LENGTH_SHORT
            ).show()
            
            // Return result to calling activity
            setResult(Activity.RESULT_OK)
            finish()
        } catch (e: Exception) {
            Toast.makeText(
                this@SOSSoundSelectionActivity,
                "Failed to save selection: ${e.message}",
                Toast.LENGTH_SHORT
            ).show()
        }
    }
    
    override fun onSupportNavigateUp(): Boolean {
        onBackPressed()
        return true
    }
}
