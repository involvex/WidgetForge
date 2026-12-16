package com.example.glance

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.data.WidgetRepository
import com.example.data.local.PinnedWidgetInstanceEntity
import com.example.model.PollingIntervalHelper
import java.util.concurrent.TimeUnit

class WidgetSyncWorker(
  appContext: Context,
  params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

  override suspend fun doWork(): Result {
    val repo = WidgetRepository.getInstance(applicationContext)
    val manager = GlanceAppWidgetManager(applicationContext)
    val targetWidgetId =
      inputData.getInt(KEY_APP_WIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)

    if (targetWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
      val instance = repo.getPinnedRuntime(targetWidgetId) ?: return Result.success()
      val updated = repo.refreshPinnedWidgetApi(targetWidgetId)
      if (updated) {
        runCatching {
          val glanceId = manager.getGlanceIdBy(targetWidgetId)
          val slotClass =
            inputData.getString(KEY_SLOT_CLASS)
              ?: WideWidgetReceiver::class.java.name
          ForgeGlanceWidget(slotClass = slotClass).update(applicationContext, glanceId)
        }
      }
      return if (instance.blueprint.dataSource != null) Result.success() else Result.success()
    }

    val updated = repo.refreshAllPinnedApis()
    for (instance in updated) {
      runCatching {
        val glanceId = manager.getGlanceIdBy(instance.appWidgetId)
        ForgeGlanceWidget(slotClass = instance.slotClass).update(applicationContext, glanceId)
      }
    }
    return Result.success()
  }

  companion object {
    private const val UNIQUE_SYNC_WORK = "widgetforge_periodic_api_sync"
    private const val KEY_APP_WIDGET_ID = "app_widget_id"
    private const val KEY_SLOT_CLASS = "slot_class"

    private fun workNameForWidget(appWidgetId: Int): String = "widgetforge_sync_$appWidgetId"

    fun schedulePeriodic(context: Context, intervalMinutes: Long = 30L) {
      val clampedMinutes =
        intervalMinutes.coerceIn(
          PollingIntervalHelper.MIN_PERIODIC_MINUTES.toLong(),
          PollingIntervalHelper.MAX_PERIODIC_MINUTES.toLong(),
        )
      val constraints =
        Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
      val request =
        PeriodicWorkRequestBuilder<WidgetSyncWorker>(clampedMinutes, TimeUnit.MINUTES)
          .setConstraints(constraints)
          .build()
      WorkManager.getInstance(context)
        .enqueueUniquePeriodicWork(
          UNIQUE_SYNC_WORK,
          ExistingPeriodicWorkPolicy.KEEP,
          request,
        )
    }

    fun schedulePeriodicForWidget(
      context: Context,
      appWidgetId: Int,
      intervalMinutes: Int,
      slotClass: String = WideWidgetReceiver::class.java.name,
    ) {
      val workManager = WorkManager.getInstance(context)
      val uniqueName = workNameForWidget(appWidgetId)
      if (intervalMinutes <= 0) {
        workManager.cancelUniqueWork(uniqueName)
        return
      }
      val clampedMinutes =
        intervalMinutes.toLong().coerceIn(
          PollingIntervalHelper.MIN_PERIODIC_MINUTES.toLong(),
          PollingIntervalHelper.MAX_PERIODIC_MINUTES.toLong(),
        )
      val constraints =
        Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
      val request =
        PeriodicWorkRequestBuilder<WidgetSyncWorker>(clampedMinutes, TimeUnit.MINUTES)
          .setConstraints(constraints)
          .setInputData(
            workDataOf(
              KEY_APP_WIDGET_ID to appWidgetId,
              KEY_SLOT_CLASS to slotClass,
            )
          )
          .build()
      workManager.enqueueUniquePeriodicWork(
        uniqueName,
        ExistingPeriodicWorkPolicy.UPDATE,
        request,
      )
    }

    fun cancelForWidget(context: Context, appWidgetId: Int) {
      WorkManager.getInstance(context).cancelUniqueWork(workNameForWidget(appWidgetId))
    }

    fun rescheduleForBlueprint(
      context: Context,
      pinnedInstances: List<PinnedWidgetInstanceEntity>,
      intervalMinutes: Int,
    ) {
      pinnedInstances.forEach { instance ->
        schedulePeriodicForWidget(
          context = context,
          appWidgetId = instance.appWidgetId,
          intervalMinutes = intervalMinutes,
          slotClass = instance.slotClass,
        )
      }
    }
  }
}
