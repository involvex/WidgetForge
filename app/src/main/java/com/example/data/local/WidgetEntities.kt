package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "widget_blueprints")
data class WidgetBlueprintEntity(
  @PrimaryKey val id: String,
  val title: String,
  val description: String,
  val prompt: String,
  val sizePreset: String,
  val blueprintJson: String,
  val createdAt: Long,
  val updatedAt: Long,
)

@Entity(tableName = "pinned_widget_instances")
data class PinnedWidgetInstanceEntity(
  @PrimaryKey val appWidgetId: Int,
  val blueprintId: String,
  val slotClass: String,
  val runtimeStateJson: String,
  val cachedApiDataJson: String,
  val lastApiFetchAt: Long?,
  val lastAttemptAt: Long? = null,
  val lastSyncError: String? = null,
)

@Entity(tableName = "widget_telemetry_events")
data class WidgetTelemetryEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val eventType: String,
  val widgetId: String?,
  val widgetTitle: String,
  val providerOrEndpoint: String,
  val latencyMs: Long,
  val promptTokens: Int,
  val outputTokens: Int,
  val totalTokens: Int,
  val success: Boolean,
  val errorMessage: String?,
  val timestamp: Long,
)
