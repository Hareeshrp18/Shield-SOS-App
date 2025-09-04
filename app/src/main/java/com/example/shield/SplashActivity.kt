package com.example.shield

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth

/**
 * SplashActivity - Launcher activity that checks authentication status
 * 
 * This activity:
 * 1. Shows a splash screen for 2 seconds
 * 2. Checks if user is logged in via FirebaseAuth
 * 3. Navigates to HomeActivity if logged in, LoginActivity if not
 */
class SplashActivity : AppCompatActivity() {
    
    private lateinit var auth: FirebaseAuth
    private val SPLASH_DELAY = 2000L // 2 seconds
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_splash)
        
        // Initialize Firebase Auth
        auth = FirebaseAuth.getInstance()
        
        // Check authentication status after splash delay
        Handler(Looper.getMainLooper()).postDelayed({
            checkAuthenticationStatus()
        }, SPLASH_DELAY)
    }
    
    /**
     * Check if user is authenticated and navigate accordingly
     */
    private fun checkAuthenticationStatus() {
        val currentUser = auth.currentUser
        
        if (currentUser != null) {
            // User is logged in - no email verification check needed
            navigateToHome()
        } else {
            // User is not logged in
            navigateToLogin()
        }
    }
    
    /**
     * Navigate to HomeActivity (existing MainActivity)
     */
    private fun navigateToHome() {
        val intent = Intent(this, MainActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }
    
    /**
     * Navigate to LoginActivity
     */
    private fun navigateToLogin() {
        val intent = Intent(this, LoginActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }
}
