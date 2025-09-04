package com.example.shield.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.shield.R
import com.example.shield.data.Contact
import com.example.shield.databinding.ItemContactBinding

class ContactAdapter(
    private val onSetPrimary: (Contact) -> Unit,
    private val onEdit: (Contact) -> Unit,
    private val onDelete: (Contact) -> Unit,
    private val onEditMessage: (Contact) -> Unit
) : ListAdapter<Contact, ContactAdapter.ContactViewHolder>(ContactDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ContactViewHolder {
        val binding = ItemContactBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ContactViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ContactViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class ContactViewHolder(
        private val binding: ItemContactBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        private var isMessageExpanded = false
        
        fun bind(contact: Contact) {
            binding.tvContactName.text = contact.name
            binding.tvContactPhone.text = contact.phoneNumber
            
            // Set contact initial (first letter of name)
            val initial = if (contact.name.isNotEmpty()) {
                contact.name.first().uppercase()
            } else {
                "?"
            }
            binding.tvContactInitial.text = initial
            
            // Show/hide primary contact indicator and set primary button
            if (contact.isPrimary) {
                binding.cvPrimaryBadge.visibility = View.VISIBLE
                binding.btnSetPrimary.visibility = View.GONE
            } else {
                binding.cvPrimaryBadge.visibility = View.GONE
                binding.btnSetPrimary.visibility = View.VISIBLE
            }
            
            // Handle custom message display
            val messageText = if (contact.customMessage.isNotEmpty()) {
                contact.customMessage
            } else {
                "Default emergency message will be sent"
            }
            binding.tvCustomMessage.text = messageText
            
            // Initially hide message section
            binding.llCustomMessage.visibility = if (isMessageExpanded) View.VISIBLE else View.GONE
            
            // Update toggle button icon based on state
            val toggleIcon = if (isMessageExpanded) {
                android.R.drawable.arrow_up_float
            } else {
                android.R.drawable.arrow_down_float
            }
            binding.btnToggleMessage.setCompoundDrawablesWithIntrinsicBounds(0, 0, toggleIcon, 0)
            
            // Set up click listeners
            binding.btnToggleMessage.setOnClickListener {
                isMessageExpanded = !isMessageExpanded
                binding.llCustomMessage.visibility = if (isMessageExpanded) View.VISIBLE else View.GONE
                
                val newIcon = if (isMessageExpanded) {
                    android.R.drawable.arrow_up_float
                } else {
                    android.R.drawable.arrow_down_float
                }
                binding.btnToggleMessage.setCompoundDrawablesWithIntrinsicBounds(0, 0, newIcon, 0)
            }
            
            binding.btnEditMessage.setOnClickListener {
                onEditMessage(contact)
            }
            
            binding.btnSetPrimary.setOnClickListener {
                onSetPrimary(contact)
            }
            
            binding.btnEdit.setOnClickListener {
                onEdit(contact)
            }
            
            binding.btnDelete.setOnClickListener {
                onDelete(contact)
            }
        }
    }

    private class ContactDiffCallback : DiffUtil.ItemCallback<Contact>() {
        override fun areItemsTheSame(oldItem: Contact, newItem: Contact): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: Contact, newItem: Contact): Boolean {
            return oldItem == newItem
        }
    }
} 