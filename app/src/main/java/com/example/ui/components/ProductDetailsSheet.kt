@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.example.ui.components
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
import androidx.compose.material3.*
import androidx.compose.runtime.*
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

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun NutriscoreBadge(grade: String, modifier: Modifier = Modifier) {
    val upperGrade = grade.uppercase()
    val (backgroundColor, textColor) = when (upperGrade) {
        "A" -> Color(0xFF008143) to Color.White
        "B" -> Color(0xFF85BB2F) to Color.White
        "C" -> Color(0xFFFECB02) to Color.Black
        "D" -> Color(0xFFEE8100) to Color.White
        "E" -> Color(0xFFE63E11) to Color.White
        else -> Color.Gray to Color.White
    }

    Surface(
        color = backgroundColor,
        shape = RoundedCornerShape(4.dp),
        modifier = modifier
    ) {
        Text(
            text = "Nutri-Score $upperGrade",
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp
            ),
            color = textColor,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}


@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun ProductDetailsSheet(
    productInfo: com.example.network.ProductInfo?,
    isLoading: Boolean,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp)
        ) {
            // Header with close button
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            ) {
                Text(
                    text = "Détails du produit",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.align(Alignment.Center)
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.CenterEnd)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Fermer")
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            } else if (productInfo != null) {
                val allergensList = remember(productInfo) {
                    formatAllergens(productInfo.allergensTags, productInfo.allergens)
                }
                val additivesList = remember(productInfo) {
                    formatAdditives(productInfo.additivesTags)
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                ) {
                    item {
                        Row(verticalAlignment = Alignment.Top) {
                            productInfo.imageLargeUrl?.let { url ->
                                AsyncImage(
                                    model = url,
                                    contentDescription = productInfo.productName,
                                    modifier = Modifier
                                        .size(100.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color.White),
                                    contentScale = ContentScale.Crop
                                )
                                Spacer(modifier = Modifier.width(16.dp))
                            }
                            
                            Column {
                                Text(
                                    text = productInfo.productName ?: "Produit inconnu",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                                )
                                if (!productInfo.brands.isNullOrBlank()) {
                                    Text(
                                        text = productInfo.brands,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (!productInfo.quantity.isNullOrBlank()) {
                                    Text(
                                        text = productInfo.quantity,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(
                                    modifier = Modifier.padding(top = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (!productInfo.nutriscoreGrade.isNullOrBlank()) {
                                        NutriscoreBadge(grade = productInfo.nutriscoreGrade)
                                    }
                                    if (productInfo.novaGroup != null) {
                                        NovaGroupBadge(group = productInfo.novaGroup)
                                    }
                                }
                            }
                        }
                        
                        HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))
                    }

                    // Indices de qualité nutritionnelle et de transformation
                    if (!productInfo.nutriscoreGrade.isNullOrBlank() || productInfo.novaGroup != null) {
                        item {
                            Text(
                                text = "Indices de qualité",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (!productInfo.nutriscoreGrade.isNullOrBlank()) {
                                    Card(
                                        modifier = Modifier.weight(1f),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            NutriscoreBadge(grade = productInfo.nutriscoreGrade)
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = when (productInfo.nutriscoreGrade.lowercase()) {
                                                    "a" -> "Très bon"
                                                    "b" -> "Bon"
                                                    "c" -> "Moyen"
                                                    "d" -> "Médiocre"
                                                    "e" -> "Mauvais"
                                                    else -> "Inconnu"
                                                },
                                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "Nutri-Score",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                                if (productInfo.novaGroup != null) {
                                    Card(
                                        modifier = Modifier.weight(1f),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            NovaGroupBadge(group = productInfo.novaGroup)
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = when (productInfo.novaGroup) {
                                                    1 -> "Non transformés"
                                                    2 -> "Ingrédients culinaires"
                                                    3 -> "Aliments transformés"
                                                    4 -> "Ultra-transformés"
                                                    else -> "Inconnu"
                                                },
                                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "Groupe NOVA",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                            HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))
                        }
                    }

                    // Allergènes
                    if (allergensList.isNotEmpty()) {
                        item {
                            Text(
                                text = "Allergènes détectés",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, color = Color(0xFFD32F2F)),
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                            FlowRow(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                            ) {
                                allergensList.forEach { allergen ->
                                    ChipItem(
                                        text = allergen,
                                        containerColor = Color(0xFFFFEBEE),
                                        contentColor = Color(0xFFC62828),
                                        isWarning = true
                                    )
                                }
                            }
                            HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))
                        }
                    }
                    
                    if (!productInfo.ingredientsText.isNullOrBlank()) {
                        item {
                            Text(
                                text = "Ingrédients",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                            Text(
                                text = productInfo.ingredientsText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))
                        }
                    }

                    // Additifs
                    if (additivesList.isNotEmpty()) {
                        item {
                            Text(
                                text = "Additifs alimentaires (${additivesList.size})",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                            FlowRow(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                            ) {
                                additivesList.forEach { additive ->
                                    ChipItem(
                                        text = additive,
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        isWarning = false
                                    )
                                }
                            }
                            HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))
                        }
                    }
                    
                    if (productInfo.nutriments != null) {
                        item {
                            Text(
                                text = "Valeurs nutritionnelles (pour 100g/ml)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                            
                            val nutriments = productInfo.nutriments
                            NutrimentRow("Énergie", "${nutriments.energyKcal ?: "-"} kcal")
                            NutrimentRow("Matières grasses", "${nutriments.fat ?: "-"} g")
                            NutrimentRow("  dont acides gras saturés", "${nutriments.saturatedFat ?: "-"} g", isSubItem = true)
                            NutrimentRow("Glucides", "${nutriments.carbohydrates ?: "-"} g")
                            NutrimentRow("  dont sucres", "${nutriments.sugars ?: "-"} g", isSubItem = true)
                            NutrimentRow("Protéines", "${nutriments.proteins ?: "-"} g")
                            NutrimentRow("Sel", "${nutriments.salt ?: "-"} g")
                            
                            Spacer(modifier = Modifier.height(16.dp))
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Impossible de charger les détails.")
                }
            }
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun NovaGroupBadge(group: Int, modifier: Modifier = Modifier) {
    val (backgroundColor, textColor, label) = when (group) {
        1 -> Triple(Color(0xFF008143), Color.White, "NOVA 1")
        2 -> Triple(Color(0xFF85BB2F), Color.White, "NOVA 2")
        3 -> Triple(Color(0xFFEE8100), Color.White, "NOVA 3")
        4 -> Triple(Color(0xFFE63E11), Color.White, "NOVA 4")
        else -> Triple(Color.Gray, Color.White, "NOVA ?")
    }

    Surface(
        color = backgroundColor,
        shape = RoundedCornerShape(4.dp),
        modifier = modifier
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp
            ),
            color = textColor,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}


@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun ChipItem(text: String, containerColor: Color, contentColor: Color, isWarning: Boolean = false) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, if (isWarning) Color(0xFFFFCDD2) else MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.padding(end = 6.dp, bottom = 6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            if (isWarning) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(Color(0xFFD32F2F), RoundedCornerShape(100))
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = contentColor
            )
        }
    }
}

fun formatAllergens(allergensTags: List<String>?, allergensStr: String?): List<String> {
    val resultList = mutableListOf<String>()
    if (!allergensTags.isNullOrEmpty()) {
        allergensTags.forEach { tag ->
            val clean = tag.replace("en:", "").replace("fr:", "").trim().lowercase()
            val translated = when (clean) {
                "milk", "lait" -> "Lait"
                "gluten" -> "Gluten"
                "soybeans", "soy", "soja" -> "Soja"
                "nuts", "fruits-a-coque", "fruits à coque" -> "Fruits à coque"
                "eggs", "oeufs", "œufs" -> "Œufs"
                "mustard", "moutarde" -> "Moutarde"
                "peanuts", "arachides" -> "Arachides"
                "fish", "poisson" -> "Poisson"
                "sesame-seeds", "sésame", "sesame" -> "Sésame"
                "celery", "céleri", "celeri" -> "Céleri"
                "molluscs", "mollusques" -> "Mollusques"
                "crustaceans", "crustacés" -> "Crustacés"
                "lupin" -> "Lupin"
                "sulphur-dioxide-and-sulphites", "anhydride-sulfureux-et-sulfites", "sulfites" -> "Sulfites"
                else -> clean.replace('-', ' ').replace('_', ' ').replaceFirstChar { it.uppercase() }
            }
            if (translated.isNotBlank() && !resultList.contains(translated)) {
                resultList.add(translated)
            }
        }
    } else if (!allergensStr.isNullOrBlank()) {
        allergensStr.split(',').forEach { part ->
            val clean = part.replace("en:", "").replace("fr:", "").trim().lowercase()
            val translated = clean.replace('-', ' ').replace('_', ' ').replaceFirstChar { it.uppercase() }
            if (translated.isNotBlank() && !resultList.contains(translated)) {
                resultList.add(translated)
            }
        }
    }
    return resultList
}

fun formatAdditives(additivesTags: List<String>?): List<String> {
    val resultList = mutableListOf<String>()
    if (!additivesTags.isNullOrEmpty()) {
        additivesTags.forEach { tag ->
            val clean = tag.replace("en:", "").replace("fr:", "").trim().lowercase()
            val uppercase = clean.uppercase()
            if (uppercase.isNotBlank() && !resultList.contains(uppercase)) {
                resultList.add(uppercase)
            }
        }
    }
    return resultList
}


@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun NutrimentRow(label: String, value: String, isSubItem: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = if (isSubItem) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
            color = if (isSubItem) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
        )
    }
}



