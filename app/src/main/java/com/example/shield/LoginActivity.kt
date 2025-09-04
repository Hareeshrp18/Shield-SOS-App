package com.example.shield

import android.content.Intent
import android.os.Bundle
import android.text.TextUtils
import android.util.Patterns
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.shield.databinding.ActivityLoginBinding
import com.google.firebase.auth.FirebaseAuth

/**
 * LoginActivity - Handles user login with Firebase Authentication
 * 
 * Features:
 * - Email and password validation
 * - Firebase Auth signInWithEmailAndPassword
 * - Navigation to SignupActivity
 * - Navigation to HomeActivity on successful login
 */
class LoginActivity : AppCompatActivity() {
    
    private lateinit var binding: ActivityLoginBinding
    private lateinit var auth: FirebaseAuth
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        // Initialize Firebase Auth
        auth = FirebaseAuth.getInstance()
        
        setupClickListeners()
    }
    
    /**
     * Setup click listeners for buttons and links
     */
    private fun setupClickListeners() {
        // Login button
        binding.btnLogin.setOnClickListener {
            performLogin()
        }
        
        // Sign up link
        binding.tvSignupLink.setOnClickListener {
            navigateToSignup()
        }
    }
    
    /**
     * Perform login validation and authentication
     */
    private fun performLogin() {
        val email = binding.etEmail.text.toString().trim()
        val password = binding.etPassword.text.toString().trim()
        
        // Validate inputs
        if (!validateInputs(email, password)) {
            return
        }
        
        // Show loading state
        showLoading(true)
        
        // Attempt Firebase authentication
        auth.signInWithEmailAndPassword(email, password)
            .addOnCompleteListener(this) { task ->
                showLoading(false)
                
                if (task.isSuccessful) {
                    // Login successful - no email verification check needed
                    val user = auth.currentUser
                    if (user != null) {
                        Toast.makeText(this, "Login successful!", Toast.LENGTH_SHORT).show()
                        navigateToHome()
                    } else {
                        Toast.makeText(this, "Login successful but user object is null", Toast.LENGTH_LONG).show()
                        auth.signOut()
                    }
                } else {
                    // Login failed
                    val errorMessage = task.exception?.message ?: "Authentication failed"
                    Toast.makeText(this, "Login failed: $errorMessage", Toast.LENGTH_LONG).show()
                    android.util.Log.e("LoginActivity", "Login failed: ${task.exception}")
                }
            }
    }
    
    /**
     * Validate email and password inputs
     */
    private fun validateInputs(email: String, password: String): Boolean {
        // Check if email is empty
        if (TextUtils.isEmpty(email)) {
            binding.etEmail.error = "Email is required"
            binding.etEmail.requestFocus()
            return false
        }
        
        // Check if email format is valid
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.etEmail.error = "Please enter a valid email"
            binding.etEmail.requestFocus()
            return false
        }
        
        // Check if password is empty
        if (TextUtils.isEmpty(password)) {
            binding.etPassword.error = "Password is required"
            binding.etPassword.requestFocus()
            return false
        }
        
        // Check if password is at least 6 characters
        if (password.length < 6) {
            binding.etPassword.error = "Password must be at least 6 characters"
            binding.etPassword.requestFocus()
            return false
        }
        
        return true
    }
    
    /**
     * Show or hide loading state
     */
    private fun showLoading(show: Boolean) {
        binding.progressBar.visibility = if (show) View.VISIBLE else View.GONE
        binding.btnLogin.isEnabled = !show
    }
    
    /**
     * Navigate to SignupActivity
     */
    private fun navigateToSignup() {
        val intent = Intent(this, SignupActivity::class.java)
        startActivity(intent)
    }
    
    /**
     * Navigate to HomeActivity (MainActivity)
     */
    private fun navigateToHome() {
        val intent = Intent(this, MainActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }
}
