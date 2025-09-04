package com.example.shield.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.shield.data.SOSSound
import com.example.shield.databinding.ItemSosSoundBinding
import java.text.DecimalFormat

class SOSSoundAdapter(
    private val onPreviewClick: (SOSSound) -> Unit,
    private val onSoundSelected: (SOSSound) -> Unit
) : ListAdapter<SOSSound, SOSSoundAdapter.SOSSoundViewHolder>(SOSSoundDiffCallback()) {

    private var selectedSoundId: String = ""

    fun setSelectedSound(soundId: String) {
        selectedSoundId = soundId
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SOSSoundViewHolder {
        val binding = ItemSosSoundBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return SOSSoundViewHolder(binding)
    }

    override fun onBindViewHolder(holder: SOSSoundViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class SOSSoundViewHolder(
        private val binding: ItemSosSoundBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(sound: SOSSound) {
            binding.tvSoundName.text = sound.displayName
            
            // Show sound type
            binding.tvSoundDescription.text = "Custom Sound"
            
            // Show file details
            val fileSize = formatFileSize(sound.fileSize)
            val duration = if (sound.duration > 0) "${sound.duration}s" else "Unknown duration"
            binding.tvSoundDetails.text = "$fileSize • $duration"
            
            binding.rbSelected.isChecked = sound.id == selectedSoundId

            binding.btnPreview.setOnClickListener {
                onPreviewClick(sound)
            }

            binding.root.setOnClickListener {
                selectedSoundId = sound.id
                onSoundSelected(sound)
                notifyDataSetChanged()
            }

            binding.rbSelected.setOnClickListener {
                selectedSoundId = sound.id
                onSoundSelected(sound)
                notifyDataSetChanged()
            }
        }
        
        private fun formatFileSize(bytes: Long): String {
            if (bytes <= 0) return "0 B"
            val units = arrayOf("B", "KB", "MB", "GB")
            val digitGroups = (Math.log10(bytes.toDouble()) / Math.log10(1024.0)).toInt()
            val df = DecimalFormat("#,##0.#")
            return "${df.format(bytes / Math.pow(1024.0, digitGroups.toDouble()))} ${units[digitGroups]}"
        }
    }

    private class SOSSoundDiffCallback : DiffUtil.ItemCallback<SOSSound>() {
        override fun areItemsTheSame(oldItem: SOSSound, newItem: SOSSound): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: SOSSound, newItem: SOSSound): Boolean {
            return oldItem == newItem
        }
    }
}
