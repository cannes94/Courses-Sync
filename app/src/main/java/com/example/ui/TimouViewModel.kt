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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

class TimouViewModel(application: Application) : AndroidViewModel(application) {

    private val _isProcessing = MutableStateFlow(false)
    val isProcessing: StateFlow<Boolean> = _isProcessing

    private val _extractedText = MutableStateFlow<String?>(null)
    val extractedText: StateFlow<String?> = _extractedText

    private val _correctedProducts = MutableStateFlow<List<String>>(emptyList())
    val correctedProducts: StateFlow<List<String>> = _correctedProducts

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage

    fun processImage(bitmap: Bitmap) {
        viewModelScope.launch {
            _isProcessing.value = true
            _errorMessage.value = null
            
            try {
                // 1. Prétraitement
                val processedBitmap = withContext(Dispatchers.Default) {
                    ImagePreprocessor.preprocessForOcr(bitmap)
                }

                // 2. Conversion en Base64
                val base64Image = withContext(Dispatchers.Default) {
                    val outputStream = ByteArrayOutputStream()
                    processedBitmap.compress(Bitmap.CompressFormat.JPEG, 90, outputStream)
                    Base64.encodeToString(outputStream.toByteArray(), Base64.NO_WRAP)
                }

                // 3. Appel à Gemini API
                val apiKey = BuildConfig.GEMINI_API_KEY
                if (apiKey.isBlank() || apiKey == "MY_GEMINI_API_KEY") {
                    _errorMessage.value = "Clé API Gemini manquante dans .env"
                    _isProcessing.value = false
                    return@launch
                }
                
                val prompt = "Extraire le texte de cette image qui représente une liste de courses manuscrite. Retourner uniquement le texte brut de la liste sans aucun autre commentaire."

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

                val model = com.example.utils.AppSettings.getGeminiModel(getApplication())
                val response = NetworkModule.geminiService.generateContent(model, apiKey, request)
                
                val text = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
                
                if (text.isNullOrBlank()) {
                    _errorMessage.value = "Aucun texte détecté sur l'image."
                } else {
                    _extractedText.value = text
                    
                    // 4. Correction et Parsing
                    val corrected = withContext(Dispatchers.Default) {
                        OcrTextCorrector.correctText(text)
                    }
                    _correctedProducts.value = corrected
                }
                
            } catch (e: retrofit2.HttpException) {
                val errorBody = e.response()?.errorBody()?.string() ?: e.localizedMessage
                if (e.code() == 403) {
                    _errorMessage.value = "Erreur 403 (Accès refusé). La clé API Gemini semble être invalide ou divulguée (leaked). Veuillez générer une nouvelle clé API et la mettre à jour dans les paramètres secrets.\n\nDétails: $errorBody"
                } else {
                    _errorMessage.value = "Erreur réseau (${e.code()}) : $errorBody"
                }
            } catch (e: Exception) {
                _errorMessage.value = "Erreur lors du traitement : ${e.localizedMessage}"
            } finally {
                _isProcessing.value = false
            }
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
            current[index] = newName
            _correctedProducts.value = current
        }
    }

    fun clearState() {
        _extractedText.value = null
        _correctedProducts.value = emptyList()
        _errorMessage.value = null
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
