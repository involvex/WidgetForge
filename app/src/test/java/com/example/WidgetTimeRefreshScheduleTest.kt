package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import com.example.glance.WidgetSyncWorker
import com.example.model.PrebuiltTemplateCatalog
import com.example.model.WidgetBlueprint
import com.example.model.WidgetNode
import com.example.model.WidgetSizePreset
import com.example.model.WidgetTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WidgetTimeRefreshScheduleTest {

  private lateinit var context: Context

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    WorkManagerTestInitHelper.initializeTestWorkManager(context)
  }

  @Test
  fun timeWidgetsScheduleUpdateOnlyWorkAndOthersDoNot() {
    val clock =
      PrebuiltTemplateCatalog.ALL_TEMPLATES
        .first { it.id == "prebuilt_cyber_status" }
        .createBlueprint()
    val staticWidget =
      WidgetBlueprint(
        id = "static",
        title = "Static",
        description = "no clock",
        prompt = "static",
        sizePreset = WidgetSizePreset.WIDE_4X2,
        theme = WidgetTheme(),
        initialState = emptyMap(),
        root = WidgetNode.TextNode(text = "Hello"),
      )

    WidgetSyncWorker.schedulePinnedWidgetWork(
      context = context,
      appWidgetId = 41,
      blueprint = clock,
      slotClass = "com.example.glance.CompactWidgetReceiver",
    )
    WidgetSyncWorker.schedulePinnedWidgetWork(
      context = context,
      appWidgetId = 42,
      blueprint = staticWidget,
      slotClass = "com.example.glance.WideWidgetReceiver",
    )

    val workManager = WorkManager.getInstance(context)
    val clockWork =
      workManager.getWorkInfosForUniqueWork(WidgetSyncWorker.timeWorkNameForWidget(41)).get()
    val staticWork =
      workManager.getWorkInfosForUniqueWork(WidgetSyncWorker.timeWorkNameForWidget(42)).get()

    assertEquals(1, clockWork.size)
    assertTrue(clockWork.first().state == WorkInfo.State.ENQUEUED || clockWork.first().state == WorkInfo.State.RUNNING)
    assertTrue(staticWork.isEmpty() || staticWork.all { it.state == WorkInfo.State.CANCELLED })

    WidgetSyncWorker.cancelForWidget(context, 41)
    val cancelled =
      workManager.getWorkInfosForUniqueWork(WidgetSyncWorker.timeWorkNameForWidget(41)).get()
    assertTrue(cancelled.isEmpty() || cancelled.all { it.state == WorkInfo.State.CANCELLED })
  }
}
