package com.example.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

private class FakeRemoteStore : ShoppingRemoteStore {
    val setCalls = mutableListOf<ShoppingItem>()
    val updateCalls = mutableListOf<Pair<String, Map<String, Any?>>>()
    val deleteCalls = mutableListOf<String>()

    /** Quand positionnée, toute opération lève et n'est pas enregistrée. */
    var failure: Exception? = null

    /** Échec ciblé de updateFields seulement (p.ex. document distant absent). */
    var updateFailure: Exception? = null

    fun reset() {
        setCalls.clear()
        updateCalls.clear()
        deleteCalls.clear()
    }

    override fun observe(owner: String, onlyArchived: Boolean): Flow<List<ShoppingItem>> =
        flow { emit(emptyList<ShoppingItem>()) }

    override suspend fun setItem(item: ShoppingItem) {
        failure?.let { throw it }
        setCalls += item
    }

    override suspend fun updateFields(id: String, fields: Map<String, Any?>) {
        updateFailure?.let { throw it }
        failure?.let { throw it }
        updateCalls += id to fields
    }

    override suspend fun deleteItem(id: String) {
        failure?.let { throw it }
        deleteCalls += id
    }
}

private class FakePendingRemoteSyncDao : PendingRemoteSyncDao {
    val rows = LinkedHashMap<String, Long>()
    val cleared = mutableListOf<String>()

    override suspend fun enqueueSync(pending: PendingRemoteSync) {
        if (!rows.containsKey(pending.itemId)) rows[pending.itemId] = pending.enqueuedAt
    }

    override suspend fun takePending(limit: Int): List<String> =
        rows.keys.take(limit).toList()

    override suspend fun clearPending(itemIds: List<String>) {
        itemIds.forEach { if (rows.remove(it) != null) cleared += it }
    }

    override suspend fun clearAllPending(): Int {
        val count = rows.size
        rows.clear()
        return count
    }
}

