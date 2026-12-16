package com.example.ai

import android.content.Context
import android.util.Log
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
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

enum class LlmProviderMode(val label: String) {
    OFF("Off (Pure JS Only)"),
    FIREBASE_GEMINI("Gemini (Firebase AI)"),
    BYO_MODEL("Bring Your Own LLM")
}

enum class ByoApiFormat(val label: String) {
    OPENAI_COMPATIBLE("OpenAI-Compatible (/chat/completions)"),
    GEMINI_REST("Gemini REST (generateContent)")
}

data class ByoModelConfig(
    val format: ByoApiFormat = ByoApiFormat.OPENAI_COMPATIBLE,
    val baseUrl: String = "https://api.openai.com/v1",
    val modelName: String = "gpt-4o-mini",
    val apiKey: String = ""
)

class OptionalLlmPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadMode(): LlmProviderMode {
        val raw = prefs.getString(KEY_MODE, LlmProviderMode.OFF.name)
        return LlmProviderMode.entries.firstOrNull { it.name == raw } ?: LlmProviderMode.OFF
    }

    fun saveMode(mode: LlmProviderMode) {
        prefs.edit().putString(KEY_MODE, mode.name).apply()
    }

    fun loadByoConfig(): ByoModelConfig {
        val fmtRaw = prefs.getString(KEY_BYO_FORMAT, ByoApiFormat.OPENAI_COMPATIBLE.name)
        val format = ByoApiFormat.entries.firstOrNull { it.name == fmtRaw } ?: ByoApiFormat.OPENAI_COMPATIBLE
        return ByoModelConfig(
            format = format,
            baseUrl = prefs.getString(KEY_BYO_URL, "https://api.openai.com/v1").orEmpty(),
            modelName = prefs.getString(KEY_BYO_MODEL, "gpt-4o-mini").orEmpty(),
            apiKey = prefs.getString(KEY_BYO_KEY, "").orEmpty()
        )
    }

    fun saveByoConfig(config: ByoModelConfig) {
        prefs.edit()
            .putString(KEY_BYO_FORMAT, config.format.name)
            .putString(KEY_BYO_URL, config.baseUrl.trim())
            .putString(KEY_BYO_MODEL, config.modelName.trim())
            .putString(KEY_BYO_KEY, config.apiKey.trim())
            .apply()
    }

    private companion object {
        const val PREFS_NAME = "automind_optional_llm_prefs"
        const val KEY_MODE = "llm_mode"
        const val KEY_BYO_FORMAT = "byo_format"
        const val KEY_BYO_URL = "byo_base_url"
        const val KEY_BYO_MODEL = "byo_model_name"
        const val KEY_BYO_KEY = "byo_api_key"
    }
}

class OptionalLlmClient {

    private fun createFirebaseModel(
        modelName: String,
        level: ThinkingLevel,
        systemPrompt: String
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = content { text(systemPrompt) }
    )

    private val primaryGeminiModel by lazy {
        createFirebaseModel(
            modelName = "gemini-4-hydrogen",
            level = ThinkingLevel.LOW,
            systemPrompt = SYSTEM_INSTRUCTION
        )
    }

