package br.com.meuassistenteia

import org.json.JSONObject

object McpProtocol {
    const val CURRENT_VERSION = "2026-07-28"
    const val LEGACY_VERSION = "2025-11-25"

    fun request(id: Long, method: String, params: JSONObject = JSONObject()) =
        JSONObject().put("jsonrpc", "2.0").put("id", id).put("method", method).put("params", params)

    fun notification(method: String, params: JSONObject = JSONObject()) =
        JSONObject().put("jsonrpc", "2.0").put("method", method).put("params", params)

    fun currentParams(params: JSONObject = JSONObject()): JSONObject {
        val meta = JSONObject()
            .put("io.modelcontextprotocol/protocolVersion", CURRENT_VERSION)
            .put("io.modelcontextprotocol/clientInfo", JSONObject()
                .put("name", "Meu Assistente IA")
                .put("version", "1.0.0"))
            .put("io.modelcontextprotocol/clientCapabilities", JSONObject())
        return JSONObject(params.toString()).put("_meta", meta)
    }

    fun currentRequest(id: Long, method: String, params: JSONObject = JSONObject()) =
        request(id, method, currentParams(params))
}
