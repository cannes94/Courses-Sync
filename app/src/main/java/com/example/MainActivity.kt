package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.room.Room
import com.example.data.AppDatabase
import com.example.data.ShoppingRepository
import com.example.ui.ShoppingListScreen
import com.example.ui.ShoppingViewModel
import com.example.ui.ShoppingViewModelFactory
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    val database = Room.databaseBuilder(
        applicationContext,
        AppDatabase::class.java, "shopping-db"
    ).fallbackToDestructiveMigration(dropAllTables = true).build()

    val repository = ShoppingRepository(database.shoppingItemDao())

    setContent {
      MyApplicationTheme(darkTheme = false) {
        val viewModel: ShoppingViewModel = viewModel(
            factory = ShoppingViewModelFactory(repository)
        )
        ShoppingListScreen(viewModel)
      }
    }
  }
}

