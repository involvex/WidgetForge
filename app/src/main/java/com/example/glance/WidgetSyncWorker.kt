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
import com.example.data.PinnedApiRefreshResult
import com.example.data.WidgetRepository
import com.example.data.local.PinnedWidgetInstanceEntity
import com.example.model.PollingIntervalHelper
import com.example.model.WidgetBlueprint
import com.example.model.WidgetEngine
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
      repo.getPinnedRuntime(targetWidgetId) ?: return Result.success()
      val slotClass =
        inputData.getString(KEY_SLOT_CLASS) ?: WideWidgetReceiver::class.java.name
      if (inputData.getBoolean(KEY_UPDATE_ONLY, false)) {
        runCatching {
          val glanceId = manager.getGlanceIdBy(targetWidgetId)
          ForgeGlanceWidget(slotClass = slotClass).update(applicationContext, glanceId)
        }
        return Result.success()
      }
      val refresh = repo.refreshPinnedWidgetApiDetailed(targetWidgetId)
      runCatching {
        val glanceId = manager.getGlanceIdBy(targetWidgetId)
        ForgeGlanceWidget(slotClass = slotClass).update(applicationContext, glanceId)
      }
      return workerResultForRefresh(refresh)
    }

    repo.refreshAllPinnedApis()
    for (instance in repo.getAllPinnedInstances()) {
      runCatching {
        val glanceId = manager.getGlanceIdBy(instance.appWidgetId)
        ForgeGlanceWidget(slotClass = instance.slotClass).update(applicationContext, glanceId)
      }
    }
    return Result.success()
  }

  companion object {
    private const val KEY_APP_WIDGET_ID = "app_widget_id"
    private const val KEY_SLOT_CLASS = "slot_class"
    private const val KEY_UPDATE_ONLY = "update_only"
    const val TIME_REFRESH_MINUTES = 15L

    fun workNameForWidget(appWidgetId: Int): String = "widgetforge_sync_$appWidgetId"

    fun timeWorkNameForWidget(appWidgetId: Int): String = "widgetforge_time_$appWidgetId"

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

    fun workerResultForRefresh(refresh: PinnedApiRefreshResult): Result =
      if (refresh.transientFailure) Result.retry() else Result.success()

    fun scheduleTimeRefreshForWidget(
      context: Context,
      appWidgetId: Int,
      slotClass: String = WideWidgetReceiver::class.java.name,
      usesTimePlaceholders: Boolean,
    ) {
      val workManager = WorkManager.getInstance(context)
      val uniqueName = timeWorkNameForWidget(appWidgetId)
      if (!usesTimePlaceholders) {
        workManager.cancelUniqueWork(uniqueName)
        return
      }
      val request =
        PeriodicWorkRequestBuilder<WidgetSyncWorker>(TIME_REFRESH_MINUTES, TimeUnit.MINUTES)
          .setInputData(
            workDataOf(
              KEY_APP_WIDGET_ID to appWidgetId,
              KEY_SLOT_CLASS to slotClass,
              KEY_UPDATE_ONLY to true,
            )
          )
          .build()
      workManager.enqueueUniquePeriodicWork(
        uniqueName,
        ExistingPeriodicWorkPolicy.UPDATE,
        request,
      )
    }

    fun schedulePinnedWidgetWork(
      context: Context,
      appWidgetId: Int,
      blueprint: WidgetBlueprint,
      slotClass: String,
    ) {
      val interval = blueprint.dataSource?.refreshIntervalMinutes ?: 0
      schedulePeriodicForWidget(
        context = context,
        appWidgetId = appWidgetId,
        intervalMinutes = interval,
        slotClass = slotClass,
      )
      scheduleTimeRefreshForWidget(
        context = context,
        appWidgetId = appWidgetId,
        slotClass = slotClass,
        usesTimePlaceholders = WidgetEngine.usesTimePlaceholders(blueprint),
      )
    }

    fun cancelForWidget(context: Context, appWidgetId: Int) {
      val workManager = WorkManager.getInstance(context)
      workManager.cancelUniqueWork(workNameForWidget(appWidgetId))
      workManager.cancelUniqueWork(timeWorkNameForWidget(appWidgetId))
    }

    fun rescheduleForBlueprint(
      context: Context,
      pinnedInstances: List<PinnedWidgetInstanceEntity>,
      intervalMinutes: Int,
      usesTimePlaceholders: Boolean = false,
    ) {
      pinnedInstances.forEach { instance ->
        schedulePeriodicForWidget(
          context = context,
          appWidgetId = instance.appWidgetId,
          intervalMinutes = intervalMinutes,
          slotClass = instance.slotClass,
        )
        scheduleTimeRefreshForWidget(
          context = context,
          appWidgetId = instance.appWidgetId,
          slotClass = instance.slotClass,
          usesTimePlaceholders = usesTimePlaceholders,
        )
      }
    }
  }
}