    private val fallbackGeminiModel by lazy {
        createFirebaseModel(
            modelName = "gemini-3.5-flash-lite",
            level = ThinkingLevel.MINIMAL,
            systemPrompt = SYSTEM_INSTRUCTION
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryGeminiModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary Gemini model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary Gemini model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackGeminiModel) }
    }

    suspend fun streamWithFirebaseGemini(
        prompt: String,
        onPartialText: (String) -> Unit
    ): String {
        val fullText = runWithFallback { model ->
            val accumulated = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onPartialText(accumulated.toString())
                }
            }
            accumulated.toString()
        }
        if (fullText.isBlank()) {
            throw IllegalStateException("Gemini returned an empty response.")
        }
        return fullText
    }

    suspend fun generateWithByoModel(
        config: ByoModelConfig,
        prompt: String,
        onPartialText: (String) -> Unit
    ): String = withContext(Dispatchers.IO) {
        val baseUrl = config.baseUrl.trim().trimEnd('/')
        val modelName = config.modelName.trim()
        require(baseUrl.startsWith("http://") || baseUrl.startsWith("https://")) {
            "BYO Base URL must start with https:// or http:// (localhost/10.0.2.2)."
        }
        require(modelName.isNotEmpty()) { "BYO Model name must not be empty." }

        when (config.format) {
            ByoApiFormat.OPENAI_COMPATIBLE -> callOpenAiCompatible(
                baseUrl = baseUrl,
                modelName = modelName,
                apiKey = config.apiKey.trim(),
                prompt = prompt,
                onPartialText = onPartialText
            )
            ByoApiFormat.GEMINI_REST -> callGeminiRest(
                baseUrl = baseUrl,
                modelName = modelName,
                apiKey = config.apiKey.trim(),
                prompt = prompt,
                onPartialText = onPartialText
            )
        }
    }

    private fun callOpenAiCompatible(
        baseUrl: String,
        modelName: String,
        apiKey: String,
        prompt: String,
        onPartialText: (String) -> Unit
    ): String {
        val endpoint = if (baseUrl.endsWith("/chat/completions")) baseUrl else "$baseUrl/chat/completions"
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 45_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "text/event-stream, application/json")
            if (apiKey.isNotEmpty()) {
                setRequestProperty("Authorization", "Bearer $apiKey")
            }
        }

        val body = JSONObject().apply {
            put("model", modelName)
            put("stream", true)
            put("temperature", 0.3)
            put("messages", JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "system")
                    put("content", SYSTEM_INSTRUCTION)
                })
                put(JSONObject().apply {
                    put("role", "user")
                    put("content", prompt)
                })
            })
        }

        try {
            conn.outputStream.use { out ->
                out.write(body.toString().toByteArray(StandardCharsets.UTF_8))
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else (conn.errorStream ?: conn.inputStream)
            if (code !in 200..299) {
                val errBody = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                throw IllegalStateException("BYO endpoint HTTP $code: ${errBody.take(400)}")
            }

            val contentType = conn.contentType.orEmpty().lowercase()
            val accumulated = StringBuilder()
            BufferedReader(InputStreamReader(stream, StandardCharsets.UTF_8)).use { reader ->
                if ("text/event-stream" in contentType) {
                    var line: String?
                    while (reader.readLine().also { line = it } != null) {
                        val trimmed = line?.trim().orEmpty()
                        if (trimmed.isEmpty() || !trimmed.startsWith("data:")) continue
                        val payload = trimmed.removePrefix("data:").trim()
                        if (payload == "[DONE]") break
                        val obj = runCatching { JSONObject(payload) }.getOrNull() ?: continue
                        val delta = obj.optJSONArray("choices")
                            ?.optJSONObject(0)
                            ?.optJSONObject("delta")
                            ?.optString("content", "")
                            .orEmpty()
                        if (delta.isNotEmpty()) {
                            accumulated.append(delta)
                            onPartialText(accumulated.toString())
                        }
                    }
                } else {
                    val raw = reader.readText()
                    val obj = JSONObject(raw)
                    val text = obj.optJSONArray("choices")
                        ?.optJSONObject(0)
                        ?.optJSONObject("message")
                        ?.optString("content", "")
                        .orEmpty()
                    if (text.isNotEmpty()) {
                        accumulated.append(text)
                        onPartialText(text)
                    }
                }
            }
            val result = accumulated.toString()
            if (result.isBlank()) {
                throw IllegalStateException("BYO model returned an empty response.")
            }
            return result
        } finally {
            conn.disconnect()
        }
    }

    private fun callGeminiRest(
        baseUrl: String,
        modelName: String,
        apiKey: String,
        prompt: String,
        onPartialText: (String) -> Unit
    ): String {
        val cleanModel = modelName.removePrefix("models/")
        val endpoint = if (baseUrl.contains(":generateContent")) {
            baseUrl
        } else {
            "$baseUrl/models/$cleanModel:generateContent"
        }
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 45_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            if (apiKey.isNotEmpty()) {
                setRequestProperty("x-goog-api-key", apiKey)
            }
        }
        val body = JSONObject().apply {
            put("systemInstruction", JSONObject().apply {
                put("parts", JSONArray().apply {
                    put(JSONObject().apply { put("text", SYSTEM_INSTRUCTION) })
                })
            })
            put("contents", JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "user")
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply { put("text", prompt) })
                    })
                })
            })
        }

        try {
            conn.outputStream.use { out ->
                out.write(body.toString().toByteArray(StandardCharsets.UTF_8))
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else (conn.errorStream ?: conn.inputStream)
            val raw = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                throw IllegalStateException("BYO Gemini REST HTTP $code: ${raw.take(400)}")
            }
            val obj = JSONObject(raw)
            val parts = obj.optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
            val text = buildString {
                if (parts != null) {
                    for (i in 0 until parts.length()) {
                        append(parts.optJSONObject(i)?.optString("text", "").orEmpty())
                    }
                }
            }
            if (text.isBlank()) {
                throw IllegalStateException("BYO Gemini REST endpoint returned an empty response.")
            }
            onPartialText(text)
            return text
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        private const val TAG = "OptionalLlmClient"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L

        private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
            "unavailable",
            "overloaded",
            "high demand",
            "resource exhausted",
            "resource_exhausted",
            "quota",
            "rate limit",
            "too many requests",
            "deadline exceeded",
        )

        private const val SYSTEM_INSTRUCTION =
            "You are an optional external reasoning module assisting AutoMind, a local pure-JavaScript " +
                "Automata, HAL sparse vector, Semantic Spacetime, and 5D Swarm intelligence engine. " +
                "AutoMind operates autonomously without you; your role when invoked is to synthesize " +
                "cross-domain insights from its current Knowledge Base or draft clear, inspectable " +
                "RULESET statements (RULE <name>: WHEN <condition> -> <effect> / CONSTRAINT <law>) " +
                "that can be ingested back into AutoMind's 14-stage local cycle."
    }
}
