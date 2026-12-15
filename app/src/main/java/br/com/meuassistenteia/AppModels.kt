package br.com.meuassistenteia

import org.json.JSONObject

data class ProviderPreset(val id: String, val name: String, val baseUrl: String, val note: String)
object ProviderPresets {
    val all = listOf(
        ProviderPreset("openrouter", "OpenRouter", "https://openrouter.ai/api/v1", "Catálogo unificado."),
        ProviderPreset("openai", "OpenAI", "https://api.openai.com/v1", "Chat Completions."),
        ProviderPreset("gemini", "Google Gemini", "https://generativelanguage.googleapis.com/v1beta/openai", "Endpoint OpenAI-compatible."),
        ProviderPreset("groq", "Groq", "https://api.groq.com/openai/v1", "Inferência rápida."),
        ProviderPreset("deepseek", "DeepSeek", "https://api.deepseek.com/v1", "API compatível com OpenAI."),
        ProviderPreset("mistral", "Mistral", "https://api.mistral.ai/v1", "API compatível com OpenAI."),
        ProviderPreset("together", "Together AI", "https://api.together.xyz/v1", "Modelos hospedados."),
        ProviderPreset("xai", "xAI", "https://api.x.ai/v1", "API compatível com OpenAI."),
        ProviderPreset("custom", "Personalizado", "https://example.com/v1", "Endpoint HTTPS OpenAI-compatible.")
    )
    fun get(id: String) = all.firstOrNull { it.id == id } ?: all.first()
}

data class ModelChoice(val id: String, val name: String)
data class LlmMessage(
    val role: String, val content: String, val name: String? = null,
    val toolCallId: String? = null, val toolCallsJson: String = "[]"
)
data class LlmToolDefinition(val name: String, val description: String, val parametersJson: String)
data class LlmToolCall(val id: String, val name: String, val argumentsJson: String) {
    fun toJson() = JSONObject().put("id", id).put("type", "function")
        .put("function", JSONObject().put("name", name).put("arguments", argumentsJson))
}
data class LlmResponse(val content: String, val toolCalls: List<LlmToolCall>)
data class WebSource(val title: String, val url: String, val snippet: String) {
    fun toJson() = JSONObject().put("title", title).put("url", url).put("snippet", snippet)
}
fun parseSourcesJson(raw: String): List<WebSource> = runCatching {
    val array = org.json.JSONArray(raw)
    (0 until array.length()).mapNotNull { i ->
        val item = array.optJSONObject(i) ?: return@mapNotNull null
        val url = item.optString("url")
        if (!url.startsWith("https://")) null else WebSource(item.optString("title", "Fonte"), url, item.optString("snippet"))
    }
}.getOrDefault(emptyList())

data class McpRemoteTool(val name: String, val description: String, val inputSchemaJson: String)
data class McpToolDescriptor(
    val functionName: String, val serverId: String, val serverName: String,
    val toolName: String, val description: String, val inputSchemaJson: String
) {
    fun toLlmTool() = LlmToolDefinition(functionName, description.take(1000), inputSchemaJson)
}
data class PendingToolApproval(
    val callId: String, val functionName: String, val serverId: String,
    val serverName: String, val toolName: String, val argumentsJson: String
)
data class AttachedDocument(val name: String, val text: String, val mimeType: String)
