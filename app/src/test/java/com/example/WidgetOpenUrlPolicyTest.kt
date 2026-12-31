package com.example

import com.example.model.WidgetAction
import com.example.model.WidgetBlueprintCodec
import com.example.model.WidgetOpenUrlPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WidgetOpenUrlPolicyTest {

  @Test
  fun allowsHttpAndHttpsAndRefusesOtherSchemes() {
    assertTrue(WidgetOpenUrlPolicy.isAllowed("https://example.com/path"))
    assertTrue(WidgetOpenUrlPolicy.isAllowed("http://example.com"))
    assertTrue(WidgetOpenUrlPolicy.isAllowed("HTTPS://EXAMPLE.COM"))
    assertFalse(WidgetOpenUrlPolicy.isAllowed("intent://scan/#Intent;scheme=zxing;end"))
    assertFalse(WidgetOpenUrlPolicy.isAllowed("file:///etc/passwd"))
    assertFalse(WidgetOpenUrlPolicy.isAllowed("javascript:alert(1)"))
    assertFalse(WidgetOpenUrlPolicy.isAllowed("content://settings/system"))
    assertFalse(WidgetOpenUrlPolicy.isAllowed("/relative/path"))
    assertFalse(WidgetOpenUrlPolicy.isAllowed(""))
  }

  @Test
  fun sanitizeFallsBackForUnsupportedSchemes() {
    assertEquals("https://example.com/ok", WidgetOpenUrlPolicy.sanitize("https://example.com/ok"))
    assertEquals(WidgetOpenUrlPolicy.FALLBACK_URL, WidgetOpenUrlPolicy.sanitize("javascript:alert(1)"))
    assertEquals(WidgetOpenUrlPolicy.FALLBACK_URL, WidgetOpenUrlPolicy.sanitize("file:///tmp/x"))
    assertEquals(WidgetOpenUrlPolicy.FALLBACK_URL, WidgetOpenUrlPolicy.sanitize("intent://evil"))
  }

  @Test
  fun codecParseSanitizesOpenUrlSchemes() {
    val https =
      WidgetBlueprintCodec.actionFromJson("""{"type":"openurl","url":"https://status.example.com"}""")
    assertEquals(WidgetAction.OpenUrl("https://status.example.com"), https)

    val refused =
      WidgetBlueprintCodec.actionFromJson("""{"type":"openurl","url":"javascript:alert(1)"}""")
    assertEquals(WidgetAction.OpenUrl(WidgetOpenUrlPolicy.FALLBACK_URL), refused)
  }
}
