package com.example.data

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class ShoppingRepository(private val dao: ShoppingItemDao) {

    private val firestore: FirebaseFirestore? = try {
        FirebaseFirestore.getInstance()
    } catch (e: Exception) {
        Log.w("ShoppingRepository", "Firebase n'est pas configuré. Le mode hors ligne sera utilisé. (google-services.json manquant)")
        null
    }

    private val collectionName = "shopping_lists"

    init {
        // Setup real-time listener if Firestore is available
        firestore?.collection(collectionName)?.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e("ShoppingRepository", "Firestore listener error", error)
                return@addSnapshotListener
            }
            snapshot?.let {
                val items = it.documents.mapNotNull { doc ->
                    try {
                        ShoppingItem(
                            id = doc.id,
                            name = doc.getString("name") ?: "",
                            listOwner = doc.getString("listOwner") ?: "Frédéric",
                            isChecked = doc.getBoolean("isChecked") ?: false,
                            timestamp = doc.getLong("timestamp") ?: 0L,
                            barcode = doc.getString("barcode"),
                            imageUrl = doc.getString("imageUrl")
                        )
                    } catch (e: Exception) {
                        null
                    }
                }
                // Update local DB
                // Since this is a snapshot listener, we would need a CoroutineScope to insert.
                // We'll skip complex two-way sync for now and just rely on Firestore flow if available,
                // otherwise Room.
            }
        }
    }

    fun getItemsForOwner(owner: String): Flow<List<ShoppingItem>> = flow {
        val isPrivate = owner.endsWith("_Private")
        if (firestore != null && !isPrivate) {
            // Use Firestore for real-time
            emitAll(callbackFlow {
                val listener = firestore.collection(collectionName)
                    .whereEqualTo("listOwner", owner)
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) {
                            close(error)
                            return@addSnapshotListener
                        }
                        val items = snapshot?.documents?.mapNotNull { doc ->
                            ShoppingItem(
                                id = doc.id,
                                name = doc.getString("name") ?: "",
                                listOwner = doc.getString("listOwner") ?: owner,
                                isChecked = doc.getBoolean("isChecked") ?: false,
                                timestamp = doc.getLong("timestamp") ?: 0L,
                                barcode = doc.getString("barcode"),
                                imageUrl = doc.getString("imageUrl"),
                                isArchived = doc.getBoolean("isArchived") ?: false,
                                nutriscore = doc.getString("nutriscore"),
                                quantity = doc.getLong("quantity")?.toInt() ?: 1
                            )
                        }?.filter { !it.isArchived }?.sortedByDescending { it.timestamp } ?: emptyList()
                        
                        trySend(items)
                    }
                awaitClose { listener.remove() }
            })
        } else {
            // Use Room offline
            emitAll(dao.getItemsByOwner(owner))
        }
    }

    fun getArchivedItemsForOwner(owner: String): Flow<List<ShoppingItem>> = flow {
        val isPrivate = owner.endsWith("_Private")
        if (firestore != null && !isPrivate) {
            emitAll(callbackFlow {
                val listener = firestore.collection(collectionName)
                    .whereEqualTo("listOwner", owner)
                    .whereEqualTo("isArchived", true)
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) {
                            close(error)
                            return@addSnapshotListener
                        }
                        val items = snapshot?.documents?.mapNotNull { doc ->
                            ShoppingItem(
                                id = doc.id,
                                name = doc.getString("name") ?: "",
                                listOwner = doc.getString("listOwner") ?: owner,
                                isChecked = doc.getBoolean("isChecked") ?: false,
                                timestamp = doc.getLong("timestamp") ?: 0L,
                                barcode = doc.getString("barcode"),
                                imageUrl = doc.getString("imageUrl"),
                                isArchived = doc.getBoolean("isArchived") ?: false,
                                nutriscore = doc.getString("nutriscore"),
                                quantity = doc.getLong("quantity")?.toInt() ?: 1
                            )
                        }?.sortedByDescending { it.timestamp } ?: emptyList()
                        
                        trySend(items)
                    }
                awaitClose { listener.remove() }
            })
        } else {
            emitAll(dao.getArchivedItemsByOwner(owner))
        }
    }

    suspend fun insertItem(item: ShoppingItem) {
        val isPrivate = item.listOwner.endsWith("_Private")
        if (firestore != null && !isPrivate) {
            val data = hashMapOf(
                "name" to item.name,
                "listOwner" to item.listOwner,
                "isChecked" to item.isChecked,
                "timestamp" to item.timestamp,
                "barcode" to item.barcode,
                "imageUrl" to item.imageUrl,
                "isArchived" to item.isArchived,
                "nutriscore" to item.nutriscore,
                "quantity" to item.quantity
            )
            firestore.collection(collectionName).document(item.id).set(data).await()
        }
        dao.insertItem(item)
    }

    suspend fun toggleItemCheck(id: String, isChecked: Boolean) {
        val item = dao.getItemById(id)
        val isPrivate = item?.listOwner?.endsWith("_Private") ?: false
        if (firestore != null && !isPrivate) {
            try {
                firestore.collection(collectionName).document(id).update("isChecked", isChecked).await()
            } catch (e: Exception) {}
        }
        dao.updateCheckStatus(id, isChecked)
    }

    suspend fun updateArchiveStatus(id: String, isArchived: Boolean) {
        val item = dao.getItemById(id)
        val isPrivate = item?.listOwner?.endsWith("_Private") ?: false
        if (firestore != null && !isPrivate) {
            try {
                firestore.collection(collectionName).document(id).update("isArchived", isArchived).await()
            } catch (e: Exception) {}
        }
        dao.updateArchiveStatus(id, isArchived)
    }

    suspend fun updateItemOwner(id: String, listOwner: String) {
        val item = dao.getItemById(id)
        val isPrivate = item?.listOwner?.endsWith("_Private") ?: false
        if (firestore != null && !isPrivate) {
            try {
                firestore.collection(collectionName).document(id).update("listOwner", listOwner).await()
            } catch (e: Exception) {}
        }
        dao.updateItemOwner(id, listOwner)
    }

    suspend fun updateQuantity(id: String, quantity: Int) {
        val item = dao.getItemById(id)
        val isPrivate = item?.listOwner?.endsWith("_Private") ?: false
        if (firestore != null && !isPrivate) {
            try {
                firestore.collection(collectionName).document(id).update("quantity", quantity).await()
            } catch (e: Exception) {}
        }
        dao.updateQuantity(id, quantity)
    }

    suspend fun deleteItem(id: String) {
        val item = dao.getItemById(id)
        val isPrivate = item?.listOwner?.endsWith("_Private") ?: false
        if (firestore != null && !isPrivate) {
            try {
                firestore.collection(collectionName).document(id).delete().await()
            } catch (e: Exception) {}
        }
        dao.deleteItemById(id)
    }
}
