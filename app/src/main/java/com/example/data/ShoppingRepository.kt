package com.example.data

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicBoolean
import com.google.firebase.firestore.FirebaseFirestoreException

/**
 * API consommée par le [com.example.ui.ShoppingViewModel] : ce que le ViewModel
 * voit du monde des données. Permet de substituer un fake en test.
 */
interface ShoppingDataSource {
    /** Notifications ponctuelles de panes de sync (aucune chaîne tant que tout va bien). */
    val syncErrors: Flow<String>

    fun getItemsForOwner(owner: String): Flow<List<ShoppingItem>>
    fun getArchivedItemsForOwner(owner: String): Flow<List<ShoppingItem>>
    suspend fun insertItem(item: ShoppingItem)
    suspend fun toggleItemCheck(id: String, isChecked: Boolean)
    suspend fun updateArchiveStatus(id: String, isArchived: Boolean)
    suspend fun updateItemOwner(id: String, listOwner: String)
    suspend fun updateQuantity(id: String, quantity: Int)
    suspend fun deleteItem(id: String)
}

class ShoppingRepository internal constructor(
    private val dao: ShoppingItemDao,
    private val remote: ShoppingRemoteStore?,
    private val pending: PendingRemoteSyncDao? = null
) : ShoppingDataSource {

    private val tag = "ShoppingRepository"

    constructor(dao: ShoppingItemDao) : this(dao, defaultShoppingRemoteStore())

    /** Événements "sync interrompue" (buffer de secours ; on ne stocke pas inutilement). */
    private val _syncErrors = MutableSharedFlow<String>(
        extraBufferCapacity = 4,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    override val syncErrors: SharedFlow<String> get() = _syncErrors

    private fun isPrivateOwner(owner: String) = owner.endsWith("_Private")

    /**
     * Traduit une panne du listener temps réel en message utilisateur : problème de
     * règles de sécurité/App Check d'un côté, simple coupure/obsolescence de l'autre.
     * Chaque panne consommée est aussi signalée au ViewModel via [syncErrors].
     */
    private fun signaleSyncInterruption(owner: String, cause: Throwable) {
        val ok = FirebaseFirestoreException.Code.PERMISSION_DENIED to
            FirebaseFirestoreException.Code.UNAUTHENTICATED
        val message = if (
            cause is FirebaseFirestoreException &&
            (cause.code == ok.first || cause.code == ok.second)
        ) {
            "Sync interrompue : accès Firestore refusé (règles de sécurité ou App Check)"
        } else {
            "Sync temps réel interrompue — la liste peut être obsolète"
        }
        Log.e(tag, "Flux temps réel arrêté pour $owner", cause)
        _syncErrors.tryEmit(message)
    }

    override fun getItemsForOwner(owner: String): Flow<List<ShoppingItem>> {
        val store = remote
        return if (store != null && !isPrivateOwner(owner)) {
            // Filet de sécurité : une erreur définitive du listener ne doit jamais
            // tuer le stateIn du ViewModel — elle est signalée à l'UI à la place.
            store.observe(owner, onlyArchived = false)
                .catch { e -> signaleSyncInterruption(owner, e) }
        } else {
            dao.getItemsByOwner(owner)
        }
    }

    override fun getArchivedItemsForOwner(owner: String): Flow<List<ShoppingItem>> {
        val store = remote
        return if (store != null && !isPrivateOwner(owner)) {
            store.observe(owner, onlyArchived = true)
                .catch { e -> signaleSyncInterruption(owner, e) }
        } else {
            dao.getArchivedItemsByOwner(owner)
        }
    }

    /**
     * Écriture distante best-effort. Hors ligne, l'attente dure jusqu'au retour du
     * serveur : elle est TOUJOURS placée APRÈS l'écriture Room et APRÈS la mise en
     * file d'attente — l'échec est journalisé, jamais absorbé au point de perdre
     * l'état local.
     */
    private suspend fun remoteWrite(what: String, block: suspend ShoppingRemoteStore.() -> Unit): Boolean {
        val store = remote ?: return false
        return try {
            block(store)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(tag, "Échec de l'écriture distante ($what)", e)
            false
        }
    }

    /** Remplit la file d'attente (uniquement s'il existe une cible distante réelle). */
    private suspend fun enqueueSync(itemId: String) {
        val queue = pending ?: return
        if (remote == null) return
        queue.enqueueSync(PendingRemoteSync(itemId, System.currentTimeMillis()))
        drainWake.trySend(Unit)
    }

    private suspend fun clearSynced(itemId: String) {
        pending?.clearPending(listOf(itemId))
    }

    override suspend fun insertItem(item: ShoppingItem) {
        dao.insertItem(item)
        if (isPrivateOwner(item.listOwner)) return
        enqueueSync(item.id)
        val written = remoteWrite("insert ${item.id}") { setItem(item) }
        if (written) clearSynced(item.id)
    }

    private suspend fun isPrivateItem(id: String): Boolean =
        dao.getItemById(id)?.listOwner?.let(::isPrivateOwner) ?: false

    /**
     * Écrit des champs distants. Le routage (privé/partagé) est décidé une seule
     * fois par l'appelant, via une lecture Room placée AVANT sa propre écriture ;
     * ce helper ne relit jamais l'état local lui-même.
     *
     * Si le document distant n'existe plus (créé hors ligne jamais envoyé, ou
     * supprimé ailleurs) et qu'une fiche Room complète existe, on répare en
     * publiant la fiche en entier — même document-id, l'upsert est idempotent.
     */
    private suspend fun pushFields(
        what: String,
        id: String,
        fields: Map<String, Any?>
    ): Boolean = remoteWrite(what) {
        try {
            updateFields(id, fields)
        } catch (missing: RemoteMissingDocumentException) {
            val row = dao.getItemById(id)
            if (row != null) setItem(row) else throw missing
        }
    }

    override suspend fun toggleItemCheck(id: String, isChecked: Boolean) {
        val isPrivate = isPrivateItem(id)
        dao.updateCheckStatus(id, isChecked)
        if (isPrivate) return
        enqueueSync(id)
        val written = pushFields("update isChecked de $id", id, mapOf("isChecked" to isChecked))
        if (written) clearSynced(id)
    }

    /**
     * Archive (ou restaure) un article : Room voit isArchived et isChecked mis à
     * jour en une seule écriture atomique, puis c'est le même état qui part distamment
     * en une seule écriture. Hors ligne, l'ordre Room -> file -> distant garantit que
     * tout le local est appliqué avant la moindre attente réseau.
     */
    override suspend fun updateArchiveStatus(id: String, isArchived: Boolean) {
        val isPrivate = isPrivateItem(id)
        dao.setArchivedAndUnchecked(id, isArchived)
        if (isPrivate) return
        enqueueSync(id)
        val written = pushFields(
            "archive $id",
            id,
            mapOf("isArchived" to isArchived, "isChecked" to false)
        )
        if (written) clearSynced(id)
    }

    /**
     * Routage décidé d'avance, AVANT l'écriture Room, à partir de l'ancien et du
     * nouveau propriétaire :
     *  - partagé  -> partagé  : update du champ listOwner
     *  - partagé  -> privé    : delete du document distant (sinon il resterait dans
     *                           une liste partagée sans y figurer)
     *  - privé    -> partagé  : publication complète du document (update ne suffit
     *                           pas : le document peut ne pas exister distamment)
     *  - privé    -> privé    : rien
     * Un article absent de Room est traité comme partagé (item lu uniquement depuis
     * Firestore sur un autre appareil). La file d'attente reprend la main si
     * l'écriture inline échoue ou meurt avec le process.
     */
    override suspend fun updateItemOwner(id: String, listOwner: String) {
        val before = dao.getItemById(id)
        val wasPrivate = before?.listOwner?.let(::isPrivateOwner) ?: false
        val willBePrivate = isPrivateOwner(listOwner)
        dao.updateItemOwner(id, listOwner)
        if (wasPrivate && willBePrivate) return // reste strictement privé

        enqueueSync(id)
        val written = when {
            !wasPrivate && !willBePrivate ->
                pushFields("move $id", id, mapOf("listOwner" to listOwner))
            !wasPrivate && willBePrivate ->
                remoteWrite("move $id") { deleteItem(id) }
            else -> {
                val item = before ?: return
                remoteWrite("move $id") { setItem(item.copy(listOwner = listOwner)) }
            }
        }
        if (written) clearSynced(id)
    }

    override suspend fun updateQuantity(id: String, quantity: Int) {
        val isPrivate = isPrivateItem(id)
        dao.updateQuantity(id, quantity)
        if (isPrivate) return
        enqueueSync(id)
        val written = pushFields("update quantity de $id", id, mapOf("quantity" to quantity))
        if (written) clearSynced(id)
    }

    override suspend fun deleteItem(id: String) {
        val isPrivate = isPrivateItem(id)
        dao.deleteItemById(id)
        if (isPrivate) return
        enqueueSync(id)
        val written = remoteWrite("delete $id") { deleteItem(id) }
        if (written) clearSynced(id)
    }

    /**
     * Un passage de drainage : pour chaque item de la file, on relit son état Room
     * COURANT et on publie la fiche complète (upsert idempotent) ; une ligne supprimée
     * de Room devient une suppression distante ; une ligne devenue privée ne doit plus
     * exister distamment (suppression du ghost). Chaque écriture réussie retire sa
     * ligne de la file ; un échec la laisse pour la prochaine tentative.
     */
    internal suspend fun drainOutboxOnce(): OutboxProgress {
        val queue = pending ?: return OutboxProgress.Empty
        if (remote == null) {
            if (queue.clearAllPending() > 0) drainWake.trySend(Unit)
            return OutboxProgress.Progressed
        }

        val ids = queue.takePending(OUTBOX_BATCH)
        if (ids.isEmpty()) return OutboxProgress.Empty

        val store = remote!!
        var someFailed = false
        for (itemId in ids) {
            val localItem = dao.getItemById(itemId)
            val done = try {
                withTimeoutOrNull(OUTBOX_WRITE_TIMEOUT_MS) {
                    when {
                        localItem != null && isPrivateOwner(localItem.listOwner) ->
                            store.deleteItem(itemId)
                        localItem != null ->
                            store.setItem(localItem)
                        else ->
                            store.deleteItem(itemId)
                    }
                } != null
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (e: Exception) {
                Log.w(tag, "Échec de la convergence distante pour $itemId", e)
                false
            }
            if (done) {
                queue.clearPending(listOf(itemId))
            } else {
                someFailed = true
            }
        }
        return if (someFailed) OutboxProgress.Failed else OutboxProgress.Progressed
    }

    /**
     * Démarre (une seule fois par process) le draineur de la file : au lancement il
     * converge le résidu des sessions précédentes, puis il vit sur ses notifications
     * (chaque mise en file l'éveille) et retente en cas d'échec réseau.
     */
    fun startOutboxDrainer() {
        if (!drainerStarted.compareAndSet(false, true)) return
        workerScope.launch { drainLoop() }
    }

    private suspend fun drainLoop() {
        while (true) {
            val progress = try {
                drainOutboxOnce()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (e: Exception) {
                Log.w(tag, "Passage de drainage interrompu", e)
                OutboxProgress.Failed
            }
            when (progress) {
                OutboxProgress.Progressed -> continue
                OutboxProgress.Empty -> drainWake.receive()
                OutboxProgress.Failed -> delay(OUTBOX_RETRY_MS)
            }
        }
    }

    companion object {
        /** Un seul draineur par process (MainActivity recrée le repository à chaque reset d'activité). */
        private val drainerStarted = AtomicBoolean(false)

        /** Scope process-lifetime du draineur : il survit aux recréations d'Activity. */
        private val workerScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        /** Conflated : une seule demande de drainage en attente suffit. */
        private val drainWake = Channel<Unit>(capacity = Channel.CONFLATED)

        private const val OUTBOX_BATCH = 25
        private const val OUTBOX_WRITE_TIMEOUT_MS = 45_000L
        private const val OUTBOX_RETRY_MS = 30_000L
    }
}
