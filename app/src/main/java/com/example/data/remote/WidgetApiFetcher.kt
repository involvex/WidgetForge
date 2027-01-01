package com.example.data.remote

import com.example.model.WidgetDataSource
import com.example.model.WidgetEngine
import java.io.IOException
import java.io.InterruptedIOException
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.ResponseBody
import okio.Buffer
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

enum class ApiFetchFailureKind {
  TRANSIENT,
  PERMANENT,
}

class ApiFetchException(
  message: String,
  val kind: ApiFetchFailureKind,
  cause: Throwable? = null,
) : Exception(message, cause)

data class ApiFetchOutcome(
  val result: Result<Map<String, String>>,
  val latencyMs: Long,
  val failureKind: ApiFetchFailureKind? = null,
) {
  val isTransientFailure: Boolean
    get() = result.isFailure && failureKind == ApiFetchFailureKind.TRANSIENT
}

class WidgetApiFetcher(
  private val client: OkHttpClient =
    OkHttpClient.Builder()
      .connectTimeout(12, TimeUnit.SECONDS)
      .readTimeout(12, TimeUnit.SECONDS)
      .build()
) {
  suspend fun fetchData(dataSource: WidgetDataSource): Result<Map<String, String>> =
    fetchDataTimed(dataSource).result

  suspend fun fetchDataTimed(dataSource: WidgetDataSource): ApiFetchOutcome =
    withContext(Dispatchers.IO) {
      val startMs = System.currentTimeMillis()
      val result =
        runCatching {
          val url = dataSource.url.trim()
          require(url.startsWith("https://") || url.startsWith("http://")) {
            "API URL must start with http:// or https://"
          }
          val request =
            Request.Builder()
              .url(url)
              .header("Accept", "application/json")
              .header("User-Agent", "WidgetForge-Android/1.0")
              .get()
              .build()
          client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
              throw httpFailure(response.code)
            }
            val body = readBodyLimited(response.body)
            if (body.isBlank()) {
              throw ApiFetchException("Empty response from API", ApiFetchFailureKind.PERMANENT)
            }
            val trimmed = body.trim()
            if (!looksLikeJson(trimmed)) {
              throw ApiFetchException("Response is not JSON", ApiFetchFailureKind.PERMANENT)
            }
            parseJsonOrThrow(trimmed)
            WidgetEngine.extractJsonPaths(trimmed, dataSource.jsonBindings)
          }
        }
      val classified = result.exceptionOrNull()?.let { classifyFailure(it) }
      val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
      ApiFetchOutcome(
        result = result.mapFailure { error -> wrapFailure(error) },
        latencyMs = elapsed,
        failureKind = classified,
      )
    }

  companion object {
    const val MAX_BODY_BYTES = 512 * 1024

    fun classifyFailure(error: Throwable): ApiFetchFailureKind {
      var current: Throwable? = error
      while (current != null) {
        when (current) {
          is ApiFetchException -> return current.kind
          is SocketTimeoutException,
          is InterruptedIOException -> return ApiFetchFailureKind.TRANSIENT
          is IOException -> return ApiFetchFailureKind.TRANSIENT
        }
        current = current.cause
      }
      val message = error.message.orEmpty()
      return when {
        message.startsWith("HTTP 429") -> ApiFetchFailureKind.TRANSIENT
        HTTP_5XX.containsMatchIn(message) -> ApiFetchFailureKind.TRANSIENT
        else -> ApiFetchFailureKind.PERMANENT
      }
    }

    private val HTTP_5XX = Regex("^HTTP 5\\d\\d")

    private fun httpFailure(code: Int): ApiFetchException {
      val kind =
        if (code == 429 || code in 500..599) {
          ApiFetchFailureKind.TRANSIENT
        } else {
          ApiFetchFailureKind.PERMANENT
        }
      return ApiFetchException("HTTP $code", kind)
    }

    private fun wrapFailure(error: Throwable): Throwable {
      if (error is ApiFetchException) return error
      val kind = classifyFailure(error)
      val message =
        when (error) {
          is SocketTimeoutException,
          is InterruptedIOException -> "Request timed out"
          is IOException -> error.localizedMessage?.takeIf { it.isNotBlank() } ?: "Network error"
          is IllegalArgumentException -> error.message ?: "Invalid API URL"
          else -> error.localizedMessage ?: error.message ?: "Network error"
        }
      return ApiFetchException(message, kind, error)
    }

    private fun looksLikeJson(body: String): Boolean =
      body.startsWith("{") || body.startsWith("[")

    private fun parseJsonOrThrow(body: String) {
      try {
        if (body.startsWith("{")) JSONObject(body) else JSONArray(body)
      } catch (e: JSONException) {
        throw ApiFetchException("Malformed JSON response", ApiFetchFailureKind.PERMANENT, e)
      }
    }

    private fun readBodyLimited(body: ResponseBody?): String {
      if (body == null) return ""
      val source = body.source()
      val sink = Buffer()
      var total = 0L
      while (true) {
        val read = source.read(sink, 8_192)
        if (read == -1L) break
        total += read
        if (total > MAX_BODY_BYTES) {
          throw ApiFetchException("Response too large", ApiFetchFailureKind.PERMANENT)
        }
      }
      return sink.readUtf8()
    }
  }
}

private fun <T> Result<T>.mapFailure(transform: (Throwable) -> Throwable): Result<T> =
  fold(onSuccess = { Result.success(it) }, onFailure = { Result.failure(transform(it)) })
