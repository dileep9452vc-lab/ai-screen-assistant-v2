package com.aiscreen.assistant.ui

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.aiscreen.assistant.AssistantApp
import com.aiscreen.assistant.ai.AiProvider
import com.aiscreen.assistant.ai.AnthropicProvider
import com.aiscreen.assistant.ai.GeminiProvider
import com.aiscreen.assistant.ai.OpenAiCompatibleProvider
import com.aiscreen.assistant.capture.FrameBus
import com.aiscreen.assistant.capture.ScreenCaptureService
import com.aiscreen.assistant.data.AnswerHistoryEntity
import com.aiscreen.assistant.domain.AiConfig
import com.aiscreen.assistant.domain.AiProviderType
import com.aiscreen.assistant.domain.AssistantStatus
import com.aiscreen.assistant.ocr.QuestionRecognitionEngine
import com.aiscreen.assistant.overlay.OverlayService
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONObject

sealed interface ConnectionTestState {
    data object Idle : ConnectionTestState
    data object Testing : ConnectionTestState
    data class Success(val latencyMs: Long) : ConnectionTestState
    data class Error(val message: String) : ConnectionTestState
}

class AssistantViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as AssistantApp
    private val ocrEngine = QuestionRecognitionEngine()

    val config: StateFlow<AiConfig> = app.settings.configFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AiConfig())

    val history = app.database.historyDao().observeRecent(100)
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    private val _status = MutableStateFlow<AssistantStatus>(
        if (FrameBus.isCapturing) AssistantStatus.Listening else AssistantStatus.Idle
    )
    val status: StateFlow<AssistantStatus> = _status.asStateFlow()

    private val _isRunning = MutableStateFlow(FrameBus.isCapturing)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val _isOverlayVisible = MutableStateFlow(FrameBus.isOverlayVisible)
    val isOverlayVisible: StateFlow<Boolean> = _isOverlayVisible.asStateFlow()

    private val _selectedOption = MutableStateFlow<String?>(null)
    val selectedOption: StateFlow<String?> = _selectedOption.asStateFlow()

    private val _connectionTest = MutableStateFlow<ConnectionTestState>(ConnectionTestState.Idle)
    val connectionTest: StateFlow<ConnectionTestState> = _connectionTest.asStateFlow()

    private var lastFingerprint: String = ""
    private var activeRequestJob: Job? = null

    init {
        FrameBus.setListener { bitmap -> handleCapturedFrame(bitmap) }
        FrameBus.setCaptureStateListener { capturing ->
            _isRunning.value = capturing
            if (!capturing) {
                activeRequestJob?.cancel()
                lastFingerprint = ""
                _status.value = AssistantStatus.Idle
            } else if (_status.value is AssistantStatus.Idle) {
                _status.value = AssistantStatus.Listening
            }
        }
        FrameBus.setOverlayStateListener { visible ->
            _isOverlayVisible.value = visible
            if (_isRunning.value) {
                val (title, text) = currentNotificationSummary()
                pushNotificationUpdate(title, text, visible)
            }
        }
    }

    fun syncRuntimeState() {
        _isRunning.value = FrameBus.isCapturing
        _isOverlayVisible.value = FrameBus.isOverlayVisible
    }

    fun setRunning(running: Boolean) {
        _isRunning.value = running
        _status.value = if (running) AssistantStatus.Listening else AssistantStatus.Idle
        if (!running) {
            activeRequestJob?.cancel()
            lastFingerprint = ""
        }
    }

    fun setOverlayVisible(visible: Boolean) {
        _isOverlayVisible.value = visible
        FrameBus.setOverlayVisible(visible)
        val ctx = getApplication<Application>()
        val overlayIntent = Intent(ctx, OverlayService::class.java).apply {
            action = if (visible) OverlayService.ACTION_SHOW else OverlayService.ACTION_HIDE
        }
        ctx.startService(overlayIntent)

        if (_isRunning.value) {
            val (title, text) = currentNotificationSummary()
            pushNotificationUpdate(title, text, visible)
        }
    }

    fun selectManualOption(option: String) {
        _selectedOption.value = if (_selectedOption.value == option) null else option
    }

    fun updateCaptureInterval(intervalMs: Long) {
        val current = config.value
        val updated = current.copy(captureIntervalMs = intervalMs.coerceIn(800L, 10_000L))
        viewModelScope.launch {
            app.settings.saveConfig(updated)
        }
        if (_isRunning.value) {
            val ctx = getApplication<Application>()
            ctx.startService(
                Intent(ctx, ScreenCaptureService::class.java).apply {
                    action = ScreenCaptureService.ACTION_UPDATE_INTERVAL
                    putExtra(ScreenCaptureService.EXTRA_INTERVAL_MS, updated.captureIntervalMs)
                }
            )
        }
    }

    fun saveConfig(updated: AiConfig, rawApiKey: String?) {
        viewModelScope.launch {
            app.settings.saveConfig(updated)
            if (rawApiKey != null) {
                app.credentialStore.saveApiKey(updated.provider.name, rawApiKey)
            }
        }
        if (_isRunning.value) {
            val ctx = getApplication<Application>()
            ctx.startService(
                Intent(ctx, ScreenCaptureService::class.java).apply {
                    action = ScreenCaptureService.ACTION_UPDATE_INTERVAL
                    putExtra(ScreenCaptureService.EXTRA_INTERVAL_MS, updated.captureIntervalMs)
                }
            )
        }
    }

    fun resetConnectionTest() {
        _connectionTest.value = ConnectionTestState.Idle
    }

    fun testConnection(cfg: AiConfig, rawApiKey: String) {
        viewModelScope.launch {
            _connectionTest.value = ConnectionTestState.Testing
            val keyToUse = rawApiKey.trim().ifBlank { app.credentialStore.readApiKey(cfg.provider.name) }
            val result = providerFor(cfg.provider).testConnection(cfg, keyToUse)
            _connectionTest.value = result.fold(
                onSuccess = { ms -> ConnectionTestState.Success(ms) },
                onFailure = { err -> ConnectionTestState.Error(err.message ?: "Connection failed") }
            )
        }
    }

    fun hasKeyFor(provider: AiProviderType): Boolean = app.credentialStore.hasApiKey(provider.name)

    fun setVerified(id: Long, verified: Boolean?) {
        viewModelScope.launch { app.database.historyDao().setVerified(id, verified) }
    }

    fun clearHistory() {
        viewModelScope.launch { app.database.historyDao().clearAll() }
    }

    private fun handleCapturedFrame(bitmap: Bitmap) {
        if (!_isRunning.value) {
            bitmap.recycle()
            return
        }
        viewModelScope.launch {
            try {
                val cfg = config.value
                val question = ocrEngine.recognizeQuestion(bitmap, cfg.languageMode)
                if (question == null) {
                    if (cfg.autoMinimizeWhenIdle) {
                        pushOverlayUpdate(
                            mode = OverlayService.MODE_READY,
                            hasQuestion = false,
                            autoExpand = true
                        )
                    }
                    return@launch
                }
                if (question.fingerprint == lastFingerprint) return@launch
                lastFingerprint = question.fingerprint
                _selectedOption.value = null

                if (cfg.enableCache) {
                    val cached = app.database.historyDao().findCached(
                        question.fingerprint,
                        System.currentTimeMillis() - 60 * 60_000L
                    )
                    if (cached != null) {
                        val answer = com.aiscreen.assistant.domain.AssistantAnswer(
                            question = cached.question,
                            suggestedAnswer = cached.suggestedAnswer,
                            answerText = cached.answerText,
                            confidence = cached.confidence,
                            explanation = cached.explanation,
                            isUncertain = cached.isUncertain
                        )
                        _status.value = AssistantStatus.Answered(answer, cached.latencyMs, true)
                        pushOverlayUpdate(
                            mode = OverlayService.MODE_ANSWERED,
                            hasQuestion = !cached.isUncertain,
                            answer = cached.suggestedAnswer,
                            answerText = cached.answerText,
                            confidence = (cached.confidence * 100).toInt()
                        )
                        pushNotificationUpdate(
                            "Answer: ${cached.suggestedAnswer} (${(cached.confidence * 100).toInt()}%)",
                            cached.answerText.ifBlank { cached.explanation },
                            _isOverlayVisible.value
                        )
                        return@launch
                    }
                }

                activeRequestJob?.cancel()
                activeRequestJob = launch {
                    _status.value = AssistantStatus.Analyzing
                    pushOverlayUpdate(mode = OverlayService.MODE_ANALYZING, hasQuestion = false, autoExpand = false)

                    val started = System.currentTimeMillis()
                    val provider = providerFor(cfg.provider)
                    val apiKey = app.credentialStore.readApiKey(cfg.provider.name)
                    val result = provider.solveQuestion(question, cfg, apiKey)
                    val elapsed = System.currentTimeMillis() - started

                    result.onSuccess { answer ->
                        _status.value = AssistantStatus.Answered(answer, elapsed, false)
                        val pct = (answer.confidence * 100).toInt()
                        pushOverlayUpdate(
                            mode = OverlayService.MODE_ANSWERED,
                            hasQuestion = !answer.isUncertain,
                            answer = answer.suggestedAnswer,
                            answerText = answer.answerText,
                            confidence = pct
                        )
                        pushNotificationUpdate(
                            if (answer.isUncertain) "Uncertain ($pct%)" else "Answer: ${answer.suggestedAnswer} · $pct%",
                            answer.answerText.ifBlank { answer.explanation },
                            _isOverlayVisible.value
                        )
                        if (cfg.saveHistory) {
                            app.database.historyDao().insert(
                                AnswerHistoryEntity(
                                    fingerprint = question.fingerprint,
                                    question = answer.question,
                                    optionsJson = JSONObject(answer.detectedOptions).toString(),
                                    suggestedAnswer = answer.suggestedAnswer,
                                    answerText = answer.answerText,
                                    confidence = answer.confidence,
                                    explanation = answer.explanation,
                                    isUncertain = answer.isUncertain,
                                    provider = cfg.provider.displayName,
                                    model = cfg.model,
                                    latencyMs = elapsed,
                                    fromCache = false
                                )
                            )
                            app.database.historyDao().trimToLimit(cfg.retentionLimit)
                        }
                    }.onFailure { err ->
                        val msg = err.message ?: "Request failed"
                        _status.value = AssistantStatus.Error(msg)
                        pushOverlayUpdate(
                            mode = OverlayService.MODE_ERROR,
                            hasQuestion = false,
                            answerText = msg.take(36),
                            autoExpand = true
                        )
                        pushNotificationUpdate(
                            "AI Screen Assistant · Error",
                            msg.take(64),
                            _isOverlayVisible.value
                        )
                    }
                }
            } finally {
                bitmap.recycle()
            }
        }
    }

    private fun currentNotificationSummary(): Pair<String, String> = when (val s = _status.value) {
        is AssistantStatus.Answered -> {
            val pct = (s.answer.confidence * 100).toInt()
            "Answer: ${s.answer.suggestedAnswer} · $pct%" to s.answer.answerText.ifBlank { s.answer.explanation }
        }
        AssistantStatus.Analyzing -> "AI Screen Assistant · Analyzing…" to "Reading question from screen."
        is AssistantStatus.Error -> "AI Screen Assistant · Error" to s.message.take(64)
        else -> {
            val hint = if (_isOverlayVisible.value) "Monitoring visible screen." else "Overlay hidden · running in background."
            "AI Screen Assistant active" to hint
        }
    }

    private fun pushOverlayUpdate(
        mode: String,
        hasQuestion: Boolean,
        answer: String = "",
        answerText: String = "",
        confidence: Int = 0,
        autoExpand: Boolean = true
    ) {
        if (!_isOverlayVisible.value) return
        val ctx = getApplication<Application>()
        val intent = Intent(ctx, OverlayService::class.java).apply {
            action = OverlayService.ACTION_UPDATE
            putExtra(OverlayService.EXTRA_MODE, mode)
            putExtra(OverlayService.EXTRA_HAS_QUESTION, hasQuestion)
            putExtra(OverlayService.EXTRA_ANSWER, answer)
            putExtra(OverlayService.EXTRA_ANSWER_TEXT, answerText)
            putExtra(OverlayService.EXTRA_CONFIDENCE, confidence)
            putExtra(OverlayService.EXTRA_AUTO_EXPAND, autoExpand)
        }
        ctx.startService(intent)
    }

    private fun pushNotificationUpdate(title: String, text: String, overlayVisible: Boolean) {
        if (!_isRunning.value) return
        val ctx = getApplication<Application>()
        val intent = Intent(ctx, ScreenCaptureService::class.java).apply {
            action = ScreenCaptureService.ACTION_UPDATE_NOTIFICATION
            putExtra(ScreenCaptureService.EXTRA_NOTIFICATION_TITLE, title)
            putExtra(ScreenCaptureService.EXTRA_NOTIFICATION_TEXT, text)
            putExtra(ScreenCaptureService.EXTRA_OVERLAY_VISIBLE, overlayVisible)
        }
        ctx.startService(intent)
    }

    private fun providerFor(type: AiProviderType): AiProvider = when (type) {
        AiProviderType.GEMINI -> GeminiProvider()
        AiProviderType.OPENAI_COMPATIBLE, AiProviderType.CUSTOM -> OpenAiCompatibleProvider()
        AiProviderType.ANTHROPIC -> AnthropicProvider()
    }

    override fun onCleared() {
        FrameBus.setListener(null)
        FrameBus.setCaptureStateListener(null)
        FrameBus.setOverlayStateListener(null)
        ocrEngine.close()
        super.onCleared()
    }
}