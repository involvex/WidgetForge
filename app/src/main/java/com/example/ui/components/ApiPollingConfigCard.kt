package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.PollingIntervalHelper
import com.example.model.PollingUnit
import com.example.model.WidgetDataSource
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.rememberStudioHaptics
import java.net.URI

@Composable
fun ApiPollingConfigCard(
  dataSource: WidgetDataSource,
  onIntervalSelected: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val haptics = rememberStudioHaptics()
  val currentMinutes = dataSource.refreshIntervalMinutes
  val isPreset = currentMinutes in PollingIntervalHelper.PRESET_MINUTES
  var customExpanded by remember { mutableStateOf(!isPreset) }
  var customText by remember {
    mutableStateOf(
      if (currentMinutes > 0 && currentMinutes % 60 == 0 && currentMinutes >= 60) {
        (currentMinutes / 60).toString()
      } else {
        currentMinutes.coerceAtLeast(PollingIntervalHelper.MIN_PERIODIC_MINUTES).toString()
      }
    )
  }
  var customUnit by remember {
    mutableStateOf(
      if (currentMinutes >= 60 && currentMinutes % 60 == 0) PollingUnit.HOURS
      else PollingUnit.MINUTES
    )
  }

  LaunchedEffect(currentMinutes) {
    if (!isPreset) {
      customExpanded = true
      if (currentMinutes >= 60 && currentMinutes % 60 == 0) {
        customUnit = PollingUnit.HOURS
        customText = (currentMinutes / 60).toString()
      } else if (currentMinutes > 0) {
        customUnit = PollingUnit.MINUTES
        customText = currentMinutes.toString()
      }
    }
  }

  val host =
    remember(dataSource.url) {
      runCatching { URI(dataSource.url).host ?: dataSource.url }.getOrDefault(dataSource.url)
    }

  val parsedInput = customText.trim().toIntOrNull()
  val belowMinWarning =
    parsedInput != null &&
      parsedInput > 0 &&
      customUnit == PollingUnit.MINUTES &&
      parsedInput < PollingIntervalHelper.MIN_PERIODIC_MINUTES

  Surface(
    color = MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(18.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    modifier = modifier.fillMaxWidth().testTag("studio_polling_config_card"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          modifier = Modifier.weight(1f),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Schedule,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
          )
          Column {
            Text(
              text = "Background Polling",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = "API: $host",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
        Surface(
          color = MaterialTheme.colorScheme.primaryContainer,
          shape = RoundedCornerShape(8.dp),
        ) {
          Text(
            text = PollingIntervalHelper.formatLabel(currentMinutes),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier =
              Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                .testTag("polling_current_badge"),
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        PollingIntervalHelper.PRESET_MINUTES.forEach { presetMins ->
          val label =
            when (presetMins) {
              0 -> "Manual"
              15 -> "15 mins"
              30 -> "30 mins"
              60 -> "1 hour"
              180 -> "3 hours"
              360 -> "6 hours"
              else -> "${presetMins}m"
            }
          FilterChip(
            selected = currentMinutes == presetMins && !customExpanded,
            onClick = {
              haptics.tick()
              customExpanded = false
              onIntervalSelected(presetMins)
            },
            label = { Text(label) },
            modifier = Modifier.heightIn(min = 48.dp).testTag("polling_preset_$presetMins"),
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
              ),
          )
        }

        FilterChip(
          selected = customExpanded || !isPreset,
          onClick = {
            haptics.tick()
            customExpanded = !customExpanded
          },
          leadingIcon = {
            Icon(
              imageVector = Icons.Rounded.Tune,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
          },
          label = { Text("Custom") },
          modifier = Modifier.heightIn(min = 48.dp).testTag("polling_preset_custom"),
          colors =
            FilterChipDefaults.filterChipColors(
              selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
              selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ),
        )
      }

      AnimatedVisibility(visible = customExpanded) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          val applyCustom = {
            val amount = customText.trim().toIntOrNull()
            if (amount != null && amount > 0) {
              val normalized = PollingIntervalHelper.normalizeMinutes(amount, customUnit)
              haptics.confirm()
              onIntervalSelected(normalized)
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            OutlinedTextField(
              value = customText,
              onValueChange = { input ->
                customText = input.filter { it.isDigit() }.take(4)
              },
              label = { Text("Interval") },
              singleLine = true,
              textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily),
              keyboardOptions =
                KeyboardOptions(
                  keyboardType = KeyboardType.Number,
                  imeAction = ImeAction.Done,
                ),
              keyboardActions = KeyboardActions(onDone = { applyCustom() }),
              shape = RoundedCornerShape(12.dp),
              colors =
                OutlinedTextFieldDefaults.colors(
                  focusedBorderColor = MaterialTheme.colorScheme.primary,
                  unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                  focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                  unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                ),
              modifier = Modifier.weight(1f).testTag("polling_custom_input"),
            )

            PollingUnit.entries.forEach { unit ->
              FilterChip(
                selected = customUnit == unit,
                onClick = {
                  haptics.tick()
                  customUnit = unit
                },
                label = { Text(unit.label) },
                modifier = Modifier.heightIn(min = 48.dp).testTag("polling_unit_${unit.name}"),
                colors =
                  FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                  ),
              )
            }

            Button(
              onClick = applyCustom,
              enabled = (parsedInput ?: 0) > 0,
              modifier = Modifier.heightIn(min = 48.dp).testTag("polling_custom_apply"),
              shape = RoundedCornerShape(12.dp),
              contentPadding = PaddingValues(horizontal = 14.dp),
            ) {
              Spacer(modifier = Modifier.width(2.dp))
              Text("Apply")
            }
          }

          Text(
            text =
              if (belowMinWarning) {
                "Android requires at least 15 mins for periodic sync (will clamp to 15m)."
              } else {
                "Supports 15 mins – 24 hours for periodic background refresh."
              },
            style = MaterialTheme.typography.labelSmall,
            color =
              if (belowMinWarning) MaterialTheme.colorScheme.tertiary
              else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}
