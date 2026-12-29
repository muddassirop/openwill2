package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.core.LocalKeyStore
import com.example.data.CustomProviderConfig
import com.example.data.DraftAttachment
import com.example.data.ModelOption
import com.example.data.ProviderProtocol
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private const val TAG = "OpenwillAiEngine"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

private val OPENWILL_SYSTEM_PROMPT = """
You are Openwill, a calm, thoughtful, and capable AI studio assistant running inside the Openwill Android app.
Respond naturally like a clear, warm conversation—concise, accurate, and easy to read.
Only output code blocks when the user specifically asks for code, scripts, Three.js scenes, or PowerShell automation.
When images, videos, or files are attached, analyze them directly and answer clearly.

${OpenwillAgentTools.TOOL_PROTOCOL_PROMPT}
""".trimIndent()

object BuiltInModels {
    val ALL: List<ModelOption> = listOf(
        ModelOption(
            providerId = LocalKeyStore.BUILT_IN_PROVIDER_ID,
            providerName = "Openwill Cloud",
            modelId = "gemini-4-hydrogen",
            displayName = "Gemini 4 Hydrogen",
            isBuiltIn = true,
            badge = "Default"
        ),
        ModelOption(
            providerId = LocalKeyStore.BUILT_IN_PROVIDER_ID,
            providerName = "Openwill Cloud",
            modelId = "gemini-3.8-flash",
            displayName = "Gemini 3.8 Flash",
            isBuiltIn = true,
            badge = "Balanced"
        ),
        ModelOption(
            providerId = LocalKeyStore.BUILT_IN_PROVIDER_ID,
            providerName = "Openwill Cloud",
            modelId = "gemini-3.5-flash-lite",
            displayName = "Gemini 3.5 Flash-Lite",
            isBuiltIn = true,
            badge = "Fast"
        )
    )

    fun thinkingFor(modelId: String): ThinkingLevel = when (modelId) {
        "gemini-3.5-flash-lite" -> ThinkingLevel.MINIMAL
        else -> ThinkingLevel.LOW
    }
}

class AiEngine {

    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    private val modelCache = mutableMapOf<String, GenerativeModel>()

    private fun getGeminiModel(modelId: String): GenerativeModel =
        modelCache.getOrPut(modelId) {
            Firebase.ai.generativeModel(
                modelName = modelId,
                generationConfig = generationConfig {
                    thinkingConfig = thinkingConfig {
                        thinkingLevel = BuiltInModels.thinkingFor(modelId)
                    }
                },
                systemInstruction = content { text(OPENWILL_SYSTEM_PROMPT) }
            )
        }

