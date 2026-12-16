package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
  entities = [WidgetBlueprintEntity::class, PinnedWidgetInstanceEntity::class],
  version = 1,
  exportSchema = false,
)
abstract class WidgetDatabase : RoomDatabase() {
  abstract fun widgetDao(): WidgetDao

  companion object {
    @Volatile private var INSTANCE: WidgetDatabase? = null

    fun getInstance(context: Context): WidgetDatabase {
      return INSTANCE
        ?: synchronized(this) {
          INSTANCE
            ?: Room.databaseBuilder(
                context.applicationContext,
                WidgetDatabase::class.java,
                "widget_forge.db",
              )
              .build()
              .also { INSTANCE = it }
        }
    }
  }
}
