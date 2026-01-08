package com.example.ondeviceai.viewmodel

import android.app.Application
import android.os.Environment
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ondeviceai.data.ChatMessage
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File


class ChatViewModel (application: Application) : AndroidViewModel(application) {
    private val _messages = MutableStateFlow<List<ChatMessage>>(listOf(
        ChatMessage("System: initializing...", isUser = false, isSystem = true)
    ))

    val messages = _messages.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading = _isLoading.asStateFlow()

    private var llmInference: LlmInference? = null

    private val MODEL_NAME = "gemma-2b-it-cpu-int4.bin"

    fun initModel(){
        viewModelScope.launch(Dispatchers.IO) {
            val modelFile = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                MODEL_NAME
            )

            if (!modelFile.exists()) {
                addSystemMessage("Error: File '$MODEL_NAME' not found in Downloads folder.")
                _isLoading.value = false
                return@launch
            }

            addSystemMessage("Loading Model... (Please wait)")


            try{
                val options = LlmInference.LlmInferenceOptions.builder()
                    .setModelPath(modelFile.absolutePath)
                    .setMaxTokens(1024)
                    .setResultListener{
                        partialResult, done ->
                        updateLastAiMessage(partialResult)
                    }
                    .build()
                llmInference = LlmInference.createFromOptions(getApplication(), options)

                addSystemMessage("Model Loaded! you can chat now. ")
                _isLoading.value = false
            } catch (e: Exception){
                addSystemMessage("Error: ${e.message}")
                _isLoading.value = false
            }
        }
    }

    fun sendMessage(text: String) {
        if (text.isBlank()) return

        val currentList = _messages.value.toMutableList()
        currentList.add(ChatMessage(text, true))
        currentList.add(ChatMessage("", false))
        _messages.value = currentList
        _isLoading.value = true

        // Create the conversational prompt
        val prompt = buildString {
            val history = _messages.value.dropLast(1)
            history.filterNot { it.isSystem }.forEach { message ->
                val role = if (message.isUser) "user" else "model"
                append("<start_of_turn>${role}\n")
                append("${message.text}<end_of_turn>\n")
            }
            append("<start_of_turn>model\n")
        }
        llmInference?.generateResponseAsync(prompt)
    }

    private fun updateLastAiMessage(newText: String){
        val currentList = _messages.value.toMutableList()
        if (currentList.isNotEmpty()) {
            val lastMessage = currentList.last()
            if (!lastMessage.isUser) {
                val updatedMessage = lastMessage.copy(text = lastMessage.text + newText)
                currentList[currentList.size - 1] = updatedMessage
                _messages.value = currentList
            }
        }
        _isLoading.value = false
    }

    private fun addSystemMessage(text: String){
        val currentList = messages.value.toMutableList()
        currentList.add(ChatMessage(text, false, true))
        _messages.value = currentList
    }
}