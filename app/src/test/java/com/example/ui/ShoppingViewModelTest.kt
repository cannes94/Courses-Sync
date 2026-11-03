package com.example.ui

import com.example.data.ShoppingDataSource
import com.example.data.ShoppingItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeShoppingDataSource : ShoppingDataSource {
    override val syncErrors = MutableSharedFlow<String>(
        extraBufferCapacity = 8,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )

    /**
     * Les vraies sources (Room, Firestore) sont des flux vivants qui ne se
     * terminent jamais : le fake reproduit ce contrat, sinon le combine du
     * ViewModel se terminerait après la première valeur.
     */
    private fun <T> aliveWith(value: T): Flow<T> = flow {
        emit(value)
        awaitCancellation()
    }

    override fun getItemsForOwner(owner: String): Flow<List<ShoppingItem>> =
        aliveWith(emptyList())

    override fun getArchivedItemsForOwner(owner: String): Flow<List<ShoppingItem>> =
        aliveWith(emptyList())

    override suspend fun insertItem(item: ShoppingItem) = Unit
    override suspend fun toggleItemCheck(id: String, isChecked: Boolean) = Unit
    override suspend fun updateArchiveStatus(id: String, isArchived: Boolean) = Unit
    override suspend fun updateItemOwner(id: String, listOwner: String) = Unit
    override suspend fun updateQuantity(id: String, quantity: Int) = Unit
    override suspend fun deleteItem(id: String) = Unit
}

class ShoppingViewModelTest {

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `une panne de synchronisation remonte dans l'état UI puis s'acquitte`() = runTest {
        // Le dispatcher Main doit être créé DANS runTest pour être lié au
        // testScheduler du test courant (sinon viewModelScope vit sur un autre
        // scheduler et advanceUntilIdle ne le contrôle plus).
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))

        val source = FakeShoppingDataSource()
        val viewModel = ShoppingViewModel(source)

        // Un abonné fantôme garde le partage WhileSubscribed actif : sans lui,
        // uiState.value resterait figé sur l'initialValue dans ce test.
        backgroundScope.launch { viewModel.uiState.collect { } }
        advanceUntilIdle()

        // Le StateFlow uiState est observable de façon déterministe via sa valeur
        // courante (patron vérifié empiriquement ; le stateIn ne met pas à jour la
        // valeur tant que personne ne s'abonne).
        source.syncErrors.tryEmit("Sync interrompue")
        advanceUntilIdle()
        assertEquals("Sync interrompue", viewModel.uiState.value.syncError)

        viewModel.clearSyncError()
        advanceUntilIdle()
        assertEquals(null, viewModel.uiState.value.syncError)
    }

    @Test
    fun `l'état UI démarre sans panne de sync`() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))

        val viewModel = ShoppingViewModel(FakeShoppingDataSource())

        assertEquals(null, viewModel.uiState.value.syncError)
    }
}
