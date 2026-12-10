package com.example.myapp.core.data.remote

import retrofit2.Response
import retrofit2.http.GET

interface HealthService {
    @GET("/health")
    suspend fun check(): Response<Unit>
}