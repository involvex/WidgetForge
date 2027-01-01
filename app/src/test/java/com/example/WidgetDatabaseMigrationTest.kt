package com.example

import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import com.example.data.local.WidgetDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WidgetDatabaseMigrationTest {

  @get:Rule
  val helper: MigrationTestHelper =
    MigrationTestHelper(
      InstrumentationRegistry.getInstrumentation(),
      WidgetDatabase::class.java,
    )

  @Test
  fun migrate1To2CreatesTelemetryTableAndKeepsExistingRows() {
    helper.createDatabase(TEST_DB, 1).use { db ->
      db.execSQL(
        """
        INSERT INTO widget_blueprints
          (id, title, description, prompt, sizePreset, blueprintJson, createdAt, updatedAt)
        VALUES
          ('bp-1', 'Clock', 'desc', 'prompt', 'WIDE_4X2', '{}', 1, 2)
        """.trimIndent()
      )
      db.execSQL(
        """
        INSERT INTO pinned_widget_instances
          (appWidgetId, blueprintId, slotClass, runtimeStateJson, cachedApiDataJson, lastApiFetchAt)
        VALUES
          (7, 'bp-1', 'com.example.glance.WideWidgetReceiver', '{}', '{}', 42)
        """.trimIndent()
      )
    }

    helper.runMigrationsAndValidate(TEST_DB, 2, true, *WidgetDatabase.ALL_MIGRATIONS).use { db ->
      db.query("SELECT title FROM widget_blueprints WHERE id = 'bp-1'").use { cursor ->
        assertTrue(cursor.moveToFirst())
        assertEquals("Clock", cursor.getString(0))
      }
      db.query("SELECT lastApiFetchAt FROM pinned_widget_instances WHERE appWidgetId = 7").use { cursor ->
        assertTrue(cursor.moveToFirst())
        assertEquals(42L, cursor.getLong(0))
      }
      db.query(
        "SELECT name FROM sqlite_master WHERE type = 'table' AND name = 'widget_telemetry_events'"
      ).use { cursor ->
        assertTrue(cursor.moveToFirst())
      }
    }
  }

  @Test
  fun migrate2To3AddsNullableSyncColumnsAndKeepsRows() {
    helper.createDatabase(TEST_DB_V3, 2).use { db ->
      db.execSQL(
        """
        INSERT INTO widget_blueprints
          (id, title, description, prompt, sizePreset, blueprintJson, createdAt, updatedAt)
        VALUES
          ('bp-2', 'Weather', 'desc', 'prompt', 'WIDE_4X2', '{}', 1, 2)
        """.trimIndent()
      )
      db.execSQL(
        """
        INSERT INTO pinned_widget_instances
          (appWidgetId, blueprintId, slotClass, runtimeStateJson, cachedApiDataJson, lastApiFetchAt)
        VALUES
          (9, 'bp-2', 'com.example.glance.WideWidgetReceiver', '{}', '{}', 99)
        """.trimIndent()
      )
    }

    helper.runMigrationsAndValidate(TEST_DB_V3, 3, true, WidgetDatabase.MIGRATION_2_3).use { db ->
      db.query(
        "SELECT lastApiFetchAt, lastAttemptAt, lastSyncError FROM pinned_widget_instances WHERE appWidgetId = 9"
      ).use { cursor ->
        assertTrue(cursor.moveToFirst())
        assertEquals(99L, cursor.getLong(0))
        assertTrue(cursor.isNull(1))
        assertTrue(cursor.isNull(2))
      }
    }
  }

  companion object {
    private const val TEST_DB = "widget-migration-test"
    private const val TEST_DB_V3 = "widget-migration-test-v3"
  }
}
