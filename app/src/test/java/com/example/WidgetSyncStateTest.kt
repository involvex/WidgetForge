package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.WidgetRepository
import com.example.data.local.WidgetDatabase
import com.example.data.remote.WidgetApiFetcher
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WidgetSyncStateTest {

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
  fun failedRefreshPersistsErrorAndLaterSuccessClearsIt() = runBlocking {
    val blueprint = apiBlueprint(server.url("/data").toString())
    repository.bindPinnedInstance(
      appWidgetId = 21,
      blueprint = blueprint,
      slotClass = "com.example.glance.WideWidgetReceiver",
    )

    server.enqueue(MockResponse().setResponseCode(503).setBody("busy"))
    val failed = repository.refreshPinnedWidgetApi(21)
    val stale = repository.getPinnedRuntime(21)

    assertEquals(false, failed)
    assertNotNull(stale)
    assertEquals("HTTP 503", stale!!.lastSyncError)
    assertNotNull(stale.lastAttemptAt)
    assertNull(stale.lastApiFetchAt)

    server.enqueue(MockResponse().setBody("""{"temp":"18"}"""))
    val recovered = repository.refreshPinnedWidgetApi(21)
    val fresh = repository.getPinnedRuntime(21)

    assertTrue(recovered)
    assertNotNull(fresh)
    assertNull(fresh!!.lastSyncError)
    assertNotNull(fresh.lastApiFetchAt)
    assertEquals("18", fresh.apiData["temp"])
  }

  private fun apiBlueprint(url: String): WidgetBlueprint =
    WidgetBlueprint(
      id = "bp-sync",
      title = "Sync Widget",
      description = "sync state",
      prompt = "test",
      sizePreset = WidgetSizePreset.WIDE_4X2,
      category = WidgetCategory.GENERAL,
      theme = WidgetTheme(),
      initialState = emptyMap(),
      dataSource =
        WidgetDataSource(
          url = url,
          jsonBindings = mapOf("temp" to "temp"),
        ),
      root = WidgetNode.ColumnNode(),
    )
}
