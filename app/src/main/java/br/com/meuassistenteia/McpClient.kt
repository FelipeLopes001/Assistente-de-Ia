package br.com.meuassistenteia

import android.util.Base64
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
    private enum class ProtocolMode { CURRENT, LEGACY }
    private data class HeaderParameter(val name: String, val path: List<String>, val type: String)

    private val ids = AtomicLong(1)
    private val modes = ConcurrentHashMap<String, ProtocolMode>()
    private val sessions = ConcurrentHashMap<String, String>()
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .callTimeout(75, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    suspend fun listTools(server: McpServerEntity, token: String?): List<McpRemoteTool> {
        val mode = modes[server.id]
        val root = if (mode == ProtocolMode.LEGACY) {
            legacyListTools(server, token)
        } else {
            try {
                val modern = postCurrent(
                    server, token,
                    McpProtocol.currentRequest(ids.getAndIncrement(), "tools/list")
                )
                modes[server.id] = ProtocolMode.CURRENT
                modern
            } catch (error: McpHttpException) {
                if (!shouldFallbackToLegacy(error)) throw error
                modes[server.id] = ProtocolMode.LEGACY
                legacyListTools(server, token)
            }
        }
        val result = root.optJSONObject("result") ?: JSONObject()
        val array = result.optJSONArray("tools") ?: JSONArray()
        val output = mutableListOf<McpRemoteTool>()
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            val name = item.optString("name")
            if (name.isBlank()) continue
            val schema = item.optJSONObject("inputSchema") ?: JSONObject()
                .put("type", "object").put("properties", JSONObject())
            val schemaString = schema.toString()
            // A malformed custom-header schema is not exposed to the model.
            if (!runCatching { headerParameters(schemaString) }.isSuccess) continue
            output.add(McpRemoteTool(
                name.take(128),
                item.optString("description", "Ferramenta MCP").take(1000),
                schemaString.take(20_000)
            ))
        }
        return output
    }

    suspend fun callTool(
        server: McpServerEntity,
        token: String?,
        toolName: String,
        argumentsJson: String,
        inputSchemaJson: String
    ): String {
        if (!modes.containsKey(server.id)) listTools(server, token)
        val arguments = runCatching { JSONObject(argumentsJson) }.getOrElse {
            throw IllegalArgumentException("Argumentos JSON inválidos.")
        }
        val params = JSONObject().put("name", toolName).put("arguments", arguments)
        val root = if (modes[server.id] == ProtocolMode.LEGACY) {
            postLegacy(server, token, McpProtocol.request(ids.getAndIncrement(), "tools/call", params))
        } else {
            postCurrent(
                server, token,
                McpProtocol.currentRequest(ids.getAndIncrement(), "tools/call", params),
                toolName,
                headerParameters(inputSchemaJson).mapNotNull { parameter ->
                    val value = valueAtPath(arguments, parameter.path) ?: return@mapNotNull null
                    parameter.name to encodeHeaderValue(value, parameter.type)
                }
            )
        }
        val result = root.optJSONObject("result") ?: JSONObject()
        val blocks = result.optJSONArray("content")
        val content = if (blocks == null) result.toString() else {
            (0 until blocks.length()).mapNotNull { index ->
                val block = blocks.optJSONObject(index) ?: return@mapNotNull null
                if (block.optString("type") == "text") block.optString("text") else null
            }.joinToString("\n")
        }
        val prefix = if (result.optBoolean("isError")) "Erro informado pela ferramenta MCP: " else ""
        return prefix + SecurityGuards.boundedText(content.ifBlank { result.toString() }, 20_000)
    }

    private suspend fun legacyListTools(server: McpServerEntity, token: String?): JSONObject {
        val initialize = JSONObject()
            .put("protocolVersion", McpProtocol.LEGACY_VERSION)
            .put("capabilities", JSONObject())
            .put("clientInfo", JSONObject().put("name", "Meu Assistente IA").put("version", "1.0.0"))
        postLegacy(server, token, McpProtocol.request(ids.getAndIncrement(), "initialize", initialize))
        postLegacy(server, token, McpProtocol.notification("notifications/initialized"), allowEmpty = true)
        return postLegacy(server, token, McpProtocol.request(ids.getAndIncrement(), "tools/list"))
    }

    private fun shouldFallbackToLegacy(error: McpHttpException): Boolean {
        if (error.status !in setOf(400, 404, 405)) return false
        val body = error.responseBody
        if (body.isBlank()) return true
        // A modern server's validation/version errors must not be hidden by a legacy retry.
        if (body.contains("-32020") || body.contains("HeaderMismatch") ||
            body.contains("MissingRequiredClientCapabilityError")) return false
        if (body.contains("UnsupportedProtocolVersionError")) {
            return body.contains(McpProtocol.LEGACY_VERSION)
        }
        return true
    }

    private suspend fun postCurrent(
        server: McpServerEntity,
        token: String?,
        json: JSONObject,
        toolName: String? = null,
        customHeaders: List<Pair<String, String>> = emptyList()
    ): JSONObject = post(
        server = server,
        token = token,
        json = json,
        protocolVersion = McpProtocol.CURRENT_VERSION,
        allowEmpty = false,
        toolName = toolName,
        customHeaders = customHeaders
    )

    private suspend fun postLegacy(
        server: McpServerEntity,
        token: String?,
        json: JSONObject,
        allowEmpty: Boolean = false
    ): JSONObject = post(server, token, json, McpProtocol.LEGACY_VERSION, allowEmpty)

    private suspend fun post(
        server: McpServerEntity,
        token: String?,
        json: JSONObject,
        protocolVersion: String,
        allowEmpty: Boolean = false,
        toolName: String? = null,
        customHeaders: List<Pair<String, String>> = emptyList()
    ): JSONObject = withContext(Dispatchers.IO) {
        val endpoint = SecurityGuards.requireHttpsEndpoint(server.endpoint)
        val method = json.optString("method")
        val builder = Request.Builder().url(endpoint)
            .header("Accept", "application/json, text/event-stream")
            .header("Content-Type", "application/json")
            .header("MCP-Protocol-Version", protocolVersion)
            .post(json.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
        if (protocolVersion == McpProtocol.CURRENT_VERSION) {
            builder.header("Mcp-Method", method)
            toolName?.let { builder.header("Mcp-Name", encodeMcpName(it)) }
            customHeaders.forEach { (name, value) -> builder.header("Mcp-Param-" + name, value) }
        } else {
            sessions[server.id]?.let { builder.header("Mcp-Session-Id", it) }
        }
        if (!token.isNullOrBlank()) builder.header("Authorization", "Bearer " + token)

        client.newCall(builder.build()).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (raw.length > 1_000_000) throw IllegalStateException("Resposta MCP excedeu 1 MB.")
            if (response.code in 300..399) {
                throw IllegalStateException("O servidor MCP redirecionou a solicitação. Configure a URL HTTPS final.")
            }
            if (!response.isSuccessful) {
                throw McpHttpException(
                    response.code,
                    raw,
                    "Servidor MCP respondeu HTTP " + response.code + ": " + SecurityGuards.safeError(raw)
                )
            }
            if (protocolVersion == McpProtocol.LEGACY_VERSION && method == "initialize") {
                response.header("Mcp-Session-Id")?.let { sessions[server.id] = it }
            }
            if (response.code == 202 && allowEmpty) return@withContext JSONObject()
            if (raw.isBlank()) {
                if (allowEmpty) return@withContext JSONObject()
                throw IllegalStateException("Resposta vazia do servidor MCP.")
            }
            val contentType = response.header("Content-Type").orEmpty().lowercase()
            val payload = if (contentType.contains("text/event-stream")) {
                extractFinalSseMessage(raw, json.opt("id"))
            } else raw
            val root = JSONObject(payload)
            val rpcError = root.optJSONObject("error")
            if (rpcError != null) {
                throw IllegalStateException(
                    "Erro JSON-RPC MCP: " + SecurityGuards.safeError(rpcError.optString("message", "erro desconhecido"))
                )
            }
            root
        }
    }

    private fun extractFinalSseMessage(raw: String, expectedId: Any?): String {
        val events = raw.split(Regex("\\r?\\n\\r?\\n"))
        val candidates = events.mapNotNull { event ->
            val data = event.lineSequence()
                .filter { it.startsWith("data:") }
                .map { it.removePrefix("data:").trimStart() }
                .joinToString("\n")
            if (data.isBlank()) null else runCatching { JSONObject(data) }.getOrNull()
        }
        val matching = candidates.lastOrNull { item ->
            item.has("id") && (expectedId == null || item.optString("id") == expectedId.toString()) &&
                (item.has("result") || item.has("error"))
        }
        return (matching ?: candidates.lastOrNull()
            ?: throw IllegalStateException("Fluxo SSE MCP sem resposta JSON-RPC.")).toString()
    }

    private fun headerParameters(schemaJson: String): List<HeaderParameter> {
        val schema = JSONObject(schemaJson)
        val output = mutableListOf<HeaderParameter>()
        val seen = mutableSetOf<String>()
        var annotationCount = 0

        fun walk(node: JSONObject, path: List<String>) {
            if (node.has("x-mcp-header")) {
                annotationCount += 1
                require(path.isNotEmpty()) { "x-mcp-header não pode estar na raiz do schema." }
                val rawName = node.optString("x-mcp-header")
                require(rawName.matches(Regex("[A-Za-z0-9-]{1,64}"))) { "Nome de x-mcp-header inválido." }
                require(seen.add(rawName.lowercase())) { "Cabeçalhos x-mcp-header duplicados." }
                val type = node.optString("type")
                require(type in setOf("string", "integer", "boolean")) { "Tipo de x-mcp-header não suportado." }
                output.add(HeaderParameter(rawName, path, type))
            }
            val properties = node.optJSONObject("properties") ?: return
            val iterator = properties.keys()
            while (iterator.hasNext()) {
                val property = iterator.next()
                val child = properties.optJSONObject(property) ?: continue
                walk(child, path + property)
            }
        }

        fun countAnnotations(node: Any?): Int {
            if (node is JSONObject) {
                var count = if (node.has("x-mcp-header")) 1 else 0
                val keys = node.keys()
                while (keys.hasNext()) count += countAnnotations(node.opt(keys.next()))
                return count
            }
            if (node is JSONArray) {
                var count = 0
                for (index in 0 until node.length()) count += countAnnotations(node.opt(index))
                return count
            }
            return 0
        }

        walk(schema, emptyList())
        require(annotationCount == countAnnotations(schema)) {
            "x-mcp-header fora de propriedades válidas não é suportado."
        }
        return output
    }

    private fun valueAtPath(arguments: JSONObject, path: List<String>): Any? {
        var current: Any? = arguments
        path.forEach { key ->
            current = (current as? JSONObject)?.opt(key) ?: return null
        }
        return current?.takeUnless { it == JSONObject.NULL }
    }

    private fun encodeHeaderValue(value: Any, expectedType: String): String {
        val normalized = when (expectedType) {
            "string" -> value as? String ?: throw IllegalArgumentException("Parâmetro MCP deve ser texto.")
            "integer" -> {
                val number = value as? Number
                    ?: throw IllegalArgumentException("Parâmetro MCP deve ser inteiro.")
                val decimal = number.toDouble()
                require(decimal.isFinite() && decimal % 1.0 == 0.0 && kotlin.math.abs(decimal) <= 9_007_199_254_740_991.0) {
                    "Parâmetro MCP inteiro fora do intervalo seguro."
                }
                number.toLong().toString()
            }
            "boolean" -> value as? Boolean
                ?: throw IllegalArgumentException("Parâmetro MCP deve ser booleano.")
            else -> throw IllegalArgumentException("Tipo de parâmetro MCP não suportado.")
        }.toString()
        val needsEncoding = normalized.any { it.code !in 0x20..0x7e } ||
            normalized != normalized.trim() ||
            (normalized.startsWith("=?base64?") && normalized.endsWith("?="))
        return if (needsEncoding) {
            "=?base64?" + Base64.encodeToString(normalized.toByteArray(Charsets.UTF_8), Base64.NO_WRAP) + "?="
        } else normalized
    }

    private fun encodeMcpName(value: String): String {
        val safe = value.isNotEmpty() && value == value.trim() &&
            value.all { it.code in 0x20..0x7e } &&
            !(value.startsWith("=?base64?") && value.endsWith("?="))
        return if (safe) value else {
            "=?base64?" + Base64.encodeToString(value.toByteArray(Charsets.UTF_8), Base64.NO_WRAP) + "?="
        }
    }

    private class McpHttpException(
        val status: Int,
        val responseBody: String,
        message: String
    ) : IllegalStateException(message)
}
