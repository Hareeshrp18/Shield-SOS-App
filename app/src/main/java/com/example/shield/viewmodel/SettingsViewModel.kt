package com.example.shield.viewmodel

import android.app.Application
import android.content.Context
import android.media.MediaPlayer
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope

import com.example.shield.data.Contact
import com.example.shield.data.ContactRepository
import com.example.shield.data.SOSSound
import com.example.shield.data.SOSSoundRepository
import com.example.shield.data.UserProfile
import com.example.shield.service.SOSSoundManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    
    private val contactRepository: ContactRepository
    private val _contacts = MutableLiveData<List<Contact>>()
    val contacts: LiveData<List<Contact>> = _contacts
    
    private val _messageSaved = MutableLiveData<Boolean>()
    val messageSaved: LiveData<Boolean> = _messageSaved
    
    private val _contactSaved = MutableLiveData<Boolean>()
    val contactSaved: LiveData<Boolean> = _contactSaved
    
    private val _primaryContactSet = MutableLiveData<Boolean>()
    val primaryContactSet: LiveData<Boolean> = _primaryContactSet
    
    // User Profile related
    private val _userProfile = MutableLiveData<UserProfile>()
    val userProfile: LiveData<UserProfile> = _userProfile
    
    private val _profileUpdated = MutableLiveData<Boolean>()
    val profileUpdated: LiveData<Boolean> = _profileUpdated
    
    // SOS Sound related
    private val _sosSounds = MutableLiveData<List<SOSSound>>()
    val sosSounds: LiveData<List<SOSSound>> = _sosSounds
    
    private val _selectedSOSSound = MutableLiveData<SOSSound>()
    val selectedSOSSound: LiveData<SOSSound> = _selectedSOSSound
    
    // Current SOS Sound
    private val _currentSOSSound = MutableLiveData<SOSSound>()
    val currentSOSSound: LiveData<SOSSound> = _currentSOSSound
    
    // Sound changed
    private val _soundChanged = MutableLiveData<Boolean>()
    val soundChanged: LiveData<Boolean> = _soundChanged
    
    // Contact deleted
    private val _contactDeleted = MutableLiveData<Boolean>()
    val contactDeleted: LiveData<Boolean> = _contactDeleted
    
    // Password change related
    private val _passwordChangeInitiated = MutableLiveData<Boolean>()
    val passwordChangeInitiated: LiveData<Boolean> = _passwordChangeInitiated
    
    private val _passwordChanged = MutableLiveData<Boolean>()
    val passwordChanged: LiveData<Boolean> = _passwordChanged
    
    private var mediaPlayer: MediaPlayer? = null
    
    private val auth = FirebaseAuth.getInstance()
    private val firestore = FirebaseFirestore.getInstance()
    
    init {
        contactRepository = ContactRepository()
        
        loadUserProfile()
        loadSOSSounds()
        loadSelectedSOSSound()
        loadContacts()
    }
    
    fun loadContacts() {
        viewModelScope.launch {
            try {
                android.util.Log.d("SettingsViewModel", "Loading contacts...")
                val result = contactRepository.getAllContacts()
                result.onSuccess { contacts ->
                    android.util.Log.d("SettingsViewModel", "Loaded ${contacts.size} contacts")
                    contacts.forEach { contact ->
                        android.util.Log.d("SettingsViewModel", "Contact: ${contact.name} - ${contact.phoneNumber}")
                    }
                    _contacts.postValue(contacts)
                }.onFailure { exception ->
                    android.util.Log.e("SettingsViewModel", "Failed to load contacts", exception)
                    _contacts.postValue(emptyList())
                }
            } catch (e: Exception) {
                android.util.Log.e("SettingsViewModel", "Error loading contacts", e)
                _contacts.postValue(emptyList())
            }
        }
    }
    
    fun loadUserProfile() {
        val currentUser = auth.currentUser
        if (currentUser != null) {
            viewModelScope.launch {
                try {
                    val document = firestore.collection("user").document(currentUser.uid).get().await()
                    if (document.exists()) {
                        val profile = UserProfile(
                            userId = currentUser.uid,
                            username = document.getString("username") ?: "",
                            email = document.getString("email") ?: "",
                            mobileNumber = document.getString("mobileno") ?: ""
                        )
                        _userProfile.postValue(profile)
                    }
                } catch (e: Exception) {
                    // Handle error
                }
            }
        }
    }
    
    fun updateUserProfile(profile: UserProfile) {
        viewModelScope.launch {
            try {
                val currentUser = auth.currentUser
                if (currentUser != null) {
                    val userData = hashMapOf(
                        "username" to profile.username,
                        "email" to profile.email,
                        "mobileno" to profile.mobileNumber,
                        "updatedAt" to System.currentTimeMillis()
                    )
                    
                    firestore.collection("user").document(currentUser.uid)
                        .update(userData.toMap())
                        .await()
                    
                    _profileUpdated.postValue(true)
                    _userProfile.postValue(profile)
                }
            } catch (e: Exception) {
                _profileUpdated.postValue(false)
            }
        }
    }
    
    fun loadSOSSounds() {
        viewModelScope.launch {
            try {
                // Load sounds from local storage and Firebase
                val soundRepository = com.example.shield.data.SOSSoundRepository(getApplication())
                val result = soundRepository.getSOSSounds()
                
                if (result.isSuccess) {
                    val sounds = result.getOrNull() ?: emptyList()
                    _sosSounds.postValue(sounds)
                    
                    // Load the currently selected sound
                    loadSelectedSOSSound()
                } else {
                    android.util.Log.e("SettingsViewModel", "Failed to load SOS sounds: ${result.exceptionOrNull()}")
                    _sosSounds.postValue(emptyList())
                }
                
            } catch (e: Exception) {
                android.util.Log.e("SettingsViewModel", "Error loading SOS sounds", e)
                _sosSounds.postValue(emptyList())
            }
        }
    }
    
    private fun loadSelectedSOSSound() {
        val sharedPrefs = getApplication<Application>().getSharedPreferences("sos_prefs", Context.MODE_PRIVATE)
        val selectedSoundId = sharedPrefs.getString("selected_sos_sound", "")
        
        // Find the sound in the loaded sounds list
        val sound = _sosSounds.value?.find { it.id == selectedSoundId }
        _selectedSOSSound.postValue(sound)
    }
    
    fun selectSOSSound(sound: SOSSound) {
        viewModelScope.launch {
            try {
                val sharedPrefs = getApplication<Application>().getSharedPreferences("sos_prefs", Context.MODE_PRIVATE)
                sharedPrefs.edit().putString("selected_sos_sound", sound.id).apply()
                
                _selectedSOSSound.postValue(sound)
                _soundChanged.postValue(true)
            } catch (e: Exception) {
                android.util.Log.e("SettingsViewModel", "Error selecting SOS sound", e)
                _soundChanged.postValue(false)
            }
        }
    }
    
    fun previewSOSSound(sound: SOSSound) {
        try {
            mediaPlayer?.release()
            
            // For Firebase sounds, we need to download and play from local file
            if (sound.downloadUrl.isNotEmpty()) {
                // Use the SOSSoundManager to handle Firebase sound preview
                val soundManager = com.example.shield.service.SOSSoundManager(getApplication())
                
                // Launch a coroutine to handle the async download and play
                viewModelScope.launch {
                    try {
                        val playResult = soundManager.playSOSSound(sound.id)
                        if (!playResult) {
                            // If preview fails, show error
                            android.util.Log.e("SettingsViewModel", "Failed to preview Firebase sound")
                        }
                    } catch (e: Exception) {
                        android.util.Log.e("SettingsViewModel", "Error previewing Firebase sound", e)
                    }
                }
                return // Exit early since we're handling preview asynchronously
            } else {
                android.util.Log.w("SettingsViewModel", "Sound has no download URL")
                return
            }
        } catch (e: Exception) {
            android.util.Log.e("SettingsViewModel", "Error in previewSOSSound", e)
        }
    }
    
    fun stopSoundPreview() {
        // Stop any preview that might be playing
        try {
            mediaPlayer?.stop()
            mediaPlayer?.release()
            mediaPlayer = null
        } catch (e: Exception) {
            android.util.Log.e("SettingsViewModel", "Error stopping sound preview", e)
        }
    }
    
    fun saveCustomSound(soundUri: android.net.Uri, fileName: String) {
        viewModelScope.launch {
            try {
                // Save sound locally
                val soundRepository = com.example.shield.data.SOSSoundRepository(getApplication())
                val uploadResult = soundRepository.uploadCustomSound(soundUri, fileName) { progress ->
                    // Handle save progress if needed
                    android.util.Log.d("SettingsViewModel", "Save progress: $progress%")
                }
                
                if (uploadResult.isSuccess) {
                    val uploadedSound = uploadResult.getOrNull()
                    
                    if (uploadedSound != null) {
                        // The repository automatically sets the uploaded sound as default
                        // Update the selected sound in the ViewModel
                        _selectedSOSSound.postValue(uploadedSound)
                        
                        // Reload sounds to include the new uploaded sound
                        loadSOSSounds()
                        
                        // Post success
                        _soundChanged.postValue(true)
                    } else {
                        _soundChanged.postValue(false)
                    }
                } else {
                    android.util.Log.e("SettingsViewModel", "Failed to upload sound: ${uploadResult.exceptionOrNull()}")
                    _soundChanged.postValue(false)
                }
            } catch (e: Exception) {
                android.util.Log.e("SettingsViewModel", "Error saving custom sound", e)
                _soundChanged.postValue(false)
            }
        }
    }
    
    fun saveCustomMessage(message: String) {
        viewModelScope.launch {
            try {
                val sharedPrefs = getApplication<Application>().getSharedPreferences("sos_prefs", Context.MODE_PRIVATE)
                sharedPrefs.edit().putString("custom_message", message).apply()
                _messageSaved.postValue(true)
            } catch (e: Exception) {
                _messageSaved.postValue(false)
            }
        }
    }
    
    fun addContact(contact: Contact) {
        viewModelScope.launch {
            try {
                // Validate contact data
                if (contact.name.isBlank() || contact.phoneNumber.isBlank()) {
                    android.util.Log.w("SettingsViewModel", "Contact validation failed: empty name or phone")
                    _contactSaved.postValue(false)
                    return@launch
                }
                
                // Validate phone number format (basic validation)
                if (!contact.phoneNumber.matches(Regex("^[+]?[0-9]{10,15}$"))) {
                    android.util.Log.w("SettingsViewModel", "Contact validation failed: invalid phone format")
                    _contactSaved.postValue(false)
                    return@launch
                }
                
                android.util.Log.d("SettingsViewModel", "Adding contact: ${contact.name} - ${contact.phoneNumber}")
                val result = contactRepository.addContact(contact)
                
                if (result.isSuccess) {
                    android.util.Log.d("SettingsViewModel", "Contact added successfully, reloading contacts")
                    _contactSaved.postValue(true)
                    // Reload contacts to update the UI
                    loadContacts()
                } else {
                    android.util.Log.e("SettingsViewModel", "Failed to add contact: ${result.exceptionOrNull()}")
                    _contactSaved.postValue(false)
                }
            } catch (e: Exception) {
                android.util.Log.e("SettingsViewModel", "Error adding contact", e)
                _contactSaved.postValue(false)
            }
        }
    }
    
    fun updateContact(contact: Contact) {
        viewModelScope.launch {
            try {
                val result = contactRepository.updateContact(contact)
                if (result.isSuccess) {
                    _contactSaved.postValue(true)
                    loadContacts() // Reload contacts to update the UI
                } else {
                    _contactSaved.postValue(false)
                }
            } catch (e: Exception) {
                _contactSaved.postValue(false)
            }
        }
    }
    
    fun deleteContact(contact: Contact) {
        viewModelScope.launch {
            try {
                val result = contactRepository.deleteContact(contact.id)
                if (result.isSuccess) {
                    _contactDeleted.postValue(true)
                    loadContacts() // Reload contacts to update the UI
                } else {
                    _contactDeleted.postValue(false)
                }
            } catch (e: Exception) {
                android.util.Log.e("SettingsViewModel", "Error deleting contact", e)
                _contactDeleted.postValue(false)
            }
        }
    }
    
    fun setPrimaryContact(contactId: String) {
        viewModelScope.launch {
            try {
                contactRepository.setPrimaryContact(contactId)
                val contact = contacts.value?.find { it.id == contactId }
                _primaryContactSet.postValue(true)
            } catch (e: Exception) {
                _primaryContactSet.postValue(false)
            }
        }
    }
    
    fun logoutUser() {
        auth.signOut()
    }
    
    fun refreshContacts() {
        loadContacts()
    }
    
    fun hasEmergencyContacts(): Boolean {
        return contacts.value?.isNotEmpty() == true
    }
    
    fun loadCurrentSOSSound() {
        loadSelectedSOSSound()
        _currentSOSSound.value = _selectedSOSSound.value
    }
    
    fun updateUserProfile(username: String, mobile: String) {
        val currentProfile = _userProfile.value
        if (currentProfile != null) {
            val updatedProfile = currentProfile.copy(
                username = username,
                mobileNumber = mobile
            )
            updateUserProfile(updatedProfile)
        }
    }
    
    fun initiatePasswordChange(currentPassword: String) {
        // Simulate password change initiation
        viewModelScope.launch {
            try {
                // Here you would verify the current password
                // For now, we'll just simulate success
                _passwordChangeInitiated.postValue(true)
            } catch (e: Exception) {
                _passwordChangeInitiated.postValue(false)
            }
        }
    }
    
    fun changePassword(verificationCode: String, newPassword: String) {
        // Simulate password change
        viewModelScope.launch {
            try {
                // Here you would change the password with the verification code
                // For now, we'll just simulate success
                _passwordChanged.postValue(true)
            } catch (e: Exception) {
                _passwordChanged.postValue(false)
            }
        }
    }
    
    override fun onCleared() {
        super.onCleared()
        stopSoundPreview()
    }
} 