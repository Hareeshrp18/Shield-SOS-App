package com.example.shield.data

data class Contact(
    val id: String = "",
    val name: String = "",
    val phoneNumber: String = "",
    val isPrimary: Boolean = false,
    val userId: String = "",
    val customMessage: String = ""
) {
    // Empty constructor for Firestore
    constructor() : this("", "", "", false, "", "")
    
    fun toMap(): Map<String, Any> {
        return mapOf(
            "id" to id,
            "name" to name,
            "phoneNumber" to phoneNumber,
            "isPrimary" to isPrimary,
            "userId" to userId,
            "customMessage" to customMessage
        )
    }
    
    companion object {
        fun fromMap(map: Map<String, Any>): Contact {
            return Contact(
                id = map["id"] as? String ?: "",
                name = map["name"] as? String ?: "",
                phoneNumber = map["phoneNumber"] as? String ?: "",
                isPrimary = map["isPrimary"] as? Boolean ?: false,
                userId = map["userId"] as? String ?: "",
                customMessage = map["customMessage"] as? String ?: ""
            )
        }
    }
} 