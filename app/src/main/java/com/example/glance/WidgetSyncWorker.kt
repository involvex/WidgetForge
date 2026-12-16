package com.example.glance

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.WidgetRepository
import java.util.concurrent.TimeUnit

class WidgetSyncWorker(
  appContext: Context,
  params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

  override suspend fun doWork(): Result {
    val repo = WidgetRepository.getInstance(applicationContext)
    val updated = repo.refreshAllPinnedApis()
    val manager = GlanceAppWidgetManager(applicationContext)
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

    fun schedulePeriodic(context: Context, intervalMinutes: Long = 30L) {
      val clampedMinutes = intervalMinutes.coerceAtLeast(15L)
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
  }
}
