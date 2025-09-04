package com.example.shield

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.shield.adapter.VideoAdapter
import com.example.shield.databinding.ActivitySosVideosBinding
import com.example.shield.utils.VideoStorageManager
import com.google.android.material.snackbar.Snackbar
import java.io.File

class SOSVideosActivity : AppCompatActivity() {
    
    private lateinit var binding: ActivitySosVideosBinding
    private lateinit var videoStorageManager: VideoStorageManager
    private lateinit var videoAdapter: VideoAdapter
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySosVideosBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        videoStorageManager = VideoStorageManager(this)
        
        setupUI()
        loadVideos()
    }
    
    private fun setupUI() {
        binding.btnBack.setOnClickListener {
            finish()
        }
        
        binding.btnCleanupOldVideos.setOnClickListener {
            showCleanupConfirmationDialog()
        }
        
        // Setup RecyclerView
        videoAdapter = VideoAdapter(
            onPlayVideo = { videoFile -> playVideo(videoFile) },
            onShareVideo = { videoFile -> shareVideo(videoFile) },
            onDeleteVideo = { videoFile -> showDeleteConfirmationDialog(videoFile) }
        )
        
        binding.rvVideos.apply {
            layoutManager = LinearLayoutManager(this@SOSVideosActivity)
            adapter = videoAdapter
        }
    }
    
    private fun loadVideos() {
        val videos = videoStorageManager.getAllSOSVideos()
        
        // Update storage info
        binding.tvVideoCount.text = videos.size.toString()
        binding.tvTotalSize.text = videoStorageManager.getFormattedTotalSize()
        
        // Update RecyclerView
        videoAdapter.submitList(videos)
        
        // Show/hide empty state
        if (videos.isEmpty()) {
            binding.rvVideos.visibility = View.GONE
            binding.llEmptyState.visibility = View.VISIBLE
        } else {
            binding.rvVideos.visibility = View.VISIBLE
            binding.llEmptyState.visibility = View.GONE
        }
    }
    
    private fun playVideo(videoFile: File) {
        try {
            val videoUri = FileProvider.getUriForFile(
                this,
                "${packageName}.fileprovider",
                videoFile
            )
            
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(videoUri, "video/mp4")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            
            if (intent.resolveActivity(packageManager) != null) {
                startActivity(intent)
            } else {
                showSnackbar("No video player app found")
            }
        } catch (e: Exception) {
            showSnackbar("Error opening video: ${e.message}")
        }
    }
    
    private fun shareVideo(videoFile: File) {
        try {
            val videoUri = FileProvider.getUriForFile(
                this,
                "${packageName}.fileprovider",
                videoFile
            )
            
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "video/mp4"
                putExtra(Intent.EXTRA_STREAM, videoUri)
                putExtra(Intent.EXTRA_SUBJECT, "SOS Emergency Video")
                putExtra(Intent.EXTRA_TEXT, "Emergency video recorded by Shield app on ${getVideoDateString(videoFile)}")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            
            val chooserIntent = Intent.createChooser(shareIntent, "Share SOS Video")
            if (chooserIntent.resolveActivity(packageManager) != null) {
                startActivity(chooserIntent)
            } else {
                showSnackbar("No apps available to share video")
            }
        } catch (e: Exception) {
            showSnackbar("Error sharing video: ${e.message}")
        }
    }
    
    private fun getVideoDateString(videoFile: File): String {
        return try {
            val videoInfo = videoStorageManager.getVideoInfo(videoFile)
            videoInfo?.timestamp ?: "Unknown date"
        } catch (e: Exception) {
            "Unknown date"
        }
    }
    
    private fun showDeleteConfirmationDialog(videoFile: File) {
        val videoInfo = videoStorageManager.getVideoInfo(videoFile)
        
        AlertDialog.Builder(this)
            .setTitle("Delete Video")
            .setMessage("Are you sure you want to delete this video?\n\n${videoInfo?.fileName}\nCreated: ${videoInfo?.timestamp}")
            .setPositiveButton("Delete") { _, _ ->
                deleteVideo(videoFile)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
    
    private fun deleteVideo(videoFile: File) {
        if (videoStorageManager.deleteVideo(videoFile)) {
            showSnackbar("Video deleted successfully")
            loadVideos() // Refresh the list
        } else {
            showSnackbar("Failed to delete video")
        }
    }
    
    private fun showCleanupConfirmationDialog() {
        AlertDialog.Builder(this)
            .setTitle("Clean Old Videos")
            .setMessage("This will delete all videos older than 7 days. Are you sure?")
            .setPositiveButton("Clean Up") { _, _ ->
                cleanupOldVideos()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
    
    private fun cleanupOldVideos() {
        val deletedCount = videoStorageManager.deleteOldVideos(7)
        showSnackbar("Deleted $deletedCount old videos")
        loadVideos() // Refresh the list
    }
    
    private fun showSnackbar(message: String) {
        Snackbar.make(binding.root, message, Snackbar.LENGTH_SHORT).show()
    }
    
    override fun onResume() {
        super.onResume()
        loadVideos() // Refresh when returning to the activity
    }
}