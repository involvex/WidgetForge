package com.example.glance

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import com.example.data.PinnedWidgetRuntime
import com.example.data.ProviderPreferences
import com.example.data.WidgetRepository
import com.example.model.WidgetBlueprint
import com.example.model.WidgetSizePreset
import com.example.model.WidgetStateValue

sealed interface PinWidgetOutcome {
  data object PromptLaunched : PinWidgetOutcome

  data class UnsupportedLauncher(val reason: String) : PinWidgetOutcome
}

object WidgetPinHelper {

  fun runtimeStateForPin(
    previewState: Map<String, WidgetStateValue>,
    initialState: Map<String, WidgetStateValue>,
  ): Map<String, WidgetStateValue> = previewState.ifEmpty { initialState }

  fun resolvePinBlueprintId(
    extraBlueprintId: String?,
    pendingBlueprintId: String?,
  ): String? = extraBlueprintId ?: pendingBlueprintId

  suspend fun pinWidgetToHomeScreen(
    context: Context,
    blueprint: WidgetBlueprint,
    currentState: Map<String, WidgetStateValue>,
    currentApiData: Map<String, String>,
  ): PinWidgetOutcome {
    val repo = WidgetRepository.getInstance(context)
    val blueprintToPin = blueprint.copy(initialState = currentState)
    repo.saveBlueprint(blueprintToPin)
    val prefs = ProviderPreferences(context)

    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
      prefs.setPendingPinBlueprintId(null)
      return PinWidgetOutcome.UnsupportedLauncher(
        "Direct pinning requires Android 8.0+. Add WidgetForge from your home screen widget drawer."
      )
    }

    val appWidgetManager = AppWidgetManager.getInstance(context)
    if (!appWidgetManager.isRequestPinAppWidgetSupported) {
      prefs.setPendingPinBlueprintId(null)
      return PinWidgetOutcome.UnsupportedLauncher(
        "Your current launcher doesn't support in-app pinning. Long-press your home screen → Widgets → WidgetForge."
      )
    }

    val receiverClass: Class<out BaseForgeWidgetReceiver> =
      when (blueprint.sizePreset) {
        WidgetSizePreset.COMPACT_2X2 -> CompactWidgetReceiver::class.java
        WidgetSizePreset.WIDE_4X2 -> WideWidgetReceiver::class.java
        WidgetSizePreset.LARGE_4X4 -> LargeWidgetReceiver::class.java
      }

    val callbackIntent =
      Intent(context, WidgetPinnedReceiver::class.java).apply {
        putExtra(WidgetPinnedReceiver.EXTRA_BLUEPRINT_ID, blueprintToPin.id)
        putExtra(WidgetPinnedReceiver.EXTRA_SLOT_CLASS, receiverClass.name)
      }

    val flags =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
      } else {
        PendingIntent.FLAG_UPDATE_CURRENT
      }

    val successCallback =
      PendingIntent.getBroadcast(
        context,
        blueprintToPin.id.hashCode(),
        callbackIntent,
        flags,
      )

    val resolvedApiData =
      if (currentApiData.isEmpty() && blueprintToPin.dataSource != null) {
        repo.fetchPreviewApiData(blueprintToPin).getOrDefault(emptyMap())
      } else {
        currentApiData
      }

    val previewRuntime =
      PinnedWidgetRuntime(
        appWidgetId = 0,
        blueprint = blueprintToPin,
        state = currentState,
        apiData = resolvedApiData,
        lastApiFetchAt = if (resolvedApiData.isNotEmpty()) System.currentTimeMillis() else null,
      )

    val sent =
      GlanceAppWidgetManager(context).requestPinGlanceAppWidget(
        receiver = receiverClass,
        preview =
          ForgeGlanceWidget(
            slotClass = receiverClass.name,
            previewRuntime = previewRuntime,
          ),
        previewState =
          DpSize(blueprint.sizePreset.widthDp.dp, blueprint.sizePreset.heightDp.dp),
        successCallback = successCallback,
      )

    return if (sent) {
      prefs.setPendingPinBlueprintId(blueprintToPin.id)
      PinWidgetOutcome.PromptLaunched
    } else {
      prefs.setPendingPinBlueprintId(null)
      PinWidgetOutcome.UnsupportedLauncher(
        "Pin request was declined by the launcher. Add WidgetForge via your home screen widget picker."
      )
    }
  }
}
