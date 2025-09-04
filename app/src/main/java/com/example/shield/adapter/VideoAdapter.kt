package com.example.shield.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.shield.databinding.ItemVideoBinding
import com.example.shield.utils.VideoStorageManager
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

class VideoAdapter(
    private val onPlayVideo: (File) -> Unit,
    private val onShareVideo: (File) -> Unit,
    private val onDeleteVideo: (File) -> Unit
) : ListAdapter<File, VideoAdapter.VideoViewHolder>(VideoDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VideoViewHolder {
        val binding = ItemVideoBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return VideoViewHolder(binding)
    }

    override fun onBindViewHolder(holder: VideoViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class VideoViewHolder(
        private val binding: ItemVideoBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(videoFile: File) {
            // Set video name
            binding.tvVideoName.text = videoFile.name
            
            // Set video date
            val date = Date(videoFile.lastModified())
            val dateFormat = SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault())
            binding.tvVideoDate.text = dateFormat.format(date)
            
            // Set video size
            val sizeInMB = videoFile.length() / (1024.0 * 1024.0)
            binding.tvVideoSize.text = String.format("%.1f MB", sizeInMB)
            
            // Set click listeners
            binding.btnPlayVideo.setOnClickListener {
                onPlayVideo(videoFile)
            }
            
            binding.btnShareVideo.setOnClickListener {
                onShareVideo(videoFile)
            }
            
            binding.btnDeleteVideo.setOnClickListener {
                onDeleteVideo(videoFile)
            }
        }
    }

    private class VideoDiffCallback : DiffUtil.ItemCallback<File>() {
        override fun areItemsTheSame(oldItem: File, newItem: File): Boolean {
            return oldItem.absolutePath == newItem.absolutePath
        }

        override fun areContentsTheSame(oldItem: File, newItem: File): Boolean {
            return oldItem.lastModified() == newItem.lastModified() && 
                   oldItem.length() == newItem.length()
        }
    }
}