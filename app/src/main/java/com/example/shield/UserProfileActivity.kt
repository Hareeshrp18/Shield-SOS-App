package com.example.shield

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.EditText
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import com.example.shield.databinding.ActivityUserProfileBinding
import com.example.shield.viewmodel.SettingsViewModel
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.auth.FirebaseAuth

class UserProfileActivity : AppCompatActivity() {
    
    private lateinit var binding: ActivityUserProfileBinding
    private lateinit var viewModel: SettingsViewModel
    private lateinit var auth: FirebaseAuth
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityUserProfileBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        auth = FirebaseAuth.getInstance()
        viewModel = ViewModelProvider(this)[SettingsViewModel::class.java]
        
        setupUI()
        setupObservers()
        loadUserProfile()
    }
    
    private fun setupUI() {
        binding.btnBack.setOnClickListener {
            finish()
        }
        
        binding.btnEditProfile.setOnClickListener {
            showEditProfileDialog()
        }
        
        binding.btnLogout.setOnClickListener {
            showLogoutConfirmationDialog()
        }
        
        binding.btnChangePassword.setOnClickListener {
            showPasswordVerificationDialog()
        }
    }
    
    private fun setupObservers() {
        viewModel.userProfile.observe(this) { profile ->
            profile?.let {
                binding.tvProfileUsername.text = it.username
                binding.tvProfileEmail.text = it.email
                binding.tvProfileMobile.text = it.mobileNumber
            }
        }
        
        viewModel.profileUpdated.observe(this) { updated ->
            if (updated) {
                showSnackbar("Profile updated successfully")
                loadUserProfile()
            }
        }
        
        viewModel.passwordChangeInitiated.observe(this) { initiated ->
            if (initiated) {
                showVerificationCodeDialog()
            }
        }
        
        viewModel.passwordChanged.observe(this) { changed ->
            if (changed) {
                showSnackbar("Password changed successfully")
            }
        }
    }
    
    private fun loadUserProfile() {
        viewModel.loadUserProfile()
    }
    
    private fun showEditProfileDialog() {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_edit_profile, null)
        val etUsername = dialogView.findViewById<EditText>(R.id.etUsername)
        val etMobile = dialogView.findViewById<EditText>(R.id.etMobile)
        
        val currentProfile = viewModel.userProfile.value
        etUsername.setText(currentProfile?.username ?: "")
        etMobile.setText(currentProfile?.mobileNumber ?: "")
        
        AlertDialog.Builder(this)
            .setTitle("Edit Profile")
            .setView(dialogView)
            .setPositiveButton("Save") { _, _ ->
                val username = etUsername.text.toString().trim()
                val mobile = etMobile.text.toString().trim()
                
                if (username.isNotEmpty() && mobile.isNotEmpty()) {
                    viewModel.updateUserProfile(username, mobile)
                } else {
                    showSnackbar("Please fill all fields")
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
    
    private fun showPasswordVerificationDialog() {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_password_verification, null)
        val etCurrentPassword = dialogView.findViewById<EditText>(R.id.etCurrentPassword)
        
        AlertDialog.Builder(this)
            .setTitle("Verify Current Password")
            .setView(dialogView)
            .setPositiveButton("Verify") { _, _ ->
                val currentPassword = etCurrentPassword.text.toString().trim()
                if (currentPassword.isNotEmpty()) {
                    viewModel.initiatePasswordChange(currentPassword)
                } else {
                    showSnackbar("Please enter your current password")
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
    
    private fun showVerificationCodeDialog() {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_verification_code, null)
        val etVerificationCode = dialogView.findViewById<EditText>(R.id.etVerificationCode)
        
        AlertDialog.Builder(this)
            .setTitle("Enter Verification Code")
            .setMessage("A verification code has been sent to your email")
            .setView(dialogView)
            .setPositiveButton("Verify") { _, _ ->
                val code = etVerificationCode.text.toString().trim()
                if (code.isNotEmpty()) {
                    showChangePasswordDialog(code)
                } else {
                    showSnackbar("Please enter the verification code")
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
    
    private fun showChangePasswordDialog(verificationCode: String) {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_change_password, null)
        val etNewPassword = dialogView.findViewById<EditText>(R.id.etNewPassword)
        val etConfirmPassword = dialogView.findViewById<EditText>(R.id.etConfirmPassword)
        
        AlertDialog.Builder(this)
            .setTitle("Set New Password")
            .setView(dialogView)
            .setPositiveButton("Change Password") { _, _ ->
                val newPassword = etNewPassword.text.toString().trim()
                val confirmPassword = etConfirmPassword.text.toString().trim()
                
                if (newPassword.isNotEmpty() && confirmPassword.isNotEmpty()) {
                    if (newPassword == confirmPassword) {
                        viewModel.changePassword(verificationCode, newPassword)
                    } else {
                        showSnackbar("Passwords do not match")
                    }
                } else {
                    showSnackbar("Please fill all fields")
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
    
    private fun showLogoutConfirmationDialog() {
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.logout))
            .setMessage(getString(R.string.logout_confirmation))
            .setPositiveButton(getString(R.string.yes)) { _, _ ->
                auth.signOut()
                val intent = Intent(this, LoginActivity::class.java)
                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                startActivity(intent)
                finish()
            }
            .setNegativeButton(getString(R.string.no), null)
            .show()
    }
    
    private fun showSnackbar(message: String) {
        Snackbar.make(binding.root, message, Snackbar.LENGTH_SHORT).show()
    }
}