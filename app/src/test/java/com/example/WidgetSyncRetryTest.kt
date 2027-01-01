package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import com.example.data.PinnedApiRefreshResult
import com.example.data.WidgetRepository
import com.example.data.local.WidgetDatabase
import com.example.data.remote.WidgetApiFetcher
import com.example.glance.WidgetSyncWorker
import com.example.model.WidgetBlueprint
import com.example.model.WidgetCategory
import com.example.model.WidgetDataSource
import com.example.model.WidgetNode
import com.example.model.WidgetSizePreset
import com.example.model.WidgetTheme
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WidgetSyncRetryTest {

  private lateinit var server: MockWebServer
  private lateinit var database: WidgetDatabase
  private lateinit var repository: WidgetRepository

  @Before
  fun setUp() {
    server = MockWebServer()
    server.start()
    val context = ApplicationProvider.getApplicationContext<Context>()
    database =
      Room.inMemoryDatabaseBuilder(context, WidgetDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    repository = WidgetRepository(database.widgetDao(), WidgetApiFetcher())
  }

  @After
  fun tearDown() {
    database.close()
    server.shutdown()
  }

  @Test
  fun http503AsksWorkManagerToRetry() = runBlocking {
    bindApiWidget()
    server.enqueue(MockResponse().setResponseCode(503).setBody("busy"))

    val refresh = repository.refreshPinnedWidgetApiDetailed(31)
    assertFalse(refresh.updated)
    assertTrue(refresh.transientFailure)
    assertEquals(ListenableWorker.Result.retry(), WidgetSyncWorker.workerResultForRefresh(refresh))
  }

  @Test
  fun http404DoesNotRetry() = runBlocking {
    bindApiWidget()
    server.enqueue(MockResponse().setResponseCode(404).setBody("missing"))

    val refresh = repository.refreshPinnedWidgetApiDetailed(31)
    assertFalse(refresh.updated)
    assertFalse(refresh.transientFailure)
    assertEquals(ListenableWorker.Result.success(), WidgetSyncWorker.workerResultForRefresh(refresh))
  }

  @Test
  fun missingInstanceDoesNotRetry() {
    assertEquals(
      ListenableWorker.Result.success(),
      WidgetSyncWorker.workerResultForRefresh(
        PinnedApiRefreshResult(updated = false, transientFailure = false)
      ),
    )
  }

  private suspend fun bindApiWidget() {
    repository.bindPinnedInstance(
      appWidgetId = 31,
      blueprint =
        WidgetBlueprint(
          id = "bp-retry",
          title = "Retry Widget",
          description = "retry",
          prompt = "test",
          sizePreset = WidgetSizePreset.WIDE_4X2,
          category = WidgetCategory.GENERAL,
          theme = WidgetTheme(),
          initialState = emptyMap(),
          dataSource = WidgetDataSource(url = server.url("/data").toString()),
          root = WidgetNode.ColumnNode(),
        ),
      slotClass = "com.example.glance.WideWidgetReceiver",
    )
  }
}
