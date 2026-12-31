package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.WidgetBlueprint
import com.example.model.WidgetBlueprintCodec
import com.example.model.WidgetCategory
import com.example.ui.components.QuickEditWidgetSheet
import com.example.ui.preview.WidgetComposePreview
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.rememberStudioHaptics

@Composable
fun LibraryScreen(
  blueprints: List<WidgetBlueprint>,
  pinnedCounts: Map<String, Int>,
  onOpenInStudio: (WidgetBlueprint) -> Unit,
  onOpenGlanceCode: (WidgetBlueprint) -> Unit,
  onQuickUpdate: (WidgetBlueprint, Boolean) -> Unit,
  onPinToHomeScreen: (WidgetBlueprint) -> Unit,
  onDuplicate: (WidgetBlueprint) -> Unit,
  onDelete: (WidgetBlueprint) -> Unit,
  onImportJson: (String) -> Boolean,
  onGoToStudio: () -> Unit,
  onGoToTemplates: () -> Unit,
  onShowMessage: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val clipboard = LocalClipboardManager.current
  val haptics = rememberStudioHaptics()

  var searchQuery by rememberSaveable { mutableStateOf("") }
  var selectedCategory by rememberSaveable { mutableStateOf<WidgetCategory?>(null) }
  var showImportDialog by remember { mutableStateOf(false) }
  var importJsonText by remember { mutableStateOf("") }
  var exportTarget by remember { mutableStateOf<WidgetBlueprint?>(null) }
  var quickEditTarget by remember { mutableStateOf<WidgetBlueprint?>(null) }
  var deleteTarget by remember { mutableStateOf<WidgetBlueprint?>(null) }

  val categoryCounts =
    remember(blueprints) { blueprints.groupingBy { it.category }.eachCount() }

  val filteredBlueprints =
    remember(blueprints, searchQuery, selectedCategory) {
      val q = searchQuery.trim().lowercase()
      blueprints.filter { bp ->
        val matchesCategory = selectedCategory == null || bp.category == selectedCategory
        val matchesQuery =
          q.isEmpty() ||
            bp.title.lowercase().contains(q) ||
            bp.description.lowercase().contains(q) ||
            bp.prompt.lowercase().contains(q) ||
            bp.category.label.lowercase().contains(q) ||
            bp.sizePreset.label.lowercase().contains(q) ||
            bp.sizePreset.gridLabel.lowercase().contains(q) ||
            bp.dataSource?.url?.lowercase()?.contains(q) == true
        matchesCategory && matchesQuery
      }
    }

  val openJsonLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        val text =
          runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
          }.getOrNull()
        if (!text.isNullOrBlank()) {
          onImportJson(text)
        } else {
          onShowMessage("Could not read selected JSON file")
        }
      }
    }

  val saveJsonLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) {
      uri ->
      val target = exportTarget
      if (uri != null && target != null) {
        val json = WidgetBlueprintCodec.toJson(target, pretty = true)
        val saved =
          runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
              out.write(json.toByteArray(Charsets.UTF_8))
            }
          }.isSuccess
        onShowMessage(if (saved) "Saved ${target.title}.json" else "Failed to save file")
        exportTarget = null
      }
    }

  Column(modifier = modifier.fillMaxSize()) {
    // Header
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text("Widget Library", style = MaterialTheme.typography.headlineSmall)
        Text(
          text =
            if (filteredBlueprints.size == blueprints.size) {
              "${blueprints.size} saved • Quick edit or re-export"
            } else {
              "Showing ${filteredBlueprints.size} of ${blueprints.size} saved"
            },
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      OutlinedButton(
        onClick = {
          haptics.tap()
          showImportDialog = true
        },
        modifier = Modifier.heightIn(min = 48.dp).testTag("library_import_json_button"),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      ) {
        Icon(
          imageVector = Icons.Rounded.FileUpload,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text("Import JSON")
      }
    }

    if (blueprints.isNotEmpty()) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedTextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          modifier = Modifier.fillMaxWidth().testTag("library_search_input"),
          placeholder = {
            Text(
              "Search saved widgets by title, prompt, or API…",
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          },
          leadingIcon = {
            Icon(
              imageVector = Icons.Rounded.Search,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          },
          trailingIcon = {
            if (searchQuery.isNotEmpty()) {
              IconButton(
                onClick = {
                  haptics.tick()
                  searchQuery = ""
                },
                modifier = Modifier.testTag("library_clear_search"),
              ) {
                Icon(imageVector = Icons.Rounded.Clear, contentDescription = "Clear search")
              }
            }
          },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedBorderColor = MaterialTheme.colorScheme.primary,
              unfocusedBorderColor = MaterialTheme.colorScheme.outline,
              focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
              unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            ),
        )

        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          FilterChip(
            selected = selectedCategory == null,
            onClick = {
              haptics.tick()
              selectedCategory = null
            },
            label = { Text("All (${blueprints.size})") },
            modifier = Modifier.heightIn(min = 48.dp).testTag("library_cat_ALL"),
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
              ),
          )
          WidgetCategory.entries.forEach { category ->
            val count = categoryCounts[category] ?: 0
            val labelText = if (count > 0) "${category.label} ($count)" else category.label
            FilterChip(
              selected = selectedCategory == category,
              onClick = {
                haptics.tick()
                selectedCategory = if (selectedCategory == category) null else category
              },
              label = { Text(labelText) },
              modifier = Modifier.heightIn(min = 48.dp).testTag("library_cat_${category.name}"),
              colors =
                FilterChipDefaults.filterChipColors(
                  selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                  selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            )
          }
        }
      }
      Spacer(modifier = Modifier.height(6.dp))
    }

    if (blueprints.isEmpty()) {
      Box(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        contentAlignment = Alignment.Center,
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Widgets,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(44.dp),
          )
          Text("Your library is empty", style = MaterialTheme.typography.titleLarge)
          Text(
            text = "Place a ready-made layout, generate a widget in Studio, or import JSON.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(modifier = Modifier.height(6.dp))
          Button(
            onClick = {
              haptics.tap()
              onGoToTemplates()
            },
            modifier = Modifier.heightIn(min = 48.dp).testTag("library_empty_go_templates"),
          ) {
            Icon(
              imageVector = Icons.Rounded.DashboardCustomize,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Browse Templates")
          }
          OutlinedButton(
            onClick = {
              haptics.tap()
              onGoToStudio()
            },
            modifier = Modifier.heightIn(min = 48.dp).testTag("library_empty_go_studio"),
          ) {
            Icon(
              imageVector = Icons.Rounded.AutoAwesome,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Create First Widget")
          }
        }
      }
    } else if (filteredBlueprints.isEmpty()) {
      Box(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        contentAlignment = Alignment.Center,
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(40.dp),
          )
          Text("No matching widgets", style = MaterialTheme.typography.titleMedium)
          Text(
            text = "Try a different keyword or clear the active category filter.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedButton(
            onClick = {
              haptics.tick()
              searchQuery = ""
              selectedCategory = null
            },
            modifier = Modifier.heightIn(min = 48.dp).testTag("library_clear_filters_button"),
            shape = RoundedCornerShape(14.dp),
          ) {
            Text("Clear Filters")
          }
        }
      }
    } else {
      BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val columns = if (maxWidth >= 680.dp) 2 else 1
        LazyVerticalGrid(
          columns = GridCells.Fixed(columns),
          contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.spacedBy(14.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
          modifier = Modifier.fillMaxSize(),
        ) {
          items(filteredBlueprints, key = { it.id }) { blueprint ->
            val pinCount = pinnedCounts[blueprint.id] ?: 0
            LibraryWidgetCard(
              blueprint = blueprint,
              pinCount = pinCount,
              onQuickEdit = {
                haptics.tap()
                quickEditTarget = blueprint
              },
              onOpenInStudio = {
                haptics.tap()
                onOpenInStudio(blueprint)
              },
              onOpenGlanceCode = {
                haptics.tap()
                onOpenGlanceCode(blueprint)
              },
              onPin = {
                haptics.confirm()
                onPinToHomeScreen(blueprint)
              },
              onExport = {
                haptics.tap()
                exportTarget = blueprint
              },
              onDuplicate = {
                haptics.tick()
                onDuplicate(blueprint)
              },
              onDelete = {
                haptics.tap()
                deleteTarget = blueprint
              },
            )
          }
        }
      }
    }
  }

  if (showImportDialog) {
    AlertDialog(
      onDismissRequest = { showImportDialog = false },
      title = { Text("Import Widget JSON") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          OutlinedButton(
            onClick = {
              showImportDialog = false
              openJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("import_pick_file_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.FileUpload,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Pick .json File")
          }
          OutlinedTextField(
            value = importJsonText,
            onValueChange = { importJsonText = it },
            label = { Text("Or paste widget JSON") },
            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
            modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp, max = 240.dp).testTag("import_paste_json_input"),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            if (onImportJson(importJsonText)) {
              importJsonText = ""
              showImportDialog = false
            }
          },
          enabled = importJsonText.isNotBlank(),
          modifier = Modifier.heightIn(min = 48.dp).testTag("import_confirm_button"),
        ) {
          Text("Import")
        }
      },
      dismissButton = {
        TextButton(
          onClick = { showImportDialog = false },
          modifier = Modifier.heightIn(min = 48.dp),
        ) {
          Text("Cancel")
        }
      },
    )
  }

  exportTarget?.let { target ->
    AlertDialog(
      onDismissRequest = { exportTarget = null },
      title = { Text("Export \"${target.title}\"") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = "Share or back up this widget as a portable JSON template.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedButton(
            onClick = {
              val json = WidgetBlueprintCodec.toJson(target, pretty = true)
              clipboard.setText(AnnotatedString(json))
              onShowMessage("Copied JSON to clipboard")
              exportTarget = null
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("export_copy_button"),
          ) {
            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Copy JSON")
          }
          OutlinedButton(
            onClick = {
              val json = WidgetBlueprintCodec.toJson(target, pretty = true)
              val shareIntent =
                Intent(Intent.ACTION_SEND).apply {
                  type = "text/plain"
                  putExtra(Intent.EXTRA_SUBJECT, "${target.title} Widget Template")
                  putExtra(Intent.EXTRA_TEXT, json)
                }
              context.startActivity(Intent.createChooser(shareIntent, "Share Widget JSON"))
              exportTarget = null
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("export_share_button"),
          ) {
            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Share via System Sheet")
          }
          Button(
            onClick = {
              val safeName =
                target.title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
                  .ifBlank { "widget" }
              saveJsonLauncher.launch("$safeName.json")
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("export_save_file_button"),
          ) {
            Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Save .json File")
          }
          OutlinedButton(
            onClick = {
              val chosen = target
              exportTarget = null
              onOpenGlanceCode(chosen)
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("export_view_glance_code_button"),
          ) {
            Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("View & Export Glance Kotlin")
          }
        }
      },
      confirmButton = {
        TextButton(
          onClick = { exportTarget = null },
          modifier = Modifier.heightIn(min = 48.dp),
        ) {
          Text("Close")
        }
      },
    )
  }
  quickEditTarget?.let { target ->
    QuickEditWidgetSheet(
      blueprint = target,
      onDismiss = { quickEditTarget = null },
      onSave = { updated ->
        onQuickUpdate(updated, false)
        quickEditTarget = null
      },
      onSaveAndReExport = { updated ->
        onQuickUpdate(updated, true)
        quickEditTarget = null
      },
      onOpenInStudio = { updated ->
        onQuickUpdate(updated, false)
        quickEditTarget = null
        onOpenInStudio(updated)
      },
    )
  }

  deleteTarget?.let { target ->
    val pinnedCount = pinnedCounts[target.id] ?: 0
    AlertDialog(
      onDismissRequest = { deleteTarget = null },
      title = { Text("Delete \"${target.title}\"?") },
      text = {
        Text(
          text =
            if (pinnedCount > 0) {
              "This removes the saved widget from your library, unpins $pinnedCount home-screen instance(s), and stops their background refresh."
            } else {
              "This removes the saved widget blueprint from your local library."
            },
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      },
      confirmButton = {
        Button(
          onClick = {
            haptics.confirm()
            onDelete(target)
            deleteTarget = null
          },
          modifier = Modifier.heightIn(min = 48.dp).testTag("library_confirm_delete_button"),
        ) {
          Text("Delete")
        }
      },
      dismissButton = {
        TextButton(
          onClick = { deleteTarget = null },
          modifier = Modifier.heightIn(min = 48.dp),
        ) {
          Text("Cancel")
        }
      },
    )
  }
}

@Composable
private fun LibraryWidgetCard(
  blueprint: WidgetBlueprint,
  pinCount: Int,
  onQuickEdit: () -> Unit,
  onOpenInStudio: () -> Unit,
  onOpenGlanceCode: () -> Unit,
  onPin: () -> Unit,
  onExport: () -> Unit,
  onDuplicate: () -> Unit,
  onDelete: () -> Unit,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    shape = RoundedCornerShape(20.dp),
    modifier = Modifier.fillMaxWidth().testTag("library_card_${blueprint.id}"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = blueprint.title,
              style = MaterialTheme.typography.titleMedium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = blueprint.description,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(8.dp),
          ) {
            Text(
              text = blueprint.sizePreset.gridLabel,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }
        }

        Row(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(8.dp),
          ) {
            Text(
              text = blueprint.category.label,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }
          if (pinCount > 0) {
            Surface(
              color = MaterialTheme.colorScheme.secondaryContainer,
              shape = RoundedCornerShape(8.dp),
            ) {
              Text(
                text = "Pinned ×$pinCount",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              )
            }
          }
          if (blueprint.dataSource != null) {
            Surface(
              color = MaterialTheme.colorScheme.surfaceVariant,
              shape = RoundedCornerShape(8.dp),
            ) {
              Text(
                text = "Live API",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              )
            }
          }
        }
      }

      Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        WidgetComposePreview(
          blueprint = blueprint,
          state = blueprint.initialState,
          apiData = emptyMap(),
          lastFetchedAt = null,
          interactive = false,
        )
      }

      if (blueprint.prompt.isNotBlank()) {
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant,
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = "\"${blueprint.prompt}\"",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Button(
          onClick = onPin,
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("library_pin_${blueprint.id}"),
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(horizontal = 12.dp),
        ) {
          Icon(Icons.AutoMirrored.Rounded.AddToHomeScreen, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(if (pinCount > 0) "Re-Pin" else "Pin", maxLines = 1)
        }

        OutlinedButton(
          onClick = onQuickEdit,
          modifier =
            Modifier.weight(1f).heightIn(min = 48.dp).testTag("library_quick_edit_${blueprint.id}"),
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(horizontal = 12.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
          Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Quick Edit", maxLines = 1)
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        TextButton(
          onClick = onOpenInStudio,
          modifier = Modifier.heightIn(min = 48.dp).testTag("library_edit_${blueprint.id}"),
        ) {
          Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Open in Studio")
        }

        Row {
          IconButton(
            onClick = onOpenGlanceCode,
            modifier = Modifier.testTag("library_code_${blueprint.id}"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Code,
              contentDescription = "View Glance Kotlin code",
              tint = MaterialTheme.colorScheme.primary,
            )
          }
          IconButton(
            onClick = onExport,
            modifier = Modifier.testTag("library_export_${blueprint.id}"),
          ) {
            Icon(Icons.Rounded.FileDownload, contentDescription = "Export JSON")
          }
          IconButton(
            onClick = onDuplicate,
            modifier = Modifier.testTag("library_duplicate_${blueprint.id}"),
          ) {
            Icon(Icons.Rounded.ContentCopy, contentDescription = "Duplicate widget")
          }
          IconButton(
            onClick = onDelete,
            modifier = Modifier.testTag("library_delete_${blueprint.id}"),
          ) {
            Icon(
              Icons.Rounded.DeleteOutline,
              contentDescription = "Delete widget",
              tint = MaterialTheme.colorScheme.error,
            )
          }
        }
      }
    }
  }
}
