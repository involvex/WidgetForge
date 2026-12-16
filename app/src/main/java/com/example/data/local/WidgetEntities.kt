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
)
