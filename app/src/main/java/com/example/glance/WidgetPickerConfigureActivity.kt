package com.example.glance

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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

    setContent {
      WidgetForgeTheme {
        val blueprints by
          repository.observeSavedBlueprints().collectAsStateWithLifecycle(initialValue = emptyList())
        val scope = rememberCoroutineScope()

        WidgetPickerScreen(
          blueprints = blueprints,
          onSelect = { blueprint ->
            scope.launch {
              val slotClass =
                when (blueprint.sizePreset) {
                  WidgetSizePreset.COMPACT_2X2 -> CompactWidgetReceiver::class.java.name
                  WidgetSizePreset.WIDE_4X2 -> WideWidgetReceiver::class.java.name
                  WidgetSizePreset.LARGE_4X4 -> LargeWidgetReceiver::class.java.name
                }
              val apiData =
                if (blueprint.dataSource != null) {
                  repository.fetchPreviewApiData(blueprint).getOrDefault(emptyMap())
                } else {
                  emptyMap()
                }
              repository.bindPinnedInstance(
                appWidgetId = appWidgetId,
                blueprint = blueprint,
                slotClass = slotClass,
                initialRuntimeState = blueprint.initialState,
                initialApiData = apiData,
              )
              val glanceId = GlanceAppWidgetManager(this@WidgetPickerConfigureActivity).getGlanceIdBy(appWidgetId)
              ForgeGlanceWidget(slotClass = slotClass).update(this@WidgetPickerConfigureActivity, glanceId)
              if (blueprint.dataSource != null && blueprint.dataSource.refreshIntervalMinutes > 0) {
                WidgetSyncWorker.schedulePeriodic(
                  this@WidgetPickerConfigureActivity,
                  blueprint.dataSource.refreshIntervalMinutes.toLong(),
                )
              }
              val resultValue =
                Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
              setResult(RESULT_OK, resultValue)
              finish()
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
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WidgetPickerScreen(
  blueprints: List<WidgetBlueprint>,
  onSelect: (WidgetBlueprint) -> Unit,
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
    if (blueprints.isEmpty()) {
      Box(
        modifier = Modifier.fillMaxSize().padding(innerPadding).padding(24.dp),
        contentAlignment = Alignment.Center,
      ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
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
            text = "Generate your first widget in WidgetForge Studio, then place it here.",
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
      LazyColumn(
        modifier = Modifier.fillMaxSize().padding(innerPadding),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        items(blueprints, key = { it.id }) { blueprint ->
          Card(
            onClick = { onSelect(blueprint) },
            colors =
              CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth().testTag("picker_widget_card_${blueprint.id}"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(16.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = blueprint.title,
                  style = MaterialTheme.typography.titleMedium,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                  text = blueprint.description,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Text(
                text = blueprint.sizePreset.gridLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 12.dp),
              )
            }
          }
        }
      }
    }
  }
}
