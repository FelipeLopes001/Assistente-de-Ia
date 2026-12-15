package br.com.meuassistenteia

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ChatMessage(val role: String, val content: String)
data class ModelOption(val id: String, val name: String)
data class AssistantState(
    val apiKey: String = "",
    val modelId: String = "",
    val models: List<ModelOption> = emptyList(),
    val messages: List<ChatMessage> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null
)

class AssistantViewModel : ViewModel() {
    private val api = OpenRouterApi()
    private val _state = MutableStateFlow(AssistantState())
    val state = _state.asStateFlow()

    fun setApiKey(value: String) = _state.update { it.copy(apiKey = value, error = null) }
    fun setModel(value: String) = _state.update { it.copy(modelId = value) }
    fun setError(value: String) = _state.update { it.copy(error = value) }

    fun loadModels() = viewModelScope.launch {
        _state.update { it.copy(loading = true, error = null) }
        runCatching { api.models(_state.value.apiKey) }
            .onSuccess { models -> _state.update { s -> s.copy(models = models, loading = false) } }
            .onFailure { e -> _state.update { s -> s.copy(loading = false, error = e.message ?: "Falha ao carregar modelos") } }
    }

    fun send(text: String) = viewModelScope.launch {
        val current = _state.value
        if (text.isBlank() || current.apiKey.isBlank() || current.modelId.isBlank()) {
            _state.update { it.copy(error = "Configure a chave e selecione um modelo nas configurações.") }
            return@launch
        }
        val updated = current.messages + ChatMessage("user", text)
        _state.update { it.copy(messages = updated, loading = true, error = null) }
        runCatching { api.chat(current.apiKey, current.modelId, updated) }
            .onSuccess { answer -> _state.update { s -> s.copy(messages = s.messages + ChatMessage("assistant", answer), loading = false) } }
            .onFailure { e -> _state.update { it.copy(loading = false, error = e.message ?: "Falha na chamada") } }
    }
}
