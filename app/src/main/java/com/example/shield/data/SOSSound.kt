package com.example.shield.data

import android.net.Uri

data class SOSSound(
    val id: String = "",
    val displayName: String = "",
    val fileName: String = "",
    val downloadUrl: String = "",
    val isCustom: Boolean = false,
    val userId: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val fileSize: Long = 0L,
    val duration: Int = 0 // Duration in seconds
) {
    // Empty constructor for Firestore
    constructor() : this("", "", "", "", false, "", 0L, 0L, 0)
    
    fun toMap(): Map<String, Any> {
        return mapOf(
            "id" to id,
            "displayName" to displayName,
            "fileName" to fileName,
            "downloadUrl" to downloadUrl,
            "isCustom" to isCustom,
            "userId" to userId,
            "createdAt" to createdAt,
            "fileSize" to fileSize,
            "duration" to duration
        )
    }
    
    companion object {
        fun fromMap(map: Map<String, Any>): SOSSound {
            return SOSSound(
                id = map["id"] as? String ?: "",
                displayName = map["displayName"] as? String ?: "",
                fileName = map["fileName"] as? String ?: "",
                downloadUrl = map["downloadUrl"] as? String ?: "",
                isCustom = map["isCustom"] as? Boolean ?: false,
                userId = map["userId"] as? String ?: "",
                createdAt = map["createdAt"] as? Long ?: System.currentTimeMillis(),
                fileSize = map["fileSize"] as? Long ?: 0L,
                duration = map["duration"] as? Int ?: 0
            )
        }
    }
}
