package com.example.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class PendingRemoteSyncDaoTest {

    private lateinit var database: AppDatabase
    private lateinit var dao: PendingRemoteSyncDao

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        ).allowMainThreadQueries().build()
        dao = database.pendingRemoteSyncDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun pending(id: String, at: Long) = PendingRemoteSync(itemId = id, enqueuedAt = at)

    @Test
    fun `file FIFO par ordre d'enregistrement`() = runTest {
        dao.enqueueSync(pending("A", 10))
        dao.enqueueSync(pending("B", 20))
        dao.enqueueSync(pending("C", 30))

        assertEquals(listOf("A", "B"), dao.takePending(2))
        assertEquals(listOf("A", "B", "C"), dao.takePending(10))
    }

    @Test
    fun `un même item n'occupe qu'une seule ligne`() = runTest {
        dao.enqueueSync(pending("A", 10))
        dao.enqueueSync(pending("A", 999))

        assertEquals(listOf("A"), dao.takePending(10))
    }

    @Test
    fun `consommation sélective et purge totale`() = runTest {
        dao.enqueueSync(pending("A", 10))
        dao.enqueueSync(pending("B", 20))

        dao.clearPending(listOf("A"))
        assertEquals(listOf("B"), dao.takePending(10))

        assertEquals(1, dao.clearAllPending())
        assertTrue(dao.takePending(10).isEmpty())
    }
}
