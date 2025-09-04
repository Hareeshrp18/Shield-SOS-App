package com.example.shield.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

class UserProfileRepository {
    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    
    companion object {
        private const val COLLECTION_USER_PROFILES = "user_profiles"
    }
    
    suspend fun getUserProfile(): Result<UserProfile?> {
        return try {
            val userId = auth.currentUser?.uid ?: throw Exception("User not authenticated")
            
            val snapshot = firestore.collection(COLLECTION_USER_PROFILES)
                .document(userId)
                .get()
                .await()
            
            val profile = if (snapshot.exists()) {
                UserProfile.fromMap(snapshot.data ?: emptyMap())
            } else {
                null
            }
            
            Result.success(profile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    suspend fun saveUserProfile(profile: UserProfile): Result<Unit> {
        return try {
            val userId = auth.currentUser?.uid ?: throw Exception("User not authenticated")
            
            val profileWithId = profile.copy(userId = userId)
            
            firestore.collection(COLLECTION_USER_PROFILES)
                .document(userId)
                .set(profileWithId.toMap())
                .await()
            
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    suspend fun updateSOSPreferences(
        selectedSoundId: String,
        customMessage: String
    ): Result<Unit> {
        return try {
            val userId = auth.currentUser?.uid ?: throw Exception("User not authenticated")
            
            val updates = mapOf(
                "selectedSOSSoundId" to selectedSoundId,
                "customMessage" to customMessage
            )
            
            firestore.collection(COLLECTION_USER_PROFILES)
                .document(userId)
                .update(updates)
                .await()
            
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    suspend fun getSOSPreferences(): Result<Pair<String, String>> {
        return try {
            val userId = auth.currentUser?.uid ?: throw Exception("User not authenticated")
            
            val snapshot = firestore.collection(COLLECTION_USER_PROFILES)
                .document(userId)
                .get()
                .await()
            
            val selectedSoundId = snapshot.getString("selectedSOSSoundId") ?: ""
            val customMessage = snapshot.getString("customMessage") ?: "Emergency! I need help immediately!"
            
            Result.success(Pair(selectedSoundId, customMessage))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
