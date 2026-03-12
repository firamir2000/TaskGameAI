package com.example.taskgame.model

import kotlinx.serialization.Serializable

@Serializable
data class GenerateStepsRequest(
    val task: String
)

@Serializable
data class GenerateStepsResponse(
    val steps: List<String>
)

data class SubTask(
    val id: Int,
    val text: String,
    val done: Boolean = false
)

data class Quest(
    val id: Int,
    val title: String,
    val expanded: Boolean = true,
    val done: Boolean = false,
    val subtasks: List<SubTask> = emptyList()
)
