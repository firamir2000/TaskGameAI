package com.example.taskgame.network

import com.example.taskgame.BuildConfig
import com.example.taskgame.model.GenerateStepsRequest
import com.example.taskgame.model.GenerateStepsResponse
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import retrofit2.Retrofit
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory


class Repository {
    private val json = Json {
        ignoreUnknownKeys = true
    }

    private val retrofit = Retrofit.Builder()
        .baseUrl(BuildConfig.BASE_URL)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()

    private val api = retrofit.create(ApiService::class.java)

    suspend fun generateSteps(task: String): GenerateStepsResponse {
        return api.generateSteps(GenerateStepsRequest(task))
    }
}
