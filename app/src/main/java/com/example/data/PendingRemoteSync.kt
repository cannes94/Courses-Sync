package com.example.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query

/**
 * Une ligne = un item local qui doit converger vers Firestore au prochain drainage.
 *
 * Sémantique "état courant" (pas journal d'opérations) : au drainage, on relit la
 * fiche Room et on publie son état COMPLET (upsert idempotent). Si la ligne a
 * disparu de Room → suppression distante. Si elle est devenue privée → rien à envoyer.
 */
@Entity(tableName = "pending_remote_sync")
data class PendingRemoteSync(
    @PrimaryKey val itemId: String,
    val enqueuedAt: Long
)

@Dao
interface PendingRemoteSyncDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun enqueueSync(pending: PendingRemoteSync)

    @Query("SELECT itemId FROM pending_remote_sync ORDER BY enqueuedAt LIMIT :limit")
    suspend fun takePending(limit: Int): List<String>

    @Query("DELETE FROM pending_remote_sync WHERE itemId IN (:itemIds)")
    suspend fun clearPending(itemIds: List<String>)

    @Query("DELETE FROM pending_remote_sync")
    suspend fun clearAllPending(): Int
}

/** Résultat d'un passage de drainage. */
sealed interface OutboxProgress {
    object Progressed : OutboxProgress
    object Empty : OutboxProgress
    object Failed : OutboxProgress
}
