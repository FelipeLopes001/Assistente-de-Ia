package br.com.meuassistenteia

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

object SecurityGuards {
    fun requireHttpsEndpoint(raw: String): HttpUrl {
        val url = raw.trim().toHttpUrlOrNull() ?: throw IllegalArgumentException("Informe uma URL válida.")
        require(url.isHttps) { "Por segurança, endpoints externos precisam usar HTTPS." }
        require(url.username.isEmpty() && url.password.isEmpty()) { "Não coloque usuário ou senha dentro da URL." }
        require(url.query == null && url.fragment == null) {
            "A URL não pode conter query string ou fragmento; configure credenciais no campo próprio."
        }
        require(url.host.length <= 253) { "Nome de host inválido." }
        return url
    }

    fun safeError(raw: String): String {
        var value = raw.take(3000)
        value = Regex("(?i)Bearer\\s+[A-Za-z0-9._~+/=-]+").replace(value, "Bearer [redigido]")
        value = Regex("""(?i)(api[_-]?key|token|secret)(["'\\s:=]+)[^\\s,"'}]+""").replace(value) { match ->
            match.groupValues[1] + match.groupValues[2] + "[redigido]"
        }
        return value
    }

    fun safeToolName(serverId: String, toolName: String): String {
        val server = serverId.filter { it.isLetterOrDigit() }.take(8).ifBlank { "server" }
        val tool = toolName.replace(Regex("[^A-Za-z0-9_-]"), "_").take(48).ifBlank { "tool" }
        return "mcp_" + server + "_" + tool
    }

    fun boundedText(value: String, maxChars: Int) = value.take(maxChars)
}
