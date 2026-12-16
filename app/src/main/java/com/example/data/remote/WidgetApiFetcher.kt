package com.example.data.remote

import com.example.model.WidgetDataSource
import com.example.model.WidgetEngine
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

class WidgetApiFetcher(
  private val client: OkHttpClient =
    OkHttpClient.Builder()
      .connectTimeout(12, TimeUnit.SECONDS)
      .readTimeout(12, TimeUnit.SECONDS)
      .build()
) {
  suspend fun fetchData(dataSource: WidgetDataSource): Result<Map<String, String>> =
    withContext(Dispatchers.IO) {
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
            error("HTTP ${response.code}: ${response.message}")
          }
          val body = response.body?.string().orEmpty()
          if (body.isBlank()) error("Empty response from API")
          WidgetEngine.extractJsonPaths(body, dataSource.jsonBindings)
        }
      }
    }
}
