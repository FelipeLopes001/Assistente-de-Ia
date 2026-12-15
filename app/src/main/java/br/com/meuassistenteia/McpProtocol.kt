package br.com.meuassistenteia

import org.json.JSONObject

object McpProtocol {
    const val VERSION = "2025-11-25"
    fun request(id: Long, method: String, params: JSONObject = JSONObject()) =
        JSONObject().put("jsonrpc", "2.0").put("id", id).put("method", method).put("params", params)
    fun notification(method: String, params: JSONObject = JSONObject()) =
        JSONObject().put("jsonrpc", "2.0").put("method", method).put("params", params)
}
