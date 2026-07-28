package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ShoppingItem
import com.example.utils.AppSettings
import com.example.utils.OcrTextCorrector

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChangeCategoryDialog(
    item: ShoppingItem,
    onDismiss: () -> Unit,
    onCategoryChanged: () -> Unit,
    onViewProductDetails: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val customMappings = remember { AppSettings.getCustomCategoryMap(context) }
    val categoriesList = remember { OcrTextCorrector.CATEGORIES.keys.toList() }
    
    val initialCategory = remember(item.name) {
        OcrTextCorrector.getCategoryName(item.name, customMappings)
    }
    
    var selectedCategoryIndex by remember {
        val idx = categoriesList.indexOf(initialCategory)
        mutableStateOf(if (idx >= 0) idx else categoriesList.size - 1)
    }
    
    val currentSelectedCategory = categoriesList[selectedCategoryIndex]

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.Category,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text("Catégorie de l'article", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    Text(item.name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Quick Move Up / Down Controls
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Déplacer la catégorie",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = currentSelectedCategory,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            FilledTonalIconButton(
                                onClick = {
                                    if (selectedCategoryIndex > 0) {
                                        selectedCategoryIndex--
                                    }
                                },
                                enabled = selectedCategoryIndex > 0,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(Icons.Default.ArrowUpward, contentDescription = "Monter dans la liste des catégories")
                            }

                            FilledTonalIconButton(
                                onClick = {
                                    if (selectedCategoryIndex < categoriesList.size - 1) {
                                        selectedCategoryIndex++
                                    }
                                },
                                enabled = selectedCategoryIndex < categoriesList.size - 1,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(Icons.Default.ArrowDownward, contentDescription = "Descendre dans la liste des catégories")
                            }
                        }
                    }
                }

                Text(
                    text = "Ou sélectionner directement dans la liste :",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(categoriesList.size) { index ->
                        val catName = categoriesList[index]
                        val isSelected = index == selectedCategoryIndex
                        
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedCategoryIndex = index }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = { selectedCategoryIndex = index }
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${index + 1}. $catName",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    ),
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                if (onViewProductDetails != null && item.barcode != null) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onViewProductDetails()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Info, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Voir la fiche OpenFoodFacts")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val newCat = categoriesList[selectedCategoryIndex]
                    AppSettings.setCustomCategory(context, item.name, newCat)
                    AppSettings.addCategoryLogEntry(context, item.name, newCat)
                    Toast.makeText(context, "${item.name} placé dans « $newCat »", Toast.LENGTH_SHORT).show()
                    onCategoryChanged()
                    onDismiss()
                }
            ) {
                Text("Enregistrer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler")
            }
        }
    )
}
