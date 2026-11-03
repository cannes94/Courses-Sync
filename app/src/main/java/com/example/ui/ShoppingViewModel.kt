package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.ShoppingDataSource
import com.example.data.ShoppingItem
import com.example.data.ShoppingRepository
import com.example.network.NetworkModule
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

import kotlinx.coroutines.flow.combine

data class ShoppingUiState(
    val currentOwner: String = "Frédéric",
    val isPrivateMode: Boolean = false,
    val isTimouMode: Boolean = false,
    val isScanning: Boolean = false,
    val scanError: String? = null,
    val selectedProductDetails: com.example.network.ProductInfo? = null,
    val isFetchingProductDetails: Boolean = false,
    val items: List<ShoppingItem> = emptyList(),
    val archivedItems: List<ShoppingItem> = emptyList(),
    /** Panne ponctuelle de sync temps réel, affichée puis acquittable par l'utilisateur. */
    val syncError: String? = null
)

class ShoppingViewModel(private val dataSource: ShoppingDataSource) : ViewModel() {

    private val _currentOwner = MutableStateFlow("Frédéric")
    private val _isPrivateMode = MutableStateFlow(false)
    private val _isTimouMode = MutableStateFlow(false)
    private val _isScanning = MutableStateFlow(false)
    private val _scanError = MutableStateFlow<String?>(null)
    private val _selectedProductDetails = MutableStateFlow<com.example.network.ProductInfo?>(null)
    private val _isFetchingProductDetails = MutableStateFlow(false)
    private val _syncError = MutableStateFlow<String?>(null)

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val _itemsFlow = combine(_currentOwner, _isPrivateMode, _isTimouMode) { owner, isPrivate, isTimou ->
        val baseOwner = if (isTimou) "Timou" else owner
        if (isPrivate) "${baseOwner}_Private" else baseOwner
    }.flatMapLatest { owner -> dataSource.getItemsForOwner(owner) }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val _archivedItemsFlow = combine(_currentOwner, _isPrivateMode, _isTimouMode) { owner, isPrivate, isTimou ->
        val baseOwner = if (isTimou) "Timou" else owner
        if (isPrivate) "${baseOwner}_Private" else baseOwner
    }.flatMapLatest { owner -> dataSource.getArchivedItemsForOwner(owner) }

    val uiState: StateFlow<ShoppingUiState> = combine(
        _currentOwner, _isPrivateMode, _isTimouMode, _isScanning, _scanError,
        _selectedProductDetails, _isFetchingProductDetails, _itemsFlow, _archivedItemsFlow,
        _syncError
    ) { args ->
        @Suppress("UNCHECKED_CAST")
        ShoppingUiState(
            currentOwner = args[0] as String,
            isPrivateMode = args[1] as Boolean,
            isTimouMode = args[2] as Boolean,
            isScanning = args[3] as Boolean,
            scanError = args[4] as String?,
            selectedProductDetails = args[5] as com.example.network.ProductInfo?,
            isFetchingProductDetails = args[6] as Boolean,
            items = args[7] as List<ShoppingItem>,
            archivedItems = args[8] as List<ShoppingItem>,
            syncError = args[9] as String?
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ShoppingUiState()
    )

    init {
        // Panne de sync temps réel → bandeau/bannière UI (acquittable via clearSyncError).
        viewModelScope.launch {
            dataSource.syncErrors.collect { message -> _syncError.value = message }
        }
    }

    fun switchOwner(owner: String) {
        _currentOwner.value = owner
    }

    fun togglePrivateMode(isPrivate: Boolean) {
        _isPrivateMode.value = isPrivate
    }

    fun toggleTimouMode(isTimou: Boolean) {
        _isTimouMode.value = isTimou
    }

    fun addItem(name: String, barcode: String? = null, imageUrl: String? = null, nutriscore: String? = null, quantity: Int = 1) {
        if (name.isBlank()) return
        val baseOwner = if (_isTimouMode.value) "Timou" else _currentOwner.value
        val listOwner = if (_isPrivateMode.value) "${baseOwner}_Private" else baseOwner
        val item = ShoppingItem(
            name = name.trim(),
            listOwner = listOwner,
            barcode = barcode,
            imageUrl = imageUrl,
            nutriscore = nutriscore,
            quantity = quantity.coerceAtLeast(1)
        )
        viewModelScope.launch {
            dataSource.insertItem(item)
        }
    }

    fun updateQuantity(id: String, quantity: Int) {
        if (quantity < 1) return
        viewModelScope.launch {
            dataSource.updateQuantity(id, quantity)
        }
    }

    fun toggleCheck(id: String, isChecked: Boolean) {
        viewModelScope.launch {
            dataSource.toggleItemCheck(id, isChecked)
        }
    }

    fun archiveItem(id: String) {
        viewModelScope.launch {
            dataSource.updateArchiveStatus(id, true) // isArchived + isChecked=false, atomique côté Room
        }
    }

    fun moveItemToOwner(id: String, newOwner: String) {
        viewModelScope.launch {
            dataSource.updateItemOwner(id, newOwner)
        }
    }

    fun restoreItem(id: String) {
        viewModelScope.launch {
            dataSource.updateArchiveStatus(id, false)
        }
    }

    fun deleteItem(id: String) {
        viewModelScope.launch {
            dataSource.deleteItem(id)
        }
    }

    fun setScanning(scanning: Boolean) {
        _isScanning.value = scanning
        if (!scanning) _scanError.value = null
    }

    fun processBarcode(barcode: String) {
        setScanning(false)
        viewModelScope.launch {
            try {
                val response = NetworkModule.openFoodFactsService.getProductByBarcode(barcode)
                val product = response.product
                if (product?.productName != null) {
                    addItem(
                        name = product.productName,
                        barcode = barcode,
                        imageUrl = product.imageUrl,
                        nutriscore = product.nutriscoreGrade
                    )
                } else {
                    _scanError.value = "Produit introuvable : $barcode"
                }
            } catch (e: Exception) {
                _scanError.value = "Erreur réseau : ${e.localizedMessage}"
            }
        }
    }

    fun clearError() {
        _scanError.value = null
    }

    fun clearSyncError() {
        _syncError.value = null
    }

    fun fetchProductDetails(barcode: String) {
        _isFetchingProductDetails.value = true
        viewModelScope.launch {
            try {
                val response = NetworkModule.openFoodFactsService.getProductByBarcode(barcode)
                _selectedProductDetails.value = response.product
            } catch (e: Exception) {
                // Could show an error, but for now just clear
                _selectedProductDetails.value = null
            } finally {
                _isFetchingProductDetails.value = false
            }
        }
    }

    fun clearProductDetails() {
        _selectedProductDetails.value = null
    }
}

class ShoppingViewModelFactory(private val dataSource: ShoppingDataSource) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ShoppingViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return ShoppingViewModel(dataSource) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
