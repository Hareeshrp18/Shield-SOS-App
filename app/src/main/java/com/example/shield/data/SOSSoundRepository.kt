package com.example.shield.data

import android.content.Context
import android.net.Uri
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

import kotlinx.coroutines.tasks.await
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.UUID

class SOSSoundRepository(private val context: Context) {
    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    
    companion object {
        private const val COLLECTION_SOS_SOUNDS = "sos_sounds"
        private const val SOUNDS_FOLDER = "sos_sounds"
    }
    
    private fun getSoundsDirectory(): File {
        val soundsDir = File(context.filesDir, SOUNDS_FOLDER)
        if (!soundsDir.exists()) {
            soundsDir.mkdirs()
        }
        return soundsDir
    }
    
    suspend fun uploadCustomSound(
        uri: Uri,
        displayName: String,
        onProgress: (Int) -> Unit = {}
    ): Result<SOSSound> {
        return try {
            val userId = auth.currentUser?.uid ?: throw Exception("User not authenticated")
            val soundId = UUID.randomUUID().toString()
            val timestamp = System.currentTimeMillis()
            val fileName = "${soundId}_${timestamp}.mp3"
            
            android.util.Log.d("SOSSoundRepository", "Starting local save for user: $userId, file: $fileName")
            
            // Validate the URI
            if (uri.toString().isEmpty()) {
                throw Exception("Invalid file URI")
            }
            
            // Create local file
            val soundsDir = getSoundsDirectory()
            val localFile = File(soundsDir, fileName)
            
            // Copy file from URI to local storage
            var inputStream: InputStream? = null
            var outputStream: FileOutputStream? = null
            var totalBytes = 0L
            var copiedBytes = 0L
            
            try {
                inputStream = context.contentResolver.openInputStream(uri)
                    ?: throw Exception("Cannot open input stream from URI")
                
                outputStream = FileOutputStream(localFile)
                
                // Get file size for progress tracking
                totalBytes = try {
                    context.contentResolver.openAssetFileDescriptor(uri, "r")?.length ?: 0L
                } catch (e: Exception) {
                    0L
                }
                
                val buffer = ByteArray(8192)
                var bytesRead: Int
                
                while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                    outputStream.write(buffer, 0, bytesRead)
                    copiedBytes += bytesRead
                    
                    // Report progress
                    if (totalBytes > 0) {
                        val progress = ((copiedBytes * 100) / totalBytes).toInt()
                        onProgress(progress)
                    }
                }
                
                outputStream.flush()
                android.util.Log.d("SOSSoundRepository", "File saved locally: ${localFile.absolutePath}")
                
            } finally {
                inputStream?.close()
                outputStream?.close()
            }
            
            val fileSize = localFile.length()
            val localPath = localFile.absolutePath
            
            // Create SOSSound object with local path
            val sosSound = SOSSound(
                id = soundId,
                displayName = displayName,
                fileName = fileName,
                downloadUrl = localPath, // Store local path instead of download URL
                isCustom = true,
                userId = userId,
                fileSize = fileSize,
                createdAt = timestamp
            )
            
            // Save metadata locally using SharedPreferences
            saveCustomSoundMetadata(sosSound)
            
            // Automatically set this as the selected SOS sound
            val sharedPrefs = context.getSharedPreferences("sos_prefs", Context.MODE_PRIVATE)
            sharedPrefs.edit().putString("selected_sos_sound", soundId).apply()
            
            android.util.Log.d("SOSSoundRepository", "Sound saved locally and set as default")
            Result.success(sosSound)
            
        } catch (e: Exception) {
            android.util.Log.e("SOSSoundRepository", "Local save failed: ${e.message}", e)
            Result.failure(Exception("Failed to save sound locally: ${e.message}"))
        }
    }
    
    suspend fun getSOSSounds(): Result<List<SOSSound>> {
        return try {
            // Get custom sounds from local storage
            val customSounds = getCustomSoundsFromLocal()
            
            // Add default sounds
            val defaultSounds = getDefaultSounds()
            
            // Combine default and custom sounds
            val allSounds = defaultSounds + customSounds
            
            Result.success(allSounds)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    private fun getDefaultSounds(): List<SOSSound> {
        return listOf(
            SOSSound(
                id = "default_alarm_1",
                displayName = "Default Alarm",
                fileName = "default_alarm.mp3",
                downloadUrl = "system_alarm",
                isCustom = false,
                userId = "",
                fileSize = 0L,
                createdAt = 0L
            ),
            SOSSound(
                id = "default_ringtone",
                displayName = "Default Ringtone",
                fileName = "default_ringtone.mp3",
                downloadUrl = "system_ringtone",
                isCustom = false,
                userId = "",
                fileSize = 0L,
                createdAt = 0L
            ),
            SOSSound(
                id = "default_notification",
                displayName = "Default Notification",
                fileName = "default_notification.mp3",
                downloadUrl = "system_notification",
                isCustom = false,
                userId = "",
                fileSize = 0L,
                createdAt = 0L
            )
        )
    }
    
    private fun saveCustomSoundMetadata(sound: SOSSound) {
        val sharedPrefs = context.getSharedPreferences("custom_sounds", Context.MODE_PRIVATE)
        val existingSounds = getCustomSoundsFromLocal().toMutableList()
        existingSounds.add(sound)
        
        // Save each sound with a unique key
        sharedPrefs.edit().apply {
            existingSounds.forEachIndexed { index, sosSound ->
                putString("sound_${index}_id", sosSound.id)
                putString("sound_${index}_displayName", sosSound.displayName)
                putString("sound_${index}_fileName", sosSound.fileName)
                putString("sound_${index}_downloadUrl", sosSound.downloadUrl)
                putBoolean("sound_${index}_isCustom", sosSound.isCustom)
                putString("sound_${index}_userId", sosSound.userId)
                putLong("sound_${index}_fileSize", sosSound.fileSize)
                putLong("sound_${index}_createdAt", sosSound.createdAt)
            }
            putInt("sounds_count", existingSounds.size)
            apply()
        }
    }
    
    private fun getCustomSoundsFromLocal(): List<SOSSound> {
        return try {
            val sharedPrefs = context.getSharedPreferences("custom_sounds", Context.MODE_PRIVATE)
            val soundsCount = sharedPrefs.getInt("sounds_count", 0)
            
            val sounds = mutableListOf<SOSSound>()
            for (i in 0 until soundsCount) {
                try {
                    val sound = SOSSound(
                        id = sharedPrefs.getString("sound_${i}_id", "") ?: "",
                        displayName = sharedPrefs.getString("sound_${i}_displayName", "") ?: "",
                        fileName = sharedPrefs.getString("sound_${i}_fileName", "") ?: "",
                        downloadUrl = sharedPrefs.getString("sound_${i}_downloadUrl", "") ?: "",
                        isCustom = sharedPrefs.getBoolean("sound_${i}_isCustom", false),
                        userId = sharedPrefs.getString("sound_${i}_userId", "") ?: "",
                        fileSize = sharedPrefs.getLong("sound_${i}_fileSize", 0L),
                        createdAt = sharedPrefs.getLong("sound_${i}_createdAt", 0L)
                    )
                    if (sound.id.isNotEmpty()) {
                        sounds.add(sound)
                    }
                } catch (e: Exception) {
                    android.util.Log.e("SOSSoundRepository", "Error parsing sound $i from local storage", e)
                }
            }
            sounds
        } catch (e: Exception) {
            android.util.Log.e("SOSSoundRepository", "Error loading custom sounds from local storage", e)
            emptyList()
        }
    }
    
    suspend fun getSOSSound(soundId: String): Result<SOSSound?> {
        return try {
            // Get all sounds (default + custom)
            val allSounds = getSOSSounds().getOrNull() ?: emptyList()
            val sound = allSounds.find { it.id == soundId }
            
            Result.success(sound)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    suspend fun deleteSOSSound(soundId: String): Result<Unit> {
        return try {
            // Get sound details first
            val sound = getSOSSound(soundId).getOrNull() ?: throw Exception("Sound not found")
            
            if (sound.isCustom) {
                // Delete from local metadata
                val customSounds = getCustomSoundsFromLocal().toMutableList()
                customSounds.removeAll { it.id == soundId }
                
                // Clear all sound data and re-save
                val sharedPrefs = context.getSharedPreferences("custom_sounds", Context.MODE_PRIVATE)
                sharedPrefs.edit().clear().apply()
                
                // Re-save remaining sounds
                sharedPrefs.edit().apply {
                    customSounds.forEachIndexed { index, sosSound ->
                        putString("sound_${index}_id", sosSound.id)
                        putString("sound_${index}_displayName", sosSound.displayName)
                        putString("sound_${index}_fileName", sosSound.fileName)
                        putString("sound_${index}_downloadUrl", sosSound.downloadUrl)
                        putBoolean("sound_${index}_isCustom", sosSound.isCustom)
                        putString("sound_${index}_userId", sosSound.userId)
                        putLong("sound_${index}_fileSize", sosSound.fileSize)
                        putLong("sound_${index}_createdAt", sosSound.createdAt)
                    }
                    putInt("sounds_count", customSounds.size)
                    apply()
                }
                
                // Delete local file
                if (sound.downloadUrl.startsWith("/")) {
                    val localFile = File(sound.downloadUrl)
                    if (localFile.exists()) {
                        localFile.delete()
                        android.util.Log.d("SOSSoundRepository", "Deleted local file: ${localFile.absolutePath}")
                    }
                }
            }
            
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    suspend fun updateSOSSound(sound: SOSSound): Result<Unit> {
        return try {
            if (sound.isCustom) {
                // Update in local storage
                val customSounds = getCustomSoundsFromLocal().toMutableList()
                val index = customSounds.indexOfFirst { it.id == sound.id }
                
                if (index >= 0) {
                    customSounds[index] = sound
                    
                    // Clear and re-save all sounds
                    val sharedPrefs = context.getSharedPreferences("custom_sounds", Context.MODE_PRIVATE)
                    sharedPrefs.edit().clear().apply()
                    
                    sharedPrefs.edit().apply {
                        customSounds.forEachIndexed { i, sosSound ->
                            putString("sound_${i}_id", sosSound.id)
                            putString("sound_${i}_displayName", sosSound.displayName)
                            putString("sound_${i}_fileName", sosSound.fileName)
                            putString("sound_${i}_downloadUrl", sosSound.downloadUrl)
                            putBoolean("sound_${i}_isCustom", sosSound.isCustom)
                            putString("sound_${i}_userId", sosSound.userId)
                            putLong("sound_${i}_fileSize", sosSound.fileSize)
                            putLong("sound_${i}_createdAt", sosSound.createdAt)
                        }
                        putInt("sounds_count", customSounds.size)
                        apply()
                    }
                }
            }
            
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    suspend fun getLocalSoundFile(sound: SOSSound): Result<File> {
        return try {
            if (sound.isCustom && sound.downloadUrl.startsWith("/")) {
                // For custom sounds stored locally
                val localFile = File(sound.downloadUrl)
                if (localFile.exists()) {
                    Result.success(localFile)
                } else {
                    Result.failure(Exception("Local sound file not found: ${localFile.absolutePath}"))
                }
            } else if (!sound.isCustom) {
                // For default sounds, return a special marker file
                // The SOSSoundManager will handle these differently
                val tempFile = File.createTempFile("default_sound_${sound.id}", ".tmp")
                tempFile.writeText(sound.downloadUrl) // Store the URI in the temp file
                Result.success(tempFile)
            } else {
                // For backward compatibility
                val localFile = File(getSoundsDirectory(), sound.fileName)
                if (localFile.exists()) {
                    Result.success(localFile)
                } else {
                    Result.failure(Exception("Local sound file not found: ${localFile.absolutePath}"))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
