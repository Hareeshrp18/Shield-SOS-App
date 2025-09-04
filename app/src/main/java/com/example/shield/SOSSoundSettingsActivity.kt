package com.example.shield

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import com.example.shield.databinding.ActivitySosSoundSettingsBinding
import com.example.shield.viewmodel.SettingsViewModel
import com.google.android.material.snackbar.Snackbar

class SOSSoundSettingsActivity : AppCompatActivity() {
    
    private lateinit var binding: ActivitySosSoundSettingsBinding
    private lateinit var viewModel: SettingsViewModel
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySosSoundSettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        viewModel = ViewModelProvider(this)[SettingsViewModel::class.java]
        
        setupUI()
        setupObservers()
        loadCurrentSound()
    }
    
    private fun setupUI() {
        binding.btnBack.setOnClickListener {
            finish()
        }
        
        binding.btnChangeSOSSound.setOnClickListener {
            showSOSSoundDialog()
        }
    }
    
    private fun setupObservers() {
        viewModel.currentSOSSound.observe(this) { sound ->
            sound?.let {
                binding.tvCurrentSOSSound.text = it.displayName ?: "Default Sound"
            }
        }
        
        viewModel.soundChanged.observe(this) { changed ->
            if (changed) {
                showSnackbar("SOS sound changed successfully")
                loadCurrentSound()
            }
        }
    }
    
    private fun loadCurrentSound() {
        viewModel.loadCurrentSOSSound()
    }
    
    private fun showSOSSoundDialog() {
        val intent = Intent(this, SOSSoundSelectionActivity::class.java)
        startActivity(intent)
    }
    
    private fun showSnackbar(message: String) {
        Snackbar.make(binding.root, message, Snackbar.LENGTH_SHORT).show()
    }
    
    override fun onResume() {
        super.onResume()
        loadCurrentSound()
    }
}