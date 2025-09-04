package com.example.shield.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.util.UUID

class ContactRepository {
    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    
    companion object {
        private const val COLLECTION_CONTACTS = "contacts"
    }
    
    suspend fun getAllContacts(): Result<List<Contact>> {
        return try {
            val userId = auth.currentUser?.uid ?: throw Exception("User not authenticated")
            android.util.Log.d("ContactRepository", "Loading contacts for user: $userId")
            
            val snapshot = firestore.collection(COLLECTION_CONTACTS)
                .whereEqualTo("userId", userId)
                .get()
                .await()
            
            android.util.Log.d("ContactRepository", "Found ${snapshot.documents.size} documents")
            
            val contacts = snapshot.documents.mapNotNull { doc ->
                try {
                    android.util.Log.d("ContactRepository", "Processing document: ${doc.id}")
                    android.util.Log.d("ContactRepository", "Document data: ${doc.data}")
                    Contact.fromMap(doc.data ?: emptyMap())
                } catch (e: Exception) {
                    android.util.Log.e("ContactRepository", "Error parsing contact document", e)
                    null
                }
            }.sortedBy { it.name } // Sort locally instead of using Firestore orderBy
            
            android.util.Log.d("ContactRepository", "Successfully parsed ${contacts.size} contacts")
            Result.success(contacts)
        } catch (e: Exception) {
            android.util.Log.e("ContactRepository", "Error loading contacts", e)
            Result.failure(e)
        }
    }
    
    suspend fun addContact(contact: Contact): Result<Unit> {
        return try {
            val userId = auth.currentUser?.uid ?: throw Exception("User not authenticated")
            
            val contactWithId = contact.copy(
                id = contact.id.ifEmpty { UUID.randomUUID().toString() },
                userId = userId
            )
            
            firestore.collection(COLLECTION_CONTACTS)
                .document(contactWithId.id)
                .set(contactWithId.toMap())
                .await()
            
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    suspend fun updateContact(contact: Contact): Result<Unit> {
        return try {
            firestore.collection(COLLECTION_CONTACTS)
                .document(contact.id)
                .set(contact.toMap())
                .await()
            
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    suspend fun deleteContact(contactId: String): Result<Unit> {
        return try {
            firestore.collection(COLLECTION_CONTACTS)
                .document(contactId)
                .delete()
                .await()
            
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    suspend fun getPrimaryContact(): Contact? {
        return try {
            val userId = auth.currentUser?.uid ?: return null
            
            val snapshot = firestore.collection(COLLECTION_CONTACTS)
                .whereEqualTo("userId", userId)
                .whereEqualTo("isPrimary", true)
                .limit(1)
                .get()
                .await()
            
            if (!snapshot.isEmpty) {
                Contact.fromMap(snapshot.documents.first().data ?: emptyMap())
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }
    
    suspend fun setPrimaryContact(contactId: String): Result<Unit> {
        return try {
            val userId = auth.currentUser?.uid ?: throw Exception("User not authenticated")
            
            // First, remove primary flag from all contacts
            val allContacts = getAllContacts().getOrNull() ?: emptyList()
            allContacts.forEach { contact ->
                if (contact.isPrimary) {
                    updateContact(contact.copy(isPrimary = false))
                }
            }
            
            // Set the new primary contact
            val contact = allContacts.find { it.id == contactId }
            contact?.let {
                updateContact(it.copy(isPrimary = true))
            }
            
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
} 