package com.example

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.data.AppDatabase
import com.example.data.ShoppingItem
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class ShoppingItemDaoTest {

    private lateinit var database: AppDatabase

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        ).allowMainThreadQueries().build()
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
        quantity: Int = 1,
        timestamp: Long = System.currentTimeMillis()
    ) = ShoppingItem(
        id = "$name-$owner-$timestamp",
        name = name,
        listOwner = owner,
        isChecked = isChecked,
        isArchived = isArchived,
        quantity = quantity,
        timestamp = timestamp
    )

    @Test
    fun `insertion et lecture par propriétaire`() = runTest {
        val dao = database.shoppingItemDao()
        dao.insertItems(listOf(item("Jambon"), item("Yaourt", owner = "Hélène")))

        val frederic = dao.getItemsByOwner("Frédéric").first()
        val helene = dao.getItemsByOwner("Hélène").first()

        assertEquals(1, frederic.size)
        assertEquals("Jambon", frederic.first().name)
        assertEquals(1, helene.size)
        assertEquals("Yaourt", helene.first().name)
    }

    @Test
    fun `articles archivés exclus de la liste active mais présents dans l'historique`() = runTest {
        val dao = database.shoppingItemDao()
        dao.insertItems(listOf(item("Pain"), item("Pain", isArchived = true, timestamp = 2)))

        assertEquals(1, dao.getItemsByOwner("Frédéric").first().size)
        assertEquals(1, dao.getArchivedItemsByOwner("Frédéric").first().size)
    }

    @Test
    fun `mise à jour du statut coché`() = runTest {
        val dao = database.shoppingItemDao()
        val i = item("Lait")
        dao.insertItem(i)

        dao.updateCheckStatus(i.id, true)

        assertTrue(dao.getItemById(i.id)!!.isChecked)
    }

    @Test
    fun `archivage puis restauration implicite via updateArchiveStatus`() = runTest {
        val dao = database.shoppingItemDao()
        val i = item("Beurre")
        dao.insertItem(i)

        dao.updateArchiveStatus(i.id, true)
        assertTrue(dao.getItemById(i.id)!!.isArchived)

        dao.updateArchiveStatus(i.id, false)
        assertTrue(!dao.getItemById(i.id)!!.isArchived)
    }

    @Test
    fun `changement de propriétaire et de quantité`() = runTest {
        val dao = database.shoppingItemDao()
        val i = item("Oeufs")
        dao.insertItem(i)

        dao.updateItemOwner(i.id, "Hélène")
        dao.updateQuantity(i.id, 6)

        val updated = dao.getItemById(i.id)!!
        assertEquals("Hélène", updated.listOwner)
        assertEquals(6, updated.quantity)
    }

    @Test
    fun `suppression par identifiant`() = runTest {
        val dao = database.shoppingItemDao()
        val kept = item("Riz")
        val removed = item("Pâtes")
        dao.insertItems(listOf(kept, removed))

        dao.deleteItemById(removed.id)

        assertNull(dao.getItemById(removed.id))
        assertEquals(listOf(kept.name), dao.getItemsByOwner("Frédéric").first().map { it.name })
    }

    @Test
    fun `tri décroissant par horodatage`() = runTest {
        val dao = database.shoppingItemDao()
        dao.insertItems(
            listOf(
                item("Premier", timestamp = 1000),
                item("Dernier", timestamp = 3000),
                item("Second", timestamp = 2000)
            )
        )

        val names = dao.getItemsByOwner("Frédéric").first().map { it.name }
        assertEquals(listOf("Dernier", "Second", "Premier"), names)
    }
}
