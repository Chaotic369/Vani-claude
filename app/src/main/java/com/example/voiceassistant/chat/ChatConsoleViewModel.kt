package com.example.voiceassistant.chat

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.voiceassistant.App
import com.example.voiceassistant.ai.AiMessage
import com.example.voiceassistant.ai.AiPool
import com.example.voiceassistant.ai.AiRequest
import com.example.voiceassistant.ai.PinnedModel
import com.example.voiceassistant.ai.normalizedForChat
import com.example.voiceassistant.macro.ConfigPatch
import com.example.voiceassistant.router.InputSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ChatUiState(
    val threadId: String = "default_thread",
    val messages: List<ChatMessageItem> = emptyList(),
    val isStreaming: Boolean = false,
    val statusLabel: String = "Ready",
    val selectedProviderOverride: String? = null,
    val pendingConfirmation: PendingActionConfirmation? = null,
    val pendingPatch: ConfigPatch? = null
)

/** Chat console: every message goes through the five-tier router first, then falls back to plain AI chat. */
class ChatConsoleViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as App
    private val repo = ChatRepository(app.database.chatDao())
    private val tts by lazy { ChatTtsPlayer(app) }

    private val _uiState = MutableStateFlow(ChatUiState())
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    private var activeJob: Job? = null

    init {
        val threadId = _uiState.value.threadId
        viewModelScope.launch {
            repo.ensureThread(threadId, "Console")
            repo.observeMessages(threadId).collect { items ->
                _uiState.update { it.copy(messages = items) }
            }
        }
        viewModelScope.launch {
            app.confirmationManager.pending.collect { req ->
                _uiState.update {
                    it.copy(
                        pendingConfirmation = req?.let { r ->
                            PendingActionConfirmation(r.id, r.risk, r.prompt, "")
                        }
                    )
                }
            }
        }
    }

    fun selectProviderOverride(provider: String?) {
        _uiState.update { it.copy(selectedProviderOverride = provider) }
    }

    fun sendMessage(rawText: String, agentMode: Boolean = true) {
        val text = rawText.trim()
        if (text.isEmpty()) return
        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            val threadId = _uiState.value.threadId
            repo.appendUserMessage(threadId, text)
            _uiState.update { it.copy(isStreaming = true, statusLabel = "Routing...") }
            try {
                if (agentMode) {
                    val r = withContext(Dispatchers.Default) {
                        app.executionRouter.handle(text, InputSource.CHAT) { step ->
                            _uiState.update { s -> s.copy(statusLabel = step) }
                        }
                    }
                    if (r.handled) {
                        repo.appendAssistantMessage(
                            threadId = threadId,
                            text = r.chatReply?.takeIf { it.isNotBlank() } ?: r.message,
                            trace = ActionTraceSummary(r.tier, r.route, r.target.orEmpty(), r.latencyMs, r.success)
                        )
                        _uiState.update { it.copy(isStreaming = false, statusLabel = "Done", pendingPatch = r.patch ?: it.pendingPatch) }
                        return@launch
                    }
                }
                streamChat(threadId)
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                repo.appendAssistantMessage(threadId, "Error: ${t.message ?: t.javaClass.simpleName}")
                _uiState.update { it.copy(isStreaming = false, statusLabel = "Error") }
            }
        }
    }

    private suspend fun streamChat(threadId: String) {
        val history = _uiState.value.messages.takeLast(12)
            .map { AiMessage(it.role, it.text) }
            .normalizedForChat()
        val msgId = repo.createStreamingAssistantMessage(threadId)
        val sb = StringBuilder()
        val pinned = _uiState.value.selectedProviderOverride?.let { p ->
            app.configManager.aiProviders.modelCatalog[p]?.firstOrNull()?.let { PinnedModel(p, it) }
        }
        try {
            val resp = app.aiOrchestrator.stream(
                pool = AiPool.CHAT,
                request = AiRequest(history, "You are a helpful, concise voice and screen assistant.", 0.4f, 1024),
                pinned = pinned,
                onStatus = { s -> _uiState.update { it.copy(statusLabel = s) } },
                onReset = { sb.clear() },
                onDelta = { chunk ->
                    sb.append(chunk)
                    viewModelScope.launch { repo.updateStreamingMessage(msgId, sb.toString()) }
                }
            )
            repo.finalizeMessage(msgId, resp.text.ifBlank { sb.toString() })
            _uiState.update { it.copy(isStreaming = false, statusLabel = "Ready") }
        } catch (e: CancellationException) {
            repo.finalizeMessage(msgId, sb.toString().ifBlank { "(stopped)" })
            throw e
        } catch (t: Throwable) {
            repo.finalizeMessage(msgId, sb.toString().ifBlank { "Error: ${t.message ?: "All AI providers failed"}" })
            _uiState.update { it.copy(isStreaming = false, statusLabel = "Error") }
        }
    }

    fun stopGeneration() {
        activeJob?.cancel()
        activeJob = null
        app.confirmationManager.cancelAll()
        _uiState.update { it.copy(isStreaming = false, statusLabel = "Stopped") }
    }

    fun approveConfirmation() {
        _uiState.value.pendingConfirmation?.let { app.confirmationManager.resolve(it.id, true) }
    }

    fun cancelConfirmation() {
        _uiState.value.pendingConfirmation?.let { app.confirmationManager.resolve(it.id, false) }
    }

    fun savePatch(patch: ConfigPatch) {
        viewModelScope.launch {
            val r = app.executionRouter.savePatch(patch)
            repo.appendAssistantMessage(_uiState.value.threadId, r.message)
            _uiState.update { it.copy(pendingPatch = null, statusLabel = if (r.ok) "Macro saved" else "Save failed") }
        }
    }

    fun dismissPatch(patch: ConfigPatch) {
        app.executionRouter.dismissPatch(patch)
        _uiState.update { it.copy(pendingPatch = null) }
    }

    fun speakMessage(text: String) {
        tts.speak(text)
    }

    override fun onCleared() {
        runCatching { tts.shutdown() }
        super.onCleared()
    }
}
