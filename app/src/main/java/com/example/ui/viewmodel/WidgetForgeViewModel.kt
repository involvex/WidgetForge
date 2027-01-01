package com.example.ui.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.glance.appwidget.GlanceAppWidgetManager
import com.example.ai.AiWidgetGenerator
import com.example.ai.PromptTemplate
import com.example.ai.TemplateCategory
import com.example.data.AiProviderType
import com.example.data.ProviderPreferences
import com.example.data.ProviderProfile
import com.example.data.ProviderSettingsState
import com.example.data.WidgetRepository
import com.example.firebase.ensureFirebaseAndAppCheck
import com.example.firebase.firebaseNotConfiguredMessage
import com.example.glance.ForgeGlanceWidget
import com.example.glance.PinWidgetOutcome
import com.example.glance.WidgetPinHelper
import com.example.glance.WidgetSyncWorker
import com.example.model.PollingIntervalHelper
import com.example.model.PrebuiltTemplateCatalog
import com.example.model.PrebuiltWidgetTemplate
import com.example.model.TelemetryAggregator
import com.example.model.TelemetryEventType
import com.example.model.TelemetryRecord
import com.example.model.TelemetrySummary
import com.example.model.WidgetAction
import com.example.model.WidgetBlueprint
import com.example.model.WidgetBlueprintCodec
import com.example.model.WidgetCategory
import com.example.model.WidgetEngine
import com.example.model.WidgetOpenUrlPolicy
import com.example.model.WidgetSizePreset
import com.example.model.WidgetStateValue
import com.example.model.WidgetThemePreset
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "WidgetForgeViewModel"

sealed interface GenerationStatus {
  data object Idle : GenerationStatus

  data class Generating(val stage: String) : GenerationStatus

  data class Error(val message: String) : GenerationStatus
}

sealed interface ProviderTestStatus {
  data object Idle : ProviderTestStatus

  data object Testing : ProviderTestStatus

  data class Success(val message: String) : ProviderTestStatus

  data class Failure(val message: String) : ProviderTestStatus
}

data class SimulationEvent(
  val id: String = UUID.randomUUID().toString(),
  val timeLabel: String = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date()),
  val summary: String,
)

data class StudioUiState(
  val promptInput: String = "",
  val refineInput: String = "",
  val preferredSize: WidgetSizePreset = WidgetSizePreset.WIDE_4X2,
  val selectedThemePreset: WidgetThemePreset? = null,
  val activeBlueprint: WidgetBlueprint? = null,
  val isSimulationMode: Boolean = true,
  val previewState: Map<String, WidgetStateValue> = emptyMap(),
  val previewApiData: Map<String, String> = emptyMap(),
  val lastApiFetchAt: Long? = null,
  val isFetchingApi: Boolean = false,
  val simulationLog: List<SimulationEvent> = emptyList(),
  val generationStatus: GenerationStatus = GenerationStatus.Idle,
  val snackbarMessage: String? = null,
  val isInspectorVisible: Boolean = false,
  val codeViewerBlueprint: WidgetBlueprint? = null,
)

class WidgetForgeViewModel(application: Application) : AndroidViewModel(application) {

  private val repository = WidgetRepository.getInstance(application)
  private val providerPrefs = ProviderPreferences(application)
  private val aiGenerator = AiWidgetGenerator()

  val savedBlueprints: StateFlow<List<WidgetBlueprint>> =
    repository
      .observeSavedBlueprints()
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val pinnedCounts: StateFlow<Map<String, Int>> =
    repository
      .observePinnedCounts()
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

  val providerSettings: StateFlow<ProviderSettingsState> =
    providerPrefs.settingsFlow.stateIn(
      viewModelScope,
      SharingStarted.WhileSubscribed(5000),
      ProviderSettingsState(),
    )

