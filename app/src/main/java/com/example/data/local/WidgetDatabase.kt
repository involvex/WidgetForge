package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities =
    [
      WidgetBlueprintEntity::class,
      PinnedWidgetInstanceEntity::class,
      WidgetTelemetryEntity::class,
    ],
  version = 3,
  exportSchema = true,
)
abstract class WidgetDatabase : RoomDatabase() {
  abstract fun widgetDao(): WidgetDao

  companion object {
    @Volatile private var INSTANCE: WidgetDatabase? = null

    val MIGRATION_1_2 =
      object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `widget_telemetry_events` (
              `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
              `eventType` TEXT NOT NULL,
              `widgetId` TEXT,
              `widgetTitle` TEXT NOT NULL,
              `providerOrEndpoint` TEXT NOT NULL,
              `latencyMs` INTEGER NOT NULL,
              `promptTokens` INTEGER NOT NULL,
              `outputTokens` INTEGER NOT NULL,
              `totalTokens` INTEGER NOT NULL,
              `success` INTEGER NOT NULL,
              `errorMessage` TEXT,
              `timestamp` INTEGER NOT NULL
            )
            """.trimIndent()
          )
        }
      }

    val MIGRATION_2_3 =
      object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL("ALTER TABLE `pinned_widget_instances` ADD COLUMN `lastAttemptAt` INTEGER")
          db.execSQL("ALTER TABLE `pinned_widget_instances` ADD COLUMN `lastSyncError` TEXT")
        }
      }

    val ALL_MIGRATIONS = arrayOf(MIGRATION_1_2, MIGRATION_2_3)

    fun getInstance(context: Context): WidgetDatabase {
      return INSTANCE
        ?: synchronized(this) {
          INSTANCE
            ?: Room.databaseBuilder(
                context.applicationContext,
                WidgetDatabase::class.java,
                "widget_forge.db",
              )
              .addMigrations(*ALL_MIGRATIONS)
              .build()
              .also { INSTANCE = it }
        }
    }
  }
}
