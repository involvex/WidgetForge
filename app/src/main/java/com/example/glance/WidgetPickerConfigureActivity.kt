package com.example.glance

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.MainActivity
import com.example.data.WidgetRepository
import com.example.model.PrebuiltTemplateCatalog
import com.example.model.PrebuiltWidgetTemplate
import com.example.model.WidgetBlueprint
import com.example.model.WidgetSizePreset
import com.example.ui.theme.WidgetForgeTheme
import kotlinx.coroutines.launch

class WidgetPickerConfigureActivity : ComponentActivity() {

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setResult(RESULT_CANCELED)

    val appWidgetId =
      intent?.extras?.getInt(
        AppWidgetManager.EXTRA_APPWIDGET_ID,
        AppWidgetManager.INVALID_APPWIDGET_ID,
      ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

    if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
      finish()
      return
    }

    val repository = WidgetRepository.getInstance(applicationContext)
    val providerClassName =
      AppWidgetManager.getInstance(this).getAppWidgetInfo(appWidgetId)?.provider?.className
    val resolvedSlotClass = slotClassForProvider(providerClassName)

    setContent {
      WidgetForgeTheme {
        val blueprints by
          repository.observeSavedBlueprints().collectAsStateWithLifecycle(initialValue = emptyList())
        val scope = rememberCoroutineScope()

        WidgetPickerScreen(
          blueprints = blueprints,
          templates = PrebuiltTemplateCatalog.ALL_TEMPLATES,
          resolvedSlotClass = resolvedSlotClass,
          onSelectBlueprint = { blueprint ->
            scope.launch { bindAndFinish(repository, appWidgetId, blueprint) }
          },
          onSelectTemplate = { template ->
            scope.launch {
              val saved = repository.getSavedBlueprints()
              val blueprint =
                PrebuiltTemplateCatalog.resolveSavedOrInstantiate(
                  template = template,
                  saved = saved,
                )
              repository.saveBlueprint(blueprint)
              bindAndFinish(repository, appWidgetId, blueprint)
            }
          },
          onOpenStudio = {
            startActivity(Intent(this, MainActivity::class.java))
            finish()
          },
        )
      }
    }
  }

  private suspend fun bindAndFinish(
    repository: WidgetRepository,
    appWidgetId: Int,
    blueprint: WidgetBlueprint,
  ) {
    val providerClassName =
      AppWidgetManager.getInstance(this).getAppWidgetInfo(appWidgetId)?.provider?.className
    val slotClass = resolvePickerSlotClass(providerClassName, blueprint.sizePreset)
    val existing = repository.getPinnedRuntime(appWidgetId)
    val preserveState = existing != null && existing.blueprint.id == blueprint.id
    val apiData =
      when {
        preserveState -> existing.apiData
        blueprint.dataSource != null ->
          repository.fetchPreviewApiData(blueprint).getOrDefault(emptyMap())
        else -> emptyMap()
      }
    repository.reconfigurePinnedInstance(
      appWidgetId = appWidgetId,
      blueprint = blueprint,
      slotClass = slotClass,
      initialApiData = apiData,
    )
    val glanceId = GlanceAppWidgetManager(this).getGlanceIdBy(appWidgetId)
    ForgeGlanceWidget(slotClass = slotClass).update(this, glanceId)
    WidgetSyncWorker.schedulePinnedWidgetWork(
      context = this,
      appWidgetId = appWidgetId,
      blueprint = blueprint,
      slotClass = slotClass,
    )
    val resultValue = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
    setResult(RESULT_OK, resultValue)
    finish()
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WidgetPickerScreen(
  blueprints: List<WidgetBlueprint>,
  templates: List<PrebuiltWidgetTemplate>,
  resolvedSlotClass: String?,
  onSelectBlueprint: (WidgetBlueprint) -> Unit,
  onSelectTemplate: (PrebuiltWidgetTemplate) -> Unit,
  onOpenStudio: () -> Unit,
) {
  Scaffold(
    contentWindowInsets = WindowInsets.safeDrawing,
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      TopAppBar(
        title = { Text("Choose a Widget", style = MaterialTheme.typography.titleLarge) },
        colors =
          TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            titleContentColor = MaterialTheme.colorScheme.onBackground,
          ),
      )
    },
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      if (blueprints.isEmpty()) {
        item(key = "picker_empty_intro") {
          Column(
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Icon(
              imageVector = Icons.Rounded.Widgets,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
              text = "No saved widgets yet",
              style = MaterialTheme.typography.titleMedium,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = "Place a ready-made layout below, or open Studio to create one.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(
              onClick = onOpenStudio,
              modifier = Modifier.testTag("picker_open_studio_button"),
            ) {
              Text("Open Studio")
            }
          }
        }
      } else {
        item(key = "picker_saved_header") {
          Text(
            text = "Saved widgets",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        items(blueprints, key = { it.id }) { blueprint ->
          PickerChoiceCard(
            title = blueprint.title,
            description = blueprint.description,
            sizeLabel = pickerSizeLabel(blueprint.sizePreset, resolvedSlotClass),
            testTag = "picker_widget_card_${blueprint.id}",
            onClick = { onSelectBlueprint(blueprint) },
          )
        }
      }

      item(key = "picker_templates_header") {
        Text(
          text = "Ready layouts",
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      items(templates, key = { "template_${it.id}" }) { template ->
        val blueprint = template.createBlueprint()
        PickerChoiceCard(
          title = template.title,
          description = template.subtitle,
          sizeLabel = pickerSizeLabel(blueprint.sizePreset, resolvedSlotClass),
          testTag = "picker_template_card_${template.id}",
          onClick = { onSelectTemplate(template) },
        )
      }
    }
  }
}

internal fun pickerSizeLabel(
  size: WidgetSizePreset,
  resolvedSlotClass: String?,
): String {
  val base = size.gridLabel
  if (resolvedSlotClass == null || isBlueprintCompatibleWithSlot(size, resolvedSlotClass)) {
    return base
  }
  return "$base · other slot"
}

@Composable
private fun PickerChoiceCard(
  title: String,
  description: String,
  sizeLabel: String,
  testTag: String,
  onClick: () -> Unit,
) {
  Card(
    onClick = onClick,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    modifier = Modifier.fillMaxWidth().testTag(testTag),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = description,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Text(
        text = sizeLabel,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 12.dp),
      )
    }
  }
}
