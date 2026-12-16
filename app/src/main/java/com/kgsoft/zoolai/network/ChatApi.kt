package com.kgsoft.zoolai.network

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class ApiMessage(val role: String, val content: String)

class ChatApiException(message: String) : IOException(message)

/**
 * Minimal OpenAI-compatible chat client with Server-Sent Events streaming.
 * Works with the Hugging Face router and the Gemini OpenAI-compatible endpoint.
 */
class ChatApi(context: Context) {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    fun stream(
        endpoint: String,
        apiKey: String,
        model: String,
        history: List<ApiMessage>,
        systemPrompt: String
    ): Flow<String> = channelFlow {
        val messages = JSONArray()
        val prompt = systemPrompt.trim().ifEmpty { DEFAULT_SYSTEM_PROMPT }
        messages.put(JSONObject().put("role", "system").put("content", prompt))
        history.forEach { messages.put(JSONObject().put("role", it.role).put("content", it.content)) }

        val payload = JSONObject()
            .put("model", model)
            .put("messages", messages)
            .put("stream", true)

        val request = Request.Builder()
            .url(endpoint)
            .header("Authorization", "Bearer $apiKey")
            .header("Accept", "text/event-stream")
            .post(payload.toString().toRequestBody(JSON_TYPE))
            .build()

        val call = client.newCall(request)
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (!call.isCanceled()) close(e)
            }

            override fun onResponse(call: Call, response: Response) {
                launch(Dispatchers.IO) {
                    try {
                        response.use { res ->
                            if (!res.isSuccessful) {
                                val raw = runCatching { res.body?.string().orEmpty() }.getOrDefault("")
                                close(ChatApiException("HTTP ${res.code}: ${extractError(raw)}"))
                                return@use
                            }
                            val source = res.body?.source()
                            if (source == null) {
                                close(ChatApiException("الرد فارغ من الخدمة."))
                                return@use
                            }
                            var receivedAny = false
                            while (isActive) {
                                val line = source.readUtf8Line() ?: break
                                val trimmed = line.trim()
                                if (trimmed.isEmpty() || trimmed.startsWith(":")) continue
                                if (!trimmed.startsWith("data:")) continue
                                val data = trimmed.removePrefix("data:").trim()
                                if (data == "[DONE]") break
                                val piece = parseDelta(data)
                                if (piece != null) {
                                    receivedAny = true
                                    send(piece)
                                }
                            }
                            if (!receivedAny) {
                                // Some gateways reply with a plain JSON body even when stream=true.
                                // Nothing more can be read from the SSE stream here, so finish cleanly.
                                close()
                            } else {
                                close()
                            }
                        }
                    } catch (t: Throwable) {
                        if (isActive) close(t)
                    }
                }
            }
        })

        awaitClose { call.cancel() }
    }

    private fun extractError(raw: String): String {
        val text = runCatching {
            val obj = JSONObject(raw)
            obj.optJSONObject("error")?.optString("message").orEmpty().ifBlank { raw }
        }.getOrDefault(raw)
        return text.trim().take(400).ifEmpty { "خطأ غير معروف" }
    }

    private fun parseDelta(data: String): String? = runCatching {
        val obj = JSONObject(data)
        val choices = obj.optJSONArray("choices") ?: return null
        val first = choices.optJSONObject(0) ?: return null
        val delta = first.optJSONObject("delta")
        val content = delta?.optString("content", "").orEmpty()
        if (content.isEmpty()) null else content
    }.getOrNull()

    companion object {
        private val JSON_TYPE = "application/json; charset=utf-8".toMediaType()

        const val DEFAULT_SYSTEM_PROMPT =
            "أنت «زول»، مساعد ذكاء اصطناعي مفيد ومباشر. أجب بلغة المستخدم، وبالعربية إذا كتب المستخدم بالعربية."
    }
}
