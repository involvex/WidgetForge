package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface WidgetDao {
  @Query("SELECT * FROM widget_blueprints ORDER BY updatedAt DESC")
  fun observeAllBlueprints(): Flow<List<WidgetBlueprintEntity>>

  @Query("SELECT * FROM widget_blueprints ORDER BY updatedAt DESC")
  suspend fun getAllBlueprints(): List<WidgetBlueprintEntity>

  @Query("SELECT * FROM widget_blueprints WHERE id = :id LIMIT 1")
  suspend fun getBlueprintById(id: String): WidgetBlueprintEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertBlueprint(entity: WidgetBlueprintEntity)

  @Query("DELETE FROM widget_blueprints WHERE id = :id")
  suspend fun deleteBlueprintById(id: String)

  @Query("SELECT * FROM pinned_widget_instances")
  fun observeAllPinnedInstances(): Flow<List<PinnedWidgetInstanceEntity>>

  @Query("SELECT * FROM pinned_widget_instances WHERE appWidgetId = :appWidgetId LIMIT 1")
  suspend fun getPinnedInstance(appWidgetId: Int): PinnedWidgetInstanceEntity?

  @Query("SELECT * FROM pinned_widget_instances WHERE blueprintId = :blueprintId")
  suspend fun getPinnedInstancesForBlueprint(blueprintId: String): List<PinnedWidgetInstanceEntity>

  @Query("SELECT * FROM pinned_widget_instances")
  suspend fun getAllPinnedInstances(): List<PinnedWidgetInstanceEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertPinnedInstance(entity: PinnedWidgetInstanceEntity)

  @Query("DELETE FROM pinned_widget_instances WHERE appWidgetId = :appWidgetId")
  suspend fun deletePinnedInstance(appWidgetId: Int)

  @Query("SELECT * FROM widget_telemetry_events ORDER BY timestamp DESC LIMIT 200")
  fun observeRecentTelemetry(): Flow<List<WidgetTelemetryEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertTelemetry(entity: WidgetTelemetryEntity)

  @Query(
    "DELETE FROM widget_telemetry_events WHERE id NOT IN (SELECT id FROM widget_telemetry_events ORDER BY timestamp DESC LIMIT 200)"
  )
  suspend fun trimOldTelemetry()

  @Query("DELETE FROM widget_telemetry_events")
  suspend fun clearAllTelemetry()
}
