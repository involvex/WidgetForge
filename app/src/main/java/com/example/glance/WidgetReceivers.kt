package com.example.glance

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import com.example.data.ProviderPreferences
import com.example.data.WidgetRepository
import com.example.model.WidgetSizePreset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private const val TAG = "BaseForgeWidgetReceiver"

abstract class BaseForgeWidgetReceiver : GlanceAppWidgetReceiver() {

  override fun onAppWidgetOptionsChanged(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetId: Int,
    newOptions: Bundle,
  ) {
    super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
    val minW = newOptions.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
    val minH = newOptions.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
    Log.d(TAG, "Widget $appWidgetId resized to ${minW}dp x ${minH}dp")
  }

  override fun onDeleted(context: Context, appWidgetIds: IntArray) {
    super.onDeleted(context, appWidgetIds)
    appWidgetIds.forEach { WidgetSyncWorker.cancelForWidget(context, it) }
    val pendingResult = goAsync()
    val appContext = context.applicationContext
    CoroutineScope(Dispatchers.IO).launch {
      try {
        WidgetRepository.getInstance(appContext).removePinnedInstances(appWidgetIds)
      } finally {
        pendingResult.finish()
      }
    }
  }
}

class CompactWidgetReceiver : BaseForgeWidgetReceiver() {
  override val glanceAppWidget: GlanceAppWidget =
    ForgeGlanceWidget(slotClass = CompactWidgetReceiver::class.java.name)
}

class WideWidgetReceiver : BaseForgeWidgetReceiver() {
  override val glanceAppWidget: GlanceAppWidget =
    ForgeGlanceWidget(slotClass = WideWidgetReceiver::class.java.name)
}

class LargeWidgetReceiver : BaseForgeWidgetReceiver() {
  override val glanceAppWidget: GlanceAppWidget =
    ForgeGlanceWidget(slotClass = LargeWidgetReceiver::class.java.name)
}

fun slotClassForSize(size: WidgetSizePreset): String =
  when (size) {
    WidgetSizePreset.COMPACT_2X2 -> CompactWidgetReceiver::class.java.name
    WidgetSizePreset.WIDE_4X2 -> WideWidgetReceiver::class.java.name
    WidgetSizePreset.LARGE_4X4 -> LargeWidgetReceiver::class.java.name
  }

fun slotClassForProvider(providerClassName: String?): String? =
  when (providerClassName) {
    CompactWidgetReceiver::class.java.name -> CompactWidgetReceiver::class.java.name
    WideWidgetReceiver::class.java.name -> WideWidgetReceiver::class.java.name
    LargeWidgetReceiver::class.java.name -> LargeWidgetReceiver::class.java.name
    else -> null
  }

fun resolvePickerSlotClass(
  providerClassName: String?,
  fallbackSize: WidgetSizePreset,
): String = slotClassForProvider(providerClassName) ?: slotClassForSize(fallbackSize)

fun isBlueprintCompatibleWithSlot(
  size: WidgetSizePreset,
  slotClass: String,
): Boolean = slotClassForSize(size) == slotClass

class WidgetPinnedReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    val appWidgetId =
      intent.getIntExtra(
        AppWidgetManager.EXTRA_APPWIDGET_ID,
        AppWidgetManager.INVALID_APPWIDGET_ID,
      )
    if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return

    val extraBlueprintId = intent.getStringExtra(EXTRA_BLUEPRINT_ID)
    val slotClass = intent.getStringExtra(EXTRA_SLOT_CLASS) ?: WideWidgetReceiver::class.java.name
    val pendingResult = goAsync()

    CoroutineScope(Dispatchers.IO).launch {
      try {
        val prefs = ProviderPreferences(context)
        val pendingBlueprintId = prefs.consumePendingPinBlueprintId()
        val blueprintId =
          WidgetPinHelper.resolvePinBlueprintId(extraBlueprintId, pendingBlueprintId)
        if (blueprintId != null) {
          val repo = WidgetRepository.getInstance(context)
          val blueprint = repo.getBlueprint(blueprintId)
          if (blueprint != null) {
            val apiData =
              if (blueprint.dataSource != null) {
                repo.fetchPreviewApiData(blueprint).getOrDefault(emptyMap())
              } else {
                emptyMap()
              }
            repo.bindPinnedInstance(
              appWidgetId = appWidgetId,
              blueprint = blueprint,
              slotClass = slotClass,
              initialRuntimeState = blueprint.initialState,
              initialApiData = apiData,
            )
            val glanceId = GlanceAppWidgetManager(context).getGlanceIdBy(appWidgetId)
            ForgeGlanceWidget(slotClass = slotClass).update(context, glanceId)
            WidgetSyncWorker.schedulePinnedWidgetWork(
              context = context,
              appWidgetId = appWidgetId,
              blueprint = blueprint,
              slotClass = slotClass,
            )
          }
        }
      } finally {
        pendingResult.finish()
      }
    }
  }

  companion object {
    const val EXTRA_BLUEPRINT_ID = "extra_blueprint_id"
    const val EXTRA_SLOT_CLASS = "extra_slot_class"
  }
}