  val telemetryRecords: StateFlow<List<TelemetryRecord>> =
    repository
      .observeRecentTelemetry()
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val telemetrySummary: StateFlow<TelemetrySummary> =
    telemetryRecords
      .map { TelemetryAggregator.summarize(it) }
      .stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        TelemetryAggregator.summarize(emptyList()),
      )

  private val _studioState = MutableStateFlow(StudioUiState())
  val studioState: StateFlow<StudioUiState> = _studioState.asStateFlow()

  private val _providerTests = MutableStateFlow<Map<AiProviderType, ProviderTestStatus>>(emptyMap())
  val providerTests: StateFlow<Map<AiProviderType, ProviderTestStatus>> =
    _providerTests.asStateFlow()

  fun onPromptChanged(value: String) {
    _studioState.update { it.copy(promptInput = value) }
  }

  fun onRefineChanged(value: String) {
    _studioState.update { it.copy(refineInput = value) }
  }

  fun setSimulationMode(enabled: Boolean) {
    _studioState.update {
      it.copy(
        isSimulationMode = enabled,
        simulationLog =
          if (enabled) {
            appendLog(it.simulationLog, "Simulation mode enabled")
          } else {
            it.simulationLog
          },
      )
    }
  }

  fun resetSimulationState() {
    val bp = _studioState.value.activeBlueprint ?: return
    _studioState.update {
      it.copy(
        previewState = bp.initialState,
        simulationLog = appendLog(it.simulationLog, "Reset state to defaults"),
      )
    }
  }

  fun onPreferredSizeSelected(size: WidgetSizePreset) {
    _studioState.update { state ->
      val updatedBlueprint = state.activeBlueprint?.copy(sizePreset = size)
      state.copy(
        preferredSize = size,
        activeBlueprint = updatedBlueprint,
        simulationLog =
          if (updatedBlueprint != null && state.isSimulationMode) {
            appendLog(state.simulationLog, "Preview size → ${size.gridLabel}")
          } else {
            state.simulationLog
          },
      )
    }
    val updated = _studioState.value.activeBlueprint
    if (updated != null) {
      viewModelScope.launch { repository.saveBlueprint(updated) }
    }
  }

  fun onThemePresetSelected(preset: WidgetThemePreset) {
    val currentActive = _studioState.value.activeBlueprint
    if (currentActive == null) {
      _studioState.update { state ->
        state.copy(
          selectedThemePreset = if (state.selectedThemePreset == preset) null else preset
        )
      }
      return
    }
    val updated =
      currentActive.copy(
        theme = preset.theme,
        updatedAt = System.currentTimeMillis(),
      )
    _studioState.update { state ->
      state.copy(
        selectedThemePreset = preset,
        activeBlueprint = updated,
        simulationLog =
          if (state.isSimulationMode) {
            appendLog(state.simulationLog, "Theme → ${preset.displayName}")
          } else {
            state.simulationLog
          },
      )
    }
    viewModelScope.launch {
      repository.saveBlueprint(updated)
      syncPinnedWidgetsForBlueprint(updated.id)
    }
  }

  private suspend fun applyPinnedDataSourceChanges(
    previous: WidgetBlueprint?,
    updated: WidgetBlueprint,
  ) {
    val pinned = repository.getPinnedInstancesForBlueprint(updated.id)
    if (pinned.isEmpty()) return

    val previousInterval = previous?.dataSource?.refreshIntervalMinutes
    val updatedInterval = updated.dataSource?.refreshIntervalMinutes
    if (updatedInterval != previousInterval) {
      WidgetSyncWorker.rescheduleForBlueprint(
        getApplication(),
        pinned,
        updatedInterval ?: 0,
        usesTimePlaceholders = WidgetEngine.usesTimePlaceholders(updated),
      )
    } else {
      pinned.forEach { instance ->
        WidgetSyncWorker.scheduleTimeRefreshForWidget(
          context = getApplication(),
          appWidgetId = instance.appWidgetId,
          slotClass = instance.slotClass,
          usesTimePlaceholders = WidgetEngine.usesTimePlaceholders(updated),
        )
      }
    }

    val previousUrl = previous?.dataSource?.url
    val updatedUrl = updated.dataSource?.url
    if (updatedUrl != null && updatedUrl != previousUrl) {
      for (instance in pinned) {
        repository.refreshPinnedWidgetApi(instance.appWidgetId)
      }
    }

    syncPinnedWidgetsForBlueprint(updated.id)
  }

  private suspend fun syncPinnedWidgetsForBlueprint(blueprintId: String) {
    val pinned = repository.getPinnedInstancesForBlueprint(blueprintId)
    if (pinned.isEmpty()) return
    val app = getApplication<Application>()
    val manager = GlanceAppWidgetManager(app)
    for (instance in pinned) {
      runCatching {
        val glanceId = manager.getGlanceIdBy(instance.appWidgetId)
        ForgeGlanceWidget(slotClass = instance.slotClass).update(app, glanceId)
      }
    }
  }

  fun prefillPromptFromTemplate(template: PromptTemplate) {
    _studioState.update {
      it.copy(
        promptInput = template.prompt,
        preferredSize = template.suggestedSize,
        activeBlueprint = null,
        previewState = emptyMap(),
        previewApiData = emptyMap(),
        lastApiFetchAt = null,
        simulationLog = emptyList(),
        generationStatus = GenerationStatus.Idle,
        refineInput = "",
        snackbarMessage = "Loaded \"${template.title}\" prompt",
      )
    }
  }

  fun generateFromTemplate(template: PromptTemplate) {
    _studioState.update {
      it.copy(
        promptInput = template.prompt,
        preferredSize = template.suggestedSize,
        activeBlueprint = null,
        previewState = emptyMap(),
        previewApiData = emptyMap(),
        lastApiFetchAt = null,
        simulationLog = emptyList(),
        generationStatus = GenerationStatus.Idle,
        refineInput = "",
      )
    }
    val mappedCategory =
      when (template.category) {
        TemplateCategory.WEATHER -> WidgetCategory.WEATHER
        TemplateCategory.PRODUCTIVITY -> WidgetCategory.PRODUCTIVITY
        TemplateCategory.AESTHETICS -> WidgetCategory.AESTHETICS
        TemplateCategory.FINANCE -> WidgetCategory.FINANCE
        TemplateCategory.HEALTH -> WidgetCategory.HEALTH
        TemplateCategory.DEVELOPER -> WidgetCategory.DEVELOPER
        TemplateCategory.ALL -> WidgetCategory.GENERAL
      }
    generateFromPrompt(overridePrompt = template.prompt, overrideCategory = mappedCategory)
  }

  fun usePrebuiltTemplate(template: PrebuiltWidgetTemplate) {
    viewModelScope.launch {
      val blueprint = resolvePrebuiltBlueprint(template)
      repository.saveBlueprint(blueprint)
      loadBlueprintIntoStudio(blueprint)
      showSnackbar("Loaded \"${blueprint.title}\" into Studio")
    }
  }

  fun pinPrebuiltTemplate(template: PrebuiltWidgetTemplate) {
    viewModelScope.launch {
      val blueprint = resolvePrebuiltBlueprint(template)
      repository.saveBlueprint(blueprint)
      pinBlueprintToHomeScreen(blueprint)
    }
  }

  private suspend fun resolvePrebuiltBlueprint(template: PrebuiltWidgetTemplate): WidgetBlueprint =
    PrebuiltTemplateCatalog.resolveSavedOrInstantiate(
      template = template,
      saved = repository.getSavedBlueprints(),
    )

  fun clearActiveWidget() {
    _studioState.update {
      it.copy(
        activeBlueprint = null,
        previewState = emptyMap(),
        previewApiData = emptyMap(),
        lastApiFetchAt = null,
        simulationLog = emptyList(),
        generationStatus = GenerationStatus.Idle,
        refineInput = "",
      )
    }
  }

  fun loadBlueprintIntoStudio(blueprint: WidgetBlueprint) {
    _studioState.update {
      it.copy(
        activeBlueprint = blueprint,
        preferredSize = blueprint.sizePreset,
        selectedThemePreset = WidgetThemePreset.fromTheme(blueprint.theme),
        isSimulationMode = true,
        previewState = blueprint.initialState,
        previewApiData = emptyMap(),
        lastApiFetchAt = null,
        simulationLog = listOf(SimulationEvent(summary = "Loaded \"${blueprint.title}\"")),
        generationStatus = GenerationStatus.Idle,
        refineInput = "",
      )
    }
    if (blueprint.dataSource != null) {
      refreshPreviewApi()
    }
  }

  fun generateFromPrompt(
    overridePrompt: String? = null,
    overrideCategory: WidgetCategory? = null,
  ) {
    val prompt = (overridePrompt ?: _studioState.value.promptInput).trim()
    if (prompt.isEmpty()) {
      showSnackbar("Describe the widget you want to create.")
      return
    }
    val activeProfile = providerSettings.value.activeProfile
    if (activeProfile.type == AiProviderType.BUILT_IN_GEMINI &&
        !ensureFirebaseAndAppCheck(getApplication())) {
      _studioState.update {
        it.copy(
          promptInput = prompt,
          generationStatus =
            GenerationStatus.Error(firebaseNotConfiguredMessage(getApplication())),
        )
      }
      return
    }
    val preferredSize = _studioState.value.preferredSize
    val selectedThemePreset = _studioState.value.selectedThemePreset

    viewModelScope.launch {
      _studioState.update {
        it.copy(
          promptInput = prompt,
          generationStatus =
            GenerationStatus.Generating("Sending prompt to ${activeProfile.type.displayName}…"),
        )
      }
      var capturedMetrics = com.example.ai.AiGenerationMetrics()
      var capturedError: String? = null
      val result =
        aiGenerator.generateWidgetWithMetrics(
          prompt = prompt,
          profile = activeProfile,
          preferredSize = preferredSize,
          existingBlueprint = null,
          onProgress = { stage ->
            _studioState.update { it.copy(generationStatus = GenerationStatus.Generating(stage)) }
          },
          onMetrics = { metrics, _, err ->
            capturedMetrics = metrics
            capturedError = err
          },
        )
      result
        .onSuccess { output ->
          val generated = output.blueprint
          val resolvedCategory =
            overrideCategory
              ?: if (generated.category == WidgetCategory.GENERAL) {
                WidgetCategory.infer(
                  generated.title,
                  generated.description,
                  generated.prompt,
                  generated.dataSource?.url,
                )
              } else {
                generated.category
              }
          val finalBlueprint =
            generated.copy(
              category = resolvedCategory,
              theme = selectedThemePreset?.theme ?: generated.theme,
            )
          repository.saveBlueprint(finalBlueprint)
          repository.recordTelemetry(
            TelemetryRecord(
              eventType = TelemetryEventType.AI_GENERATION,
              widgetId = finalBlueprint.id,
              widgetTitle = finalBlueprint.title,
              providerOrEndpoint =
                "${activeProfile.type.displayName} (${output.metrics.modelUsed})",
              latencyMs = output.metrics.latencyMs,
              promptTokens = output.metrics.promptTokens,
              outputTokens = output.metrics.outputTokens,
              totalTokens = output.metrics.totalTokens,
              success = true,
            )
          )
          _studioState.update {
            it.copy(
              activeBlueprint = finalBlueprint,
              preferredSize = finalBlueprint.sizePreset,
              selectedThemePreset =
                selectedThemePreset ?: WidgetThemePreset.fromTheme(finalBlueprint.theme),
              isSimulationMode = true,
              previewState = finalBlueprint.initialState,
              previewApiData = emptyMap(),
              lastApiFetchAt = null,
              simulationLog =
                listOf(
                  SimulationEvent(
                    summary = "Simulation ready (${finalBlueprint.sizePreset.gridLabel})"
                  )
                ),
              generationStatus = GenerationStatus.Idle,
            )
          }
          if (finalBlueprint.dataSource != null) {
            refreshPreviewApi()
          }
        }
        .onFailure { err ->
          repository.recordTelemetry(
            TelemetryRecord(
              eventType = TelemetryEventType.AI_GENERATION,
              widgetId = null,
              widgetTitle = prompt.take(36),
              providerOrEndpoint =
                "${activeProfile.type.displayName} (${capturedMetrics.modelUsed})",
              latencyMs = capturedMetrics.latencyMs,
              promptTokens = capturedMetrics.promptTokens,
              outputTokens = capturedMetrics.outputTokens,
              totalTokens = capturedMetrics.totalTokens,
              success = false,
              errorMessage = capturedError ?: err.localizedMessage,
            )
          )
          Log.e(TAG, "Widget generation failed", err)
          _studioState.update {
            it.copy(
              generationStatus =
                GenerationStatus.Error(err.localizedMessage ?: "Failed to generate widget.")
            )
          }
        }
    }
  }

  fun refineActiveWidget() {
    val current = _studioState.value.activeBlueprint ?: return
    val refinePrompt = _studioState.value.refineInput.trim()
    if (refinePrompt.isEmpty()) return
    val activeProfile = providerSettings.value.activeProfile
    if (activeProfile.type == AiProviderType.BUILT_IN_GEMINI &&
        !ensureFirebaseAndAppCheck(getApplication())) {
      _studioState.update {
        it.copy(
          generationStatus =
            GenerationStatus.Error(firebaseNotConfiguredMessage(getApplication()))
        )
      }
      return
    }

    viewModelScope.launch {
      _studioState.update {
        it.copy(
          generationStatus =
            GenerationStatus.Generating("Refining widget with ${activeProfile.type.displayName}…")
        )
      }
      var capturedMetrics = com.example.ai.AiGenerationMetrics()
      var capturedError: String? = null
      val result =
        aiGenerator.generateWidgetWithMetrics(
          prompt = refinePrompt,
          profile = activeProfile,
          preferredSize = _studioState.value.preferredSize,
          existingBlueprint = current,
          onProgress = { stage ->
            _studioState.update { it.copy(generationStatus = GenerationStatus.Generating(stage)) }
          },
          onMetrics = { metrics, _, err ->
            capturedMetrics = metrics
            capturedError = err
          },
        )
      result
        .onSuccess { output ->
          val updated = output.blueprint
          repository.saveBlueprint(updated)
          repository.recordTelemetry(
            TelemetryRecord(
              eventType = TelemetryEventType.AI_GENERATION,
              widgetId = updated.id,
              widgetTitle = updated.title,
              providerOrEndpoint =
                "${activeProfile.type.displayName} (${output.metrics.modelUsed})",
              latencyMs = output.metrics.latencyMs,
              promptTokens = output.metrics.promptTokens,
              outputTokens = output.metrics.outputTokens,
              totalTokens = output.metrics.totalTokens,
              success = true,
            )
          )
          _studioState.update {
            it.copy(
              activeBlueprint = updated,
              preferredSize = updated.sizePreset,
              selectedThemePreset = WidgetThemePreset.fromTheme(updated.theme),
              previewState = updated.initialState,
              refineInput = "",
              simulationLog = appendLog(it.simulationLog, "Refined widget layout"),
              generationStatus = GenerationStatus.Idle,
              snackbarMessage = "Widget updated",
            )
          }
          if (updated.dataSource != null) {
            refreshPreviewApi()
          }
        }
        .onFailure { err ->
          repository.recordTelemetry(
            TelemetryRecord(
              eventType = TelemetryEventType.AI_GENERATION,
              widgetId = current.id,
              widgetTitle = current.title,
              providerOrEndpoint =
                "${activeProfile.type.displayName} (${capturedMetrics.modelUsed})",
              latencyMs = capturedMetrics.latencyMs,
              promptTokens = capturedMetrics.promptTokens,
              outputTokens = capturedMetrics.outputTokens,
              totalTokens = capturedMetrics.totalTokens,
              success = false,
              errorMessage = capturedError ?: err.localizedMessage,
            )
          )
          Log.e(TAG, "Widget refinement failed", err)
          _studioState.update {
            it.copy(
              generationStatus =
                GenerationStatus.Error(err.localizedMessage ?: "Failed to refine widget.")
            )
          }
        }
    }
  }

  fun dispatchPreviewAction(action: WidgetAction) {
    val blueprint = _studioState.value.activeBlueprint ?: return
    if (!_studioState.value.isSimulationMode) return
    when (action) {
      WidgetAction.RefreshApi -> refreshPreviewApi()
      is WidgetAction.OpenUrl -> {
        _studioState.update {
          it.copy(simulationLog = appendLog(it.simulationLog, "OpenUrl → ${action.url}"))
        }
        if (!WidgetOpenUrlPolicy.isAllowed(action.url)) {
          showSnackbar("Only http and https links can be opened")
        } else {
          runCatching {
            val intent =
              Intent(Intent.ACTION_VIEW, Uri.parse(action.url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
              }
            getApplication<Application>().startActivity(intent)
          }.onFailure { showSnackbar("Could not open link: ${action.url}") }
        }
      }
      WidgetAction.OpenStudio -> {
        _studioState.update {
          it.copy(simulationLog = appendLog(it.simulationLog, "Tapped OpenStudio action"))
        }
      }
      else -> {
        val nextState =
          WidgetEngine.applyAction(action, blueprint, _studioState.value.previewState)
        val summary = describeAction(action, nextState)
        _studioState.update {
          it.copy(
            previewState = nextState,
            simulationLog = appendLog(it.simulationLog, summary),
          )
        }
      }
    }
  }

  fun refreshPreviewApi() {
    val blueprint = _studioState.value.activeBlueprint ?: return
    if (blueprint.dataSource == null) {
      _studioState.update {
        it.copy(
          simulationLog = appendLog(it.simulationLog, "No API endpoint configured; timestamp updated"),
          lastApiFetchAt = System.currentTimeMillis(),
        )
      }
      return
    }
    viewModelScope.launch {
      _studioState.update {
        it.copy(
          isFetchingApi = true,
          simulationLog = appendLog(it.simulationLog, "Fetching live API data…"),
        )
      }
      repository
        .fetchPreviewApiData(blueprint)
        .onSuccess { data ->
          _studioState.update {
            it.copy(
              isFetchingApi = false,
              previewApiData = data,
              lastApiFetchAt = System.currentTimeMillis(),
              simulationLog = appendLog(it.simulationLog, "API refreshed (${data.size} bindings)"),
            )
          }
        }
        .onFailure { err ->
          val msg = err.localizedMessage ?: "Network error"
          _studioState.update {
            it.copy(
              isFetchingApi = false,
              simulationLog = appendLog(it.simulationLog, "API error: $msg"),
            )
          }
          showSnackbar("API fetch failed: $msg")
        }
    }
  }

  fun setInspectorVisible(visible: Boolean) {
    _studioState.update { it.copy(isInspectorVisible = visible) }
  }

  fun applyRawJsonUpdate(rawJson: String): Boolean {
    val result = WidgetBlueprintCodec.fromJson(rawJson)
    return result.fold(
      onSuccess = { parsed ->
        val existingId = _studioState.value.activeBlueprint?.id ?: parsed.id
        val normalized = parsed.copy(id = existingId, updatedAt = System.currentTimeMillis())
        viewModelScope.launch { repository.saveBlueprint(normalized) }
        _studioState.update {
          it.copy(
            activeBlueprint = normalized,
            preferredSize = normalized.sizePreset,
            selectedThemePreset = WidgetThemePreset.fromTheme(normalized.theme),
            previewState = normalized.initialState,
            simulationLog = appendLog(it.simulationLog, "Applied raw JSON edit"),
            isInspectorVisible = false,
            snackbarMessage = "Blueprint JSON applied",
          )
        }
        if (normalized.dataSource != null) {
          refreshPreviewApi()
        }
        true
      },
      onFailure = { err ->
        showSnackbar("Invalid JSON: ${err.localizedMessage ?: "Parse error"}")
        false
      },
    )
  }

  fun updatePollingInterval(minutes: Int) {
    val current = _studioState.value.activeBlueprint ?: return
    val ds = current.dataSource ?: return
    val normalized =
      if (minutes <= 0) {
        0
      } else {
        minutes.coerceIn(
          PollingIntervalHelper.MIN_PERIODIC_MINUTES,
          PollingIntervalHelper.MAX_PERIODIC_MINUTES,
        )
      }
    val updated =
      current.copy(
        dataSource = ds.copy(refreshIntervalMinutes = normalized),
        updatedAt = System.currentTimeMillis(),
      )
    val label = PollingIntervalHelper.formatLabel(normalized)
    _studioState.update { state ->
      state.copy(
        activeBlueprint = updated,
        simulationLog =
          if (state.isSimulationMode) {
            appendLog(state.simulationLog, "Polling → $label")
          } else {
            state.simulationLog
          },
        snackbarMessage = "Background polling set to $label",
      )
    }
    viewModelScope.launch {
      repository.saveBlueprint(updated)
      val pinned = repository.getPinnedInstancesForBlueprint(updated.id)
      WidgetSyncWorker.rescheduleForBlueprint(
        getApplication(),
        pinned,
        normalized,
        usesTimePlaceholders = WidgetEngine.usesTimePlaceholders(updated),
      )
    }
  }

  fun updateBlueprintMetadata(title: String, refreshIntervalMinutes: Int, apiUrl: String) {
    val current = _studioState.value.activeBlueprint ?: return
    val normalizedInterval =
      if (refreshIntervalMinutes <= 0) {
        0
      } else {
        refreshIntervalMinutes.coerceIn(
          PollingIntervalHelper.MIN_PERIODIC_MINUTES,
          PollingIntervalHelper.MAX_PERIODIC_MINUTES,
        )
      }
    val updatedDataSource =
      if (current.dataSource != null && apiUrl.isNotBlank()) {
        current.dataSource.copy(
          url = apiUrl.trim(),
          refreshIntervalMinutes = normalizedInterval,
        )
      } else {
        current.dataSource
      }
    val updated =
      current.copy(
        title = title.trim().ifBlank { current.title },
        dataSource = updatedDataSource,
        updatedAt = System.currentTimeMillis(),
      )
    viewModelScope.launch {
      repository.saveBlueprint(updated)
      applyPinnedDataSourceChanges(previous = current, updated = updated)
    }
    _studioState.update {
      it.copy(
        activeBlueprint = updated,
        isInspectorVisible = false,
        snackbarMessage = "Widget settings saved",
      )
    }
  }

  fun pinActiveWidgetToHomeScreen() {
    val current = _studioState.value.activeBlueprint ?: return
    pinBlueprintToHomeScreen(
      blueprint = current,
      runtimeState =
        WidgetPinHelper.runtimeStateForPin(
          previewState = _studioState.value.previewState,
          initialState = current.initialState,
        ),
      apiData = _studioState.value.previewApiData,
    )
  }

  fun pinBlueprintToHomeScreen(
    blueprint: WidgetBlueprint,
    runtimeState: Map<String, WidgetStateValue> = blueprint.initialState,
    apiData: Map<String, String> = emptyMap(),
  ) {
    viewModelScope.launch {
      when (
        val outcome =
          WidgetPinHelper.pinWidgetToHomeScreen(
            context = getApplication(),
            blueprint = blueprint,
            currentState = runtimeState,
            currentApiData = apiData,
          )
      ) {
        PinWidgetOutcome.PromptLaunched ->
          showSnackbar("Confirm on your launcher prompt to pin \"${blueprint.title}\"")
        is PinWidgetOutcome.UnsupportedLauncher -> showSnackbar(outcome.reason)
      }
    }
  }

  fun quickUpdateBlueprint(updated: WidgetBlueprint, pinAfterSave: Boolean = false) {
    val normalized =
      updated.copy(
        title = updated.title.trim().ifBlank { "Custom Widget" },
        description = updated.description.trim().ifBlank { updated.description },
        updatedAt = System.currentTimeMillis(),
      )
    viewModelScope.launch {
      val previous = repository.getBlueprint(normalized.id)
      repository.saveBlueprint(normalized)
      applyPinnedDataSourceChanges(previous = previous, updated = normalized)
      if (_studioState.value.activeBlueprint?.id == normalized.id) {
        _studioState.update { state ->
          state.copy(
            activeBlueprint = normalized,
            preferredSize = normalized.sizePreset,
            selectedThemePreset = WidgetThemePreset.fromTheme(normalized.theme),
          )
        }
      }
      if (pinAfterSave) {
        pinBlueprintToHomeScreen(normalized)
      } else {
        showSnackbar("Saved \"${normalized.title}\"")
      }
    }
  }

  fun duplicateBlueprint(blueprint: WidgetBlueprint) {
    viewModelScope.launch {
      val now = System.currentTimeMillis()
      val copy =
        blueprint.copy(
          id = UUID.randomUUID().toString(),
          title = "${blueprint.title} Copy",
          createdAt = now,
          updatedAt = now,
        )
      repository.saveBlueprint(copy)
      showSnackbar("Duplicated \"${blueprint.title}\"")
    }
  }

  fun deleteBlueprint(blueprint: WidgetBlueprint) {
    viewModelScope.launch {
      val pinned = repository.getPinnedInstancesForBlueprint(blueprint.id)
      val app = getApplication<Application>()
      pinned.forEach { instance ->
        WidgetSyncWorker.cancelForWidget(app, instance.appWidgetId)
      }
      repository.deleteBlueprintAndPinnedInstances(blueprint.id)
      val manager = GlanceAppWidgetManager(app)
      for (instance in pinned) {
        runCatching {
          val glanceId = manager.getGlanceIdBy(instance.appWidgetId)
          ForgeGlanceWidget(slotClass = instance.slotClass).update(app, glanceId)
        }
      }
      if (_studioState.value.activeBlueprint?.id == blueprint.id) {
        clearActiveWidget()
      }
      showSnackbar("Deleted \"${blueprint.title}\"")
    }
  }

  fun importBlueprintJson(rawJson: String, openInStudio: Boolean = true): Boolean {
    return WidgetBlueprintCodec.fromJson(rawJson).fold(
      onSuccess = { parsed ->
        val now = System.currentTimeMillis()
        val imported =
          parsed.copy(
            id = UUID.randomUUID().toString(),
            createdAt = now,
            updatedAt = now,
          )
        viewModelScope.launch { repository.saveBlueprint(imported) }
        if (openInStudio) {
          loadBlueprintIntoStudio(imported)
        }
        showSnackbar("Imported \"${imported.title}\"")
        true
      },
      onFailure = { err ->
        showSnackbar("Import failed: ${err.localizedMessage ?: "Invalid widget JSON"}")
        false
      },
    )
  }

  fun selectProvider(type: AiProviderType) {
    viewModelScope.launch { providerPrefs.setActiveProvider(type) }
  }

  fun saveProviderProfile(profile: ProviderProfile) {
    viewModelScope.launch {
      providerPrefs.updateProfile(profile)
      showSnackbar("${profile.type.displayName} settings saved")
    }
  }

  fun testProvider(profile: ProviderProfile) {
    viewModelScope.launch {
      providerPrefs.updateProfile(profile)
      if (profile.type == AiProviderType.BUILT_IN_GEMINI &&
          !ensureFirebaseAndAppCheck(getApplication())) {
        _providerTests.update {
          it +
            (profile.type to
              ProviderTestStatus.Failure(firebaseNotConfiguredMessage(getApplication())))
        }
        return@launch
      }
      _providerTests.update { it + (profile.type to ProviderTestStatus.Testing) }
      try {
        val result = aiGenerator.testProviderConnection(profile)
        _providerTests.update {
          it +
            (profile.type to
              result.fold(
                onSuccess = { msg -> ProviderTestStatus.Success(msg) },
                onFailure = { err ->
                  ProviderTestStatus.Failure(err.localizedMessage ?: "Connection failed")
                },
              ))
        }
      } catch (e: CancellationException) {
        throw e
      }
    }
  }

  fun clearTelemetry() {
    viewModelScope.launch {
      repository.clearAllTelemetry()
      showSnackbar("Telemetry logs cleared")
    }
  }

  fun runTelemetrySyncProbe() {
    val active = _studioState.value.activeBlueprint
    viewModelScope.launch {
      _studioState.update { it.copy(isFetchingApi = true) }
      val refreshedPinned = repository.refreshAllPinnedApis()
      if (refreshedPinned.isNotEmpty()) {
        val app = getApplication<Application>()
        val manager = GlanceAppWidgetManager(app)
        for (instance in refreshedPinned) {
          runCatching {
            val glanceId = manager.getGlanceIdBy(instance.appWidgetId)
            ForgeGlanceWidget(slotClass = instance.slotClass).update(app, glanceId)
          }
        }
      }
      if (active?.dataSource != null) {
        repository
          .fetchPreviewApiData(active)
          .onSuccess { data ->
            _studioState.update {
              it.copy(
                previewApiData = data,
                lastApiFetchAt = System.currentTimeMillis(),
              )
            }
          }
      }
      _studioState.update { it.copy(isFetchingApi = false) }
      val msg =
        when {
          refreshedPinned.isNotEmpty() ->
            "Synced ${refreshedPinned.size} pinned widget(s)"
          active?.dataSource != null -> "Probed ${active.title} API endpoint"
          else -> "Pin or open an API-connected widget to probe sync latency"
        }
      showSnackbar(msg)
    }
  }

  fun openGlanceCode(blueprint: WidgetBlueprint) {
    _studioState.update { it.copy(codeViewerBlueprint = blueprint) }
  }

  fun closeGlanceCode() {
    _studioState.update { it.copy(codeViewerBlueprint = null) }
  }

  fun showSnackbar(message: String) {
    _studioState.update { it.copy(snackbarMessage = message) }
  }

  fun consumeSnackbar() {
    _studioState.update { it.copy(snackbarMessage = null) }
  }

  private fun appendLog(
    existing: List<SimulationEvent>,
    summary: String,
  ): List<SimulationEvent> {
    return (listOf(SimulationEvent(summary = summary)) + existing).take(12)
  }

  private fun describeAction(
    action: WidgetAction,
    nextState: Map<String, WidgetStateValue>,
  ): String {
    return when (action) {
      is WidgetAction.ToggleState -> {
        val v = (nextState[action.key] as? WidgetStateValue.BoolVal)?.value ?: false
        "Toggle ${action.key} → $v"
      }
      is WidgetAction.IncrementState -> {
        val v = (nextState[action.key] as? WidgetStateValue.NumVal)?.value ?: 0.0
        "Increment ${action.key} → ${formatNum(v)}"
      }
      is WidgetAction.DecrementState -> {
        val v = (nextState[action.key] as? WidgetStateValue.NumVal)?.value ?: 0.0
        "Decrement ${action.key} → ${formatNum(v)}"
      }
      is WidgetAction.SetState -> "Set ${action.key}"
      is WidgetAction.CycleOption -> {
        val v = (nextState[action.key] as? WidgetStateValue.StrVal)?.value.orEmpty()
        "Cycle ${action.key} → $v"
      }
      WidgetAction.ResetAllState -> "Reset all widget state"
      WidgetAction.RefreshApi -> "Refresh API data"
      is WidgetAction.OpenUrl -> "Open ${action.url}"
      WidgetAction.OpenStudio -> "Open Studio"
    }
  }

  private fun formatNum(v: Double): String =
    if (v % 1.0 == 0.0) v.toLong().toString() else v.toString()
}
