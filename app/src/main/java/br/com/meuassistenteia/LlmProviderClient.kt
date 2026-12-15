package br.com.meuassistenteia

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSource
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.TimeUnit

class LlmProviderClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .callTimeout(3, TimeUnit.MINUTES)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()
    private val jsonType = "application/json; charset=utf-8".toMediaType()

    suspend fun models(baseUrl: String, apiKey: String): List<ModelChoice> = withContext(Dispatchers.IO) {
        val url = SecurityGuards.requireHttpsEndpoint(baseUrl).newBuilder().addPathSegment("models").build()
        val request = Request.Builder().url(url).header("Authorization", "Bearer " + apiKey)
            .header("Accept", "application/json").get().build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IllegalStateException(
                "Falha ao listar modelos (HTTP " + response.code + "): " + SecurityGuards.safeError(body)
            )
            val data = JSONObject(body).optJSONArray("data")
                ?: throw IllegalStateException("O provedor não retornou catálogo compatível. Informe o ID manualmente.")
            (0 until data.length()).mapNotNull { index ->
                val item = data.optJSONObject(index) ?: return@mapNotNull null
                val id = item.optString("id")
                if (id.isBlank()) null else ModelChoice(id, item.optString("name", id))
            }.sortedBy { it.name.lowercase() }
        }
    }

    suspend fun complete(
        baseUrl: String, apiKey: String, model: String,
        messages: List<LlmMessage>, tools: List<LlmToolDefinition>,
        onDelta: (String) -> Unit
    ): LlmResponse = withContext(Dispatchers.IO) {
        require(apiKey.isNotBlank()) { "Configure a chave do provedor." }
        require(model.isNotBlank()) { "Selecione ou informe o ID do modelo." }
        val url = SecurityGuards.requireHttpsEndpoint(baseUrl).newBuilder()
            .addPathSegments("chat/completions").build()
        val payload = JSONObject().put("model", model)
            .put("messages", JSONArray().apply { messages.forEach { put(messageJson(it)) } })
            .put("stream", true)
        if (tools.isNotEmpty()) payload.put("tools", toolsJson(tools)).put("tool_choice", "auto")
        val request = Request.Builder().url(url)
            .header("Authorization", "Bearer " + apiKey)
            .header("Content-Type", "application/json")
            .header("Accept", "text/event-stream, application/json")
            .post(payload.toString().toRequestBody(jsonType)).build()

        client.newCall(request).execute().use { response ->
            val body = response.body ?: throw IllegalStateException("O provedor retornou resposta vazia.")
            if (!response.isSuccessful) {
                throw IllegalStateException(
                    "Erro do provedor (HTTP " + response.code + "): " + SecurityGuards.safeError(body.string())
                )
            }
            if (response.header("Content-Type").orEmpty().lowercase().contains("text/event-stream")) {
                parseSse(body.source(), onDelta)
            } else parseJsonResponse(body.string(), onDelta)
        }
    }

    private fun messageJson(message: LlmMessage): JSONObject {
        val json = JSONObject().put("role", message.role).put("content", message.content)
        if (!message.name.isNullOrBlank()) json.put("name", message.name)
        if (!message.toolCallId.isNullOrBlank()) json.put("tool_call_id", message.toolCallId)
        if (message.role == "assistant" && message.toolCallsJson != "[]") json.put("tool_calls", JSONArray(message.toolCallsJson))
        return json
    }

    private fun toolsJson(tools: List<LlmToolDefinition>) = JSONArray().apply {
        tools.forEach { tool ->
            val parameters = runCatching { JSONObject(tool.parametersJson) }.getOrElse {
                JSONObject().put("type", "object").put("properties", JSONObject())
            }
            put(JSONObject().put("type", "function").put("function",
                JSONObject().put("name", tool.name).put("description", tool.description).put("parameters", parameters)))
        }
    }

    private fun parseJsonResponse(body: String, onDelta: (String) -> Unit): LlmResponse {
        val choice = JSONObject(body).optJSONArray("choices")?.optJSONObject(0)
            ?: throw IllegalStateException("Resposta do modelo sem choices.")
        val message = choice.optJSONObject("message") ?: JSONObject()
        val content = contentToString(message.opt("content"))
        if (content.isNotEmpty()) onDelta(content)
        return LlmResponse(content, parseFullToolCalls(message.optJSONArray("tool_calls")))
    }

    private fun parseSse(source: BufferedSource, onDelta: (String) -> Unit): LlmResponse {
        val content = StringBuilder()
        val calls = linkedMapOf<Int, ToolAccumulator>()
        var consumed = 0
        while (!source.exhausted()) {
            val line = source.readUtf8Line() ?: break
            consumed += line.length
            if (consumed > 2_000_000) throw IllegalStateException("Fluxo de resposta excedeu o limite de 2 MB.")
            if (!line.startsWith("data:")) continue
            val data = line.removePrefix("data:").trim()
            if (data.isBlank() || data == "[DONE]") continue
            val root = runCatching { JSONObject(data) }.getOrNull() ?: continue
            val choice = root.optJSONArray("choices")?.optJSONObject(0) ?: continue
            val delta = choice.optJSONObject("delta") ?: continue
            val fragment = contentToString(delta.opt("content"))
            if (fragment.isNotEmpty() && content.length < 250_000) {
                val safe = fragment.take(250_000 - content.length)
                content.append(safe)
                onDelta(safe)
            }
            val deltas = delta.optJSONArray("tool_calls") ?: continue
            for (index in 0 until deltas.length()) {
                val item = deltas.optJSONObject(index) ?: continue
                val position = item.optInt("index", index)
                val accumulator = calls.getOrPut(position) { ToolAccumulator() }
                if (item.has("id")) accumulator.id = item.optString("id")
                val function = item.optJSONObject("function") ?: continue
                if (function.has("name")) accumulator.name.append(function.optString("name"))
                if (function.has("arguments")) accumulator.arguments.append(function.optString("arguments"))
            }
        }
        val finished = calls.values.mapNotNull { item ->
            val name = item.name.toString().take(64)
            if (name.isBlank()) null else LlmToolCall(
                item.id.ifBlank { UUID.randomUUID().toString() }, name,
                item.arguments.toString().take(60_000).ifBlank { "{}" }
            )
        }
        return LlmResponse(content.toString(), finished)
    }

    private fun parseFullToolCalls(array: JSONArray?): List<LlmToolCall> {
        if (array == null) return emptyList()
        return (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            val function = item.optJSONObject("function") ?: return@mapNotNull null
            val name = function.optString("name")
            if (name.isBlank()) null else LlmToolCall(
                item.optString("id", UUID.randomUUID().toString()), name,
                function.optString("arguments", "{}").take(60_000)
            )
        }
    }

    private fun contentToString(value: Any?): String = when (value) {
        null, JSONObject.NULL -> ""
        is String -> value
        is JSONArray -> (0 until value.length()).mapNotNull { index ->
            value.optJSONObject(index)?.optString("text")?.takeIf { it.isNotBlank() }
        }.joinToString("\n")
        else -> value.toString()
    }

    private class ToolAccumulator {
        var id: String = ""
        val name = StringBuilder()
        val arguments = StringBuilder()
    }
}
