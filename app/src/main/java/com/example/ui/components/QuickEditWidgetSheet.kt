package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.WidgetBlueprint
import com.example.model.WidgetCategory
import com.example.model.WidgetSizePreset
import com.example.model.WidgetThemePreset
import com.example.ui.preview.WidgetComposePreview
import com.example.ui.theme.rememberStudioHaptics

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickEditWidgetSheet(
  blueprint: WidgetBlueprint,
  onDismiss: () -> Unit,
  onSave: (WidgetBlueprint) -> Unit,
  onSaveAndReExport: (WidgetBlueprint) -> Unit,
  onOpenInStudio: (WidgetBlueprint) -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val haptics = rememberStudioHaptics()

  var title by remember(blueprint.id) { mutableStateOf(blueprint.title) }
  var description by remember(blueprint.id) { mutableStateOf(blueprint.description) }
  var category by remember(blueprint.id) { mutableStateOf(blueprint.category) }
  var sizePreset by remember(blueprint.id) { mutableStateOf(blueprint.sizePreset) }
  var theme by remember(blueprint.id) { mutableStateOf(blueprint.theme) }

  val draftBlueprint =
    blueprint.copy(
      title = title.ifBlank { blueprint.title },
      description = description,
      category = category,
      sizePreset = sizePreset,
      theme = theme,
    )
  val activeThemePreset = WidgetThemePreset.fromTheme(theme)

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
        Text("Quick Edit Widget", style = MaterialTheme.typography.titleLarge)
        TextButton(
          onClick = {
            haptics.tap()
            onOpenInStudio(draftBlueprint)
          },
          modifier = Modifier.heightIn(min = 48.dp).testTag("quick_edit_open_studio"),
        ) {
          Icon(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("AI Studio")
        }
      }

      Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        WidgetComposePreview(
          blueprint = draftBlueprint,
          state = draftBlueprint.initialState,
          apiData = emptyMap(),
          lastFetchedAt = null,
          interactive = false,
        )
      }

      OutlinedTextField(
        value = title,
        onValueChange = { title = it },
        label = { Text("Widget Title") },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().testTag("quick_edit_title_input"),
      )

      OutlinedTextField(
        value = description,
        onValueChange = { description = it },
        label = { Text("Description") },
        maxLines = 2,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().testTag("quick_edit_description_input"),
      )

      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = "Category",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          WidgetCategory.entries.forEach { cat ->
            FilterChip(
              selected = cat == category,
              onClick = {
                haptics.tick()
                category = cat
              },
              label = { Text(cat.label) },
              modifier = Modifier.heightIn(min = 48.dp).testTag("quick_edit_cat_${cat.name}"),
              colors =
                FilterChipDefaults.filterChipColors(
                  selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                  selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            )
          }
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = "Grid Size",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          WidgetSizePreset.entries.forEach { preset ->
            FilterChip(
              selected = preset == sizePreset,
              onClick = {
                haptics.tick()
                sizePreset = preset
              },
              label = { Text("${preset.label} ${preset.gridLabel}") },
              modifier = Modifier.heightIn(min = 48.dp).testTag("quick_edit_size_${preset.name}"),
              colors =
                FilterChipDefaults.filterChipColors(
                  selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                  selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            )
          }
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = "Theme Preset",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          WidgetThemePreset.entries.forEach { preset ->
            val bg = parseColorHex(preset.theme.backgroundColor, MaterialTheme.colorScheme.surface)
            val accent = parseColorHex(preset.theme.accentColor, MaterialTheme.colorScheme.primary)
            val border =
              if (preset == WidgetThemePreset.MINIMALIST_LIGHT) Color(0xFFCBD5E1) else accent
            FilterChip(
              selected = preset == activeThemePreset,
              onClick = {
                haptics.tick()
                theme = preset.theme
              },
              leadingIcon = {
                Box(
                  modifier =
                    Modifier.size(18.dp)
                      .background(bg, CircleShape)
                      .drawBehind {
                        drawCircle(color = border, style = Stroke(width = 1.5.dp.toPx()))
                      },
                  contentAlignment = Alignment.Center,
                ) {
                  Box(modifier = Modifier.size(7.dp).background(accent, CircleShape))
                }
              },
              label = { Text(preset.displayName) },
              modifier = Modifier.heightIn(min = 48.dp).testTag("quick_edit_theme_${preset.name}"),
              colors =
                FilterChipDefaults.filterChipColors(
                  selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                  selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedButton(
          onClick = {
            haptics.confirm()
            onSave(draftBlueprint)
          },
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("quick_edit_save_button"),
          shape = RoundedCornerShape(14.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
          Text("Save")
        }
        Button(
          onClick = {
            haptics.confirm()
            onSaveAndReExport(draftBlueprint)
          },
          modifier = Modifier.weight(1.4f).heightIn(min = 48.dp).testTag("quick_edit_repin_button"),
          shape = RoundedCornerShape(14.dp),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.AddToHomeScreen,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("Save & Re-Export", maxLines = 1)
        }
      }

      Spacer(modifier = Modifier.height(16.dp))
    }
  }
}

private fun parseColorHex(hex: String, fallback: Color): Color {
  return runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(fallback)
}
