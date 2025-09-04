package com.example.shield

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.example.shield.databinding.ActivitySettingsMenuBinding

class SettingsMenuActivity : AppCompatActivity() {
    
    private lateinit var binding: ActivitySettingsMenuBinding
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsMenuBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        setupClickListeners()
    }
    
    private fun setupClickListeners() {
        binding.cardUserProfile.setOnClickListener {
            startActivity(Intent(this, UserProfileActivity::class.java))
        }
        
        binding.cardSOSSound.setOnClickListener {
            startActivity(Intent(this, SOSSoundSettingsActivity::class.java))
        }
        
        binding.cardEmergencyContacts.setOnClickListener {
            startActivity(Intent(this, EmergencyContactsActivity::class.java))
        }
        
        binding.cardSOSVideos.setOnClickListener {
            startActivity(Intent(this, SOSVideosActivity::class.java))
        }
    }
}