package br.com.meuassistenteia

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

class McpClient {
    private val ids = AtomicLong(1)
    private val sessions = ConcurrentHashMap<String, String>()
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS)
        .callTimeout(75, TimeUnit.SECONDS).followRedirects(false).followSslRedirects(false).build()

    suspend fun listTools(server: McpServerEntity, token: String?): List<McpRemoteTool> {
        val initialize = JSONObject().put("protocolVersion", McpProtocol.VERSION)
            .put("capabilities", JSONObject())
            .put("clientInfo", JSONObject().put("name", "Meu Assistente IA").put("version", "1.0.0"))
        post(server, token, McpProtocol.request(ids.getAndIncrement(), "initialize", initialize))
        post(server, token, McpProtocol.notification("notifications/initialized"), allowEmpty = true)
        val output = mutableListOf<McpRemoteTool>()
        var cursor: String? = null
        repeat(5) {
            val params = JSONObject()
            if (!cursor.isNullOrBlank()) params.put("cursor", cursor)
            val root = post(server, token, McpProtocol.request(ids.getAndIncrement(), "tools/list", params))
            val result = root.optJSONObject("result") ?: JSONObject()
            val tools = result.optJSONArray("tools") ?: JSONArray()
            for (index in 0 until tools.length()) {
                val item = tools.optJSONObject(index) ?: continue
                val name = item.optString("name")
                if (name.isBlank()) continue
                val schema = item.optJSONObject("inputSchema")
                    ?: JSONObject().put("type", "object").put("properties", JSONObject())
                output.add(McpRemoteTool(name.take(128), item.optString("description", "Ferramenta MCP").take(1000), schema.toString().take(20_000)))
            }
            cursor = result.optString("nextCursor").takeIf { value -> value.isNotBlank() }
            if (cursor == null) return output
        }
        return output
    }

    suspend fun callTool(server: McpServerEntity, token: String?, toolName: String, argumentsJson: String): String {
        if (!sessions.containsKey(server.id)) listTools(server, token)
        val args = runCatching { JSONObject(argumentsJson) }.getOrElse {
            throw IllegalArgumentException("Argumentos JSON inválidos.")
        }
        val params = JSONObject().put("name", toolName).put("arguments", args)
        val root = post(server, token, McpProtocol.request(ids.getAndIncrement(), "tools/call", params))
        val result = root.optJSONObject("result") ?: JSONObject()
        val blocks = result.optJSONArray("content")
        val content = if (blocks == null) result.toString() else {
            (0 until blocks.length()).mapNotNull { index ->
                val block = blocks.optJSONObject(index) ?: return@mapNotNull null
                if (block.optString("type") == "text") block.optString("text") else null
            }.joinToString("\n")
        }
        val prefix = if (result.optBoolean("isError")) "Erro informado pela ferramenta MCP: " else ""
        prefix + SecurityGuards.boundedText(content.ifBlank { result.toString() }, 20_000)
    }

    private suspend fun post(
        server: McpServerEntity, token: String?, json: JSONObject, allowEmpty: Boolean = false
    ): JSONObject = withContext(Dispatchers.IO) {
        val endpoint = SecurityGuards.requireHttpsEndpoint(server.endpoint)
        val builder = Request.Builder().url(endpoint)
            .header("Accept", "application/json, text/event-stream")
            .header("Content-Type", "application/json")
            .header("MCP-Protocol-Version", McpProtocol.VERSION)
            .post(json.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
        if (!token.isNullOrBlank()) builder.header("Authorization", "Bearer " + token)
        sessions[server.id]?.let { builder.header("Mcp-Session-Id", it) }

        client.newCall(builder.build()).execute().use { response ->
            response.header("Mcp-Session-Id")?.let { sessions[server.id] = it }
            if (response.code in 300..399) throw IllegalStateException("O servidor MCP redirecionou a solicitação. Configure a URL HTTPS final.")
            val raw = response.body?.string().orEmpty()
            if (raw.length > 1_000_000) throw IllegalStateException("Resposta MCP excedeu 1 MB.")
            if (response.code == 202 && allowEmpty) return@withContext JSONObject()
            if (!response.isSuccessful) throw IllegalStateException(
                "Servidor MCP respondeu HTTP " + response.code + ": " + SecurityGuards.safeError(raw)
            )
            if (raw.isBlank()) {
                if (allowEmpty) return@withContext JSONObject()
                throw IllegalStateException("Resposta vazia do servidor MCP.")
            }
            val contentType = response.header("Content-Type").orEmpty().lowercase()
            val payload = if (contentType.contains("text/event-stream")) {
                raw.lineSequence().filter { it.startsWith("data:") }.map { it.removePrefix("data:").trim() }
                    .filter { it.isNotBlank() && it != "[DONE]" }.lastOrNull()
                    ?: throw IllegalStateException("Fluxo SSE MCP sem resposta JSON.")
            } else raw
            val root = JSONObject(payload)
            val rpcError = root.optJSONObject("error")
            if (rpcError != null) throw IllegalStateException(
                "Erro JSON-RPC MCP: " + SecurityGuards.safeError(rpcError.optString("message", "erro desconhecido"))
            )
            root
        }
    }
}
