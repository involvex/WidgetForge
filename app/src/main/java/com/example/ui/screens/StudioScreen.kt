package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.AddToHomeScreen
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.StarterPrompt
import com.example.ai.WidgetPromptContract
import com.example.data.ProviderSettingsState
import com.example.model.PollingIntervalHelper
import com.example.model.TelemetryRecord
import com.example.model.TelemetrySummary
import com.example.model.WidgetAction
import com.example.model.WidgetBlueprint
import com.example.model.WidgetBlueprintCodec
import com.example.model.WidgetSizePreset
import com.example.model.WidgetThemePreset
import com.example.ui.components.ApiPollingConfigCard
import com.example.ui.components.StudioTelemetryTab
import com.example.ui.preview.WidgetComposePreview
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.rememberStudioHaptics
import com.example.ui.viewmodel.GenerationStatus
import com.example.ui.viewmodel.StudioUiState
import java.net.URI

private enum class StudioSubTab(val label: String) {
  BUILDER("Builder"),
  TELEMETRY("Telemetry"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioScreen(
  studioState: StudioUiState,
  providerSettings: ProviderSettingsState,
  telemetrySummary: TelemetrySummary,
  telemetryRecords: List<TelemetryRecord>,
  onPromptChanged: (String) -> Unit,
  onRefineChanged: (String) -> Unit,
  onSizeSelected: (WidgetSizePreset) -> Unit,
  onThemeSelected: (WidgetThemePreset) -> Unit,
  onGenerate: (String?) -> Unit,
  onRefine: () -> Unit,
  onClearWidget: () -> Unit,
  onPreviewAction: (WidgetAction) -> Unit,
  onRefreshApi: () -> Unit,
  onPollingIntervalSelected: (Int) -> Unit,
  onToggleSimulationMode: (Boolean) -> Unit,
  onResetSimulationState: () -> Unit,
  onPinToHomeScreen: () -> Unit,
  onOpenGlanceCode: () -> Unit,
  onOpenProviders: () -> Unit,
  onOpenTemplates: () -> Unit,
  onToggleInspector: (Boolean) -> Unit,
  onSaveMeta: (title: String, refreshMinutes: Int, apiUrl: String) -> Unit,
  onApplyRawJson: (String) -> Boolean,
  onRunSyncProbe: () -> Unit,
  onClearTelemetry: () -> Unit,
  onShowMessage: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val scrollState = rememberScrollState()
  val haptics = rememberStudioHaptics()
  var activeSubTab by rememberSaveable { mutableStateOf(StudioSubTab.BUILDER) }
  val isGenerating = studioState.generationStatus is GenerationStatus.Generating
  val activeBlueprint = studioState.activeBlueprint

  BackHandler(enabled = activeSubTab == StudioSubTab.TELEMETRY) {
    activeSubTab = StudioSubTab.BUILDER
  }

  Column(modifier = modifier.fillMaxSize()) {
    // Top Studio Bar with Provider Pill
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "WidgetForge",
          style = MaterialTheme.typography.headlineSmall,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
          text = "Prompt to Home Screen",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      Surface(
        onClick = onOpenProviders,
        shape = RoundedCornerShape(99.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.heightIn(min = 48.dp).testTag("studio_provider_pill"),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Box(
            modifier =
              Modifier.size(8.dp)
                .background(MaterialTheme.colorScheme.secondary, CircleShape)
          )
          Text(
            text = providerSettings.activeProvider.displayName,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Icon(
            imageVector = Icons.Rounded.Hub,
            contentDescription = "Switch AI Provider",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
          )
        }
      }
    }

    // Studio Sub-Tab Switcher (Builder | Telemetry)
    StudioSubTabBar(
      activeTab = activeSubTab,
      telemetryCount = telemetryRecords.size,
      onSelectTab = { tab ->
        if (activeSubTab != tab) {
          haptics.tick()
          activeSubTab = tab
        }
      },
      modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp),
    )

    // Main Scrollable Studio Canvas
    Column(
      modifier =
        Modifier.weight(1f)
          .fillMaxWidth()
          .verticalScroll(scrollState)
          .padding(horizontal = 16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      if (activeSubTab == StudioSubTab.TELEMETRY) {
        StudioTelemetryTab(
          summary = telemetrySummary,
          records = telemetryRecords,
          activeBlueprint = activeBlueprint,
          isFetchingProbe = studioState.isFetchingApi,
          onRunSyncProbe = onRunSyncProbe,
          onClearTelemetry = onClearTelemetry,
          onGoToBuilder = { activeSubTab = StudioSubTab.BUILDER },
        )
      } else {
        if (studioState.generationStatus is GenerationStatus.Error) {
          GenerationErrorBanner(
            message = studioState.generationStatus.message,
            onOpenProviders = onOpenProviders,
            onRetry = {
              if (activeBlueprint != null && studioState.refineInput.isNotBlank()) {
                onRefine()
              } else {
                onGenerate(null)
              }
            },
          )
        }

        AnimatedVisibility(visible = isGenerating, enter = fadeIn(), exit = fadeOut()) {
          val stageText =
            (studioState.generationStatus as? GenerationStatus.Generating)?.stage
              ?: "Generating widget…"
          GeneratingStatusCard(stage = stageText)
        }

        if (activeBlueprint == null) {
          StudioZeroState(
            promptInput = studioState.promptInput,
            selectedSize = studioState.preferredSize,
            selectedTheme = studioState.selectedThemePreset,
            isGenerating = isGenerating,
            onPromptChanged = onPromptChanged,
            onSizeSelected = {
              haptics.tick()
              onSizeSelected(it)
            },
            onThemeSelected = {
              haptics.tick()
              onThemeSelected(it)
            },
            onGenerate = {
              haptics.tap()
              onGenerate(null)
            },
            onOpenTemplates = onOpenTemplates,
            onStarterClick = { starter ->
              haptics.tick()
              onSizeSelected(starter.suggestedSize)
              onPromptChanged(starter.prompt)
            },
          )
        } else {
          StudioActiveWorkspace(
            blueprint = activeBlueprint,
            studioState = studioState,
            isGenerating = isGenerating,
            onSizeSelected = onSizeSelected,
            onThemeSelected = onThemeSelected,
            onPreviewAction = onPreviewAction,
            onRefreshApi = onRefreshApi,
            onPollingIntervalSelected = onPollingIntervalSelected,
            onToggleSimulationMode = onToggleSimulationMode,
            onResetSimulationState = onResetSimulationState,
            onPinToHomeScreen = onPinToHomeScreen,
            onOpenGlanceCode = onOpenGlanceCode,
            onOpenInspector = { onToggleInspector(true) },
            onNewWidget = onClearWidget,
          )
        }
      }

      Spacer(modifier = Modifier.height(8.dp))
    }

    // Bottom Refinement Bar when on Builder tab with an active widget
    if (activeSubTab == StudioSubTab.BUILDER && activeBlueprint != null) {
      Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedTextField(
            value = studioState.refineInput,
            onValueChange = onRefineChanged,
            modifier = Modifier.weight(1f).testTag("studio_refine_input"),
            placeholder = {
              Text(
                "Refine widget (e.g. add reset button, amber accent)…",
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { if (!isGenerating) onRefine() }),
            colors =
              OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
              ),
          )
          Button(
            onClick = onRefine,
            enabled = !isGenerating && studioState.refineInput.isNotBlank(),
            modifier = Modifier.heightIn(min = 48.dp).testTag("studio_refine_send_button"),
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(horizontal = 14.dp),
          ) {
            if (isGenerating) {
              CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary,
              )
            } else {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.Send,
                contentDescription = "Apply refinement",
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }
      }
    }
  }

  if (studioState.isInspectorVisible && activeBlueprint != null) {
    WidgetInspectorBottomSheet(
      blueprint = activeBlueprint,
      onDismiss = { onToggleInspector(false) },
      onSaveMeta = onSaveMeta,
      onApplyRawJson = onApplyRawJson,
      onShowMessage = onShowMessage,
    )
  }
}

@Composable
private fun StudioZeroState(
  promptInput: String,
  selectedSize: WidgetSizePreset,
  selectedTheme: WidgetThemePreset?,
  isGenerating: Boolean,
  onPromptChanged: (String) -> Unit,
  onSizeSelected: (WidgetSizePreset) -> Unit,
  onThemeSelected: (WidgetThemePreset) -> Unit,
  onGenerate: () -> Unit,
  onOpenTemplates: () -> Unit,
  onStarterClick: (StarterPrompt) -> Unit,
) {
  Column(
    modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    Card(
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      shape = RoundedCornerShape(22.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
          )
          Text(
            text = "Describe your widget",
            style = MaterialTheme.typography.titleMedium,
          )
        }

        OutlinedTextField(
          value = promptInput,
          onValueChange = onPromptChanged,
          modifier = Modifier.fillMaxWidth().heightIn(min = 112.dp).testTag("studio_prompt_input"),
          placeholder = {
            Text(
              "e.g. A 4-task morning habit checklist with progress bar that turns green when done, or live BTC price card…",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          },
          maxLines = 5,
          shape = RoundedCornerShape(16.dp),
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedBorderColor = MaterialTheme.colorScheme.primary,
              unfocusedBorderColor = MaterialTheme.colorScheme.outline,
              focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
              unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            ),
        )

        // Size Preset Selector
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "Target Grid Size",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          SizePresetRow(selectedSize = selectedSize, onSizeSelected = onSizeSelected)
        }

        // Preset Widget Theme Selector
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Widget Theme",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text = selectedTheme?.displayName ?: "AI Auto",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
            )
          }
          ThemePresetRow(selectedTheme = selectedTheme, onThemeSelected = onThemeSelected)
        }

        Button(
          onClick = onGenerate,
          enabled = !isGenerating && promptInput.isNotBlank(),
          modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("studio_generate_button"),
          shape = RoundedCornerShape(14.dp),
        ) {
          if (isGenerating) {
            CircularProgressIndicator(
              modifier = Modifier.size(18.dp),
              strokeWidth = 2.dp,
              color = MaterialTheme.colorScheme.onPrimary,
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text("Generating Widget…")
          } else {
            Icon(
              imageVector = Icons.Rounded.AutoAwesome,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Generate Widget")
          }
        }
      }
    }

    // Starter Prompts
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Starter Ideas",
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(
          onClick = onOpenTemplates,
          modifier = Modifier.heightIn(min = 48.dp).testTag("studio_browse_templates_button"),
        ) {
          Text("Browse All Templates →", color = MaterialTheme.colorScheme.primary)
        }
      }
      WidgetPromptContract.STARTER_PROMPTS.forEach { starter ->
        Card(
          onClick = { if (!isGenerating) onStarterClick(starter) },
          colors =
            CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.fillMaxWidth().testTag("starter_prompt_${starter.title}"),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = starter.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                  color = MaterialTheme.colorScheme.primaryContainer,
                  shape = RoundedCornerShape(8.dp),
                ) {
                  Text(
                    text = starter.category,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                  )
                }
                Surface(
                  color = MaterialTheme.colorScheme.surface,
                  shape = RoundedCornerShape(8.dp),
                ) {
                  Text(
                    text = starter.suggestedSize.gridLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                  )
                }
              }
            }
            Text(
              text = starter.prompt,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun StudioActiveWorkspace(
  blueprint: WidgetBlueprint,
  studioState: StudioUiState,
  isGenerating: Boolean,
  onSizeSelected: (WidgetSizePreset) -> Unit,
  onThemeSelected: (WidgetThemePreset) -> Unit,
  onPreviewAction: (WidgetAction) -> Unit,
  onRefreshApi: () -> Unit,
  onPollingIntervalSelected: (Int) -> Unit,
  onToggleSimulationMode: (Boolean) -> Unit,
  onResetSimulationState: () -> Unit,
  onPinToHomeScreen: () -> Unit,
  onOpenGlanceCode: () -> Unit,
  onOpenInspector: () -> Unit,
  onNewWidget: () -> Unit,
) {
  val isSimMode = studioState.isSimulationMode
  val haptics = rememberStudioHaptics()
  val latestEventId = studioState.simulationLog.firstOrNull()?.id

  val infiniteTransition = rememberInfiniteTransition(label = "sim_neon_breathe")
  val breatheAlpha by
    infiniteTransition.animateFloat(
      initialValue = 0.25f,
      targetValue = 0.65f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(1800, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "breathe_alpha",
    )

  val actionPulse = remember { Animatable(0f) }
  LaunchedEffect(latestEventId) {
    if (latestEventId != null && isSimMode) {
      actionPulse.snapTo(1f)
      actionPulse.animateTo(
        targetValue = 0f,
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
      )
    }
  }

  Column(
    modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // Header & Size Preset Selector
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = blueprint.title,
          style = MaterialTheme.typography.titleLarge,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = blueprint.description,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
      IconButton(
        onClick = {
          haptics.tap()
          onNewWidget()
        },
        modifier = Modifier.testTag("studio_new_widget_button"),
      ) {
        Icon(
          imageVector = Icons.Rounded.Add,
          contentDescription = "New Widget",
          tint = MaterialTheme.colorScheme.onSurface,
        )
      }
    }

    // Simulation Mode Switcher & Size Preset Row
    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      FilterChip(
        selected = isSimMode,
        onClick = {
          haptics.tick()
          onToggleSimulationMode(true)
        },
        leadingIcon = {
          Icon(
            imageVector = Icons.Rounded.PlayArrow,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
        },
        label = { Text("Live Sim") },
        modifier = Modifier.heightIn(min = 48.dp).testTag("studio_mode_simulate"),
        colors =
          FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
            selectedLeadingIconColor = MaterialTheme.colorScheme.secondary,
          ),
      )
      FilterChip(
        selected = !isSimMode,
        onClick = {
          haptics.tick()
          onToggleSimulationMode(false)
        },
        leadingIcon = {
          Icon(
            imageVector = Icons.Rounded.Visibility,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
        },
        label = { Text("Design") },
        modifier = Modifier.heightIn(min = 48.dp).testTag("studio_mode_design"),
        colors =
          FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
          ),
      )
    }

    SizePresetRow(
      selectedSize = blueprint.sizePreset,
      onSizeSelected = {
        haptics.tick()
        onSizeSelected(it)
      },
    )

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Theme Color Preset",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = studioState.selectedThemePreset?.displayName ?: "Custom",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.primary,
        )
      }
      ThemePresetRow(
        selectedTheme = studioState.selectedThemePreset,
        onThemeSelected = {
          haptics.tick()
          onThemeSelected(it)
        },
      )
    }

    // Simulated Home Screen Canvas with Subtle Neon Accent Halo
    val dotColor = MaterialTheme.colorScheme.outline
    val neonMint = MaterialTheme.colorScheme.secondary
    val neonCyan = MaterialTheme.colorScheme.primary
    val animatedBorderColor by
      animateColorAsState(
        targetValue =
          if (isSimMode) {
            neonMint.copy(alpha = (0.35f + actionPulse.value * 0.55f).coerceIn(0f, 1f))
          } else {
            MaterialTheme.colorScheme.outline
          },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "canvas_border",
      )

    Surface(
      shape = RoundedCornerShape(24.dp),
      color = MaterialTheme.colorScheme.background,
      border = BorderStroke((1f + actionPulse.value * 0.8f).dp, animatedBorderColor),
      modifier =
        Modifier.fillMaxWidth()
          .drawBehind {
            if (isSimMode) {
              val corner = 24.dp.toPx()
              val haloAlpha = (breatheAlpha * 0.16f + actionPulse.value * 0.28f).coerceIn(0f, 0.5f)
              drawRoundRect(
                brush = Brush.linearGradient(listOf(neonCyan, neonMint)),
                alpha = haloAlpha,
                cornerRadius = CornerRadius(corner, corner),
                style = Stroke(width = (4f + actionPulse.value * 5f).dp.toPx()),
              )
            }
          },
    ) {
      Column(modifier = Modifier.fillMaxWidth()) {
        // Simulation Status Strip
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .background(
                if (isSimMode) {
                  MaterialTheme.colorScheme.secondaryContainer.copy(
                    alpha = 0.28f + actionPulse.value * 0.22f
                  )
                } else {
                  MaterialTheme.colorScheme.surface
                }
              )
              .padding(horizontal = 14.dp, vertical = 8.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Box(
              modifier =
                Modifier.size(8.dp)
                  .graphicsLayer {
                    val s = if (isSimMode) 1f + actionPulse.value * 0.45f else 1f
                    scaleX = s
                    scaleY = s
                  }
                  .background(
                    if (isSimMode) neonMint.copy(alpha = (0.55f + breatheAlpha * 0.45f).coerceIn(0f, 1f))
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    CircleShape,
                  )
            )
            Text(
              text =
                if (isSimMode) "LIVE SIMULATION • TAP CONTROLS TO TEST"
                else "DESIGN PREVIEW • INTERACTIONS PAUSED",
              style = MaterialTheme.typography.labelSmall,
              color =
                if (isSimMode) MaterialTheme.colorScheme.secondary
                else MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Text(
            text = blueprint.sizePreset.gridLabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
          )
        }

        Box(
          modifier =
            Modifier.fillMaxWidth()
              .drawBehind {
                if (isSimMode && actionPulse.value > 0.01f) {
                  drawRect(
                    brush =
                      Brush.radialGradient(
                        colors =
                          listOf(
                            neonCyan.copy(alpha = actionPulse.value * 0.14f),
                            Color.Transparent,
                          ),
                        center = center,
                        radius = size.maxDimension * 0.65f,
                      )
                  )
                }
              }
              .padding(18.dp),
          contentAlignment = Alignment.Center,
        ) {
          Canvas(modifier = Modifier.matchParentSize()) {
            val step = 22.dp.toPx()
            var x = step / 2f
            while (x < size.width) {
              var y = step / 2f
              while (y < size.height) {
                drawCircle(
                  color =
                    if (isSimMode) {
                      neonCyan.copy(alpha = 0.12f + breatheAlpha * 0.12f + actionPulse.value * 0.18f)
                    } else {
                      dotColor.copy(alpha = 0.45f)
                    },
                  radius = 1.3.dp.toPx(),
                  center = Offset(x, y),
                )
                y += step
              }
              x += step
            }
          }

          WidgetComposePreview(
            blueprint = blueprint,
            state =
              if (isSimMode) studioState.previewState else blueprint.initialState,
            apiData = studioState.previewApiData,
            lastFetchedAt = studioState.lastApiFetchAt,
            interactive = isSimMode,
            onAction = onPreviewAction,
            modifier = Modifier.testTag("studio_live_widget_preview"),
          )
        }
      }
    }

    // Live Simulation Console (Reset, Refresh, Live State & Event Log)
    AnimatedVisibility(visible = isSimMode) {
      SimulationConsoleCard(
        blueprint = blueprint,
        studioState = studioState,
        pulseIntensity = actionPulse.value,
        onResetState = {
          haptics.confirm()
          onResetSimulationState()
        },
        onRefreshApi = {
          haptics.tap()
          onRefreshApi()
        },
      )
    }

    // Background Polling Configuration Panel for API-connected widgets
    if (blueprint.dataSource != null) {
      ApiPollingConfigCard(
        dataSource = blueprint.dataSource,
        onIntervalSelected = onPollingIntervalSelected,
      )
    }

    // Primary Export & Inspector Action Row
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Button(
        onClick = {
          haptics.confirm()
          onPinToHomeScreen()
        },
        enabled = !isGenerating,
        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("studio_pin_button"),
        shape = RoundedCornerShape(14.dp),
        colors =
          ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
          ),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.AddToHomeScreen,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text("Add to Home Screen", maxLines = 1, overflow = TextOverflow.Ellipsis)
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedButton(
          onClick = {
            haptics.tap()
            onOpenGlanceCode()
          },
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("studio_glance_code_button"),
          shape = RoundedCornerShape(14.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
        ) {
          Icon(
            imageVector = Icons.Rounded.Code,
            contentDescription = "View and export Glance Kotlin code",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("Glance Code", maxLines = 1, overflow = TextOverflow.Ellipsis)
        }

        OutlinedButton(
          onClick = {
            haptics.tap()
            onOpenInspector()
          },
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("studio_inspector_button"),
          shape = RoundedCornerShape(14.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
          Icon(
            imageVector = Icons.Rounded.Tune,
            contentDescription = "Inspect & edit widget JSON",
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("Inspect JSON", maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
      }
    }
  }
}

@Composable
private fun SimulationConsoleCard(
  blueprint: WidgetBlueprint,
  studioState: StudioUiState,
  pulseIntensity: Float,
  onResetState: () -> Unit,
  onRefreshApi: () -> Unit,
) {
  val borderGlow by
    animateColorAsState(
      targetValue =
        if (pulseIntensity > 0.1f) MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
        else MaterialTheme.colorScheme.outlineVariant,
      animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
      label = "console_border_glow",
    )

  Surface(
    color = MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(18.dp),
    border = BorderStroke(1.dp, borderGlow),
    modifier = Modifier.fillMaxWidth().testTag("studio_simulation_console"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Simulation Controls",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(
            onClick = onResetState,
            modifier = Modifier.heightIn(min = 48.dp).testTag("simulation_reset_button"),
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 12.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          ) {
            Icon(
              imageVector = Icons.Rounded.RestartAlt,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text("Reset", style = MaterialTheme.typography.labelMedium)
          }

          if (blueprint.dataSource != null) {
            OutlinedButton(
              onClick = onRefreshApi,
              enabled = !studioState.isFetchingApi,
              modifier = Modifier.heightIn(min = 48.dp).testTag("studio_refresh_api_button"),
              shape = RoundedCornerShape(12.dp),
              contentPadding = PaddingValues(horizontal = 12.dp),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
            ) {
              if (studioState.isFetchingApi) {
                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
              } else {
                Icon(
                  imageVector = Icons.Rounded.Refresh,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(16.dp),
                )
              }
              Spacer(modifier = Modifier.width(4.dp))
              Text("Fetch Data", style = MaterialTheme.typography.labelMedium)
            }
          }
        }
      }

      if (blueprint.dataSource != null) {
        val host =
          runCatching { URI(blueprint.dataSource.url).host ?: blueprint.dataSource.url }
            .getOrDefault(blueprint.dataSource.url)
        Text(
          text =
            "API: $host • ${PollingIntervalHelper.formatLabel(blueprint.dataSource.refreshIntervalMinutes)}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.primary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      if (studioState.previewState.isNotEmpty()) {
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          studioState.previewState.forEach { (key, value) ->
            val label =
              when (value) {
                is com.example.model.WidgetStateValue.BoolVal -> "$key=${value.value}"
                is com.example.model.WidgetStateValue.NumVal ->
                  "$key=${if (value.value % 1.0 == 0.0) value.value.toLong() else value.value}"
                is com.example.model.WidgetStateValue.StrVal -> "$key=${value.value}"
              }
            Surface(
              color = MaterialTheme.colorScheme.surfaceVariant,
              shape = RoundedCornerShape(8.dp),
            ) {
              Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              )
            }
          }
        }
      }

      if (studioState.simulationLog.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
          studioState.simulationLog.take(3).forEach { entry ->
            Text(
              text = "[${entry.timeLabel}] ${entry.summary}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun SizePresetRow(
  selectedSize: WidgetSizePreset,
  onSizeSelected: (WidgetSizePreset) -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    WidgetSizePreset.entries.forEach { preset ->
      val selected = preset == selectedSize
      FilterChip(
        selected = selected,
        onClick = { onSizeSelected(preset) },
        label = { Text("${preset.label} ${preset.gridLabel}") },
        modifier = Modifier.heightIn(min = 48.dp).testTag("size_chip_${preset.name}"),
        colors =
          FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
          ),
      )
    }
  }
}

@Composable
private fun ThemePresetRow(
  selectedTheme: WidgetThemePreset?,
  onThemeSelected: (WidgetThemePreset) -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    WidgetThemePreset.entries.forEach { preset ->
      val selected = preset == selectedTheme
      val swatchBg = parsePresetHex(preset.theme.backgroundColor, MaterialTheme.colorScheme.surface)
      val swatchAccent = parsePresetHex(preset.theme.accentColor, MaterialTheme.colorScheme.primary)
      val swatchBorder =
        if (preset == WidgetThemePreset.MINIMALIST_LIGHT) {
          Color(0xFFCBD5E1)
        } else {
          swatchAccent
        }
      FilterChip(
        selected = selected,
        onClick = { onThemeSelected(preset) },
        leadingIcon = {
          Box(
            modifier =
              Modifier.size(18.dp)
                .background(swatchBg, CircleShape)
                .drawBehind {
                  drawCircle(
                    color = swatchBorder,
                    style = Stroke(width = 1.5.dp.toPx()),
                  )
                },
            contentAlignment = Alignment.Center,
          ) {
            Box(
              modifier = Modifier.size(7.dp).background(swatchAccent, CircleShape)
            )
          }
        },
        label = { Text(preset.displayName) },
        modifier = Modifier.heightIn(min = 48.dp).testTag("theme_chip_${preset.name}"),
        colors =
          FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
          ),
      )
    }
  }
}

private fun parsePresetHex(hex: String, fallback: Color): Color {
  return runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(fallback)
}

@Composable
private fun GeneratingStatusCard(stage: String) {
  Surface(
    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
    shape = RoundedCornerShape(16.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      CircularProgressIndicator(
        modifier = Modifier.size(20.dp),
        strokeWidth = 2.5.dp,
        color = MaterialTheme.colorScheme.primary,
      )
      Text(
        text = stage,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )
    }
  }
}

@Composable
private fun GenerationErrorBanner(
  message: String,
  onOpenProviders: () -> Unit,
  onRetry: () -> Unit,
) {
  Surface(
    color = MaterialTheme.colorScheme.errorContainer,
    shape = RoundedCornerShape(16.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.ErrorOutline,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.error,
          modifier = Modifier.size(20.dp),
        )
        Text(
          text = message,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onErrorContainer,
          modifier = Modifier.weight(1f),
        )
      }
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(onClick = onRetry, modifier = Modifier.heightIn(min = 48.dp)) {
          Text("Retry", color = MaterialTheme.colorScheme.onErrorContainer, fontWeight = FontWeight.Bold)
        }
        TextButton(onClick = onOpenProviders, modifier = Modifier.heightIn(min = 48.dp)) {
          Text("Check Provider", color = MaterialTheme.colorScheme.primary)
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WidgetInspectorBottomSheet(
  blueprint: WidgetBlueprint,
  onDismiss: () -> Unit,
  onSaveMeta: (title: String, refreshMinutes: Int, apiUrl: String) -> Unit,
  onApplyRawJson: (String) -> Boolean,
  onShowMessage: (String) -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val clipboard = LocalClipboardManager.current

  var title by remember(blueprint.id) { mutableStateOf(blueprint.title) }
  var apiUrl by remember(blueprint.id) { mutableStateOf(blueprint.dataSource?.url.orEmpty()) }
  var refreshMinutes by remember(blueprint.id) {
    mutableIntStateOf(blueprint.dataSource?.refreshIntervalMinutes ?: 30)
  }
  var showJsonEditor by remember { mutableStateOf(false) }
  var rawJson by remember(blueprint) {
    mutableStateOf(WidgetBlueprintCodec.toJson(blueprint, pretty = true))
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("Widget Inspector", style = MaterialTheme.typography.titleLarge)
        Row {
          IconButton(
            onClick = { showJsonEditor = !showJsonEditor },
            modifier = Modifier.testTag("inspector_toggle_json_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Code,
              contentDescription = "Toggle raw JSON editor",
              tint =
                if (showJsonEditor) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          IconButton(
            onClick = {
              clipboard.setText(AnnotatedString(rawJson))
              onShowMessage("Widget JSON copied")
            },
            modifier = Modifier.testTag("inspector_copy_json_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.ContentCopy,
              contentDescription = "Copy JSON",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      if (!showJsonEditor) {
        OutlinedTextField(
          value = title,
          onValueChange = { title = it },
          label = { Text("Widget Title") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("inspector_title_input"),
        )

        if (blueprint.dataSource != null) {
          OutlinedTextField(
            value = apiUrl,
            onValueChange = { apiUrl = it },
            label = { Text("Live API Endpoint (GET JSON)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("inspector_api_url_input"),
          )

          Text(
            text = "Background Sync Cadence",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            listOf(0 to "Manual", 15 to "15m", 30 to "30m", 60 to "1h", 180 to "3h", 360 to "6h")
              .forEach { (mins, label) ->
                FilterChip(
                  selected = refreshMinutes == mins,
                  onClick = { refreshMinutes = mins },
                  label = { Text(label) },
                  modifier = Modifier.heightIn(min = 48.dp),
                )
              }
          }
        }

        Button(
          onClick = { onSaveMeta(title, refreshMinutes, apiUrl) },
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("inspector_save_button"),
        ) {
          Text("Save Widget Settings")
        }
      } else {
        OutlinedTextField(
          value = rawJson,
          onValueChange = { rawJson = it },
          label = { Text("Blueprint JSON") },
          textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
          modifier = Modifier.fillMaxWidth().heightIn(min = 240.dp, max = 380.dp).testTag("inspector_raw_json_input"),
        )

        Button(
          onClick = { onApplyRawJson(rawJson) },
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("inspector_apply_json_button"),
        ) {
          Text("Apply JSON Changes")
        }
      }

      Spacer(modifier = Modifier.height(20.dp))
    }
  }
}

@Composable
private fun StudioSubTabBar(
  activeTab: StudioSubTab,
  telemetryCount: Int,
  onSelectTab: (StudioSubTab) -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(14.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    modifier = modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(4.dp),
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      StudioSubTab.entries.forEach { tab ->
        val selected = activeTab == tab
        val bgColor by
          animateColorAsState(
            targetValue =
              if (selected) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent,
            animationSpec = tween(durationMillis = 180),
            label = "subtab_bg",
          )
        val borderColor by
          animateColorAsState(
            targetValue =
              if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
              else Color.Transparent,
            animationSpec = tween(durationMillis = 180),
            label = "subtab_border",
          )
        val icon =
          when (tab) {
            StudioSubTab.BUILDER -> Icons.Rounded.AutoAwesome
            StudioSubTab.TELEMETRY -> Icons.Rounded.Insights
          }
        val tag =
          when (tab) {
            StudioSubTab.BUILDER -> "studio_subtab_builder"
            StudioSubTab.TELEMETRY -> "studio_subtab_telemetry"
          }

        Surface(
          onClick = { onSelectTab(tab) },
          color = bgColor,
          shape = RoundedCornerShape(10.dp),
          border = BorderStroke(1.dp, borderColor),
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag(tag),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = icon,
              contentDescription = null,
              tint =
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = tab.label,
              style = MaterialTheme.typography.labelLarge,
              color =
                if (selected) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (tab == StudioSubTab.TELEMETRY && telemetryCount > 0) {
              Spacer(modifier = Modifier.width(6.dp))
              Surface(
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                shape = RoundedCornerShape(99.dp),
              ) {
                Text(
                  text = telemetryCount.toString(),
                  style =
                    MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                  color = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
              }
            }
          }
        }
      }
    }
  }
}

