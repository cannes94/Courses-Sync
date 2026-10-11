package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Base64
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.network.GeminiContent
import com.example.network.GeminiInlineData
import com.example.network.GeminiPart
import com.example.network.GeminiRequest
import com.example.network.NetworkModule
import com.example.utils.ImagePreprocessor
import com.example.utils.OcrTextCorrector
import com.example.utils.GeminiErrorMapper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.SocketTimeoutException

class TimouViewModel(application: Application) : AndroidViewModel(application) {

    private val _isProcessing = MutableStateFlow(false)
    val isProcessing: StateFlow<Boolean> = _isProcessing

    private val _extractedText = MutableStateFlow<String?>(null)
    val extractedText: StateFlow<String?> = _extractedText

    private val _correctedProducts = MutableStateFlow<List<OcrTextCorrector.ParsedProduct>>(emptyList())
    val correctedProducts: StateFlow<List<OcrTextCorrector.ParsedProduct>> = _correctedProducts

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage

    private val _canRetry = MutableStateFlow(false)
    val canRetry: StateFlow<Boolean> = _canRetry

    private var lastBitmap: Bitmap? = null

    fun processImage(bitmap: Bitmap) {
        lastBitmap = bitmap
        _canRetry.value = true
        viewModelScope.launch {
            executeWithRetry(bitmap, forcedModel = null)
        }
    }

    fun retryLast() {
        val bitmap = lastBitmap ?: return
        viewModelScope.launch {
            executeWithRetry(bitmap, forcedModel = null)
        }
    }

    fun retryWithStableFallback() {
        val bitmap = lastBitmap ?: return
        viewModelScope.launch {
            executeWithRetry(bitmap, forcedModel = "gemini-2.5-flash")
        }
    }

