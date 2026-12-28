package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DashboardCustomize
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.firebase.configureAppCheck
import com.example.ui.screens.GlanceCodeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.ProvidersScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.screens.TemplatesScreen
import com.example.ui.theme.WidgetForgeTheme
import com.example.ui.viewmodel.WidgetForgeViewModel

enum class AppTab(
  val label: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
) {
  STUDIO("Studio", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_studio"),
  TEMPLATES("Templates", Icons.Rounded.DashboardCustomize, Icons.Outlined.DashboardCustomize, "nav_templates"),
  LIBRARY("Library", Icons.Rounded.Widgets, Icons.Outlined.Widgets, "nav_library"),
  PROVIDERS("Providers", Icons.Rounded.Hub, Icons.Outlined.Hub, "nav_providers"),
}

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    // Configure Firebase App Check with launch intent before UI or ViewModels
    configureAppCheck(this, intent)

    enableEdgeToEdge()
    setContent {
      WidgetForgeTheme {
        WidgetForgeApp()
      }
    }
  }
}

@Composable
fun WidgetForgeApp(viewModel: WidgetForgeViewModel = viewModel()) {
  var currentTab by rememberSaveable { mutableStateOf(AppTab.STUDIO) }
  val studioState by viewModel.studioState.collectAsStateWithLifecycle()
  val savedBlueprints by viewModel.savedBlueprints.collectAsStateWithLifecycle()
  val pinnedCounts by viewModel.pinnedCounts.collectAsStateWithLifecycle()
  val providerSettings by viewModel.providerSettings.collectAsStateWithLifecycle()
  val providerTests by viewModel.providerTests.collectAsStateWithLifecycle()
  val telemetryRecords by viewModel.telemetryRecords.collectAsStateWithLifecycle()
  val telemetrySummary by viewModel.telemetrySummary.collectAsStateWithLifecycle()

  val snackbarHostState = remember { SnackbarHostState() }

  LaunchedEffect(studioState.snackbarMessage) {
    val msg = studioState.snackbarMessage
    if (msg != null) {
      snackbarHostState.showSnackbar(msg)
      viewModel.consumeSnackbar()
    }
  }

  val codeViewerBlueprint = studioState.codeViewerBlueprint

  if (currentTab != AppTab.STUDIO && codeViewerBlueprint == null) {
    BackHandler { currentTab = AppTab.STUDIO }
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useRail = maxWidth >= 720.dp

    Scaffold(
      modifier = Modifier.fillMaxSize(),
      containerColor = MaterialTheme.colorScheme.background,
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      bottomBar = {
        if (!useRail && codeViewerBlueprint == null) {
          NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
            AppTab.entries.forEach { tab ->
              val selected = currentTab == tab
              NavigationBarItem(
                selected = selected,
                onClick = { currentTab = tab },
                icon = {
                  Icon(
                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                    contentDescription = tab.label,
                  )
                },
                label = { Text(tab.label) },
                modifier = Modifier.testTag(tab.testTag),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        if (useRail && codeViewerBlueprint == null) {
          NavigationRail(
            containerColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxHeight(),
          ) {
            AppTab.entries.forEach { tab ->
              val selected = currentTab == tab
              NavigationRailItem(
                selected = selected,
                onClick = { currentTab = tab },
                icon = {
                  Icon(
                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                    contentDescription = tab.label,
                  )
                },
                label = { Text(tab.label) },
                modifier = Modifier.testTag(tab.testTag),
              )
            }
          }
        }

        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
          if (codeViewerBlueprint != null) {
            GlanceCodeScreen(
              blueprint = codeViewerBlueprint,
              onBack = viewModel::closeGlanceCode,
              onShowMessage = viewModel::showSnackbar,
            )
          } else {
            when (currentTab) {
              AppTab.STUDIO ->
                StudioScreen(
                  studioState = studioState,
                  providerSettings = providerSettings,
                  telemetrySummary = telemetrySummary,
                  telemetryRecords = telemetryRecords,
                  onPromptChanged = viewModel::onPromptChanged,
                  onRefineChanged = viewModel::onRefineChanged,
                  onSizeSelected = viewModel::onPreferredSizeSelected,
                  onThemeSelected = viewModel::onThemePresetSelected,
                  onGenerate = viewModel::generateFromPrompt,
                  onRefine = viewModel::refineActiveWidget,
                  onClearWidget = viewModel::clearActiveWidget,
                  onPreviewAction = viewModel::dispatchPreviewAction,
                  onRefreshApi = viewModel::refreshPreviewApi,
                  onPollingIntervalSelected = viewModel::updatePollingInterval,
                  onToggleSimulationMode = viewModel::setSimulationMode,
                  onResetSimulationState = viewModel::resetSimulationState,
                  onPinToHomeScreen = viewModel::pinActiveWidgetToHomeScreen,
                  onOpenGlanceCode = {
                    studioState.activeBlueprint?.let(viewModel::openGlanceCode)
                  },
                  onOpenProviders = { currentTab = AppTab.PROVIDERS },
                  onOpenTemplates = { currentTab = AppTab.TEMPLATES },
                  onToggleInspector = viewModel::setInspectorVisible,
                  onSaveMeta = viewModel::updateBlueprintMetadata,
                  onApplyRawJson = viewModel::applyRawJsonUpdate,
                  onRunSyncProbe = viewModel::runTelemetrySyncProbe,
                  onClearTelemetry = viewModel::clearTelemetry,
                  onShowMessage = viewModel::showSnackbar,
                )

              AppTab.TEMPLATES ->
                TemplatesScreen(
                  onUsePrebuiltTemplate = { template ->
                    viewModel.usePrebuiltTemplate(template)
                    currentTab = AppTab.STUDIO
                  },
                  onPinPrebuiltTemplate = { template ->
                    viewModel.pinPrebuiltTemplate(template)
                  },
                  onPrefillPrompt = { template ->
                    viewModel.prefillPromptFromTemplate(template)
                    currentTab = AppTab.STUDIO
                  },
                  onPrefillAndGenerate = { template ->
                    viewModel.generateFromTemplate(template)
                    currentTab = AppTab.STUDIO
                  },
                )

              AppTab.LIBRARY ->
                LibraryScreen(
                  blueprints = savedBlueprints,
                  pinnedCounts = pinnedCounts,
                  onOpenInStudio = { bp ->
                    viewModel.loadBlueprintIntoStudio(bp)
                    currentTab = AppTab.STUDIO
                  },
                  onOpenGlanceCode = viewModel::openGlanceCode,
                  onQuickUpdate = viewModel::quickUpdateBlueprint,
                  onPinToHomeScreen = { bp -> viewModel.pinBlueprintToHomeScreen(bp) },
                  onDuplicate = viewModel::duplicateBlueprint,
                  onDelete = viewModel::deleteBlueprint,
                  onImportJson = { raw ->
                    val ok = viewModel.importBlueprintJson(raw, openInStudio = true)
                    if (ok) currentTab = AppTab.STUDIO
                    ok
                  },
                  onGoToStudio = { currentTab = AppTab.STUDIO },
                  onGoToTemplates = { currentTab = AppTab.TEMPLATES },
                  onShowMessage = viewModel::showSnackbar,
                )

              AppTab.PROVIDERS ->
                ProvidersScreen(
                  settings = providerSettings,
                  testStatuses = providerTests,
                  onSelectProvider = viewModel::selectProvider,
                  onSaveProfile = viewModel::saveProviderProfile,
                  onTestProvider = viewModel::testProvider,
                )
            }
          }
        }
      }
    }
  }
}
