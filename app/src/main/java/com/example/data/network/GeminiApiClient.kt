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

    private suspend fun callGenerateContent(
        prompt: String,
        expectJson: Boolean,
        temperature: Double,
    ): GeminiResult<String> = withContext(Dispatchers.IO) {
        val apiKey = configStorage.getApiKey()
        if (apiKey.isBlank()) {
            return@withContext GeminiResult.Error(
                message = "No Gemini API key configured. Add yours in Settings → AI Settings.",
                missingKey = true,
            )
        }
        if (!NetworkStatusHelper.isOnline(context)) {
            return@withContext GeminiResult.Error(
                message = "You're offline. Connect to the internet to use Gemini AI.",
                isOffline = true,
            )
        }

        val model = configStorage.getModel()
            .replace(Regex("[^a-zA-Z0-9._-]"), "")
            .ifEmpty { AiConfigStorage.DEFAULT_MODEL }

        val encodedModel = URLEncoder.encode(model, "UTF-8")
        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/$encodedModel:generateContent")

        var connection: HttpURLConnection? = null
        try {
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 45_000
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
                val apiMsg = runCatching {
                    JSONObject(body).optJSONObject("error")?.optString("message")
                }.getOrNull().orEmpty()
                val friendly = when (code) {
                    400, 403 -> "API key or model rejected ($code). ${apiMsg.ifBlank { "Check Settings → AI Settings." }}"
                    404 -> "Model \"$model\" not found. Try gemini-2.5-flash."
                    429 -> "Rate limit reached. Please wait a moment and try again."
                    else -> apiMsg.ifBlank { "Gemini request failed (HTTP $code)." }
                }
                return@withContext GeminiResult.Error(friendly)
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
                GeminiResult.Error("Gemini returned an empty response.")
            } else {
                GeminiResult.Success(text)
            }
        } catch (ex: Exception) {
            GeminiResult.Error(ex.message ?: "Network error contacting Gemini.")
        } finally {
            connection?.disconnect()
        }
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
