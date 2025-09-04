package com.example.shield.utils

import android.content.Context
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

class VideoStorageManager(private val context: Context) {
    
    companion object {
        private const val TAG = "VideoStorageManager"
        private const val VIDEO_FOLDER_NAME = "SOS_Videos"
    }
    
    private val videoDirectory: File by lazy {
        File(context.getExternalFilesDir(null), VIDEO_FOLDER_NAME).apply {
            if (!exists()) {
                mkdirs()
            }
        }
    }
    
    /**
     * Get all recorded SOS videos
     */
    fun getAllSOSVideos(): List<File> {
        return try {
            videoDirectory.listFiles { file ->
                file.isFile && file.name.endsWith(".mp4") && file.name.startsWith("SOS_VIDEO_")
            }?.sortedByDescending { it.lastModified() } ?: emptyList()
        } catch (e: Exception) {
            Log.e(TAG, "Error getting SOS videos", e)
            emptyList()
        }
    }
    
    /**
     * Get the most recent SOS video
     */
    fun getLatestSOSVideo(): File? {
        return getAllSOSVideos().firstOrNull()
    }
    
    /**
     * Delete a specific video file
     */
    fun deleteVideo(videoFile: File): Boolean {
        return try {
            if (videoFile.exists()) {
                val deleted = videoFile.delete()
                Log.d(TAG, "Video deleted: ${videoFile.name}, success: $deleted")
                deleted
            } else {
                Log.w(TAG, "Video file does not exist: ${videoFile.name}")
                false
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error deleting video: ${videoFile.name}", e)
            false
        }
    }
    
    /**
     * Delete all SOS videos older than specified days
     */
    fun deleteOldVideos(daysOld: Int = 7): Int {
        val cutoffTime = System.currentTimeMillis() - (daysOld * 24 * 60 * 60 * 1000L)
        var deletedCount = 0
        
        getAllSOSVideos().forEach { video ->
            if (video.lastModified() < cutoffTime) {
                if (deleteVideo(video)) {
                    deletedCount++
                }
            }
        }
        
        Log.d(TAG, "Deleted $deletedCount old videos (older than $daysOld days)")
        return deletedCount
    }
    
    /**
     * Get total size of all SOS videos in bytes
     */
    fun getTotalVideoSize(): Long {
        return getAllSOSVideos().sumOf { it.length() }
    }
    
    /**
     * Get formatted size string
     */
    fun getFormattedTotalSize(): String {
        val sizeInBytes = getTotalVideoSize()
        return when {
            sizeInBytes < 1024 -> "$sizeInBytes B"
            sizeInBytes < 1024 * 1024 -> "${sizeInBytes / 1024} KB"
            sizeInBytes < 1024 * 1024 * 1024 -> "${sizeInBytes / (1024 * 1024)} MB"
            else -> "${sizeInBytes / (1024 * 1024 * 1024)} GB"
        }
    }
    
    /**
     * Get video info including creation time
     */
    fun getVideoInfo(videoFile: File): VideoInfo? {
        return if (videoFile.exists()) {
            val timestamp = extractTimestampFromFileName(videoFile.name)
            VideoInfo(
                file = videoFile,
                fileName = videoFile.name,
                size = videoFile.length(),
                createdAt = Date(videoFile.lastModified()),
                timestamp = timestamp
            )
        } else {
            null
        }
    }
    
    private fun extractTimestampFromFileName(fileName: String): String? {
        return try {
            // Extract timestamp from filename like "SOS_VIDEO_20240810_185030.mp4"
            val timestampPart = fileName.removePrefix("SOS_VIDEO_").removeSuffix(".mp4")
            val inputFormat = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault())
            val outputFormat = SimpleDateFormat("MMM dd, yyyy HH:mm:ss", Locale.getDefault())
            val date = inputFormat.parse(timestampPart)
            date?.let { outputFormat.format(it) }
        } catch (e: Exception) {
            Log.w(TAG, "Could not extract timestamp from filename: $fileName", e)
            null
        }
    }
    
    /**
     * Check if storage has enough space for video recording
     */
    fun hasEnoughSpace(requiredSpaceMB: Long = 100): Boolean {
        return try {
            val freeSpace = videoDirectory.freeSpace / (1024 * 1024) // Convert to MB
            freeSpace >= requiredSpaceMB
        } catch (e: Exception) {
            Log.e(TAG, "Error checking storage space", e)
            false
        }
    }
    
    data class VideoInfo(
        val file: File,
        val fileName: String,
        val size: Long,
        val createdAt: Date,
        val timestamp: String?
    )
}