package com.example.data

import android.content.Context
import com.example.data.local.PinnedWidgetInstanceEntity
import com.example.data.local.WidgetBlueprintEntity
import com.example.data.local.WidgetDao
import com.example.data.local.WidgetDatabase
import com.example.data.local.WidgetTelemetryEntity
import com.example.data.remote.WidgetApiFetcher
import com.example.model.TelemetryEventType
import com.example.model.TelemetryRecord
import com.example.model.WidgetAction
import com.example.model.WidgetBlueprint
import com.example.model.WidgetBlueprintCodec
import com.example.model.WidgetEngine
import com.example.model.WidgetStateValue
import java.net.URI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

data class PinnedWidgetRuntime(
  val appWidgetId: Int,
  val blueprint: WidgetBlueprint,
  val state: Map<String, WidgetStateValue>,
  val apiData: Map<String, String>,
  val lastApiFetchAt: Long?,
  val lastAttemptAt: Long? = null,
  val lastSyncError: String? = null,
)

data class PinnedApiRefreshResult(
  val updated: Boolean,
  val transientFailure: Boolean,
)

class WidgetRepository(
  private val dao: WidgetDao,
  private val apiFetcher: WidgetApiFetcher = WidgetApiFetcher(),
) {

  fun observeSavedBlueprints(): Flow<List<WidgetBlueprint>> =
    dao.observeAllBlueprints().map { entities ->
      entities.mapNotNull { entity ->
        WidgetBlueprintCodec.fromJson(entity.blueprintJson, entity.prompt).getOrNull()
      }
    }

  fun observePinnedCounts(): Flow<Map<String, Int>> =
    dao.observeAllPinnedInstances().map { list ->
      list.groupingBy { it.blueprintId }.eachCount()
    }

  fun observeRecentTelemetry(): Flow<List<TelemetryRecord>> =
    dao.observeRecentTelemetry().map { rows ->
      rows.map { row ->
        TelemetryRecord(
          id = row.id,
          eventType =
            runCatching { TelemetryEventType.valueOf(row.eventType) }
              .getOrDefault(TelemetryEventType.API_PREVIEW),
          widgetId = row.widgetId,
          widgetTitle = row.widgetTitle,
          providerOrEndpoint = row.providerOrEndpoint,
          latencyMs = row.latencyMs,
          promptTokens = row.promptTokens,
          outputTokens = row.outputTokens,
          totalTokens = row.totalTokens,
          success = row.success,
          errorMessage = row.errorMessage,
          timestamp = row.timestamp,
        )
      }
    }

  suspend fun recordTelemetry(record: TelemetryRecord) =
    withContext(Dispatchers.IO) {
      dao.insertTelemetry(
        WidgetTelemetryEntity(
          eventType = record.eventType.name,
          widgetId = record.widgetId,
          widgetTitle = record.widgetTitle,
          providerOrEndpoint = record.providerOrEndpoint,
          latencyMs = record.latencyMs,
          promptTokens = record.promptTokens,
          outputTokens = record.outputTokens,
          totalTokens = record.totalTokens,
          success = record.success,
          errorMessage = record.errorMessage,
          timestamp = record.timestamp,
        )
      )
      dao.trimOldTelemetry()
    }

  suspend fun clearAllTelemetry() =
    withContext(Dispatchers.IO) { dao.clearAllTelemetry() }

  suspend fun getBlueprint(id: String): WidgetBlueprint? =
    withContext(Dispatchers.IO) {
      val entity = dao.getBlueprintById(id) ?: return@withContext null
      WidgetBlueprintCodec.fromJson(entity.blueprintJson, entity.prompt).getOrNull()
    }

  suspend fun getSavedBlueprints(): List<WidgetBlueprint> =
    withContext(Dispatchers.IO) {
      dao.getAllBlueprints().mapNotNull { entity ->
        WidgetBlueprintCodec.fromJson(entity.blueprintJson, entity.prompt).getOrNull()
      }
    }

  suspend fun saveBlueprint(blueprint: WidgetBlueprint) =
    withContext(Dispatchers.IO) {
      val now = System.currentTimeMillis()
      val updated = blueprint.copy(updatedAt = now)
      val json = WidgetBlueprintCodec.toJson(updated, pretty = false)
      dao.upsertBlueprint(
        WidgetBlueprintEntity(
          id = updated.id,
          title = updated.title,
          description = updated.description,
          prompt = updated.prompt,
          sizePreset = updated.sizePreset.name,
          blueprintJson = json,
          createdAt = updated.createdAt,
          updatedAt = updated.updatedAt,
        )
      )
    }

  suspend fun deleteBlueprint(id: String) =
    withContext(Dispatchers.IO) { dao.deleteBlueprintById(id) }

  /**
   * Deletes pinned instance rows for [id], then the blueprint. Returns the pinned
   * rows that were removed so callers can cancel work and refresh Glance views.
   */
  suspend fun deleteBlueprintAndPinnedInstances(id: String): List<PinnedWidgetInstanceEntity> =
    withContext(Dispatchers.IO) {
      val pinned = dao.getPinnedInstancesForBlueprint(id)
      pinned.forEach { dao.deletePinnedInstance(it.appWidgetId) }
      dao.deleteBlueprintById(id)
      pinned
    }

  suspend fun bindPinnedInstance(
    appWidgetId: Int,
    blueprint: WidgetBlueprint,
    slotClass: String,
    initialRuntimeState: Map<String, WidgetStateValue>? = null,
    initialApiData: Map<String, String> = emptyMap(),
  ) =
    withContext(Dispatchers.IO) {
      saveBlueprint(blueprint)
      val stateToPersist = initialRuntimeState ?: blueprint.initialState
      dao.upsertPinnedInstance(
        PinnedWidgetInstanceEntity(
          appWidgetId = appWidgetId,
          blueprintId = blueprint.id,
          slotClass = slotClass,
          runtimeStateJson = WidgetBlueprintCodec.stateMapToJson(stateToPersist),
          cachedApiDataJson = WidgetBlueprintCodec.stringMapToJson(initialApiData),
          lastApiFetchAt = if (initialApiData.isNotEmpty()) System.currentTimeMillis() else null,
        )
      )
    }

  suspend fun reconfigurePinnedInstance(
    appWidgetId: Int,
    blueprint: WidgetBlueprint,
    slotClass: String,
    initialApiData: Map<String, String> = emptyMap(),
  ) =
    withContext(Dispatchers.IO) {
      val existing = dao.getPinnedInstance(appWidgetId)
      if (existing != null && existing.blueprintId == blueprint.id) {
        saveBlueprint(blueprint)
        dao.upsertPinnedInstance(existing.copy(slotClass = slotClass))
      } else {
        bindPinnedInstance(
          appWidgetId = appWidgetId,
          blueprint = blueprint,
          slotClass = slotClass,
          initialRuntimeState = blueprint.initialState,
          initialApiData = initialApiData,
        )
      }
    }

  suspend fun getPinnedRuntime(appWidgetId: Int): PinnedWidgetRuntime? =
    withContext(Dispatchers.IO) {
      val instance = dao.getPinnedInstance(appWidgetId) ?: return@withContext null
      val blueprint = getBlueprint(instance.blueprintId) ?: return@withContext null
      val state =
        WidgetBlueprintCodec.stateMapFromJson(instance.runtimeStateJson).ifEmpty {
          blueprint.initialState
        }
      val apiData = WidgetBlueprintCodec.stringMapFromJson(instance.cachedApiDataJson)
      PinnedWidgetRuntime(
        appWidgetId = appWidgetId,
        blueprint = blueprint,
        state = state,
        apiData = apiData,
        lastApiFetchAt = instance.lastApiFetchAt,
        lastAttemptAt = instance.lastAttemptAt,
        lastSyncError = instance.lastSyncError,
      )
    }

  suspend fun applyActionToPinnedWidget(appWidgetId: Int, action: WidgetAction) =
    withContext(Dispatchers.IO) {
      val instance = dao.getPinnedInstance(appWidgetId) ?: return@withContext
      val blueprint = getBlueprint(instance.blueprintId) ?: return@withContext
      when (action) {
        WidgetAction.RefreshApi -> refreshPinnedWidgetApi(appWidgetId)
        else -> {
          val current =
            WidgetBlueprintCodec.stateMapFromJson(instance.runtimeStateJson).ifEmpty {
              blueprint.initialState
            }
          val next = WidgetEngine.applyAction(action, blueprint, current)
          dao.upsertPinnedInstance(
            instance.copy(runtimeStateJson = WidgetBlueprintCodec.stateMapToJson(next))
          )
        }
      }
    }

  suspend fun refreshPinnedWidgetApi(appWidgetId: Int): Boolean =
    refreshPinnedWidgetApiDetailed(appWidgetId).updated

  suspend fun refreshPinnedWidgetApiDetailed(appWidgetId: Int): PinnedApiRefreshResult =
    withContext(Dispatchers.IO) {
      val instance = dao.getPinnedInstance(appWidgetId)
        ?: return@withContext PinnedApiRefreshResult(updated = false, transientFailure = false)
      val blueprint = getBlueprint(instance.blueprintId)
        ?: return@withContext PinnedApiRefreshResult(updated = false, transientFailure = false)
      val ds = blueprint.dataSource
        ?: return@withContext PinnedApiRefreshResult(updated = false, transientFailure = false)
      val outcome = apiFetcher.fetchDataTimed(ds)
      val host = extractHost(ds.url)
      val attemptedAt = System.currentTimeMillis()
      outcome.result.fold(
        onSuccess = { fetched ->
          dao.upsertPinnedInstance(
            instance.copy(
              cachedApiDataJson = WidgetBlueprintCodec.stringMapToJson(fetched),
              lastApiFetchAt = attemptedAt,
              lastAttemptAt = attemptedAt,
              lastSyncError = null,
            )
          )
          recordTelemetry(
            TelemetryRecord(
              eventType = TelemetryEventType.BACKGROUND_SYNC,
              widgetId = blueprint.id,
              widgetTitle = blueprint.title,
              providerOrEndpoint = host,
              latencyMs = outcome.latencyMs,
              success = true,
            )
          )
          PinnedApiRefreshResult(updated = true, transientFailure = false)
        },
        onFailure = { err ->
          dao.upsertPinnedInstance(
            instance.copy(
              lastAttemptAt = attemptedAt,
              lastSyncError = err.message ?: err.localizedMessage ?: "Network error",
            )
          )
          recordTelemetry(
            TelemetryRecord(
              eventType = TelemetryEventType.BACKGROUND_SYNC,
              widgetId = blueprint.id,
              widgetTitle = blueprint.title,
              providerOrEndpoint = host,
              latencyMs = outcome.latencyMs,
              success = false,
              errorMessage = err.localizedMessage ?: "Network error",
            )
          )
          PinnedApiRefreshResult(updated = false, transientFailure = outcome.isTransientFailure)
        },
      )
    }

  suspend fun refreshAllPinnedApis(): List<PinnedWidgetInstanceEntity> =
    withContext(Dispatchers.IO) {
      val all = dao.getAllPinnedInstances()
      val updatedList = mutableListOf<PinnedWidgetInstanceEntity>()
      for (instance in all) {
        val blueprint = getBlueprint(instance.blueprintId) ?: continue
        val ds = blueprint.dataSource ?: continue
        val outcome = apiFetcher.fetchDataTimed(ds)
        val host = extractHost(ds.url)
        val attemptedAt = System.currentTimeMillis()
        outcome.result.fold(
          onSuccess = { fetched ->
            val updated =
              instance.copy(
                cachedApiDataJson = WidgetBlueprintCodec.stringMapToJson(fetched),
                lastApiFetchAt = attemptedAt,
                lastAttemptAt = attemptedAt,
                lastSyncError = null,
              )
            dao.upsertPinnedInstance(updated)
            updatedList.add(updated)
            recordTelemetry(
              TelemetryRecord(
                eventType = TelemetryEventType.BACKGROUND_SYNC,
                widgetId = blueprint.id,
                widgetTitle = blueprint.title,
                providerOrEndpoint = host,
                latencyMs = outcome.latencyMs,
                success = true,
              )
            )
          },
          onFailure = { err ->
            dao.upsertPinnedInstance(
              instance.copy(
                lastAttemptAt = attemptedAt,
                lastSyncError = err.message ?: err.localizedMessage ?: "Network error",
              )
            )
            recordTelemetry(
              TelemetryRecord(
                eventType = TelemetryEventType.BACKGROUND_SYNC,
                widgetId = blueprint.id,
                widgetTitle = blueprint.title,
                providerOrEndpoint = host,
                latencyMs = outcome.latencyMs,
                success = false,
                errorMessage = err.localizedMessage ?: "Network error",
              )
            )
          },
        )
      }
      updatedList
    }

  suspend fun removePinnedInstances(appWidgetIds: IntArray) =
    withContext(Dispatchers.IO) {
      appWidgetIds.forEach { dao.deletePinnedInstance(it) }
    }

  suspend fun getPinnedInstancesForBlueprint(blueprintId: String): List<PinnedWidgetInstanceEntity> =
    withContext(Dispatchers.IO) { dao.getPinnedInstancesForBlueprint(blueprintId) }

  suspend fun getAllPinnedInstances(): List<PinnedWidgetInstanceEntity> =
    withContext(Dispatchers.IO) { dao.getAllPinnedInstances() }

  suspend fun fetchPreviewApiData(blueprint: WidgetBlueprint): Result<Map<String, String>> {
    val ds = blueprint.dataSource ?: return Result.success(emptyMap())
    val outcome = apiFetcher.fetchDataTimed(ds)
    val host = extractHost(ds.url)
    recordTelemetry(
      TelemetryRecord(
        eventType = TelemetryEventType.API_PREVIEW,
        widgetId = blueprint.id,
        widgetTitle = blueprint.title,
        providerOrEndpoint = host,
        latencyMs = outcome.latencyMs,
        success = outcome.result.isSuccess,
        errorMessage = outcome.result.exceptionOrNull()?.localizedMessage,
      )
    )
    return outcome.result
  }

  private fun extractHost(url: String): String =
    runCatching { URI(url).host ?: url }.getOrDefault(url)

  companion object {
    @Volatile private var INSTANCE: WidgetRepository? = null

    fun getInstance(context: Context): WidgetRepository {
      return INSTANCE
        ?: synchronized(this) {
          INSTANCE
            ?: WidgetRepository(WidgetDatabase.getInstance(context).widgetDao()).also {
              INSTANCE = it
            }
        }
    }
  }
}