/**
 * Matrice de routage Room/Firestore du repository.
 *
 * Convention : les items dont le propriétaire finit par "_Private" sont locaux,
 * les items partagés partent vers Firestore APRÈS l'écriture Room.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class ShoppingRepositoryTest {

    private lateinit var database: AppDatabase
    private lateinit var dao: ShoppingItemDao
    private lateinit var remote: FakeRemoteStore
    private lateinit var repository: ShoppingRepository

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        ).allowMainThreadQueries().build()
        dao = database.shoppingItemDao()
        remote = FakeRemoteStore()
        repository = ShoppingRepository(dao, remote)
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun item(
        name: String,
        owner: String = "Frédéric",
        isChecked: Boolean = false,
        isArchived: Boolean = false,
        quantity: Int = 1
    ) = ShoppingItem(
        id = name,
        name = name,
        listOwner = owner,
        isChecked = isChecked,
        isArchived = isArchived,
        quantity = quantity,
        timestamp = 10_000L
    )

    @Test
    fun `ajout d'un article partagé écrit Room puis Firestore`() = runTest {
        val jambon = item("Jambon")

        repository.insertItem(jambon)

        assertEquals("Jambon", dao.getItemById("Jambon")!!.name)
        assertEquals(listOf(jambon), remote.setCalls.toList())
    }

    @Test
    fun `ajout d'un article privé n'écrit pas Firestore`() = runTest {
        repository.insertItem(item("Secret", owner = "Frédéric_Private"))

        assertNotNull(dao.getItemById("Secret"))
        assertTrue(remote.setCalls.isEmpty())
    }

    @Test
    fun `cocher un article partagé met à jour Room puis Firestore`() = runTest {
        repository.insertItem(item("Lait"))
        remote.reset()

        repository.toggleItemCheck("Lait", true)

        assertTrue(dao.getItemById("Lait")!!.isChecked)
        assertEquals(
            listOf("Lait" to mapOf<String, Any?>("isChecked" to true)),
            remote.updateCalls.toList()
        )
    }

    @Test
    fun `cocher un article absent de Room (créé sur un autre appareil) met à jour Firestore`() = runTest {
        repository.toggleItemCheck("Distante", true)

        assertNull(dao.getItemById("Distante"))
        assertEquals(
            listOf("Distante" to mapOf<String, Any?>("isChecked" to true)),
            remote.updateCalls.toList()
        )
    }

    @Test
    fun `cocher un article privé ne met pas à jour Firestore`() = runTest {
        repository.insertItem(item("Secret", owner = "Frédéric_Private"))
        remote.reset()

        repository.toggleItemCheck("Secret", true)

        assertTrue(dao.getItemById("Secret")!!.isChecked)
        assertTrue(remote.updateCalls.isEmpty())
    }

    @Test
    fun `archiver un article partagé décoche en Room et met à jour les deux champs en une écriture Firestore`() = runTest {
        repository.insertItem(item("Pain", isChecked = true))
        remote.reset()

        repository.updateArchiveStatus("Pain", true)

        val archived = dao.getItemById("Pain")!!
        assertTrue(archived.isArchived)
        assertFalse(archived.isChecked)
        assertEquals(
            listOf("Pain" to mapOf<String, Any?>("isArchived" to true, "isChecked" to false)),
            remote.updateCalls.toList()
        )
    }

    @Test
    fun `restaurer un article partagé met à jour les deux champs en une écriture Firestore`() = runTest {
        repository.insertItem(item("Pain", isChecked = true))
        repository.updateArchiveStatus("Pain", true)
        remote.reset()

        repository.updateArchiveStatus("Pain", false)

        val restored = dao.getItemById("Pain")!!
        assertFalse(restored.isArchived)
        assertFalse(restored.isChecked)
        assertEquals(
            listOf("Pain" to mapOf<String, Any?>("isArchived" to false, "isChecked" to false)),
            remote.updateCalls.toList()
        )
    }

    @Test
    fun `archiver un article privé ne met pas à jour Firestore`() = runTest {
        repository.insertItem(item("Secret", owner = "Frédéric_Private"))
        remote.reset()

        repository.updateArchiveStatus("Secret", true)

        assertTrue(dao.getItemById("Secret")!!.isArchived)
        assertTrue(remote.updateCalls.isEmpty())
    }

    @Test
    fun `maj d'un champ dont le document distant est absent recrée la fiche complète`() = runTest {
        repository.insertItem(item("Yaourt"))
        remote.reset()
        remote.updateFailure = RemoteMissingDocumentException("Yaourt absent du serveur")

        repository.toggleItemCheck("Yaourt", true)

        assertEquals(true, dao.getItemById("Yaourt")!!.isChecked)
        // Le doc n'existait plus : publication complète depuis la fiche Room à jour
        val healed = remote.setCalls.single()
        assertEquals("Yaourt", healed.id)
        assertEquals(true, healed.isChecked)
        assertTrue(remote.updateCalls.isEmpty())
    }

    @Test
    fun `champ sur doc distant absent sans fiche Room ne tente pas de publication`() = runTest {
        remote.updateFailure = RemoteMissingDocumentException("Distante absent du serveur")

        repository.toggleItemCheck("Distante", true)

        // Aucune fiche locale complète → impossible d'upscaler proprement, on s'arrête là
        assertTrue(remote.setCalls.isEmpty())
        assertTrue(remote.updateCalls.isEmpty())
    }

    @Test
    fun `échec Firestore n'empêche pas l'état local`() = runTest {
        remote.failure = RuntimeException("réseau coupé")

        repository.insertItem(item("Café"))
        repository.toggleItemCheck("Café", true)

        val saved = dao.getItemById("Café")!!
        assertTrue(saved.isChecked)
    }

    @Test
    fun `déplacer un article partagé vers l'autre propriétaire met à jour Firestore`() = runTest {
        repository.insertItem(item("Oeufs"))
        remote.reset()

        repository.updateItemOwner("Oeufs", "Hélène")

        assertEquals("Hélène", dao.getItemById("Oeufs")!!.listOwner)
        assertEquals(
            listOf("Oeufs" to mapOf<String, Any?>("listOwner" to "Hélène")),
            remote.updateCalls.toList()
        )
        assertTrue(remote.deleteCalls.isEmpty())
    }

    @Test
    fun `déplacer un article partagé en privé supprime le document distant sans le mettre à jour`() = runTest {
        repository.insertItem(item("Oeufs"))
        remote.reset()

        repository.updateItemOwner("Oeufs", "Hélène_Private")

        assertEquals("Hélène_Private", dao.getItemById("Oeufs")!!.listOwner)
        assertEquals(listOf("Oeufs"), remote.deleteCalls.toList())
        assertTrue(remote.updateCalls.isEmpty())
    }

    @Test
    fun `déplacer un article privé vers le partagé publie le document distant`() = runTest {
        repository.insertItem(item("Secret", owner = "Frédéric_Private"))
        remote.reset()

        repository.updateItemOwner("Secret", "Hélène")

        assertEquals("Hélène", dao.getItemById("Secret")!!.listOwner)
        val published = remote.setCalls.single()
        assertEquals("Secret", published.id)
        assertEquals("Hélène", published.listOwner)
        assertTrue(remote.updateCalls.isEmpty())
        assertTrue(remote.deleteCalls.isEmpty())
    }

    @Test
    fun `déplacer un article absent de Room (créé sur un autre appareil) vers privé supprime le document distant`() = runTest {
        repository.updateItemOwner("Distante", "Hélène_Private")

        assertEquals(listOf("Distante"), remote.deleteCalls.toList())
        assertTrue(remote.updateCalls.isEmpty())
    }

    @Test
    fun `changer la quantité d'un article partagé met à jour Firestore`() = runTest {
        repository.insertItem(item("Yaourt"))
        remote.reset()

        repository.updateQuantity("Yaourt", 3)

        assertEquals(3, dao.getItemById("Yaourt")!!.quantity)
        assertEquals(
            listOf("Yaourt" to mapOf<String, Any?>("quantity" to 3)),
            remote.updateCalls.toList()
        )
    }

    @Test
    fun `supprimer un article partagé supprime aussi le document distant`() = runTest {
        repository.insertItem(item("Crème"))
        remote.reset()

        repository.deleteItem("Crème")

        assertNull(dao.getItemById("Crème"))
        assertEquals(listOf("Crème"), remote.deleteCalls.toList())
    }

    @Test
    fun `supprimer un article privé ne touche pas Firestore`() = runTest {
        repository.insertItem(item("Secret", owner = "Frédéric_Private"))
        remote.reset()

        repository.deleteItem("Secret")

        assertNull(dao.getItemById("Secret"))
        assertTrue(remote.deleteCalls.isEmpty())
    }

    @Test
    fun `une panne définitive du listener remonte comme message de sync`() = runTest {
        val broken = object : ShoppingRemoteStore {
            override fun observe(owner: String, onlyArchived: Boolean): Flow<List<ShoppingItem>> =
                flow {
                    throw FirebaseFirestoreException(
                        "règles",
                        FirebaseFirestoreException.Code.PERMISSION_DENIED
                    )
                }
            override suspend fun setItem(item: ShoppingItem) = Unit
            override suspend fun updateFields(id: String, fields: Map<String, Any?>) = Unit
            override suspend fun deleteItem(id: String) = Unit
        }
        val repo = ShoppingRepository(dao, broken, FakePendingRemoteSyncDao())
        val received = mutableListOf<String>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            repo.syncErrors.collect { received += it }
        }

        // la panne frappe dès la souscription au flux d'items partagés
        repo.getItemsForOwner("Frédéric").firstOrNull()

        assertTrue("attendu au moins un message de sync, obtenu $received", received.isNotEmpty())
        assertTrue(received.single().contains("refusé"))
    }

    // ---- file d'attente de synchronisation (outbox) ----

    private fun repositoryWithOutbox(pending: FakePendingRemoteSyncDao) =
        ShoppingRepository(dao, remote, pending)

    @Test
    fun `écriture partagée met l'item en file et le consomme après succès inline`() = runTest {
        val pending = FakePendingRemoteSyncDao()
        val repo = repositoryWithOutbox(pending)

        repo.insertItem(item("Jambon"))

        // l'écriture inline a réussi : la ligne est consommée immédiatement,
        // la file ne repart pas dans un état sale
        assertEquals(listOf("Jambon"), pending.cleared.toList())
        assertTrue(pending.rows.isEmpty())
    }

    @Test
    fun `écritures privées ne remplissent pas la file`() = runTest {
        val pending = FakePendingRemoteSyncDao()
        val repo = repositoryWithOutbox(pending)

        repo.insertItem(item("Secret", owner = "Frédéric_Private"))
        repo.toggleItemCheck("Secret", true)
        repo.updateArchiveStatus("Secret", true)
        repo.updateQuantity("Secret", 2)
        repo.updateItemOwner("Secret", "Hélène_Private")
        repo.deleteItem("Secret")

        assertTrue(pending.rows.isEmpty())
    }

    @Test
    fun `écriture distante échouée reste en file et le draineur la fait converger`() = runTest {
        val pending = FakePendingRemoteSyncDao()
        val repo = repositoryWithOutbox(pending)

        remote.failure = RuntimeException("hors ligne")
        repo.insertItem(item("Jambon"))

        assertEquals(listOf("Jambon"), pending.rows.keys.toList())
        assertTrue(pending.cleared.isEmpty())

        remote.failure = null
        assertEquals(OutboxProgress.Progressed, repo.drainOutboxOnce())

        val synced = remote.setCalls.single()
        assertEquals("Jambon", synced.id)
        assertEquals(listOf("Jambon"), pending.cleared.toList())
    }

    @Test
    fun `un article devenu privé est consommé par suppression du document distant`() = runTest {
        val pending = FakePendingRemoteSyncDao()
        val repo = repositoryWithOutbox(pending)

        repo.insertItem(item("Jambon"))
        pending.rows.clear(); pending.cleared.clear()

        remote.failure = RuntimeException("hors ligne")
        repo.updateItemOwner("Jambon", "Hélène_Private")
        assertEquals(listOf("Jambon"), pending.rows.keys.toList())

        remote.failure = null
        assertEquals(OutboxProgress.Progressed, repo.drainOutboxOnce())

        // le "ghost" partagé est supprimé du serveur, l'item reste privé en local
        assertEquals(listOf("Jambon"), remote.deleteCalls.toList())
        assertEquals("Hélène_Private", dao.getItemById("Jambon")!!.listOwner)
        assertEquals(listOf("Jambon"), pending.cleared.toList())
    }

    @Test
    fun `suppression partagée hors ligne converge par suppression distante`() = runTest {
        val pending = FakePendingRemoteSyncDao()
        val repo = repositoryWithOutbox(pending)

        repo.insertItem(item("Crème"))
        pending.rows.clear(); pending.cleared.clear()

        remote.failure = RuntimeException("hors ligne")
        repo.deleteItem("Crème")
        assertNull(dao.getItemById("Crème"))
        assertEquals(listOf("Crème"), pending.rows.keys.toList())

        remote.failure = null
        assertEquals(OutboxProgress.Progressed, repo.drainOutboxOnce())

        assertEquals(listOf("Crème"), remote.deleteCalls.toList())
        assertEquals(listOf("Crème"), pending.cleared.toList())
    }

    @Test
    fun `drain sur file vide ne fait rien`() = runTest {
        val repo = repositoryWithOutbox(FakePendingRemoteSyncDao())

        assertEquals(OutboxProgress.Empty, repo.drainOutboxOnce())
        assertTrue(remote.setCalls.isEmpty())
    }

    @Test
    fun `drain en échec garde la ligne en file`() = runTest {
        val pending = FakePendingRemoteSyncDao()
        val repo = repositoryWithOutbox(pending)
        pending.enqueueSync(PendingRemoteSync("Z", 1))
        remote.failure = RuntimeException("hors ligne")

        assertEquals(OutboxProgress.Failed, repo.drainOutboxOnce())

        assertTrue(pending.rows.containsKey("Z"))
        assertTrue(remote.deleteCalls.isEmpty())
        assertTrue(pending.cleared.isEmpty())
    }

    @Test
    fun `drain sans cible distante purge la file`() = runTest {
        val pending = FakePendingRemoteSyncDao()
        val repo = ShoppingRepository(dao, null, pending)
        pending.enqueueSync(PendingRemoteSync("X", 1))

        assertEquals(OutboxProgress.Progressed, repo.drainOutboxOnce())
        assertTrue(pending.rows.isEmpty())
    }
}
