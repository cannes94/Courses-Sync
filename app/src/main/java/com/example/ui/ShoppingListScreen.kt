package com.example.ui

import com.example.ui.components.*

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.ShoppingItem

import androidx.compose.ui.platform.LocalContext
import com.example.ui.TimouScreen
import com.example.ui.TimouViewModel
import com.example.ui.TimouViewModelFactory

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShoppingListScreen(viewModel: ShoppingViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    
    val items = uiState.items
    val archivedItems = uiState.archivedItems
    val currentOwner = uiState.currentOwner
    val isScanning = uiState.isScanning
    val scanError = uiState.scanError
    val syncError = uiState.syncError
    val isPrivateMode = uiState.isPrivateMode
    val selectedProductDetails = uiState.selectedProductDetails
    val isFetchingProductDetails = uiState.isFetchingProductDetails
    val isTimouMode = uiState.isTimouMode

    val context = LocalContext.current
    var showHistory by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showTimouScanner by remember { mutableStateOf(false) }
    var isSortedByCategory by remember { mutableStateOf(false) }
    var selectedItemForCategoryChange by remember { mutableStateOf<ShoppingItem?>(null) }
    var customCategoryVersion by remember { mutableIntStateOf(0) }
    
    val customCategoryMap = remember(customCategoryVersion) { com.example.utils.AppSettings.getCustomCategoryMap(context) }

    val displayItems = if (isSortedByCategory) {
        items.sortedBy { com.example.utils.OcrTextCorrector.getCategoryRank(it.name, customCategoryMap) }
    } else {
        items
    }


    if (isScanning) {
        BarcodeScannerScreen(
            onBarcodeScanned = { viewModel.processBarcode(it) },
            onClose = { viewModel.setScanning(false) }
        )
        return
    }

    if (showTimouScanner) {
        val application = LocalContext.current.applicationContext as android.app.Application
        val timouViewModel: TimouViewModel = androidx.lifecycle.viewmodel.compose.viewModel(
            factory = TimouViewModelFactory(application)
        )
        TimouScreen(
            viewModel = timouViewModel,
            shoppingViewModel = viewModel,
            onNavigateBack = { showTimouScanner = false }
        )
        return
    }

    if (showHistory) {
        HistoryBottomSheet(
            archivedItems = archivedItems,
            onRestore = { viewModel.restoreItem(it) },
            onDelete = { viewModel.deleteItem(it) },
            onDismiss = { showHistory = false }
        )
    }

    if (showSettings) {
        SettingsDialog(
            onDismiss = { showSettings = false }
        )
    }

    selectedItemForCategoryChange?.let { item ->
        ChangeCategoryDialog(
            item = item,
            onDismiss = { selectedItemForCategoryChange = null },
            onCategoryChanged = { customCategoryVersion++ },
            onViewProductDetails = {
                item.barcode?.let { viewModel.fetchProductDetails(it) }
            }
        )
    }


    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = if (isTimouMode) "Courses de Timou" else if (isPrivateMode) "Courses Privées" else "Courses Famille",
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = (-0.5).sp
                                )
                            )
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                                Box(modifier = Modifier.size(8.dp).background(
                                    when {
                                        isTimouMode -> Color(0xFF9C27B0)
                                        isPrivateMode -> Color(0xFF9E9E9E)
                                        syncError != null -> Color(0xFFF44336)
                                        else -> Color(0xFF4CAF50)
                                    },
                                    RoundedCornerShape(100)
                                ))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = when {
                                        isTimouMode -> "MODE TIMOU - v${com.example.BuildConfig.VERSION_NAME}"
                                        isPrivateMode -> "MODE HORS LIGNE (PRIVÉ) - v${com.example.BuildConfig.VERSION_NAME}"
                                        syncError != null -> "SYNC INTERROMPUE - v${com.example.BuildConfig.VERSION_NAME}"
                                        else -> "MODE SYNC TEMPS RÉEL - v${com.example.BuildConfig.VERSION_NAME}"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    actions = {
                        Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(end = 8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (isPrivateMode) Icons.Default.Lock else Icons.Default.Cloud,
                                    contentDescription = if (isPrivateMode) "Mode Privé" else "Mode Partagé",
                                    modifier = Modifier.size(14.dp),
                                    tint = if (isPrivateMode) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Switch(
                                    checked = isPrivateMode,
                                    onCheckedChange = { viewModel.togglePrivateMode(it) },
                                    modifier = Modifier.scale(0.75f, 0.55f).height(24.dp)
                                )
                                IconButton(onClick = { showHistory = true }, modifier = Modifier.size(24.dp)) {
                                    Icon(Icons.Default.History, contentDescription = "Historique", modifier = Modifier.size(18.dp))
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Timou",
                                    modifier = Modifier.size(14.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Text("Timou", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(modifier = Modifier.width(2.dp))
                                Switch(
                                    checked = isTimouMode,
                                    onCheckedChange = { viewModel.toggleTimouMode(it) },
                                    modifier = Modifier.scale(0.75f, 0.55f).height(24.dp)
                                )
                                IconButton(onClick = { showSettings = true }, modifier = Modifier.size(24.dp)) {
                                    Icon(Icons.Default.Settings, contentDescription = "Paramètres du programme", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground
                    )
                )
                
                if (!isTimouMode) {
                    Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp)) {
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth().height(40.dp)) {
                            SegmentedButton(
                                selected = currentOwner == "Frédéric",
                                onClick = { viewModel.switchOwner("Frédéric") },
                                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                                colors = SegmentedButtonDefaults.colors(
                                    activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            ) {
                                Text("Frédéric", fontWeight = FontWeight.Medium)
                            }
                            SegmentedButton(
                                selected = currentOwner == "Hélène",
                                onClick = { viewModel.switchOwner("Hélène") },
                                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                                colors = SegmentedButtonDefaults.colors(
                                    activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            ) {
                                Text("Hélène", fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
            }
        },
        floatingActionButton = {
            var showAddDialog by remember { mutableStateOf(false) }
            if (showAddDialog) {
                AddItemDialog(
                    onDismiss = { showAddDialog = false },
                    onAdd = { name ->
                        viewModel.addItem(name)
                        showAddDialog = false
                    }
                )
            }
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.size(56.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Ajouter un article", modifier = Modifier.size(28.dp))
            }
        },
        floatingActionButtonPosition = FabPosition.End
    ) { paddingValues ->
        Box(modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(paddingValues)) {
            
            Column(modifier = Modifier.fillMaxSize()) {
                if (isTimouMode) {
                    // Timou Feature Banner
                    Box(modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.tertiaryContainer, RoundedCornerShape(24.dp))
                                .padding(16.dp)
                                .clickable { showTimouScanner = true },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(Color.White, RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.Edit,
                                    contentDescription = "Timou",
                                    tint = MaterialTheme.colorScheme.tertiary
                                )
                            }
                            Spacer(modifier = Modifier.width(16.dp))
                            Column {
                                Text(
                                    text = "TIMOU - SCAN MANUSCRIT",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Text(
                                    text = "Reconnaissance d'écriture",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "LISTE ACTIVE",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
                        color = MaterialTheme.colorScheme.primary
                    )
                    
                    FilledTonalIconToggleButton(
                        checked = isSortedByCategory,
                        onCheckedChange = { isSortedByCategory = it },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Sort,
                            contentDescription = "Trier par catégorie",
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Text(
                        text = "${items.size} articles",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (items.isEmpty()) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "La liste est vide.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(displayItems, key = { it.id }) { item ->
                            val dismissState = rememberSwipeToDismissBoxState(
                                confirmValueChange = { dismissValue ->
                                    when (dismissValue) {
                                        SwipeToDismissBoxValue.StartToEnd -> {
                                            if (isTimouMode || currentOwner == "Frédéric") {
                                                viewModel.moveItemToOwner(item.id, "Hélène")
                                                true
                                            } else {
                                                false
                                            }
                                        }
                                        SwipeToDismissBoxValue.EndToStart -> {
                                            if (isTimouMode || currentOwner == "Hélène") {
                                                viewModel.moveItemToOwner(item.id, "Frédéric")
                                                true
                                            } else {
                                                false
                                            }
                                        }
                                        else -> false
                                    }
                                }
                            )

                            SwipeToDismissBox(
                                state = dismissState,
                                enableDismissFromStartToEnd = !isPrivateMode && (isTimouMode || currentOwner == "Frédéric"),
                                enableDismissFromEndToStart = !isPrivateMode && (isTimouMode || currentOwner == "Hélène"),
                                backgroundContent = {
                                    val direction = dismissState.dismissDirection
                                    val alignment = when (direction) {
                                        SwipeToDismissBoxValue.StartToEnd -> Alignment.CenterStart
                                        SwipeToDismissBoxValue.EndToStart -> Alignment.CenterEnd
                                        else -> Alignment.Center
                                    }
                                    val color = when (direction) {
                                        SwipeToDismissBoxValue.StartToEnd -> Color(0xFF2196F3) // Soft blue for Hélène
                                        SwipeToDismissBoxValue.EndToStart -> Color(0xFF4CAF50) // Soft green for Frédéric
                                        else -> Color.Transparent
                                    }
                                    val text = when (direction) {
                                        SwipeToDismissBoxValue.StartToEnd -> "Déplacer vers Hélène"
                                        SwipeToDismissBoxValue.EndToStart -> "Déplacer vers Frédéric"
                                        else -> ""
                                    }

                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(color)
                                            .padding(horizontal = 20.dp),
                                        contentAlignment = alignment
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            if (direction == SwipeToDismissBoxValue.StartToEnd) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                                    contentDescription = null,
                                                    tint = Color.White
                                                )
                                                Text(
                                                    text = text,
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold,
                                                    style = MaterialTheme.typography.bodyMedium
                                                )
                                            } else if (direction == SwipeToDismissBoxValue.EndToStart) {
                                                Text(
                                                    text = text,
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold,
                                                    style = MaterialTheme.typography.bodyMedium
                                                )
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                                    contentDescription = null,
                                                    tint = Color.White
                                                )
                                            }
                                        }
                                    }
                                },
                                content = {
                                    ShoppingItemRow(
                                        item = item,
                                        onCheckedChange = { viewModel.toggleCheck(item.id, !item.isChecked) },
                                        onLongClick = { selectedItemForCategoryChange = item },
                                        onDelete = { viewModel.archiveItem(item.id) },
                                        onQuantityChange = { newQuantity -> viewModel.updateQuantity(item.id, newQuantity) }
                                    )

                                }
                            )
                        }
                    }
                }

                // Scan Preview Area
                Box(modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(24.dp))
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .background(Color.White, RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            IconButton(onClick = { viewModel.setScanning(true) }) {
                                Icon(
                                    Icons.Default.CameraAlt,
                                    contentDescription = "Scanner",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Column {
                            Text(
                                text = "SCANNER UN PRODUIT",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "Ajout via code-barres",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            scanError?.let { error ->
                Snackbar(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(16.dp),
                    action = {
                        TextButton(onClick = { viewModel.clearError() }) {
                            Text("OK", color = MaterialTheme.colorScheme.inversePrimary)
                        }
                    }
                ) {
                    Text(error)
                }
            }

            syncError?.let { message ->
                Snackbar(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(16.dp),
                    action = {
                        TextButton(onClick = { viewModel.clearSyncError() }) {
                            Text("OK", color = MaterialTheme.colorScheme.inversePrimary)
                        }
                    }
                ) {
                    Text(message)
                }
            }
        }

        if (selectedProductDetails != null || isFetchingProductDetails) {
            ProductDetailsSheet(
                productInfo = selectedProductDetails,
                isLoading = isFetchingProductDetails,
                onDismiss = { viewModel.clearProductDetails() }
            )
        }
    }
}

