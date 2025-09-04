package com.example.shield.data

data class UserProfile(
    val userId: String = "",
    val username: String = "",
    val email: String = "",
    val mobileNumber: String = "",
    val selectedSOSSoundId: String = "",
    val customMessage: String = "Emergency! I need help immediately!"
) {
    // Empty constructor for Firestore
    constructor() : this("", "", "", "", "", "")
    
    fun toMap(): Map<String, Any> {
        return mapOf(
            "userId" to userId,
            "username" to username,
            "email" to email,
            "mobileNumber" to mobileNumber,
            "selectedSOSSoundId" to selectedSOSSoundId,
            "customMessage" to customMessage
        )
    }
    
    companion object {
        fun fromMap(map: Map<String, Any>): UserProfile {
            return UserProfile(
                userId = map["userId"] as? String ?: "",
                username = map["username"] as? String ?: "",
                email = map["email"] as? String ?: "",
                mobileNumber = map["mobileNumber"] as? String ?: "",
                selectedSOSSoundId = map["selectedSOSSoundId"] as? String ?: "",
                customMessage = map["customMessage"] as? String ?: "Emergency! I need help immediately!"
            )
        }
    }
}
