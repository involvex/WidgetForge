package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.WidgetRepository
import com.example.data.local.WidgetDatabase
import com.example.model.WidgetBlueprint
import com.example.model.WidgetCategory
import com.example.model.WidgetNode
import com.example.model.WidgetSizePreset
import com.example.model.WidgetStateValue
import com.example.model.WidgetTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WidgetPickerReconfigureTest {

  private lateinit var database: WidgetDatabase
  private lateinit var repository: WidgetRepository

  @Before
  fun setUp() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    database =
      Room.inMemoryDatabaseBuilder(context, WidgetDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    repository = WidgetRepository(database.widgetDao())
  }

  @After
  fun tearDown() {
    database.close()
  }

  @Test
  fun reconfigureSameBlueprintPreservesRuntimeState() = runBlocking {
    val blueprint = sampleBlueprint("bp-keep", "Keep")
    repository.bindPinnedInstance(
      appWidgetId = 51,
      blueprint = blueprint,
      slotClass = "com.example.glance.WideWidgetReceiver",
      initialRuntimeState = mapOf("count" to WidgetStateValue.NumVal(4.0)),
      initialApiData = mapOf("temp" to "21"),
    )

    repository.reconfigurePinnedInstance(
      appWidgetId = 51,
      blueprint = blueprint.copy(title = "Keep renamed"),
      slotClass = "com.example.glance.CompactWidgetReceiver",
      initialApiData = emptyMap(),
    )

    val runtime = repository.getPinnedRuntime(51)!!
    assertEquals(WidgetStateValue.NumVal(4.0), runtime.state["count"])
    assertEquals("21", runtime.apiData["temp"])
    assertEquals("Keep renamed", runtime.blueprint.title)
  }

  @Test
  fun reconfigureDifferentBlueprintResetsRuntimeState() = runBlocking {
    repository.bindPinnedInstance(
      appWidgetId = 52,
      blueprint = sampleBlueprint("bp-old", "Old"),
      slotClass = "com.example.glance.WideWidgetReceiver",
      initialRuntimeState = mapOf("count" to WidgetStateValue.NumVal(9.0)),
    )

    repository.reconfigurePinnedInstance(
      appWidgetId = 52,
      blueprint =
        sampleBlueprint("bp-new", "New").copy(
          initialState = mapOf("count" to WidgetStateValue.NumVal(1.0))
        ),
      slotClass = "com.example.glance.WideWidgetReceiver",
    )

    val runtime = repository.getPinnedRuntime(52)!!
    assertEquals("bp-new", runtime.blueprint.id)
    assertEquals(WidgetStateValue.NumVal(1.0), runtime.state["count"])
  }

  private fun sampleBlueprint(id: String, title: String): WidgetBlueprint =
    WidgetBlueprint(
      id = id,
      title = title,
      description = "picker",
      prompt = "test",
      sizePreset = WidgetSizePreset.WIDE_4X2,
      category = WidgetCategory.GENERAL,
      theme = WidgetTheme(),
      initialState = mapOf("count" to WidgetStateValue.NumVal(0.0)),
      root = WidgetNode.ColumnNode(),
    )
}
