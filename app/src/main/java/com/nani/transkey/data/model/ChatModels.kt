package com.nani.transkey.data.model

data class ChatMessage(
    val role: String,    // "user" or "assistant"
    val content: String
)

data class ChatRequest(
    val messages: List<ChatMessage>,
    val language: String
)

data class ChatResponse(
    val reply: String,
    val provider: String
)
