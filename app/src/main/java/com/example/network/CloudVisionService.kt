package com.example.network

import com.squareup.moshi.JsonClass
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

@JsonClass(generateAdapter = true)
data class VisionRequest(
    val requests: List<AnnotateImageRequest>
)

@JsonClass(generateAdapter = true)
data class AnnotateImageRequest(
    val image: VisionImage,
    val features: List<VisionFeature>
)

@JsonClass(generateAdapter = true)
data class VisionImage(
    val content: String // Base64 encoded image
)

@JsonClass(generateAdapter = true)
data class VisionFeature(
    val type: String = "DOCUMENT_TEXT_DETECTION",
    val maxResults: Int = 1
)

@JsonClass(generateAdapter = true)
data class VisionResponse(
    val responses: List<AnnotateImageResponse>?
)

@JsonClass(generateAdapter = true)
data class AnnotateImageResponse(
    val fullTextAnnotation: TextAnnotation?,
    val error: VisionError?
)

@JsonClass(generateAdapter = true)
data class TextAnnotation(
    val text: String?
)

@JsonClass(generateAdapter = true)
data class VisionError(
    val code: Int?,
    val message: String?
)
