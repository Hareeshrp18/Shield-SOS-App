package com.example.shield

import android.content.Intent
import android.os.Bundle
import android.text.TextUtils
import android.util.Patterns
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.shield.databinding.ActivitySignupBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

/**
 * SignupActivity - Handles user registration with Firebase Authentication and Firestore
 * 
 * Features:
 * - Input validation (username, email, mobile, password, confirm password)
 * - Firebase Auth createUserWithEmailAndPassword
 * - Store additional user data in Firestore
 * - Email verification
 * - Navigation to LoginActivity
 * - Navigation to HomeActivity on successful signup
 */
class SignupActivity : AppCompatActivity() {
    
    private lateinit var binding: ActivitySignupBinding
    private lateinit var auth: FirebaseAuth
    private lateinit var firestore: FirebaseFirestore
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySignupBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        // Initialize Firebase Auth and Firestore
        auth = FirebaseAuth.getInstance()
        firestore = FirebaseFirestore.getInstance()
        
        setupClickListeners()
    }
    
    /**
     * Setup click listeners for buttons and links
     */
    private fun setupClickListeners() {
        // Sign up button
        binding.btnSignup.setOnClickListener {
            performSignup()
        }
        
        // Login link
        binding.tvLoginLink.setOnClickListener {
            navigateToLogin()
        }
    }
    
    /**
     * Perform signup validation and authentication
     */
    private fun performSignup() {
        val username = binding.etUsername.text.toString().trim()
        val email = binding.etEmail.text.toString().trim()
        val mobile = binding.etMobile.text.toString().trim()
        val password = binding.etPassword.text.toString().trim()
        val confirmPassword = binding.etConfirmPassword.text.toString().trim()
        
        // Validate inputs
        if (!validateInputs(username, email, mobile, password, confirmPassword)) {
            return
        }
        
        // Show loading state
        showLoading(true)
        
        // Create user with Firebase Auth
        auth.createUserWithEmailAndPassword(email, password)
            .addOnCompleteListener(this) { task ->
                if (task.isSuccessful) {
                    // User created successfully
                    val user = auth.currentUser
                    if (user != null) {
                        // Save additional user data to Firestore
                        saveUserDataToFirestore(user.uid, username, email, mobile)
                    } else {
                        showLoading(false)
                        Toast.makeText(this, "User created but current user is null", Toast.LENGTH_LONG).show()
                    }
                } else {
                    // Signup failed
                    showLoading(false)
                    val errorMessage = task.exception?.message ?: "Signup failed"
                    Toast.makeText(this, "Signup failed: $errorMessage", Toast.LENGTH_LONG).show()
                    // Log the error for debugging
                    android.util.Log.e("SignupActivity", "Signup failed: ${task.exception}")
                }
            }
    }
    
    /**
     * Save user data to Firestore
     */
    private fun saveUserDataToFirestore(uid: String, username: String, email: String, mobile: String) {
        val userData = hashMapOf(
            "username" to username,
            "email" to email,
            "mobileno" to mobile,  // Changed to match your Firebase collection
            "createdAt" to System.currentTimeMillis()
        )
        
        firestore.collection("user").document(uid)  // Changed from "users" to "user"
            .set(userData)
            .addOnSuccessListener {
                // User data saved successfully
                showLoading(false)
                Toast.makeText(this, "Account created successfully!", Toast.LENGTH_SHORT).show()
                
                // Log success
                android.util.Log.d("SignupActivity", "User data saved to Firestore successfully")
                
                // Navigate to home immediately - no email verification required
                navigateToHome()
            }
            .addOnFailureListener { e ->
                // Failed to save user data
                showLoading(false)
                Toast.makeText(this, "Failed to save user data: ${e.message}", Toast.LENGTH_LONG).show()
                
                // Log the error for debugging
                android.util.Log.e("SignupActivity", "Firestore save failed: ${e.message}", e)
                
                // Delete the created user account
                auth.currentUser?.delete()
                    ?.addOnCompleteListener { deleteTask ->
                        if (deleteTask.isSuccessful) {
                            android.util.Log.d("SignupActivity", "User account deleted after Firestore failure")
                        } else {
                            android.util.Log.e("SignupActivity", "Failed to delete user account: ${deleteTask.exception}")
                        }
                    }
            }
    }
    
    /**
     * Validate all input fields
     */
    private fun validateInputs(
        username: String,
        email: String,
        mobile: String,
        password: String,
        confirmPassword: String
    ): Boolean {
        // Check if username is empty
        if (TextUtils.isEmpty(username)) {
            binding.etUsername.error = "Username is required"
            binding.etUsername.requestFocus()
            return false
        }
        
        // Check if username is at least 3 characters
        if (username.length < 3) {
            binding.etUsername.error = "Username must be at least 3 characters"
            binding.etUsername.requestFocus()
            return false
        }
        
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
        
        // Check if mobile is empty
        if (TextUtils.isEmpty(mobile)) {
            binding.etMobile.error = "Mobile number is required"
            binding.etMobile.requestFocus()
            return false
        }
        
        // Check if mobile is at least 10 digits
        if (mobile.length < 10) {
            binding.etMobile.error = "Please enter a valid mobile number"
            binding.etMobile.requestFocus()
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
        
        // Check if confirm password is empty
        if (TextUtils.isEmpty(confirmPassword)) {
            binding.etConfirmPassword.error = "Please confirm your password"
            binding.etConfirmPassword.requestFocus()
            return false
        }
        
        // Check if passwords match
        if (password != confirmPassword) {
            binding.etConfirmPassword.error = "Passwords do not match"
            binding.etConfirmPassword.requestFocus()
            return false
        }
        
        return true
    }
    
    /**
     * Show or hide loading state
     */
    private fun showLoading(show: Boolean) {
        binding.progressBar.visibility = if (show) View.VISIBLE else View.GONE
        binding.btnSignup.isEnabled = !show
    }
    
    /**
     * Navigate to LoginActivity
     */
    private fun navigateToLogin() {
        val intent = Intent(this, LoginActivity::class.java)
        startActivity(intent)
        finish()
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
