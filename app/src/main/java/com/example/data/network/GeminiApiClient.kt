package com.example.data.network

import android.content.Context
import com.example.data.security.AiConfigStorage
import com.example.domain.ai.AiPromptMode
import com.example.domain.ai.MindFlowPromptBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class AiTopicSuggestion(
    val text: String,
    val emoji: String = "",
    val note: String = "",
    val selected: Boolean = true,
)

data class GeminiModelInfo(
    val id: String,
    val displayName: String,
)

data class AiQuizQuestion(
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String,
)

sealed interface GeminiResult<out T> {
    data class Success<T>(val data: T) : GeminiResult<T>
    data class Error(
        val message: String,
        val isOffline: Boolean = false,
        val missingKey: Boolean = false,
    ) : GeminiResult<Nothing>
}

/**
 * Lightweight HTTPS-only Gemini REST client using platform HttpURLConnection.
 * Sends the user's API key exclusively via the `x-goog-api-key` header (never in URLs or logs).
 */
class GeminiApiClient(
    private val context: Context,
    private val configStorage: AiConfigStorage,
) {
    fun hasApiKey(): Boolean = configStorage.getApiKey().isNotBlank()

    fun getConfiguredModel(): String = configStorage.getModel().trim().removePrefix("models/").trim()
    suspend fun generateMindMapJson(
        topicOrNotes: String,
        mode: AiPromptMode = AiPromptMode.STANDARD,
        customInstruction: String = "",
    ): GeminiResult<String> {
        val basePrompt = MindFlowPromptBuilder.buildPrompt(
            mode = mode,
            customInstruction = customInstruction,
        ).replace("[PASTE OR TYPE YOUR TOPIC HERE]", topicOrNotes.trim())
            .replace("[PASTE OR TYPE YOUR PROJECT HERE]", topicOrNotes.trim())
            .replace("[PASTE OR TYPE YOUR BRANCH TOPIC HERE]", topicOrNotes.trim())

        return callGenerateContent(
            prompt = basePrompt,
            expectJson = true,
            temperature = 0.5,
        )
    }

    suspend fun expandNodeTopics(
        nodeText: String,
        mapTitle: String,
        parentContext: String? = null,
    ): GeminiResult<List<AiTopicSuggestion>> {
        val contextHint = buildString {
            append("Mind map title: \"$mapTitle\". ")
            if (!parentContext.isNullOrBlank()) append("Parent node: \"$parentContext\". ")
            append("Target node to expand: \"$nodeText\".")
        }
        val prompt = """
You are helping expand a node in a mind map.
$contextHint

Return ONLY a valid JSON object matching this exact schema (3 to 6 concise, high-value sub-topics):
{
  "suggestions": [
    {
      "text": "Short sub-topic (2-6 words)",
      "emoji": "single relevant emoji",
      "note": "One crisp explanatory sentence"
    }
  ]
}
        """.trimIndent()

        return when (val res = callGenerateContent(prompt, expectJson = true, temperature = 0.6)) {
            is GeminiResult.Error -> res
            is GeminiResult.Success -> {
                try {
                    val obj = JSONObject(extractJsonObject(res.data))
                    val arr = obj.optJSONArray("suggestions") ?: JSONArray()
                    val items = buildList {
                        for (i in 0 until arr.length()) {
                            val item = arr.optJSONObject(i) ?: continue
                            val text = item.optString("text", "").trim()
                            if (text.isNotEmpty()) {
                                add(
                                    AiTopicSuggestion(
                                        text = text.take(80),
                                        emoji = item.optString("emoji", "").trim().take(6),
                                        note = item.optString("note", "").trim().take(240),
                                        selected = true,
                                    )
                                )
                            }
                        }
                    }
                    if (items.isEmpty()) {
                        GeminiResult.Error("No sub-topics were returned. Please try again.")
                    } else {
                        GeminiResult.Success(items.take(6))
                    }
                } catch (ex: Exception) {
                    GeminiResult.Error("Could not parse AI suggestions: ${ex.message ?: "invalid JSON"}")
                }
            }
        }
    }

    suspend fun summarizeBranch(
        branchTitle: String,
        branchOutline: String,
    ): GeminiResult<String> {
        val prompt = """
Summarize this mind map branch concisely in 1 to 3 clear sentences (plain text only, no markdown headings or bullet spam).

Branch: "$branchTitle"
Content:
$branchOutline
        """.trimIndent()

        return callGenerateContent(prompt = prompt, expectJson = false, temperature = 0.35)
    }

    /**
     * Generates 5–10 multiple-choice quiz questions strictly from the active mind map outline
     * using the exact dynamically saved Gemini model ID and 60s HTTP timeouts.
     */
    suspend fun generateQuizQuestions(
        mapTitle: String,
        mapOutline: String,
        questionCount: Int = 7,
    ): GeminiResult<List<AiQuizQuestion>> {
        val count = questionCount.coerceIn(5, 10)
        val prompt = """
You are creating a study quiz based STRICTLY on the mind map content below.
Do NOT invent facts outside the outline. Make every question clear, accurate, and useful for recall.

Generate exactly $count multiple-choice questions with 4 distinct answer options each.
Return ONLY a valid JSON object matching this exact schema:
{
  "questions": [
    {
      "question": "Clear question text",
      "options": ["Option A", "Option B", "Option C", "Option D"],
      "correctIndex": 0,
      "explanation": "Short 1-sentence explanation grounded in the mind map"
    }
  ]
}

Mind Map Title: "$mapTitle"
Content:
$mapOutline
        """.trimIndent()

        return when (val res = callGenerateContent(prompt = prompt, expectJson = true, temperature = 0.4)) {
            is GeminiResult.Error -> res
            is GeminiResult.Success -> {
                try {
                    val obj = JSONObject(extractJsonObject(res.data))
                    val arr = obj.optJSONArray("questions") ?: JSONArray()
                    val parsed = buildList {
                        for (i in 0 until arr.length()) {
                            val item = arr.optJSONObject(i) ?: continue
                            val q = item.optString("question", "").trim()
                            val optsArr = item.optJSONArray("options") ?: continue
                            val opts = buildList {
                                for (j in 0 until optsArr.length()) {
                                    val optText = optsArr.optString(j, "").trim()
                                    if (optText.isNotEmpty()) add(optText.take(200))
                                }
                            }
                            if (q.isNotEmpty() && opts.size >= 2) {
                                val rawIdx = item.optInt("correctIndex", 0)
                                val safeIdx = rawIdx.coerceIn(0, opts.lastIndex)
                                val explanation = item.optString("explanation", "")
                                    .trim()
                                    .ifEmpty { "Correct answer: ${opts[safeIdx]}" }
                                    .take(400)
                                add(
                                    AiQuizQuestion(
                                        question = q.take(360),
                                        options = opts.take(4),
                                        correctIndex = safeIdx.coerceAtMost(3),
                                        explanation = explanation,
                                    )
                                )
                            }
                        }
                    }
                    if (parsed.isEmpty()) {
                        GeminiResult.Error("No valid quiz questions were returned. Please try again.")
                    } else {
                        GeminiResult.Success(parsed.take(10))
                    }
                } catch (ex: Exception) {
                    GeminiResult.Error("Could not parse quiz JSON: ${ex.message ?: "invalid format"}")
                }
            }
        }
    }

    /**
     * Fetches all Gemini models available for the given API key that support `generateContent`.
     * Strips the leading `models/` prefix so every returned [GeminiModelInfo.id] is ready for requests.
     */
    suspend fun fetchAvailableModels(apiKey: String): GeminiResult<List<GeminiModelInfo>> =
        withContext(Dispatchers.IO) {
            val cleanKey = apiKey.trim()
            if (cleanKey.isBlank()) {
                return@withContext GeminiResult.Error(
                    message = "Enter or save a Gemini API key first.",
                    missingKey = true,
                )
            }
            if (!NetworkStatusHelper.isOnline(context)) {
                return@withContext GeminiResult.Error(
                    message = "You're offline. Connect to the internet to load available models.",
                    isOffline = true,
                )
            }

            val modelsById = linkedMapOf<String, GeminiModelInfo>()
            var pageToken: String? = null
            var pagesFetched = 0

            try {
                do {
                    val urlStr = buildString {
                        append(MODELS_ENDPOINT)
                        append("?pageSize=1000")
                        if (!pageToken.isNullOrBlank()) {
                            append("&pageToken=")
                            append(URLEncoder.encode(pageToken, "UTF-8"))
                        }
                    }

                    var connection: HttpURLConnection? = null
                    try {
                        connection = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                            requestMethod = "GET"
                            connectTimeout = TIMEOUT_MS
                            readTimeout = TIMEOUT_MS
                            setRequestProperty("Accept", "application/json")
                            setRequestProperty("x-goog-api-key", cleanKey)
                        }

                        val code = connection.responseCode
                        val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                        val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()

                        if (code !in 200..299) {
                            return@withContext GeminiResult.Error(formatHttpError(code, body))
                        }

                        val root = JSONObject(body)
                        val arr = root.optJSONArray("models") ?: JSONArray()
                        for (i in 0 until arr.length()) {
                            val item = arr.optJSONObject(i) ?: continue
                            val methods = item.optJSONArray("supportedGenerationMethods") ?: continue
                            var supportsGenerate = false
                            for (m in 0 until methods.length()) {
                                if (methods.optString(m) == "generateContent") {
                                    supportsGenerate = true
                                    break
                                }
                            }
                            if (!supportsGenerate) continue

                            val rawName = item.optString("name", "").trim()
                            val modelId = rawName.removePrefix("models/").trim()
                            if (modelId.isEmpty()) continue

                            val displayName = item.optString("displayName", "").trim().ifEmpty { modelId }
                            modelsById.putIfAbsent(modelId, GeminiModelInfo(id = modelId, displayName = displayName))
                        }

                        pageToken = root.optString("nextPageToken", "").trim().takeIf { it.isNotEmpty() }
                        pagesFetched++
                    } finally {
                        connection?.disconnect()
                    }
                } while (!pageToken.isNullOrBlank() && pagesFetched < MAX_MODEL_PAGES)

                val sorted = modelsById.values.sortedBy { it.id }
                if (sorted.isEmpty()) {
                    GeminiResult.Error("No models supporting generateContent were returned for this API key.")
                } else {
                    GeminiResult.Success(sorted)
                }
            } catch (ex: Exception) {
                GeminiResult.Error(ex.message ?: "Network error while loading Gemini models.")
            }
        }

    private suspend fun callGenerateContent(
        prompt: String,
        expectJson: Boolean,
        temperature: Double,
    ): GeminiResult<String> = withContext(Dispatchers.IO) {
        val apiKey = configStorage.getApiKey().trim()
        if (apiKey.isBlank()) {
            return@withContext GeminiResult.Error(
                message = "No Gemini API key configured. Add yours in Settings → Built-In Gemini AI.",
                missingKey = true,
            )
        }
        if (!NetworkStatusHelper.isOnline(context)) {
            return@withContext GeminiResult.Error(
                message = "You're offline. Connect to the internet to use Gemini AI.",
                isOffline = true,
            )
        }

        val model = configStorage.getModel().trim().removePrefix("models/").trim()
        if (model.isEmpty()) {
            return@withContext GeminiResult.Error(
                message = "No Gemini model selected. Open Settings → Built-In Gemini AI and load or enter a model ID.",
            )
        }

        val encodedModel = URLEncoder.encode(model, "UTF-8").replace("+", "%20")
        val url = URL("$MODELS_ENDPOINT/$encodedModel:generateContent")

        var connection: HttpURLConnection? = null
        try {
            // Note: java.net.HttpURLConnection exposes connectTimeout and readTimeout (no separate writeTimeout API).
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("x-goog-api-key", apiKey)
            }

            val payload = JSONObject().apply {
                put("contents", JSONArray().apply {
                    put(JSONObject().apply {
                        put("parts", JSONArray().apply {
                            put(JSONObject().apply { put("text", prompt) })
                        })
                    })
                })
                put("generationConfig", JSONObject().apply {
                    put("temperature", temperature)
                    if (expectJson) {
                        put("responseMimeType", "application/json")
                    }
                })
            }

            OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(payload.toString())
                writer.flush()
            }

            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()

            if (code !in 200..299) {
                return@withContext GeminiResult.Error(formatHttpError(code, body, model))
            }

            val root = JSONObject(body)
            val candidates = root.optJSONArray("candidates")
            val text = candidates
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?.optJSONObject(0)
                ?.optString("text")
                ?.trim()

            if (text.isNullOrEmpty()) {
                GeminiResult.Error("Gemini returned an empty response for model \"$model\".")
            } else {
                GeminiResult.Success(text)
            }
        } catch (ex: Exception) {
            GeminiResult.Error(ex.message ?: "Network error contacting Gemini.")
        } finally {
            connection?.disconnect()
        }
    }

    private fun formatHttpError(code: Int, body: String, model: String? = null): String {
        val apiMsg = runCatching {
            JSONObject(body).optJSONObject("error")?.optString("message")
        }.getOrNull()?.trim().orEmpty()
        val detail = apiMsg.ifBlank { body.trim().take(280) }.ifBlank { "Request failed." }
        return if (!model.isNullOrBlank()) {
            "HTTP $code (model: $model): $detail"
        } else {
            "HTTP $code: $detail"
        }
    }

    companion object {
        private const val MODELS_ENDPOINT = "https://generativelanguage.googleapis.com/v1beta/models"
        private const val TIMEOUT_MS = 60_000
        private const val MAX_MODEL_PAGES = 10
    }

    private fun extractJsonObject(raw: String): String {
        val cleaned = raw.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val start = cleaned.indexOf('{')
        val end = cleaned.lastIndexOf('}')
        return if (start >= 0 && end > start) cleaned.substring(start, end + 1) else cleaned
    }
}
