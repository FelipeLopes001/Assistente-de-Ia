package br.com.meuassistenteia

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class WebSearchClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS)
        .callTimeout(45, TimeUnit.SECONDS).followRedirects(false).followSslRedirects(false).build()

    suspend fun search(engine: String, query: String, apiKey: String): List<WebSource> = withContext(Dispatchers.IO) {
        require(query.isNotBlank()) { "Digite algo para pesquisar." }
        require(apiKey.isNotBlank()) { "Configure a chave do serviço de pesquisa." }
        val raw: String
        if (engine == "brave") {
            val url = SecurityGuards.requireHttpsEndpoint("https://api.search.brave.com/res/v1/web/search")
                .newBuilder().addQueryParameter("q", query.take(500)).addQueryParameter("count", "5").build()
            val request = Request.Builder().url(url).header("Accept", "application/json")
                .header("X-Subscription-Token", apiKey).get().build()
            raw = execute(request)
            parseResults(JSONObject(raw).optJSONObject("web")?.optJSONArray("results"))
        } else {
            val url = SecurityGuards.requireHttpsEndpoint("https://api.tavily.com/search")
            val payload = JSONObject().put("api_key", apiKey).put("query", query.take(500))
                .put("search_depth", "basic").put("max_results", 5).put("include_answer", false)
            val request = Request.Builder().url(url).header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())).build()
            raw = execute(request)
            parseResults(JSONObject(raw).optJSONArray("results"))
        }
    }

    private fun execute(request: Request) = client.newCall(request).execute().use { response ->
        val body = response.body?.string().orEmpty()
        if (body.length > 1_000_000) throw IllegalStateException("Resposta de pesquisa excedeu 1 MB.")
        if (!response.isSuccessful) throw IllegalStateException(
            "Pesquisa web falhou (HTTP " + response.code + "): " + SecurityGuards.safeError(body)
        )
        body
    }

    private fun parseResults(array: org.json.JSONArray?): List<WebSource> {
        if (array == null) return emptyList()
        return (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            val url = item.optString("url")
            if (!url.startsWith("https://")) null else WebSource(
                item.optString("title", url).take(300), url.take(2000),
                item.optString("content", item.optString("description")).take(1500)
            )
        }
    }
}