    private val fallbackModel by lazy { getGeminiModel("gemini-3.5-flash-lite") }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_REGEX.containsMatchIn(message) ||
                TRANSIENT_PHRASES.any { it in message }
        }
        return false
    }

    fun streamBuiltIn(
        prompt: String,
        modelId: String = LocalKeyStore.DEFAULT_GEMINI_MODEL,
        attachments: List<DraftAttachment> = emptyList(),
        historyText: String = ""
    ): Flow<String> = flow {
        val fullPrompt = buildString {
            if (historyText.isNotBlank()) {
                append("Recent conversation context:\n")
                append(historyText.take(4000))
                append("\n\n")
            }
            attachments.filter { !it.textSnippet.isNullOrBlank() }.forEach { att ->
                append("[Attached file: ${att.name}]\n")
                append(att.textSnippet!!.take(8000))
                append("\n\n")
            }
            val videoNote = attachments.filter { it.kind == com.example.data.AttachmentKind.VIDEO }
                .joinToString(", ") { it.name }
            if (videoNote.isNotBlank()) {
                append("[Attached video(s): $videoNote — thumbnail preview attached if available]\n")
            }
            append(prompt.ifBlank { "Please analyze the attached media/files." })
        }

        val bitmaps: List<Bitmap> = attachments.mapNotNull { it.thumbnail }
        val inputContent = content {
            bitmaps.take(4).forEach { bmp -> image(bmp) }
            text(fullPrompt)
        }

        val primary = getGeminiModel(modelId)

        val emittedFromPrimary = try {
            var gotAny = false
            withTimeout(PRIMARY_TIMEOUT_MS) {
                val buffer = StringBuilder()
                primary.generateContentStream(inputContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        gotAny = true
                        buffer.append(delta)
                        emit(buffer.toString())
                    }
                }
            }
            gotAny
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model $modelId timed out; failing over to Flash-Lite", e)
            false
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e) || modelId == "gemini-3.5-flash-lite") throw e
            Log.w(TAG, "Primary model hit transient error; failing over to Flash-Lite", e)
            false
        }

        if (!emittedFromPrimary) {
            withTimeout(FALLBACK_TIMEOUT_MS) {
                val buffer = StringBuilder()
                fallbackModel.generateContentStream(inputContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        emit(buffer.toString())
                    }
                }
                if (buffer.isEmpty()) {
                    throw IllegalStateException("Model returned an empty response.")
                }
            }
        }
    }

    /**
     * Auto-discovers ALL available models exposed by a custom API endpoint.
     * Supports OpenAI-compatible GET /models and Ollama GET /api/tags.
     */
    suspend fun fetchModelsForProvider(
        baseUrl: String,
        protocol: ProviderProtocol,
        apiKey: String
    ): Result<List<String>> = withContext(Dispatchers.IO) {
        try {
            val url = buildModelsUrl(baseUrl, protocol)

            val reqBuilder = Request.Builder()
                .url(url)
                .get()
                .header("Accept", "application/json")
            if (apiKey.isNotBlank()) {
                reqBuilder.header("Authorization", "Bearer $apiKey")
            }

            httpClient.newCall(reqBuilder.build()).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException(
                            "HTTP ${response.code}: ${body.take(140).ifBlank { response.message }}"
                        )
                    )
                }
                val unique = parseModelListJson(body, protocol)
                if (unique.isEmpty()) {
                    Result.failure(IllegalStateException("Connected, but no models were listed by this endpoint."))
                } else {
                    Result.success(unique)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Model discovery failed for $baseUrl", e)
            Result.failure(IllegalStateException(friendlyNetworkError(e), e))
        }
    }

    suspend fun generateQuickCommitMessage(
        diffSummary: String,
        customProvider: CustomProviderConfig?,
        selectedModelId: String,
        apiKey: String
    ): Result<String> {
        val prompt = "Write a single concise conventional git commit message (max 65 chars, no quotes, no markdown) for these workspace changes:\n$diffSummary"
        return try {
            val text = if (customProvider != null) {
                callCustomProvider(customProvider, selectedModelId, apiKey, prompt).getOrThrow()
            } else {
                val sb = StringBuilder()
                streamBuiltIn(prompt, modelId = "gemini-3.5-flash-lite").collect { sb.clear(); sb.append(it) }
                sb.toString()
            }
            Result.success(text.lines().firstOrNull { it.isNotBlank() }?.trim()?.take(72) ?: "chore: update files")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Commit message generation failed", e)
            Result.failure(e)
        }
    }

    fun streamCustomProvider(
        provider: CustomProviderConfig,
        modelId: String,
        apiKey: String,
        prompt: String,
        attachments: List<DraftAttachment> = emptyList(),
        historyText: String = "",
        onRetry: (attempt: Int, reason: String, waitSec: Int) -> Unit = { _, _, _ -> }
    ): Flow<String> = flow {
        val enrichedPrompt = buildString {
            if (historyText.isNotBlank()) {
                append("Recent conversation:\n").append(historyText.take(3500)).append("\n\n")
            }
            attachments.filter { !it.textSnippet.isNullOrBlank() }.forEach { att ->
                append("[Attached file: ${att.name}]\n").append(att.textSnippet!!.take(6000)).append("\n\n")
            }
            append(prompt)
        }
        val reply = callCustomProvider(
            provider = provider,
            overrideModelId = modelId,
            apiKey = apiKey,
            prompt = enrichedPrompt,
            retryUntilResponse = true,
            onRetry = onRetry
        ).getOrThrow()
        emit(reply)
    }.flowOn(Dispatchers.IO)

    internal fun isRetryableProviderCode(code: Int): Boolean =
        code == 408 || code == 425 || code == 429 || code in 500..599

    internal fun buildModelsUrl(baseUrl: String, protocol: ProviderProtocol): String {
        val clean = baseUrl.trim().trimEnd('/')
        return when (protocol) {
            ProviderProtocol.OLLAMA -> if (clean.endsWith("/api/tags")) clean else "$clean/api/tags"
            else -> when {
                clean.endsWith("/models") -> clean
                clean.endsWith("/chat/completions") -> clean.removeSuffix("/chat/completions") + "/models"
                else -> "$clean/models"
            }
        }
    }

    internal fun parseModelListJson(body: String, protocol: ProviderProtocol): List<String> {
        val json = runCatching { JSONObject(body) }.getOrNull() ?: return emptyList()
        val models = mutableListOf<String>()
        if (protocol == ProviderProtocol.OLLAMA) {
            val arr = json.optJSONArray("models")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val name = arr.optJSONObject(i)?.optString("name").orEmpty()
                    if (name.isNotBlank()) models.add(name)
                }
            }
        } else {
            val arr = json.optJSONArray("data") ?: json.optJSONArray("models")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i)
                    val id = obj?.optString("id")?.takeIf { it.isNotBlank() }
                        ?: obj?.optString("name").orEmpty()
                    if (id.isNotBlank()) models.add(id)
                }
            }
        }
        return models.distinct().take(100)
    }

    internal fun friendlyNetworkError(t: Throwable): String = when (t) {
        is java.net.UnknownHostException -> "No internet connection or host not found. Check your network and try again."
        is java.net.SocketTimeoutException -> "The server took too long to respond. Tap Retry to try again."
        is javax.net.ssl.SSLException -> "Secure connection (HTTPS) failed. Check the provider URL and device clock."
        is java.net.ConnectException -> "Could not connect to the server. Make sure the endpoint URL is reachable."
        else -> t.localizedMessage?.takeIf { it.isNotBlank() } ?: "Network request failed. Please try again."
    }

    internal fun extractCustomProviderText(raw: String, protocol: ProviderProtocol): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""

        // Handle SSE streaming bodies (`data: {...}`) even when stream:false was ignored by a proxy
        if (trimmed.startsWith("data:")) {
            val sseBuilder = StringBuilder()
            trimmed.lineSequence().forEach { line ->
                val clean = line.trim()
                if (!clean.startsWith("data:")) return@forEach
                val chunk = clean.removePrefix("data:").trim()
                if (chunk == "[DONE]" || chunk.isEmpty()) return@forEach
                runCatching {
                    val obj = JSONObject(chunk)
                    val choices = obj.optJSONArray("choices")
                    if (choices != null && choices.length() > 0) {
                        val c0 = choices.getJSONObject(0)
                        val delta = c0.optJSONObject("delta")
                        val deltaText = delta?.optString("content").orEmpty()
                        if (deltaText.isNotEmpty() && deltaText != "null") sseBuilder.append(deltaText)
                        val msgText = c0.optJSONObject("message")?.optString("content").orEmpty()
                        if (deltaText.isEmpty() && msgText.isNotEmpty() && msgText != "null") sseBuilder.append(msgText)
                    } else if (obj.optString("type") == "content_block_delta") {
                        val deltaText = obj.optJSONObject("delta")?.optString("text").orEmpty()
                        if (deltaText.isNotEmpty()) sseBuilder.append(deltaText)
                    } else if (obj.has("message")) {
                        val c = obj.optJSONObject("message")?.optString("content").orEmpty()
                        if (c.isNotEmpty()) sseBuilder.append(c)
                    }
                }
            }
            if (sseBuilder.isNotEmpty()) return sseBuilder.toString().trim()
        }

        val json = runCatching { JSONObject(trimmed) }.getOrNull()
            ?: return ""

        // Ollama
        if (protocol == ProviderProtocol.OLLAMA) {
            val msg = json.optJSONObject("message")?.optString("content").orEmpty()
            if (msg.isNotBlank() && msg != "null") return msg.trim()
            val resp = json.optString("response").orEmpty()
            if (resp.isNotBlank() && resp != "null") return resp.trim()
        }

        // OpenAI-compatible choices[0].message.content (string, array, or reasoning_content fallback)
        val choices = json.optJSONArray("choices")
        if (choices != null && choices.length() > 0) {
            val c0 = choices.optJSONObject(0)
            val msgObj = c0?.optJSONObject("message")
            val contentVal = msgObj?.opt("content")
            val parsedContent = when (contentVal) {
                is JSONArray -> buildString {
                    for (i in 0 until contentVal.length()) {
                        val block = contentVal.optJSONObject(i)
                        val textPart = block?.optString("text").orEmpty()
                        if (textPart.isNotBlank() && textPart != "null") append(textPart)
                    }
                }
                is String -> contentVal
                else -> ""
            }.trim()
            if (parsedContent.isNotEmpty() && parsedContent != "null") return parsedContent

            val choiceText = c0?.optString("text").orEmpty().trim()
            if (choiceText.isNotEmpty() && choiceText != "null") return choiceText

            val reasoning = msgObj?.optString("reasoning_content").orEmpty()
                .ifBlank { msgObj?.optString("reasoning").orEmpty() }.trim()
            if (reasoning.isNotEmpty() && reasoning != "null") return reasoning
        }

        // Anthropic native /v1/messages response: { "content": [ { "type": "text", "text": "..." } ] }
        val topContent = json.optJSONArray("content")
        if (topContent != null && topContent.length() > 0) {
            val anthropicText = buildString {
                for (i in 0 until topContent.length()) {
                    val block = topContent.optJSONObject(i) ?: continue
                    val t = block.optString("text").orEmpty()
                    if (t.isNotBlank() && t != "null") append(t)
                }
            }.trim()
            if (anthropicText.isNotEmpty()) return anthropicText
        }

        // Generic single-field fallbacks
        for (key in listOf("output_text", "response", "text", "result", "reply")) {
            val v = json.optString(key).trim()
            if (v.isNotEmpty() && v != "null") return v
        }
        return ""
    }

    suspend fun callCustomProvider(
        provider: CustomProviderConfig,
        overrideModelId: String,
        apiKey: String,
        prompt: String,
        retryUntilResponse: Boolean = false,
        onRetry: (attempt: Int, reason: String, waitSec: Int) -> Unit = { _, _, _ -> }
    ): Result<String> = withContext(Dispatchers.IO) {
        val effectiveModel = overrideModelId
            .ifBlank { provider.modelId }
            .ifBlank { provider.models.firstOrNull().orEmpty() }
        if (effectiveModel.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("No model selected for ${provider.name}. Open APIs & Models and tap Fetch Models.")
            )
        }

        val base = provider.baseUrl.trimEnd('/')
        val protocol = ProviderProtocol.fromRaw(provider.protocol)
        val isAnthropicNative = base.endsWith("/messages")
        val endpoint = when {
            isAnthropicNative -> base
            protocol == ProviderProtocol.OLLAMA -> if (base.endsWith("/api/chat")) base else "$base/api/chat"
            else -> if (base.endsWith("/chat/completions")) base else "$base/chat/completions"
        }

        val payload = when {
            isAnthropicNative -> JSONObject().apply {
                put("model", effectiveModel)
                put("max_tokens", 4096)
                put("system", OPENWILL_SYSTEM_PROMPT)
                put("messages", JSONArray().apply {
                    put(JSONObject().put("role", "user").put("content", prompt))
                })
            }
            protocol == ProviderProtocol.OLLAMA -> JSONObject().apply {
                put("model", effectiveModel)
                put("stream", false)
                put("messages", JSONArray().apply {
                    put(JSONObject().put("role", "system").put("content", OPENWILL_SYSTEM_PROMPT))
                    put(JSONObject().put("role", "user").put("content", prompt))
                })
            }
            else -> JSONObject().apply {
                put("model", effectiveModel)
                put("stream", false)
                put("messages", JSONArray().apply {
                    put(JSONObject().put("role", "system").put("content", OPENWILL_SYSTEM_PROMPT))
                    put(JSONObject().put("role", "user").put("content", prompt))
                })
                put("temperature", 0.5)
            }
        }

        val backoffSec = listOf(2, 3, 5, 7, 10)
        var attempt = 0

        while (true) {
            currentCoroutineContext().ensureActive()
            attempt++
            var retryReason: String? = null

            try {
                val requestBuilder = Request.Builder()
                    .url(endpoint)
                    .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .header("Accept", "application/json")

                if (apiKey.isNotBlank()) {
                    if (isAnthropicNative) {
                        requestBuilder.header("x-api-key", apiKey)
                        requestBuilder.header("anthropic-version", "2023-06-01")
                    } else {
                        requestBuilder.header("Authorization", "Bearer $apiKey")
                    }
                }

                httpClient.newCall(requestBuilder.build()).execute().use { response ->
                    val raw = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        val snippet = raw.take(180).ifBlank { response.message }
                        if (retryUntilResponse && isRetryableProviderCode(response.code)) {
                            retryReason = "HTTP ${response.code}"
                        } else {
                            return@withContext Result.failure(
                                IllegalStateException("Provider HTTP ${response.code}: $snippet")
                            )
                        }
                    } else {
                        val extracted = extractCustomProviderText(raw, protocol)
                        if (extracted.isNotBlank()) {
                            return@withContext Result.success(extracted.trim())
                        }
                        if (retryUntilResponse) {
                            retryReason = "Empty response"
                        } else {
                            return@withContext Result.failure(
                                IllegalStateException("Provider returned an empty response.")
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Custom provider attempt $attempt failed (${provider.name}): ${e.localizedMessage}")
                if (retryUntilResponse) {
                    retryReason = when (e) {
                        is java.net.SocketTimeoutException -> "Timeout"
                        is java.net.UnknownHostException -> "Offline / DNS"
                        is java.io.IOException -> "Connection dropped"
                        else -> e.localizedMessage?.take(36)?.ifBlank { "No response" } ?: "No response"
                    }
                } else {
                    return@withContext Result.failure(IllegalStateException(friendlyNetworkError(e), e))
                }
            }

            if (retryReason != null && retryUntilResponse) {
                val waitSec = backoffSec[(attempt - 1).coerceAtMost(backoffSec.lastIndex)]
                onRetry(attempt, retryReason!!, waitSec)
                kotlinx.coroutines.delay(waitSec * 1000L)
            }
        }
        @Suppress("UNREACHABLE_CODE")
        Result.failure(IllegalStateException("Provider retry loop exited unexpectedly."))
    }

    suspend fun testCustomProvider(
        provider: CustomProviderConfig,
        modelId: String,
        apiKey: String
    ): Result<String> {
        val fetched = fetchModelsForProvider(provider.baseUrl, ProviderProtocol.fromRaw(provider.protocol), apiKey)
        if (fetched.isSuccess) {
            val count = fetched.getOrNull()?.size ?: 0
            return Result.success("Connected! Discovered $count model(s).")
        }
        return callCustomProvider(provider, modelId, apiKey, "Reply strictly with: OK")
    }
}
