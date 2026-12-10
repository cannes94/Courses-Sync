package com.example.network

import com.example.BuildConfig
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor

object NetworkModule {
    private const val BASE_URL = "https://world.openfoodfacts.org/"

    private val moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()

    // Niveau BODY réservé aux builds debug : en release, aucune requête/réponse
    // n'est écrite dans Logcat.
    private fun loggingInterceptor(vararg redactedHeaders: String) =
        HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BODY
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
            redactedHeaders.forEach { redactHeader(it) }
        }

    private val client = OkHttpClient.Builder()
        .addInterceptor(loggingInterceptor())
        .build()

    private val retrofit = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(client)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()

    val openFoodFactsService: OpenFoodFactsService by lazy {
        retrofit.create(OpenFoodFactsService::class.java)
    }

    private const val GEMINI_BASE_URL = "https://generativelanguage.googleapis.com/"

    private val geminiClient = OkHttpClient.Builder()
        .connectTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
        .writeTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
        // "x-goog-api-key" est redacté même en debug : la clé n'apparaît jamais dans Logcat.
        .addInterceptor(loggingInterceptor("x-goog-api-key"))
        .build()

    private val geminiRetrofit = Retrofit.Builder()
        .baseUrl(GEMINI_BASE_URL)
        .client(geminiClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()

    val geminiService: GeminiService by lazy {
        geminiRetrofit.create(GeminiService::class.java)
    }

    private const val UPDATE_BASE_URL = "https://drive.google.com/"

    /**
     * ID du fichier update.json sur Google Drive (lien « Toute personne disposant du lien »).
     * À remplacer par l'ID réel après création du fichier sur Drive — l'ID fait partie du
     * lien de partage : ne pas pousser ce fichier sur un dépôt public sans réfléchir
     * (l'ID y deviendrait public, comme dans l'APK distribué).
     */
    const val UPDATE_JSON_FILE_ID = "REMPLACER_PAR_ID_GOOGLE_DRIVE"

    private val updateRetrofit = Retrofit.Builder()
        .baseUrl(UPDATE_BASE_URL)
        .client(client)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()

    val appUpdateService: AppUpdateService by lazy {
        updateRetrofit.create(AppUpdateService::class.java)
    }

    // APK bytes must never go through the logging interceptor (even in debug).
    val downloadClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(120, java.util.concurrent.TimeUnit.SECONDS)
        .writeTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
        .build()
}
