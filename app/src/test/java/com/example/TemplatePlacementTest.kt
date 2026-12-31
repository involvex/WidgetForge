package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.ProviderPreferences
import com.example.glance.CompactWidgetReceiver
import com.example.glance.LargeWidgetReceiver
import com.example.glance.PinWidgetOutcome
import com.example.glance.WideWidgetReceiver
import com.example.glance.WidgetPinHelper
import com.example.glance.isBlueprintCompatibleWithSlot
import com.example.glance.pickerSizeLabel
import com.example.glance.resolvePickerSlotClass
import com.example.glance.slotClassForProvider
import com.example.glance.slotClassForSize
import com.example.model.WidgetBlueprint
import com.example.model.WidgetCategory
import com.example.model.WidgetNode
import com.example.model.WidgetSizePreset
import com.example.model.WidgetStateValue
import com.example.model.WidgetTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TemplatePlacementTest {

  @Test
  fun pinRuntimeStatePrefersStudioPreviewOverBlueprintDefaults() {
    val initial = mapOf("n1" to WidgetStateValue.BoolVal(false))
    val preview = mapOf("n1" to WidgetStateValue.BoolVal(true))

    assertEquals(preview, WidgetPinHelper.runtimeStateForPin(preview, initial))
    assertEquals(initial, WidgetPinHelper.runtimeStateForPin(emptyMap(), initial))
  }

  @Test
  fun pinBlueprintIdPrefersCallbackExtraThenPending() {
    assertEquals("from-extra", WidgetPinHelper.resolvePinBlueprintId("from-extra", "from-pending"))
    assertEquals("from-pending", WidgetPinHelper.resolvePinBlueprintId(null, "from-pending"))
    assertNull(WidgetPinHelper.resolvePinBlueprintId(null, null))
  }

  @Test
  fun pickerSlotClassMatchesWidgetSizePreset() {
    assertEquals(
      CompactWidgetReceiver::class.java.name,
      slotClassForSize(WidgetSizePreset.COMPACT_2X2),
    )
    assertEquals(
      WideWidgetReceiver::class.java.name,
      slotClassForSize(WidgetSizePreset.WIDE_4X2),
    )
    assertEquals(
      LargeWidgetReceiver::class.java.name,
      slotClassForSize(WidgetSizePreset.LARGE_4X4),
    )
  }

  @Test
  fun pickerSlotClassPrefersProviderOverBlueprintSize() {
    assertEquals(
      CompactWidgetReceiver::class.java.name,
      slotClassForProvider(CompactWidgetReceiver::class.java.name),
    )
    assertEquals(
      CompactWidgetReceiver::class.java.name,
      resolvePickerSlotClass(
        CompactWidgetReceiver::class.java.name,
        WidgetSizePreset.LARGE_4X4,
      ),
    )
    assertEquals(
      LargeWidgetReceiver::class.java.name,
      resolvePickerSlotClass(null, WidgetSizePreset.LARGE_4X4),
    )
    assertTrue(
      isBlueprintCompatibleWithSlot(
        WidgetSizePreset.COMPACT_2X2,
        CompactWidgetReceiver::class.java.name,
      )
    )
    assertEquals(
      "4×4 · other slot",
      pickerSizeLabel(WidgetSizePreset.LARGE_4X4, CompactWidgetReceiver::class.java.name),
    )
  }

  @Test
  fun consumingPendingPinIdClearsLeftoverPreference() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = ProviderPreferences(context)

    prefs.setPendingPinBlueprintId("pending-template")
    assertEquals("pending-template", prefs.settingsFlow.first().pendingPinBlueprintId)

    val consumed = prefs.consumePendingPinBlueprintId()
    assertEquals("pending-template", consumed)
    assertNull(prefs.settingsFlow.first().pendingPinBlueprintId)
  }

  @Test
  fun failedPinLeavesNoPendingBlueprintId() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = ProviderPreferences(context)
    prefs.setPendingPinBlueprintId("stale-pending")

    val blueprint =
      WidgetBlueprint(
        id = "pin-fail-blueprint",
        title = "Pin Fail",
        description = "pending id cleanup",
        prompt = "test",
        sizePreset = WidgetSizePreset.WIDE_4X2,
        category = WidgetCategory.GENERAL,
        theme = WidgetTheme(),
        initialState = emptyMap(),
        root = WidgetNode.ColumnNode(),
      )

    val outcome =
      WidgetPinHelper.pinWidgetToHomeScreen(
        context = context,
        blueprint = blueprint,
        currentState = emptyMap(),
        currentApiData = emptyMap(),
      )

    val pending = prefs.settingsFlow.first().pendingPinBlueprintId
    when (outcome) {
      PinWidgetOutcome.PromptLaunched -> assertEquals(blueprint.id, pending)
      is PinWidgetOutcome.UnsupportedLauncher -> {
        assertNull(pending)
        assertTrue(outcome.reason.isNotBlank())
      }
    }
  }
}
