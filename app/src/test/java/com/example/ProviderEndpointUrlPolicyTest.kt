package com.example

import com.example.data.ProviderEndpointUrlPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProviderEndpointUrlPolicyTest {

  @Test
  fun httpsIsAlwaysAllowed() {
    assertNull(ProviderEndpointUrlPolicy.validationError("https://api.openai.com/v1", allowHttp = false))
    assertNull(ProviderEndpointUrlPolicy.validationError("https://api.openai.com/v1", allowHttp = true))
  }

  @Test
  fun httpIsAllowedOnlyWhenDebugHttpIsEnabled() {
    assertNull(
      ProviderEndpointUrlPolicy.validationError("http://localhost:11434/v1", allowHttp = true)
    )
    assertNull(
      ProviderEndpointUrlPolicy.validationError("http://10.0.2.2:11434/v1", allowHttp = true)
    )
    assertEquals(
      ProviderEndpointUrlPolicy.HTTP_RELEASE_MESSAGE,
      ProviderEndpointUrlPolicy.validationError("http://localhost:11434/v1", allowHttp = false),
    )
    assertEquals(
      ProviderEndpointUrlPolicy.HTTP_RELEASE_MESSAGE,
      ProviderEndpointUrlPolicy.validationError("http://example.com/v1", allowHttp = false),
    )
  }

  @Test
  fun missingSchemeIsRejected() {
    assertEquals(
      ProviderEndpointUrlPolicy.SCHEME_MESSAGE,
      ProviderEndpointUrlPolicy.validationError("localhost:11434", allowHttp = true),
    )
    assertEquals(
      ProviderEndpointUrlPolicy.SCHEME_MESSAGE,
      ProviderEndpointUrlPolicy.validationError("", allowHttp = false),
    )
  }
}
