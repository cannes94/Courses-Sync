package com.example.network

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class OpenFoodFactsResponse(
    val status: Int,
    val product: ProductInfo?
)

@JsonClass(generateAdapter = true)
data class ProductInfo(
    @field:Json(name = "product_name") val productName: String?,
    @field:Json(name = "image_front_small_url") val imageUrl: String?,
    @field:Json(name = "image_front_url") val imageLargeUrl: String?,
    @field:Json(name = "nutriscore_grade") val nutriscoreGrade: String?,
    @field:Json(name = "brands") val brands: String?,
    @field:Json(name = "quantity") val quantity: String?,
    @field:Json(name = "ingredients_text") val ingredientsText: String?,
    @field:Json(name = "nutriments") val nutriments: Nutriments?,
    @field:Json(name = "nova_group") val novaGroup: Int?,
    @field:Json(name = "allergens") val allergens: String?,
    @field:Json(name = "allergens_tags") val allergensTags: List<String>?,
    @field:Json(name = "additives_tags") val additivesTags: List<String>?
)

@JsonClass(generateAdapter = true)
data class Nutriments(
    @field:Json(name = "energy-kcal_100g") val energyKcal: Double?,
    @field:Json(name = "fat_100g") val fat: Double?,
    @field:Json(name = "saturated-fat_100g") val saturatedFat: Double?,
    @field:Json(name = "carbohydrates_100g") val carbohydrates: Double?,
    @field:Json(name = "sugars_100g") val sugars: Double?,
    @field:Json(name = "proteins_100g") val proteins: Double?,
    @field:Json(name = "salt_100g") val salt: Double?
)