    private suspend fun executeWithRetry(bitmap: Bitmap, forcedModel: String?) {
        _isProcessing.value = true
        _errorMessage.value = null

        try {
            // 1. Prétraitement
            val processedBitmap = withContext(Dispatchers.Default) {
                ImagePreprocessor.preprocessForOcr(bitmap)
            }

            // 2. Conversion en Base64 (une seule fois, réutilisée pour tous les essais)
            val base64Image = withContext(Dispatchers.Default) {
                val outputStream = ByteArrayOutputStream()
                processedBitmap.compress(Bitmap.CompressFormat.JPEG, 90, outputStream)
                Base64.encodeToString(outputStream.toByteArray(), Base64.NO_WRAP)
            }

            // 3. Appels Gemini avec retry + fallback
            val apiKey = BuildConfig.GEMINI_API_KEY
            if (apiKey.isBlank() || apiKey == "MY_GEMINI_API_KEY") {
                _errorMessage.value = "Clé API Gemini manquante dans .env"
                return
            }

            val prompt = "Extraire le texte de cette image qui représente une liste de courses manuscrite. Retourner uniquement le texte brut de la liste, une ligne par article, sans puces (-, *, •), sans guillemets, sans aucun autre commentaire."

            val request = GeminiRequest(
                contents = listOf(
                    GeminiContent(
                        parts = listOf(
                            GeminiPart(text = prompt),
                            GeminiPart(
                                inlineData = GeminiInlineData(
                                    mimeType = "image/jpeg",
                                    data = base64Image
                                )
                            )
                        )
                    )
                )
            )

            val primaryModel = forcedModel
                ?: com.example.utils.AppSettings.getGeminiModel(getApplication())
            val modelsToTry = if (forcedModel != null) {
                listOf(forcedModel)
            } else {
                GeminiErrorMapper.buildAttemptModels(primaryModel)
            }

            var lastErrorCode: Int? = null
            var lastErrorModel = modelsToTry.first()
            var usedFallback = false

            for ((modelIndex, model) in modelsToTry.withIndex()) {
                // 2 essais sur le modèle principal, 1 seul sur les fallbacks
                val maxAttempts = if (modelIndex == 0 && forcedModel == null) 2 else 1
                for (attempt in 1..maxAttempts) {
                    try {
                        val response = NetworkModule.geminiService.generateContent(model, apiKey, request)
                        val text = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text

                        if (text.isNullOrBlank()) {
                            _errorMessage.value = GeminiErrorMapper.noTextMessage()
                        } else {
                            _extractedText.value = text

                            // 4. Correction et Parsing (nettoie puces "- citron" -> "Citron", extrait "x5" en quantité)
                            val corrected = withContext(Dispatchers.Default) {
                                OcrTextCorrector.parseProducts(text)
                            }
                            _correctedProducts.value = corrected
                            _errorMessage.value = null
                        }
                        return
                    } catch (e: retrofit2.HttpException) {
                        val code = e.code()
                        lastErrorCode = code
                        lastErrorModel = model
                        // Ne jamais logger le body brut (peut contenir la clé) : message ami uniquement.
                        if (!GeminiErrorMapper.shouldFallback(code)) {
                            _errorMessage.value = GeminiErrorMapper.friendlyMessage(code, model)
                            return
                        }
                        usedFallback = modelIndex < modelsToTry.lastIndex || attempt < maxAttempts
                        // 429 (quota épuisé) : pas de retry du même modèle, on passe au suivant.
                        if (GeminiErrorMapper.isQuotaExceeded(code)) break
                        // 5xx saturation : retry du même modèle après 3 s.
                        if (attempt < maxAttempts) {
                            delay(3000L)
                        }
                    } catch (e: SocketTimeoutException) {
                        lastErrorCode = null
                        lastErrorModel = model
                        if (attempt < maxAttempts) {
                            delay(3000L)
                        }
                    } catch (e: java.net.UnknownHostException) {
                        _errorMessage.value = "Pas de connexion internet. Vérifie ton réseau puis touche Réessayer."
                        return
                    }
                }
                // Passage au modèle suivant après échec retryable (pas de délai supplémentaire ici,
                // le prochain appel part tout de suite pour rester réactif).
            }

            // Tous les modèles ont échoué : message ami basé sur la dernière erreur vue.
            val code = lastErrorCode
            _errorMessage.value = if (code != null) {
                val base = GeminiErrorMapper.friendlyMessage(code, lastErrorModel)
                if (usedFallback && modelsToTry.size > 1) {
                    "$base\n\nTous les modèles essayés (${modelsToTry.joinToString(", ")}) sont indisponibles pour le moment."
                } else {
                    base
                }
            } else {
                GeminiErrorMapper.timeoutMessage(lastErrorModel)
            }

        } catch (e: Exception) {
            _errorMessage.value = "Erreur lors du traitement : ${e.localizedMessage}"
        } finally {
            _isProcessing.value = false
        }
    }

    fun processUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource(getApplication<Application>().contentResolver, uri))
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(getApplication<Application>().contentResolver, uri)
                }
                
                // Copy bitmap to ensure it's mutable if needed and in ARGB_8888
                val softwareBitmap = bitmap.copy(Bitmap.Config.ARGB_8888, true)
                processImage(softwareBitmap)
            } catch (e: Exception) {
                _errorMessage.value = "Erreur de lecture de l'image : ${e.localizedMessage}"
            }
        }
    }

    fun removeProduct(index: Int) {
        val current = _correctedProducts.value.toMutableList()
        if (index in current.indices) {
            current.removeAt(index)
            _correctedProducts.value = current
        }
    }
    
    fun updateProduct(index: Int, newName: String) {
        val current = _correctedProducts.value.toMutableList()
        if (index in current.indices && newName.isNotBlank()) {
            current[index] = current[index].copy(name = newName.trim())
            _correctedProducts.value = current
        }
    }

    fun updateQuantity(index: Int, quantity: Int) {
        val current = _correctedProducts.value.toMutableList()
        if (index in current.indices) {
            current[index] = current[index].copy(quantity = quantity.coerceIn(1, 99))
            _correctedProducts.value = current
        }
    }

    fun clearState() {
        _extractedText.value = null
        _correctedProducts.value = emptyList()
        _errorMessage.value = null
        lastBitmap = null
        _canRetry.value = false
    }
}

class TimouViewModelFactory(private val application: Application) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(TimouViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return TimouViewModel(application) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
