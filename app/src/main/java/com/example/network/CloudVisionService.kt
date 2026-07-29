package com.example.network

import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

interface CloudVisionService {
    @POST("v1/images:annotate")
    suspend fun annotateImage(
        @Header("x-goog-api-key") apiKey: String,
        @Body request: VisionRequest
    ): VisionResponse
}

data class VisionRequest(
    val requests: List<AnnotateImageRequest>
)

data class AnnotateImageRequest(
    val image: VisionImage,
    val features: List<VisionFeature>
)

data class VisionImage(
    val content: String // Base64 encoded image
)

data class VisionFeature(
    val type: String = "DOCUMENT_TEXT_DETECTION",
    val maxResults: Int = 1
)

data class VisionResponse(
    val responses: List<AnnotateImageResponse>?
)

data class AnnotateImageResponse(
    val fullTextAnnotation: TextAnnotation?,
    val error: VisionError?
)

data class TextAnnotation(
    val text: String?
)

data class VisionError(
    val code: Int?,
    val message: String?
)
