package com.example.ui.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiWidgetGenerator
import com.example.ai.PromptTemplate
import com.example.data.AiProviderType
import com.example.data.ProviderPreferences
import com.example.data.ProviderProfile
import com.example.data.ProviderSettingsState
import com.example.data.WidgetRepository
import com.example.glance.PinWidgetOutcome
import com.example.glance.WidgetPinHelper
import com.example.model.WidgetAction
import com.example.model.WidgetBlueprint
import com.example.model.WidgetBlueprintCodec
import com.example.model.WidgetEngine
import com.example.model.WidgetSizePreset
import com.example.model.WidgetStateValue
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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

data class StudioUiState(
  val promptInput: String = "",
  val refineInput: String = "",
  val preferredSize: WidgetSizePreset = WidgetSizePreset.WIDE_4X2,
  val activeBlueprint: WidgetBlueprint? = null,
  val previewState: Map<String, WidgetStateValue> = emptyMap(),
  val previewApiData: Map<String, String> = emptyMap(),
  val lastApiFetchAt: Long? = null,
  val isFetchingApi: Boolean = false,
  val generationStatus: GenerationStatus = GenerationStatus.Idle,
  val snackbarMessage: String? = null,
  val isInspectorVisible: Boolean = false,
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

  fun onPreferredSizeSelected(size: WidgetSizePreset) {
    _studioState.update { state ->
      val updatedBlueprint = state.activeBlueprint?.copy(sizePreset = size)
      state.copy(preferredSize = size, activeBlueprint = updatedBlueprint)
    }
    val updated = _studioState.value.activeBlueprint
    if (updated != null) {
      viewModelScope.launch { repository.saveBlueprint(updated) }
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
        generationStatus = GenerationStatus.Idle,
        refineInput = "",
      )
    }
    generateFromPrompt(template.prompt)
  }

  fun clearActiveWidget() {
    _studioState.update {
      it.copy(
        activeBlueprint = null,
        previewState = emptyMap(),
        previewApiData = emptyMap(),
        lastApiFetchAt = null,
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
        previewState = blueprint.initialState,
        previewApiData = emptyMap(),
        lastApiFetchAt = null,
        generationStatus = GenerationStatus.Idle,
        refineInput = "",
      )
    }
    if (blueprint.dataSource != null) {
      refreshPreviewApi()
    }
  }

  fun generateFromPrompt(overridePrompt: String? = null) {
    val prompt = (overridePrompt ?: _studioState.value.promptInput).trim()
    if (prompt.isEmpty()) {
      showSnackbar("Describe the widget you want to create.")
      return
    }
    val activeProfile = providerSettings.value.activeProfile
    val preferredSize = _studioState.value.preferredSize

    viewModelScope.launch {
      _studioState.update {
        it.copy(
          promptInput = prompt,
          generationStatus = GenerationStatus.Generating("Sending prompt to ${activeProfile.type.displayName}…"),
        )
      }
      val result =
        aiGenerator.generateWidget(
          prompt = prompt,
          profile = activeProfile,
          preferredSize = preferredSize,
          existingBlueprint = null,
          onProgress = { stage ->
            _studioState.update { it.copy(generationStatus = GenerationStatus.Generating(stage)) }
          },
        )
      result
        .onSuccess { blueprint ->
          repository.saveBlueprint(blueprint)
          _studioState.update {
            it.copy(
              activeBlueprint = blueprint,
              preferredSize = blueprint.sizePreset,
              previewState = blueprint.initialState,
              previewApiData = emptyMap(),
              lastApiFetchAt = null,
              generationStatus = GenerationStatus.Idle,
            )
          }
          if (blueprint.dataSource != null) {
            refreshPreviewApi()
          }
        }
        .onFailure { err ->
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

    viewModelScope.launch {
      _studioState.update {
        it.copy(
          generationStatus = GenerationStatus.Generating("Refining widget with ${activeProfile.type.displayName}…")
        )
      }
      val result =
        aiGenerator.generateWidget(
          prompt = refinePrompt,
          profile = activeProfile,
          preferredSize = _studioState.value.preferredSize,
          existingBlueprint = current,
          onProgress = { stage ->
            _studioState.update { it.copy(generationStatus = GenerationStatus.Generating(stage)) }
          },
        )
      result
        .onSuccess { updated ->
          repository.saveBlueprint(updated)
          _studioState.update {
            it.copy(
              activeBlueprint = updated,
              preferredSize = updated.sizePreset,
              previewState = updated.initialState,
              refineInput = "",
              generationStatus = GenerationStatus.Idle,
              snackbarMessage = "Widget updated",
            )
          }
          if (updated.dataSource != null) {
            refreshPreviewApi()
          }
        }
        .onFailure { err ->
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
    when (action) {
      WidgetAction.RefreshApi -> refreshPreviewApi()
      is WidgetAction.OpenUrl -> {
        runCatching {
          val intent =
            Intent(Intent.ACTION_VIEW, Uri.parse(action.url)).apply {
              addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
          getApplication<Application>().startActivity(intent)
        }.onFailure { showSnackbar("Could not open link: ${action.url}") }
      }
      WidgetAction.OpenStudio -> Unit
      else -> {
        val nextState =
          WidgetEngine.applyAction(action, blueprint, _studioState.value.previewState)
        _studioState.update { it.copy(previewState = nextState) }
      }
    }
  }

  fun refreshPreviewApi() {
    val blueprint = _studioState.value.activeBlueprint ?: return
    if (blueprint.dataSource == null) return
    viewModelScope.launch {
      _studioState.update { it.copy(isFetchingApi = true) }
      repository
        .fetchPreviewApiData(blueprint)
        .onSuccess { data ->
          _studioState.update {
            it.copy(
              isFetchingApi = false,
              previewApiData = data,
              lastApiFetchAt = System.currentTimeMillis(),
            )
          }
        }
        .onFailure { err ->
          _studioState.update { it.copy(isFetchingApi = false) }
          showSnackbar("API fetch failed: ${err.localizedMessage ?: "Network error"}")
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
            previewState = normalized.initialState,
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

  fun updateBlueprintMetadata(title: String, refreshIntervalMinutes: Int, apiUrl: String) {
    val current = _studioState.value.activeBlueprint ?: return
    val updatedDataSource =
      if (current.dataSource != null && apiUrl.isNotBlank()) {
        current.dataSource.copy(
          url = apiUrl.trim(),
          refreshIntervalMinutes = refreshIntervalMinutes,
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
    viewModelScope.launch { repository.saveBlueprint(updated) }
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
      runtimeState = _studioState.value.previewState,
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
      repository.deleteBlueprint(blueprint.id)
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

  fun showSnackbar(message: String) {
    _studioState.update { it.copy(snackbarMessage = message) }
  }

  fun consumeSnackbar() {
    _studioState.update { it.copy(snackbarMessage = null) }
  }
}
