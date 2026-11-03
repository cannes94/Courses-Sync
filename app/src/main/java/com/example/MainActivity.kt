package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.AppDatabase
import com.example.data.ShoppingRepository
import com.example.data.defaultShoppingRemoteStore
import com.example.ui.ShoppingListScreen
import com.example.ui.ShoppingViewModel
import com.example.ui.ShoppingViewModelFactory
import com.example.ui.theme.CourseFamilyTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    val database = AppDatabase.getInstance(applicationContext)

    val repository = ShoppingRepository(
        dao = database.shoppingItemDao(),
        remote = defaultShoppingRemoteStore(),
        pending = database.pendingRemoteSyncDao()
    )
    // Convergence des écritures restées en attente (session précédente, hors ligne…)
    repository.startOutboxDrainer()

    setContent {
      CourseFamilyTheme(darkTheme = false) {
        val viewModel: ShoppingViewModel = viewModel(
            factory = ShoppingViewModelFactory(repository)
        )
        ShoppingListScreen(viewModel)
      }
    }
  }
}
