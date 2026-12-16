package com.example.data

import android.content.Context
import com.example.data.local.PinnedWidgetInstanceEntity
import com.example.data.local.WidgetBlueprintEntity
import com.example.data.local.WidgetDao
import com.example.data.local.WidgetDatabase
import com.example.data.remote.WidgetApiFetcher
import com.example.model.WidgetAction
import com.example.model.WidgetBlueprint
import com.example.model.WidgetBlueprintCodec
import com.example.model.WidgetEngine
import com.example.model.WidgetStateValue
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

  suspend fun getBlueprint(id: String): WidgetBlueprint? =
    withContext(Dispatchers.IO) {
      val entity = dao.getBlueprintById(id) ?: return@withContext null
      WidgetBlueprintCodec.fromJson(entity.blueprintJson, entity.prompt).getOrNull()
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
    withContext(Dispatchers.IO) {
      val instance = dao.getPinnedInstance(appWidgetId) ?: return@withContext false
      val blueprint = getBlueprint(instance.blueprintId) ?: return@withContext false
      val ds = blueprint.dataSource ?: return@withContext false
      val fetched = apiFetcher.fetchData(ds).getOrNull() ?: return@withContext false
      dao.upsertPinnedInstance(
        instance.copy(
          cachedApiDataJson = WidgetBlueprintCodec.stringMapToJson(fetched),
          lastApiFetchAt = System.currentTimeMillis(),
        )
      )
      true
    }

  suspend fun refreshAllPinnedApis(): List<PinnedWidgetInstanceEntity> =
    withContext(Dispatchers.IO) {
      val all = dao.getAllPinnedInstances()
      val updatedList = mutableListOf<PinnedWidgetInstanceEntity>()
      for (instance in all) {
        val blueprint = getBlueprint(instance.blueprintId) ?: continue
        val ds = blueprint.dataSource ?: continue
        val fetched = apiFetcher.fetchData(ds).getOrNull() ?: continue
        val updated =
          instance.copy(
            cachedApiDataJson = WidgetBlueprintCodec.stringMapToJson(fetched),
            lastApiFetchAt = System.currentTimeMillis(),
          )
        dao.upsertPinnedInstance(updated)
        updatedList.add(updated)
      }
      updatedList
    }

  suspend fun removePinnedInstances(appWidgetIds: IntArray) =
    withContext(Dispatchers.IO) {
      appWidgetIds.forEach { dao.deletePinnedInstance(it) }
    }

  suspend fun getPinnedInstancesForBlueprint(blueprintId: String): List<PinnedWidgetInstanceEntity> =
    withContext(Dispatchers.IO) { dao.getPinnedInstancesForBlueprint(blueprintId) }

  suspend fun fetchPreviewApiData(blueprint: WidgetBlueprint): Result<Map<String, String>> {
    val ds = blueprint.dataSource ?: return Result.success(emptyMap())
    return apiFetcher.fetchData(ds)
  }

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
