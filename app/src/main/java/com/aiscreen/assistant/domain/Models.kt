package com.aiscreen.assistant.domain

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

enum class AiProviderType(val displayName: String, val defaultBaseUrl: String, val defaultModel: String) {
    GEMINI("Google Gemini", "https://generativelanguage.googleapis.com/v1beta", "gemini-2.5-flash-lite"),
    OPENAI_COMPATIBLE("OpenAI-Compatible", "https://api.openai.com/v1", "gpt-4o-mini"),
    ANTHROPIC("Anthropic Claude", "https://api.anthropic.com/v1", "claude-3-5-haiku-latest"),
    CUSTOM("Custom Endpoint", "https://example.com/v1", "custom-model")
}

enum class OcrLanguageMode(val label: String) {
    AUTO("Auto"),
    ENGLISH("English"),
    HINDI("Hindi"),
    BILINGUAL("Hindi + English")
}

@Serializable
data class StructuredQuestion(
    val question: String,
    @SerialName("detected_options") val detectedOptions: Map<String, String> = emptyMap(),
    val language: String = "en",
    val isMath: Boolean = false,
    val fingerprint: String = ""
)

@Serializable
data class AssistantAnswer(
    val question: String = "",
    @SerialName("detected_options") val detectedOptions: Map<String, String> = emptyMap(),
    @SerialName("suggested_answer") val suggestedAnswer: String = "UNCERTAIN",
    @SerialName("answer_text") val answerText: String = "",
    val confidence: Double = 0.0,
    val explanation: String = "",
    @SerialName("is_uncertain") val isUncertain: Boolean = false
)

data class AiConfig(
    val provider: AiProviderType = AiProviderType.GEMINI,
    val model: String = provider.defaultModel,
    val baseUrl: String = provider.defaultBaseUrl,
    val temperature: Float = 0.1f,
    val maxTokens: Int = 384,
    val timeoutMs: Long = 20_000L,
    val captureIntervalMs: Long = 1_200L,
    val frameDiffThresholdPct: Float = 4.0f,
    val languageMode: OcrLanguageMode = OcrLanguageMode.BILINGUAL,
    val confidenceThreshold: Double = 0.65,
    val autoMinimizeWhenIdle: Boolean = true,
    val retentionLimit: Int = 50,
    val enableCache: Boolean = true,
    val saveHistory: Boolean = true
)

sealed interface AssistantStatus {
    data object Idle : AssistantStatus
    data object Listening : AssistantStatus
    data object Analyzing : AssistantStatus
    data class Answered(val answer: AssistantAnswer, val latencyMs: Long, val fromCache: Boolean) : AssistantStatus
    data class Error(val message: String) : AssistantStatus
}