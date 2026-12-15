package br.com.meuassistenteia

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class OpenRouterApi {
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build()
    private val jsonType = "application/json; charset=utf-8".toMediaType()

    suspend fun models(key: String): List<ModelOption> = withContext(Dispatchers.IO) {
        val request = Request.Builder().url("https://openrouter.ai/api/v1/models")
            .header("Authorization", "Bearer $key").get().build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("OpenRouter (${response.code}): ${response.body?.string().orEmpty()}")
            val data = JSONObject(response.body!!.string()).getJSONArray("data")
            (0 until data.length()).map { i ->
                val item = data.getJSONObject(i)
                ModelOption(item.optString("id"), item.optString("name", item.optString("id")))
            }.sortedBy { it.name.lowercase() }
        }
    }

    suspend fun chat(key: String, model: String, messages: List<ChatMessage>): String = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            put("model", model)
            put("messages", JSONArray().apply {
                messages.forEach { msg -> put(JSONObject().put("role", msg.role).put("content", msg.content)) }
            })
        }
        val request = Request.Builder().url("https://openrouter.ai/api/v1/chat/completions")
            .header("Authorization", "Bearer $key")
            .header("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonType)).build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) error("OpenRouter (${response.code}): $body")
            JSONObject(body).getJSONArray("choices").getJSONObject(0)
                .getJSONObject("message").optString("content")
        }
    }
}
