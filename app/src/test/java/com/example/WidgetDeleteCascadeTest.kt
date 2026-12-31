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
import com.example.model.WidgetTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WidgetDeleteCascadeTest {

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
  fun deletingBlueprintRemovesPinnedRowsAndLeavesOtherWidgetsIntact() = runBlocking {
    val doomed = sampleBlueprint("bp-doomed", "Doomed Widget")
    val kept = sampleBlueprint("bp-kept", "Kept Widget")
    repository.bindPinnedInstance(
      appWidgetId = 11,
      blueprint = doomed,
      slotClass = "com.example.glance.WideWidgetReceiver",
    )
    repository.bindPinnedInstance(
      appWidgetId = 12,
      blueprint = kept,
      slotClass = "com.example.glance.CompactWidgetReceiver",
    )

    val removed = repository.deleteBlueprintAndPinnedInstances(doomed.id)

    assertEquals(listOf(11), removed.map { it.appWidgetId })
    assertNull(repository.getBlueprint(doomed.id))
    assertNull(repository.getPinnedRuntime(11))
    assertEquals(emptyList<Int>(), repository.getPinnedInstancesForBlueprint(doomed.id).map { it.appWidgetId })
    assertNotNull(repository.getBlueprint(kept.id))
    assertNotNull(repository.getPinnedRuntime(12))
  }

  private fun sampleBlueprint(id: String, title: String): WidgetBlueprint =
    WidgetBlueprint(
      id = id,
      title = title,
      description = "cascade test",
      prompt = "test",
      sizePreset = WidgetSizePreset.WIDE_4X2,
      category = WidgetCategory.GENERAL,
      theme = WidgetTheme(),
      initialState = emptyMap(),
      root = WidgetNode.ColumnNode(),
    )
}
