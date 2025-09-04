package com.example.shield

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.EditText
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.shield.adapter.ContactAdapter
import com.example.shield.data.Contact
import com.example.shield.databinding.ActivityEmergencyContactsBinding
import com.example.shield.viewmodel.SettingsViewModel
import com.google.android.material.snackbar.Snackbar

class EmergencyContactsActivity : AppCompatActivity() {
    
    private lateinit var binding: ActivityEmergencyContactsBinding
    private lateinit var viewModel: SettingsViewModel
    private lateinit var contactAdapter: ContactAdapter
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityEmergencyContactsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        viewModel = ViewModelProvider(this)[SettingsViewModel::class.java]
        
        setupUI()
        setupObservers()
        viewModel.loadContacts()
    }
    
    private fun setupUI() {
        binding.btnBack.setOnClickListener {
            finish()
        }
        
        // Add Contact Button
        binding.btnAddContact.setOnClickListener {
            showAddContactDialog()
        }
        
        binding.btnAddFirstContact.setOnClickListener {
            showAddContactDialog()
        }
        
        // Setup RecyclerView for contacts
        contactAdapter = ContactAdapter(
            onSetPrimary = { contact -> viewModel.setPrimaryContact(contact.id) },
            onEdit = { contact -> showEditContactDialog(contact) },
            onDelete = { contact -> showDeleteContactDialog(contact) },
            onEditMessage = { contact -> showEditMessageDialog(contact) }
        )
        binding.rvContacts.apply {
            layoutManager = LinearLayoutManager(this@EmergencyContactsActivity)
            adapter = contactAdapter
        }
    }
    
    private fun setupObservers() {
        viewModel.contacts.observe(this) { contacts ->
            contactAdapter.submitList(contacts)
            binding.tvNoContacts.visibility = if (contacts.isEmpty()) View.VISIBLE else View.GONE
            binding.llEmptyState.visibility = if (contacts.isEmpty()) View.VISIBLE else View.GONE
        }
        
        viewModel.contactSaved.observe(this) { saved ->
            if (saved) {
                showSnackbar("Contact saved successfully")
            } else {
                showSnackbar("Failed to save contact")
            }
        }
        
        viewModel.contactDeleted.observe(this) { deleted ->
            if (deleted) {
                showSnackbar("Contact deleted successfully")
            } else {
                showSnackbar("Failed to delete contact")
            }
        }
        
        viewModel.primaryContactSet.observe(this) { set ->
            if (set) {
                showSnackbar("Primary contact updated")
            } else {
                showSnackbar("Failed to update primary contact")
            }
        }
    }
    
    private fun showAddContactDialog() {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_contact, null)
        val etName = dialogView.findViewById<EditText>(R.id.etContactName)
        val etPhone = dialogView.findViewById<EditText>(R.id.etContactPhone)
        val etCustomMessage = dialogView.findViewById<EditText>(R.id.etCustomMessage)
        
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.add_contact))
            .setView(dialogView)
            .setPositiveButton(getString(R.string.save)) { _, _ ->
                val name = etName.text.toString().trim()
                val phone = etPhone.text.toString().trim()
                val customMessage = etCustomMessage.text.toString().trim()
                
                if (name.isNotEmpty() && phone.isNotEmpty()) {
                    val contact = Contact(name = name, phoneNumber = phone, customMessage = customMessage)
                    viewModel.addContact(contact)
                } else {
                    showSnackbar("Please fill all fields")
                }
            }
            .setNegativeButton(getString(R.string.cancel), null)
            .show()
    }
    
    private fun showEditContactDialog(contact: Contact) {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_contact, null)
        val etName = dialogView.findViewById<EditText>(R.id.etContactName)
        val etPhone = dialogView.findViewById<EditText>(R.id.etContactPhone)
        val etCustomMessage = dialogView.findViewById<EditText>(R.id.etCustomMessage)
        
        etName.setText(contact.name)
        etPhone.setText(contact.phoneNumber)
        etCustomMessage.setText(contact.customMessage)
        
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.edit_contact))
            .setView(dialogView)
            .setPositiveButton(getString(R.string.save)) { _, _ ->
                val name = etName.text.toString().trim()
                val phone = etPhone.text.toString().trim()
                val customMessage = etCustomMessage.text.toString().trim()
                
                if (name.isNotEmpty() && phone.isNotEmpty()) {
                    val updatedContact = contact.copy(name = name, phoneNumber = phone, customMessage = customMessage)
                    viewModel.updateContact(updatedContact)
                } else {
                    showSnackbar("Please fill all fields")
                }
            }
            .setNegativeButton(getString(R.string.cancel), null)
            .show()
    }
    
    private fun showEditMessageDialog(contact: Contact) {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_edit_message, null)
        val etMessage = dialogView.findViewById<EditText>(R.id.etMessageContent)
        
        etMessage.setText(contact.customMessage)
        
        AlertDialog.Builder(this)
            .setTitle("Edit Emergency Message for ${contact.name}")
            .setView(dialogView)
            .setPositiveButton(getString(R.string.save)) { _, _ ->
                val customMessage = etMessage.text.toString().trim()
                val updatedContact = contact.copy(customMessage = customMessage)
                viewModel.updateContact(updatedContact)
            }
            .setNegativeButton(getString(R.string.cancel), null)
            .show()
    }
    
    private fun showDeleteContactDialog(contact: Contact) {
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.confirm_delete))
            .setMessage(getString(R.string.delete_contact_message))
            .setPositiveButton(getString(R.string.yes)) { _, _ ->
                viewModel.deleteContact(contact)
            }
            .setNegativeButton(getString(R.string.no), null)
            .show()
    }
    
    private fun showSnackbar(message: String) {
        Snackbar.make(binding.root, message, Snackbar.LENGTH_SHORT).show()
    }
}