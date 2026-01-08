package com.example.ondeviceai.data

data class ChatMessage(
    val text: String = "",
    val isUser: Boolean,
    val isSystem: Boolean = false

)