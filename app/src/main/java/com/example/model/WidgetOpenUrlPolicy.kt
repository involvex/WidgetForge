package com.example.model

import java.net.URI

object WidgetOpenUrlPolicy {
  const val FALLBACK_URL = "https://example.com"

  fun isAllowed(url: String): Boolean {
    val trimmed = url.trim()
    if (trimmed.isEmpty()) return false
    val scheme =
      runCatching { URI(trimmed).scheme?.lowercase() }.getOrNull()
        ?: trimmed.substringBefore(':', missingDelimiterValue = "").lowercase()
    return scheme == "http" || scheme == "https"
  }

  fun sanitize(url: String): String {
    val trimmed = url.trim()
    return if (isAllowed(trimmed)) trimmed else FALLBACK_URL
  }
}
