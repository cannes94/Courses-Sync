package com.example.network

import retrofit2.http.GET

interface AppUpdateService {
    @GET("cannes94/Courses-Sync/main/update.json")
    suspend fun fetchLatest(): AppUpdateInfo
}
