package com.example.taskgame.network

import com.example.taskgame.model.GenerateStepsRequest
import com.example.taskgame.model.GenerateStepsResponse
import retrofit2.http.Body
import retrofit2.http.POST

interface ApiService {
    @POST("generate-steps")
    suspend fun generateSteps(
        @Body request: GenerateStepsRequest
    ): GenerateStepsResponse
}
