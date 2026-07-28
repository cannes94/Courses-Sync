package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "shopping_items")
data class ShoppingItem(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val listOwner: String, // "Frédéric" or "Hélène"
    val isChecked: Boolean = false,
    val timestamp: Long = System.currentTimeMillis(),
    val barcode: String? = null,
    val imageUrl: String? = null,
    val isArchived: Boolean = false,
    val nutriscore: String? = null,
    val quantity: Int = 1
)
