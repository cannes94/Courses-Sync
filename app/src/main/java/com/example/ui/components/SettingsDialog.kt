package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.filled.Refresh
import com.example.BuildConfig
import com.example.network.AppApkDownloader
import com.example.network.AppUpdateInfo
import com.example.network.NetworkModule
import com.example.utils.AppSettings
import com.example.utils.AppUpdateChecker
import com.example.utils.ApkInstaller
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var currentModel by remember { mutableStateOf(AppSettings.getGeminiModel(context)) }
    var inputModel by remember { mutableStateOf(currentModel) }
    var categoryLogText by remember { mutableStateOf(AppSettings.getCategoryLogText(context)) }

    val scope = rememberCoroutineScope()
    var isChecking by remember { mutableStateOf(false) }
    var availableUpdate by remember { mutableStateOf<AppUpdateInfo?>(null) }
    var updateStatusText by remember { mutableStateOf<String?>(null) }
    var updateErrorText by remember { mutableStateOf<String?>(null) }
    var downloadPercent by remember { mutableStateOf<Int?>(null) } // null = pas de téléchargement, -1 = indéterminé
    var pendingApkFile by remember { mutableStateOf<File?>(null) }

    val installImpossibleText =
        "Installation impossible : l'installateur n'a pas pu être lancé. Réessayez."

    val installPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        val file = pendingApkFile
        if (file != null && ApkInstaller.canRequestInstalls(context)) {
            val started = try {
                context.startActivity(ApkInstaller.buildInstallIntent(context, file))
                true
            } catch (e: Exception) {
                false
            }
            if (started) {
                availableUpdate = null
                updateStatusText = "Téléchargement terminé : installation…"
            } else {
                updateStatusText = null
                updateErrorText = installImpossibleText
            }
        } else if (file != null) {
            updateStatusText = null
            updateErrorText = "Autorisation d'installation refusée : la mise à jour ne peut pas être installée."
        }
    }

    fun launchInstall(file: File) {
        pendingApkFile = file
        val direct = ApkInstaller.canRequestInstalls(context)
        val started = ApkInstaller.tryStartInstall(context, file) { intent ->
            installPermissionLauncher.launch(intent)
        }
        if (!started) {
            updateStatusText = null
            updateErrorText = installImpossibleText
        } else if (direct) {
            availableUpdate = null
            updateStatusText = "Téléchargement terminé : installation…"
        } else {
            updateStatusText = "Téléchargement terminé : autorisation d'installation requise…"
        }
    }

    val presetModels = listOf(
        "gemini-3.6-flash",
        "gemini-3.5-flash",
        "gemini-3.5-flash-lite",
        "gemini-3.8-flash"
    )

    val scrollState = rememberScrollState()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.Settings,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Paramètres du programme", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Active Model Banner
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "MODÈLE GEMINI ACTIF",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp),
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = currentModel,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                HorizontalDivider()

                // Register / Modify Model
                Text(
                    text = "Changer ou enregistrer un nouveau modèle",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )

                // Quick presets
                Text(
                    text = "Suggérés :",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(presetModels) { preset ->
                        val isSelected = preset.equals(inputModel, ignoreCase = true)
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                inputModel = preset
                            },
                            label = { Text(preset, style = MaterialTheme.typography.labelSmall) },
                            leadingIcon = if (isSelected) {
                                { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp)) }
                            } else null
                        )
                    }
                }

                // Chaîne de secours automatique
                Text(
                    text = "Secours automatique si le modèle sélectionné échoue : gemini-3.5-flash-lite (500 requêtes/jour), puis les modèles suivants de la liste, et enfin gemini-2.5-flash puis gemini-2.5-flash-lite.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Custom Input
                OutlinedTextField(
                    value = inputModel,
                    onValueChange = { inputModel = it },
                    label = { Text("Identifiant du modèle Gemini") },
                    placeholder = { Text("ex: gemini-3.6-flash") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Saisissez un nom de modèle Gemini si une nouvelle version apparaît sans recompiler l'application.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                HorizontalDivider()

                // App Update Section (vérification manuelle uniquement)
                Text(
                    text = "Mise à jour de l'application",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    text = "Version actuelle : ${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                val availableInfo = availableUpdate
                if (!availableInfo?.changelog.isNullOrBlank()) {
                    Text(
                        text = "Nouveautés de la version ${availableInfo?.versionName} :\n${availableInfo?.changelog}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Button(
                    onClick = {
                        if (availableInfo != null) {
                            downloadPercent = 0
                            updateErrorText = null
                            scope.launch {
                                try {
                                    val file = AppApkDownloader.downloadApk(
                                        context,
                                        availableInfo.apkUrl,
                                        availableInfo.sha256
                                    ) { read, total ->
                                        downloadPercent =
                                            if (total > 0) ((read * 100) / total).toInt() else -1
                                    }
                                    launchInstall(file)
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    val detail = e.localizedMessage?.takeIf { it.isNotBlank() }
                                    updateErrorText =
                                        if (detail != null && (detail.startsWith("Téléchargement") || detail.startsWith("Fichier"))) {
                                            detail
                                        } else {
                                            "Téléchargement impossible" + (detail?.let { " : $it" } ?: ". Réessayez.")
                                        }
                                } finally {
                                    downloadPercent = null
                                }
                            }
                        } else {
                            isChecking = true
                            updateErrorText = null
                            scope.launch {
                                try {
                                    val remote = NetworkModule.appUpdateService.fetchLatest(
                                        NetworkModule.UPDATE_JSON_FILE_ID
                                    )
                                    if (AppUpdateChecker.isUpdateAvailable(BuildConfig.VERSION_CODE, remote)) {
                                        availableUpdate = remote
                                        updateStatusText = null
                                    } else {
                                        availableUpdate = null
                                        updateStatusText = "Vous êtes à jour (version ${BuildConfig.VERSION_NAME})"
                                    }
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    updateErrorText = AppUpdateChecker.friendlyMessage(e)
                                } finally {
                                    isChecking = false
                                }
                            }
                        }
                    },
                    enabled = !isChecking && downloadPercent == null,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        when {
                            isChecking -> "Vérification…"
                            downloadPercent != null ->
                                if (downloadPercent!! >= 0) "Téléchargement… ${downloadPercent}%" else "Téléchargement…"
                            availableInfo != null -> "Télécharger la version ${availableInfo.versionName}"
                            else -> "Vérifier les mises à jour"
                        }
                    )
                }

                if (isChecking) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Vérification en cours…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (downloadPercent != null) {
                    val percent = downloadPercent!!
                    if (percent >= 0) {
                        LinearProgressIndicator(
                            progress = { percent / 100f },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }

                if (!updateStatusText.isNullOrBlank()) {
                    Text(
                        text = updateStatusText!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (!updateErrorText.isNullOrBlank()) {
                    Text(
                        text = updateErrorText!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                HorizontalDivider()

                // Category Log Section
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.AutoMirrored.Filled.ListAlt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Journal des catégories d'articles",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Text(
                    text = "Liste des nouveaux articles ou modifications de catégories effectuées :",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 80.dp, max = 160.dp)
                ) {
                    Box(modifier = Modifier.padding(10.dp)) {
                        if (categoryLogText.isBlank()) {
                            Text(
                                text = "Aucune modif ou nouvel article enregistré.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Text(
                                text = categoryLogText,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            if (categoryLogText.isNotBlank()) {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                val clip = ClipData.newPlainText("Journal des catégories", categoryLogText)
                                clipboard.setPrimaryClip(clip)
                                Toast.makeText(context, "Journal copié dans le presse-papier !", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, "Le journal est vide", Toast.LENGTH_SHORT).show()
                            }
                        },
                        enabled = categoryLogText.isNotBlank()
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copier le journal")
                    }

                    if (categoryLogText.isNotBlank()) {
                        TextButton(
                            onClick = {
                                AppSettings.clearCategoryLog(context)
                                categoryLogText = ""
                                Toast.makeText(context, "Journal effacé", Toast.LENGTH_SHORT).show()
                            }
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Effacer")
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (inputModel.isNotBlank()) {
                        AppSettings.setGeminiModel(context, inputModel.trim())
                        currentModel = AppSettings.getGeminiModel(context)
                        Toast.makeText(context, "Modèle Gemini enregistré : $currentModel", Toast.LENGTH_SHORT).show()
                        onDismiss()
                    }
                },
                enabled = inputModel.isNotBlank()
            ) {
                Text("Enregistrer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Fermer")
            }
        }
    )
}

