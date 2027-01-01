package com.example.ai

import android.util.Log
import com.example.data.AiProviderType
import com.example.data.ProviderEndpointUrlPolicy
import com.example.data.ProviderProfile
import dev.involvex.BuildConfig
import com.example.model.WidgetBlueprint
import com.example.model.WidgetBlueprintCodec
import com.example.model.WidgetSizePreset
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
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "AiWidgetGenerator"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES =
  listOf(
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

data class AiGenerationMetrics(
  val latencyMs: Long = 0L,
  val promptTokens: Int = 0,
  val outputTokens: Int = 0,
  val totalTokens: Int = 0,
  val modelUsed: String = "",
)

data class AiWidgetOutput(
  val blueprint: WidgetBlueprint,
  val metrics: AiGenerationMetrics,
)

private data class RawAiPayload(
  val text: String,
  val promptTokens: Int = 0,
  val outputTokens: Int = 0,
  val totalTokens: Int = 0,
  val modelUsed: String = "",
)

class AiWidgetGenerator(
  private val httpClient: OkHttpClient =
    OkHttpClient.Builder()
      .connectTimeout(20, TimeUnit.SECONDS)
      .readTimeout(55, TimeUnit.SECONDS)
      .writeTimeout(20, TimeUnit.SECONDS)
      .build()
) {

  private fun createGeminiModel(modelName: String, level: ThinkingLevel): GenerativeModel =
    Firebase.ai.generativeModel(
      modelName = modelName,
      generationConfig =
        generationConfig {
          responseMimeType = "application/json"
          maxOutputTokens = 8192
          thinkingConfig = thinkingConfig { thinkingLevel = level }
        },
      systemInstruction = content { text(WidgetPromptContract.SYSTEM_INSTRUCTION) },
    )

  private val primaryGeminiModel by lazy {
    createGeminiModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
  }

  private val fallbackGeminiModel by lazy {
    createGeminiModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
  }

  suspend fun generateWidget(
    prompt: String,
    profile: ProviderProfile,
    preferredSize: WidgetSizePreset?,
    existingBlueprint: WidgetBlueprint?,
    onProgress: (String) -> Unit = {},
  ): Result<WidgetBlueprint> =
    generateWidgetWithMetrics(
      prompt = prompt,
      profile = profile,
      preferredSize = preferredSize,
      existingBlueprint = existingBlueprint,
      onProgress = onProgress,
    ).map { it.blueprint }

  suspend fun generateWidgetWithMetrics(
    prompt: String,
    profile: ProviderProfile,
    preferredSize: WidgetSizePreset?,
    existingBlueprint: WidgetBlueprint?,
    onProgress: (String) -> Unit = {},
    onMetrics: (AiGenerationMetrics, Boolean, String?) -> Unit = { _, _, _ -> },
  ): Result<AiWidgetOutput> {
    val startMs = System.currentTimeMillis()
    val fullPrompt = WidgetPromptContract.buildUserPrompt(prompt, preferredSize, existingBlueprint)
    return try {
      val payload =
        when (profile.type) {
          AiProviderType.BUILT_IN_GEMINI -> generateWithBuiltInGemini(fullPrompt, onProgress)
          AiProviderType.OPENAI,
          AiProviderType.CUSTOM_OPENAI_COMPATIBLE ->
            generateWithOpenAiCompatible(fullPrompt, profile, onProgress)
          AiProviderType.ANTHROPIC -> generateWithAnthropic(fullPrompt, profile, onProgress)
          AiProviderType.GEMINI_BYOK -> generateWithGeminiRestKey(fullPrompt, profile, onProgress)
        }

      val elapsedMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
      val metrics =
        AiGenerationMetrics(
          latencyMs = elapsedMs,
          promptTokens = payload.promptTokens,
          outputTokens = payload.outputTokens,
          totalTokens =
            if (payload.totalTokens > 0) payload.totalTokens
            else payload.promptTokens + payload.outputTokens,
          modelUsed = payload.modelUsed.ifBlank { profile.modelId.ifBlank { profile.type.defaultModel } },
        )

      if (payload.text.isBlank()) {
        val err = IllegalStateException("AI provider returned an empty response.")
        onMetrics(metrics, false, err.message)
        return Result.failure(err)
      }
      val parsedResult =
        WidgetBlueprintCodec.fromJson(payload.text, fallbackPrompt = prompt).map { parsed ->
          val bp =
            if (existingBlueprint != null) {
              parsed.copy(
                id = existingBlueprint.id,
                createdAt = existingBlueprint.createdAt,
                prompt = prompt,
              )
            } else {
              parsed
            }
          AiWidgetOutput(blueprint = bp, metrics = metrics)
        }
      parsedResult
        .onSuccess { onMetrics(metrics, true, null) }
        .onFailure { err -> onMetrics(metrics, false, err.localizedMessage) }
      parsedResult
    } catch (e: TimeoutCancellationException) {
      val elapsedMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
      onMetrics(
        AiGenerationMetrics(latencyMs = elapsedMs, modelUsed = profile.modelId.ifBlank { profile.type.defaultModel }),
        false,
        "Timed out",
      )
      Log.e(TAG, "Widget generation timed out", e)
      Result.failure(Exception("Widget generation timed out. Try again or switch provider."))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      val elapsedMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
      onMetrics(
        AiGenerationMetrics(latencyMs = elapsedMs, modelUsed = profile.modelId.ifBlank { profile.type.defaultModel }),
        false,
        e.localizedMessage,
      )
      Log.e(TAG, "Widget generation failed", e)
      Result.failure(e)
    }
  }

  suspend fun testProviderConnection(profile: ProviderProfile): Result<String> {
    return try {
      when (profile.type) {
        AiProviderType.BUILT_IN_GEMINI -> {
          val reply =
            runGeminiWithFallback { model, _ ->
              model.generateContent("Return {\"status\":\"ok\"} as JSON.").text.orEmpty()
            }
          if (reply.isNotBlank()) Result.success("Connected to Built-in Gemini")
          else Result.failure(Exception("Empty response from Built-in Gemini"))
        }
        AiProviderType.OPENAI,
        AiProviderType.CUSTOM_OPENAI_COMPATIBLE -> {
          val payload =
            callOpenAiEndpoint(
              userPrompt = "Reply with {\"status\":\"ok\"}",
              systemPrompt = "Return valid JSON only.",
              profile = profile,
            )
          if (payload.text.isNotBlank()) Result.success("Connected to ${profile.modelId}")
          else Result.failure(Exception("Empty response from endpoint"))
        }
        AiProviderType.ANTHROPIC -> {
          val payload =
            callAnthropicEndpoint(
              userPrompt = "Reply with {\"status\":\"ok\"}",
              systemPrompt = "Return valid JSON only.",
              profile = profile,
            )
          if (payload.text.isNotBlank()) Result.success("Connected to ${profile.modelId}")
          else Result.failure(Exception("Empty response from Anthropic"))
        }
        AiProviderType.GEMINI_BYOK -> {
          val payload =
            callGeminiRestEndpoint(
              userPrompt = "Reply with {\"status\":\"ok\"}",
              systemPrompt = "Return valid JSON only.",
              profile = profile,
            )
          if (payload.text.isNotBlank()) Result.success("Connected to ${profile.modelId}")
          else Result.failure(Exception("Empty response from Gemini API"))
        }
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e(TAG, "Provider connection test failed", e)
      Result.failure(e)
    }
  }

  private suspend fun generateWithBuiltInGemini(
    prompt: String,
    onProgress: (String) -> Unit,
  ): RawAiPayload {
    onProgress("Connecting to Built-in Gemini…")
    return runGeminiWithFallback { model, modelName ->
      val buffer = StringBuilder()
      var announcedBuilding = false
      var promptTokens = 0
      var outputTokens = 0
      var totalTokens = 0
      model.generateContentStream(prompt).collect { chunk ->
        val delta = chunk.text
        if (!delta.isNullOrEmpty()) {
          buffer.append(delta)
          if (!announcedBuilding) {
            announcedBuilding = true
            onProgress("Composing widget layout & actions…")
          }
        }
        chunk.usageMetadata?.let { meta ->
          promptTokens = meta.promptTokenCount
          outputTokens = meta.candidatesTokenCount ?: 0
          totalTokens = meta.totalTokenCount
        }
      }
      RawAiPayload(
        text = buffer.toString(),
        promptTokens = promptTokens,
        outputTokens = outputTokens,
        totalTokens = totalTokens,
        modelUsed = modelName,
      )
    }
  }

  private suspend fun <T> runGeminiWithFallback(
    block: suspend (GenerativeModel, String) -> T
  ): T {
    try {
      return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryGeminiModel, "gemini-4-hydrogen") }
    } catch (e: TimeoutCancellationException) {
      currentCoroutineContext().ensureActive()
      Log.w(TAG, "Primary Gemini model timed out; failing over to flash-lite", e)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (!isTransientAiFailure(e)) {
        throw e
      }
      Log.w(TAG, "Primary Gemini model hit transient error; failing over to flash-lite", e)
    }
    return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackGeminiModel, "gemini-3.5-flash-lite") }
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

  private suspend fun generateWithOpenAiCompatible(
    prompt: String,
    profile: ProviderProfile,
    onProgress: (String) -> Unit,
  ): RawAiPayload {
    onProgress("Generating via ${profile.modelId}…")
    return callOpenAiEndpoint(
      userPrompt = prompt,
      systemPrompt = WidgetPromptContract.SYSTEM_INSTRUCTION,
      profile = profile,
    )
  }

  private suspend fun callOpenAiEndpoint(
    userPrompt: String,
    systemPrompt: String,
    profile: ProviderProfile,
  ): RawAiPayload =
    withContext(Dispatchers.IO) {
      if (profile.type.requiresKey && profile.apiKey.isBlank()) {
        error("Enter an API key for ${profile.type.displayName} in Providers.")
      }
      val baseUrl = profile.baseUrl.trimEnd('/')
      ProviderEndpointUrlPolicy.requireAllowed(baseUrl, allowHttp = BuildConfig.DEBUG)
      val endpoint =
        if (baseUrl.endsWith("/chat/completions")) baseUrl else "$baseUrl/chat/completions"

      val modelId = profile.modelId.ifBlank { profile.type.defaultModel }
      val bodyJson =
        JSONObject().apply {
          put("model", modelId)
          put(
            "messages",
            JSONArray().apply {
              put(JSONObject().apply {
                put("role", "system")
                put("content", systemPrompt)
              })
              put(JSONObject().apply {
                put("role", "user")
                put("content", userPrompt)
              })
            },
          )
          put("temperature", 0.3)
        }

      val reqBuilder =
        Request.Builder()
          .url(endpoint)
          .header("Content-Type", "application/json")
          .post(bodyJson.toString().toRequestBody("application/json".toMediaType()))

      if (profile.apiKey.isNotBlank()) {
        reqBuilder.header("Authorization", "Bearer ${profile.apiKey.trim()}")
      }

      httpClient.newCall(reqBuilder.build()).execute().use { response ->
        val raw = response.body?.string().orEmpty()
        if (!response.isSuccessful) {
          val msg = extractErrorMessage(raw) ?: "HTTP ${response.code}: ${response.message}"
          error(msg)
        }
        val json = JSONObject(raw)
        val choices = json.optJSONArray("choices")
        val first = choices?.optJSONObject(0)
        val message = first?.optJSONObject("message")
        val usage = json.optJSONObject("usage")
        val promptTokens = usage?.optInt("prompt_tokens", 0) ?: 0
        val outputTokens = usage?.optInt("completion_tokens", 0) ?: 0
        val totalTokens = usage?.optInt("total_tokens", promptTokens + outputTokens) ?: 0
        RawAiPayload(
          text = message?.optString("content").orEmpty(),
          promptTokens = promptTokens,
          outputTokens = outputTokens,
          totalTokens = totalTokens,
          modelUsed = modelId,
        )
      }
    }

  private suspend fun generateWithAnthropic(
    prompt: String,
    profile: ProviderProfile,
    onProgress: (String) -> Unit,
  ): RawAiPayload {
    onProgress("Generating via ${profile.modelId}…")
    return callAnthropicEndpoint(
      userPrompt = prompt,
      systemPrompt = WidgetPromptContract.SYSTEM_INSTRUCTION,
      profile = profile,
    )
  }

  private suspend fun callAnthropicEndpoint(
    userPrompt: String,
    systemPrompt: String,
    profile: ProviderProfile,
  ): RawAiPayload =
    withContext(Dispatchers.IO) {
      if (profile.apiKey.isBlank()) {
        error("Enter your Anthropic API key in Providers.")
      }
      val baseUrl = profile.baseUrl.trimEnd('/')
      ProviderEndpointUrlPolicy.requireAllowed(baseUrl, allowHttp = BuildConfig.DEBUG)
      val endpoint = if (baseUrl.endsWith("/messages")) baseUrl else "$baseUrl/messages"

      val modelId = profile.modelId.ifBlank { profile.type.defaultModel }
      val bodyJson =
        JSONObject().apply {
          put("model", modelId)
          put("max_tokens", 4096)
          put("system", systemPrompt)
          put(
            "messages",
            JSONArray().apply {
              put(JSONObject().apply {
                put("role", "user")
                put("content", userPrompt)
              })
            },
          )
        }

      val req =
        Request.Builder()
          .url(endpoint)
          .header("Content-Type", "application/json")
          .header("x-api-key", profile.apiKey.trim())
          .header("anthropic-version", "2023-06-01")
          .post(bodyJson.toString().toRequestBody("application/json".toMediaType()))
          .build()

      httpClient.newCall(req).execute().use { response ->
        val raw = response.body?.string().orEmpty()
        if (!response.isSuccessful) {
          val msg = extractErrorMessage(raw) ?: "HTTP ${response.code}: ${response.message}"
          error(msg)
        }
        val json = JSONObject(raw)
        val contentArr = json.optJSONArray("content")
        val first = contentArr?.optJSONObject(0)
        val usage = json.optJSONObject("usage")
        val promptTokens = usage?.optInt("input_tokens", 0) ?: 0
        val outputTokens = usage?.optInt("output_tokens", 0) ?: 0
        RawAiPayload(
          text = first?.optString("text").orEmpty(),
          promptTokens = promptTokens,
          outputTokens = outputTokens,
          totalTokens = promptTokens + outputTokens,
          modelUsed = modelId,
        )
      }
    }

  private suspend fun generateWithGeminiRestKey(
    prompt: String,
    profile: ProviderProfile,
    onProgress: (String) -> Unit,
  ): RawAiPayload {
    onProgress("Generating via Gemini API Key…")
    return callGeminiRestEndpoint(
      userPrompt = prompt,
      systemPrompt = WidgetPromptContract.SYSTEM_INSTRUCTION,
      profile = profile,
    )
  }

  private suspend fun callGeminiRestEndpoint(
    userPrompt: String,
    systemPrompt: String,
    profile: ProviderProfile,
  ): RawAiPayload =
    withContext(Dispatchers.IO) {
      if (profile.apiKey.isBlank()) {
        error("Enter your Gemini API key in Providers (or switch to Built-in Gemini).")
      }
      val baseUrl = profile.baseUrl.trimEnd('/')
      ProviderEndpointUrlPolicy.requireAllowed(baseUrl, allowHttp = BuildConfig.DEBUG)
      val model = profile.modelId.ifBlank { profile.type.defaultModel }
      val endpoint = "$baseUrl/models/$model:generateContent?key=${profile.apiKey.trim()}"

      val bodyJson =
        JSONObject().apply {
          put(
            "systemInstruction",
            JSONObject().apply {
              put("parts", JSONArray().apply { put(JSONObject().apply { put("text", systemPrompt) }) })
            },
          )
          put(
            "contents",
            JSONArray().apply {
              put(JSONObject().apply {
                put("role", "user")
                put("parts", JSONArray().apply { put(JSONObject().apply { put("text", userPrompt) }) })
              })
            },
          )
          put(
            "generationConfig",
            JSONObject().apply {
              put("responseMimeType", "application/json")
              put("temperature", 0.3)
            },
          )
        }

      val req =
        Request.Builder()
          .url(endpoint)
          .header("Content-Type", "application/json")
          .post(bodyJson.toString().toRequestBody("application/json".toMediaType()))
          .build()

      httpClient.newCall(req).execute().use { response ->
        val raw = response.body?.string().orEmpty()
        if (!response.isSuccessful) {
          val msg = extractErrorMessage(raw) ?: "HTTP ${response.code}: ${response.message}"
          error(msg)
        }
        val json = JSONObject(raw)
        val candidates = json.optJSONArray("candidates")
        val content = candidates?.optJSONObject(0)?.optJSONObject("content")
        val parts = content?.optJSONArray("parts")
        val usage = json.optJSONObject("usageMetadata")
        val promptTokens = usage?.optInt("promptTokenCount", 0) ?: 0
        val outputTokens = usage?.optInt("candidatesTokenCount", 0) ?: 0
        val totalTokens = usage?.optInt("totalTokenCount", promptTokens + outputTokens) ?: 0
        RawAiPayload(
          text = parts?.optJSONObject(0)?.optString("text").orEmpty(),
          promptTokens = promptTokens,
          outputTokens = outputTokens,
          totalTokens = totalTokens,
          modelUsed = model,
        )
      }
    }

  private fun extractErrorMessage(rawBody: String): String? {
    return runCatching {
      val obj = JSONObject(rawBody)
      obj.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
        ?: obj.optString("message").takeIf { it.isNotBlank() }
    }.getOrNull()
  }
}
