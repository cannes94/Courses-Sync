package com.example.network

import retrofit2.http.GET
import retrofit2.http.Query

interface AppUpdateService {
    @GET("uc?export=download")
    suspend fun fetchLatest(@Query("id") fileId: String): AppUpdateInfo
}
