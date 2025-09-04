package com.example.shield

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity

class SettingsActivity : AppCompatActivity() {
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Redirect to the new settings menu
        val intent = Intent(this, SettingsMenuActivity::class.java)
        startActivity(intent)
        finish()
    }
}