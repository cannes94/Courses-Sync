package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ShoppingItemDao {
    @Query("SELECT * FROM shopping_items WHERE listOwner = :owner AND isArchived = 0 ORDER BY timestamp DESC")
    fun getItemsByOwner(owner: String): Flow<List<ShoppingItem>>

    @Query("SELECT * FROM shopping_items WHERE listOwner = :owner AND isArchived = 1 ORDER BY timestamp DESC")
    fun getArchivedItemsByOwner(owner: String): Flow<List<ShoppingItem>>

    @Query("SELECT * FROM shopping_items WHERE id = :id LIMIT 1")
    suspend fun getItemById(id: String): ShoppingItem?

    @Query("SELECT * FROM shopping_items ORDER BY timestamp DESC")
    fun getAllItems(): Flow<List<ShoppingItem>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItem(item: ShoppingItem)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<ShoppingItem>)

    @Query("DELETE FROM shopping_items WHERE id = :id")
    suspend fun deleteItemById(id: String)
    
    @Query("UPDATE shopping_items SET isChecked = :isChecked WHERE id = :id")
    suspend fun updateCheckStatus(id: String, isChecked: Boolean)

    @Query("UPDATE shopping_items SET isArchived = :isArchived WHERE id = :id")
    suspend fun updateArchiveStatus(id: String, isArchived: Boolean)

    /**
     * Archive (ou restaure) un article et le décoche dans la même écriture :
     * l'état Room reste atomique même si le process meurt avant la sync distante.
     */
    @Query("UPDATE shopping_items SET isArchived = :isArchived, isChecked = 0 WHERE id = :id")
    suspend fun setArchivedAndUnchecked(id: String, isArchived: Boolean)

    @Query("UPDATE shopping_items SET listOwner = :listOwner WHERE id = :id")
    suspend fun updateItemOwner(id: String, listOwner: String)

    @Query("UPDATE shopping_items SET quantity = :quantity WHERE id = :id")
    suspend fun updateQuantity(id: String, quantity: Int)
}
