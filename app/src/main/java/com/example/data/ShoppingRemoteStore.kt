package com.example.data

import android.util.Log
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Levée quand un champ est mis à jour sur un document distant inexistant :
 * contexte « item créé hors ligne jamais envoyé » ou supprimé sur un autre appareil.
 * Le repository l'exploite pour réparer via un upsert complet quand la fiche locale existe.
 */
class RemoteMissingDocumentException(message: String) : Exception(message)

/**
 * Point d'accès distant (Firestore) pour les listes partagées.
 * Les listes dont le propriétaire finit par "_Private" ne passent jamais ici.
 */
interface ShoppingRemoteStore {
    fun observe(owner: String, onlyArchived: Boolean): Flow<List<ShoppingItem>>
    suspend fun setItem(item: ShoppingItem)
    suspend fun updateFields(id: String, fields: Map<String, Any?>)
    suspend fun deleteItem(id: String)
}

private const val TAG = "ShoppingRemoteStore"
private const val COLLECTION = "shopping_lists"

private fun DocumentSnapshot.toShoppingItem(defaultOwner: String) = ShoppingItem(
    id = id,
    name = getString("name") ?: "",
    listOwner = getString("listOwner") ?: defaultOwner,
    isChecked = getBoolean("isChecked") ?: false,
    timestamp = getLong("timestamp") ?: 0L,
    barcode = getString("barcode"),
    imageUrl = getString("imageUrl"),
    isArchived = getBoolean("isArchived") ?: false,
    nutriscore = getString("nutriscore"),
    quantity = getLong("quantity")?.toInt() ?: 1
)

private fun ShoppingItem.toDocument() = mapOf(
    "name" to name,
    "listOwner" to listOwner,
    "isChecked" to isChecked,
    "timestamp" to timestamp,
    "barcode" to barcode,
    "imageUrl" to imageUrl,
    "isArchived" to isArchived,
    "nutriscore" to nutriscore,
    "quantity" to quantity
)

/**
 * Instance distante par défaut : null quand Firebase n'est pas configuré
 * (google-services.json absent). Partagée par le repository et le draineur de la
 * file d'attente pour que tout le monde parle du même Firestore.
 */
fun defaultShoppingRemoteStore(): ShoppingRemoteStore? = try {
    FirestoreShoppingRemoteStore(FirebaseFirestore.getInstance())
} catch (e: Exception) {
    Log.w(TAG, "Firebase n'est pas configuré. Le mode hors ligne sera utilisé. (google-services.json manquant)")
    null
}

/**
 * Établissement du listener brut. Un snapshot listener Firestore est TERMINÉ par le
 * SDK dès qu'il remonte une erreur : on referme donc le flux et c'est
 * [retryWithReset] (côté appelant) qui re-souscrit un nouveau listener. Les
 * micro-coupures réseau, elles, sont gérées par le SDK lui-même.
 */
private fun observeListener(
    db: FirebaseFirestore,
    owner: String,
    onlyArchived: Boolean
): Flow<List<ShoppingItem>> = callbackFlow {
    var query: Query = db.collection(COLLECTION).whereEqualTo("listOwner", owner)
    if (onlyArchived) query = query.whereEqualTo("isArchived", true)

    val registration = query.addSnapshotListener { snapshot, error ->
        if (error != null) {
            close(error)
            return@addSnapshotListener
        }
        if (snapshot == null) return@addSnapshotListener
        val docs = snapshot.documents.map { it.toShoppingItem(owner) }
        val items = (if (onlyArchived) docs else docs.filter { !it.isArchived })
            .sortedByDescending { it.timestamp }
        trySend(items)
    }
    awaitClose { registration.remove() }
}

class FirestoreShoppingRemoteStore(private val db: FirebaseFirestore) : ShoppingRemoteStore {

    override fun observe(owner: String, onlyArchived: Boolean): Flow<List<ShoppingItem>> =
        retryWithReset(
            base = { observeListener(db, owner, onlyArchived) },
            isFatal = { FirestoreRetryPolicy.isFatal(it) },
            backoffMs = { attempt -> FirestoreRetryPolicy.backoffMs(attempt) },
            onRetry = { cause, waitMs ->
                Log.w(TAG, "Listener Firestore interrompu, nouvelle tentative dans ${waitMs}ms", cause)
            }
        )

    override suspend fun setItem(item: ShoppingItem) {
        db.collection(COLLECTION).document(item.id).set(item.toDocument()).await()
    }

    override suspend fun updateFields(id: String, fields: Map<String, Any?>) {
        try {
            db.collection(COLLECTION).document(id).update(fields).await()
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                throw RemoteMissingDocumentException("document absent pour $id")
            }
            throw e
        }
    }

    override suspend fun deleteItem(id: String) {
        db.collection(COLLECTION).document(id).delete().await()
    }
}
