package com.example.data

object ProviderEndpointUrlPolicy {
  const val HTTP_RELEASE_MESSAGE =
    "Use https. http is only allowed in debug builds for local endpoints."
  const val SCHEME_MESSAGE = "Base URL must start with http:// or https://"

  fun validationError(url: String, allowHttp: Boolean): String? {
    val trimmed = url.trim()
    if (trimmed.isEmpty()) return SCHEME_MESSAGE
    val lower = trimmed.lowercase()
    val isHttp = lower.startsWith("http://")
    val isHttps = lower.startsWith("https://")
    if (!isHttp && !isHttps) return SCHEME_MESSAGE
    if (isHttp && !allowHttp) return HTTP_RELEASE_MESSAGE
    return null
  }

  fun requireAllowed(url: String, allowHttp: Boolean) {
    val error = validationError(url, allowHttp)
    require(error == null) { error ?: SCHEME_MESSAGE }
  }
}
