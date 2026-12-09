package com.example.data.network

import com.example.BuildConfig

object ApiKeyConfig {
    @Volatile
    private var manualGeminiKey: String = ""

    @Volatile
    private var manualOpenRouterKey: String = ""

    fun updateManualKeys(geminiKey: String, openRouterKey: String) {
        manualGeminiKey = geminiKey.trim()
        manualOpenRouterKey = openRouterKey.trim()
    }

    val geminiApiKey: String
        get() = manualGeminiKey.ifEmpty { BuildConfig.GEMINI_API_KEY.trim() }

    val openRouterApiKey: String
        get() = manualOpenRouterKey.ifEmpty { BuildConfig.OPENROUTER_API_KEY.trim() }

    val isGeminiManual: Boolean
        get() = manualGeminiKey.isNotEmpty()

    val isOpenRouterManual: Boolean
        get() = manualOpenRouterKey.isNotEmpty()

    val isGeminiConfigured: Boolean
        get() = geminiApiKey.isNotEmpty() && geminiApiKey != "MY_GEMINI_API_KEY"

    val isOpenRouterConfigured: Boolean
        get() = openRouterApiKey.isNotEmpty() && openRouterApiKey != "MY_OPENROUTER_API_KEY"
}
