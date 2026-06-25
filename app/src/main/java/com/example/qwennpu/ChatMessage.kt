package com.example.qwennpu

data class ChatMessage(
    val text: String,
    val isUser: Boolean,
    val isComplete: Boolean = true
)
