package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Token
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.TelemetryEventType
import com.example.model.TelemetryRecord
import com.example.model.TelemetrySummary
import com.example.model.WidgetBlueprint
import com.example.model.WidgetTelemetryBreakdown
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.rememberStudioHaptics
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun StudioTelemetryTab(
  summary: TelemetrySummary,
  records: List<TelemetryRecord>,
  activeBlueprint: WidgetBlueprint?,
  isFetchingProbe: Boolean,
  onRunSyncProbe: () -> Unit,
  onClearTelemetry: () -> Unit,
  onGoToBuilder: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val haptics = rememberStudioHaptics()
  val timeFormatter = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

  Column(
    modifier = modifier.fillMaxWidth().widthIn(max = 680.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // Action Row
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "Performance & Telemetry",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
          text = "Measured API latency, AI token usage & sync reliability",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      if (records.isNotEmpty()) {
        OutlinedButton(
          onClick = {
            haptics.confirm()
            onClearTelemetry()
          },
          modifier = Modifier.heightIn(min = 48.dp).testTag("telemetry_clear_button"),
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(horizontal = 12.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
          Icon(
            imageVector = Icons.Rounded.DeleteSweep,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("Clear")
        }
      }
    }

    // 3 KPI Summary Cards
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
      val stacked = maxWidth < 420.dp
      val syncColor =
        when (val rate = summary.syncSuccessRatePercent) {
          null -> MaterialTheme.colorScheme.secondary
          in 90..100 -> MaterialTheme.colorScheme.secondary
          in 70..89 -> MaterialTheme.colorScheme.tertiary
          else -> MaterialTheme.colorScheme.error
        }

      if (stacked) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            TelemetryKpiCard(
              title = "API Latency",
              value = summary.avgApiLatencyMs?.let { "$it ms" } ?: "—",
              subtitle =
                if (summary.apiCallCount > 0) {
                  "P95 ${summary.p95ApiLatencyMs}ms • ${summary.apiCallCount} calls"
                } else {
                  "No API calls yet"
                },
              icon = Icons.Rounded.Speed,
              accentColor = MaterialTheme.colorScheme.primary,
              modifier = Modifier.weight(1f).testTag("telemetry_kpi_latency"),
            )
            TelemetryKpiCard(
              title = "Token Usage",
              value = if (summary.totalTokens > 0) formatTokens(summary.totalTokens) else "—",
              subtitle =
                if (summary.aiGenerationCount > 0) {
                  "${summary.totalPromptTokens} in / ${summary.totalOutputTokens} out"
                } else {
                  "No AI runs yet"
                },
              icon = Icons.Rounded.Token,
              accentColor = MaterialTheme.colorScheme.tertiary,
              modifier = Modifier.weight(1f).testTag("telemetry_kpi_tokens"),
            )
          }
          TelemetryKpiCard(
            title = "Background Sync Success",
            value = summary.syncSuccessRatePercent?.let { "$it%" } ?: "—",
            subtitle =
              if (summary.syncTotalCount > 0) {
                "${summary.syncSuccessCount}/${summary.syncTotalCount} background syncs succeeded"
              } else {
                "No background syncs recorded yet"
              },
            icon = Icons.Rounded.Sync,
            accentColor = syncColor,
            modifier = Modifier.fillMaxWidth().testTag("telemetry_kpi_sync_rate"),
          )
        }
      } else {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          TelemetryKpiCard(
            title = "API Latency",
            value = summary.avgApiLatencyMs?.let { "$it ms" } ?: "—",
            subtitle =
              if (summary.apiCallCount > 0) {
                "P95 ${summary.p95ApiLatencyMs}ms • ${summary.apiCallCount} calls"
              } else {
                "No API calls yet"
              },
            icon = Icons.Rounded.Speed,
            accentColor = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f).testTag("telemetry_kpi_latency"),
          )
          TelemetryKpiCard(
            title = "Token Usage",
            value = if (summary.totalTokens > 0) formatTokens(summary.totalTokens) else "—",
            subtitle =
              if (summary.aiGenerationCount > 0) {
                "${summary.totalPromptTokens} in / ${summary.totalOutputTokens} out"
              } else {
                "No AI runs yet"
              },
            icon = Icons.Rounded.Token,
            accentColor = MaterialTheme.colorScheme.tertiary,
            modifier = Modifier.weight(1f).testTag("telemetry_kpi_tokens"),
          )
          TelemetryKpiCard(
            title = "Sync Rate",
            value = summary.syncSuccessRatePercent?.let { "$it%" } ?: "—",
            subtitle =
              if (summary.syncTotalCount > 0) {
                "${summary.syncSuccessCount}/${summary.syncTotalCount} bg syncs"
              } else {
                "No bg syncs yet"
              },
            icon = Icons.Rounded.Sync,
            accentColor = syncColor,
            modifier = Modifier.weight(1f).testTag("telemetry_kpi_sync_rate"),
          )
        }
      }
    }

    // Live Probe Action Button
    OutlinedButton(
      onClick = {
        haptics.tap()
        onRunSyncProbe()
      },
      enabled = !isFetchingProbe,
      modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("telemetry_probe_button"),
      shape = RoundedCornerShape(14.dp),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
    ) {
      if (isFetchingProbe) {
        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
      } else {
        Icon(
          imageVector = Icons.Rounded.Refresh,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(18.dp),
        )
      }
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text =
          if (activeBlueprint?.dataSource != null) {
            "Probe \"${activeBlueprint.title}\" & Sync Pinned Widgets"
          } else {
            "Sync All Pinned API Widgets"
          },
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    if (records.isEmpty()) {
      Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth().testTag("telemetry_empty_state"),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(20.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Insights,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(36.dp),
          )
          Text(
            text = "No telemetry recorded yet",
            style = MaterialTheme.typography.titleMedium,
          )
          Text(
            text =
              "Generate a widget in the Builder tab or fetch an API-connected widget to track response latency, token counts, and background sync success rates.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(modifier = Modifier.height(2.dp))
          Button(
            onClick = {
              haptics.tap()
              onGoToBuilder()
            },
            modifier = Modifier.heightIn(min = 48.dp).testTag("telemetry_go_builder_button"),
            shape = RoundedCornerShape(12.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.AutoAwesome,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Open Builder")
          }
        }
      }
    } else {
      // Per-Widget Breakdown
      if (summary.perWidgetStats.isNotEmpty()) {
        Text(
          text = "Per-Widget Performance",
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          summary.perWidgetStats.forEach { stat ->
            WidgetBreakdownRow(stat = stat)
          }
        }
      }

      // Recent Event Feed
      Text(
        text = "Recent Events (${records.size})",
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        records.take(25).forEach { rec ->
          TelemetryEventRow(
            record = rec,
            timeLabel = timeFormatter.format(Date(rec.timestamp)),
          )
        }
      }
    }
  }
}

@Composable
private fun TelemetryKpiCard(
  title: String,
  value: String,
  subtitle: String,
  icon: ImageVector,
  accentColor: Color,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(16.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = accentColor,
          modifier = Modifier.size(16.dp),
        )
        Text(
          text = title,
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Text(
        text = value,
        style =
          MaterialTheme.typography.headlineSmall.copy(
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
          ),
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun WidgetBreakdownRow(stat: WidgetTelemetryBreakdown) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceVariant,
    shape = RoundedCornerShape(14.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = Modifier.fillMaxWidth().testTag("telemetry_widget_${stat.widgetKey}"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text(
        text = stat.widgetTitle,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        MetricPill(
          label = "API ${stat.avgApiLatencyMs?.let { "${it}ms" } ?: "—"}",
          accent = MaterialTheme.colorScheme.primary,
        )
        MetricPill(
          label =
            stat.syncSuccessRatePercent?.let {
              "Sync $it% (${stat.syncSuccessCount}/${stat.syncTotalCount})"
            } ?: "Sync —",
          accent = MaterialTheme.colorScheme.secondary,
        )
        if (stat.totalTokens > 0) {
          MetricPill(
            label = "${formatTokens(stat.totalTokens)} tok",
            accent = MaterialTheme.colorScheme.tertiary,
          )
        }
      }
    }
  }
}

@Composable
private fun MetricPill(label: String, accent: Color) {
  Surface(
    color = accent.copy(alpha = 0.14f),
    shape = RoundedCornerShape(8.dp),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
      color = accent,
      maxLines = 1,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
    )
  }
}

@Composable
private fun TelemetryEventRow(record: TelemetryRecord, timeLabel: String) {
  val statusColor =
    if (record.success) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error

  Surface(
    color = MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(14.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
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
          Box(modifier = Modifier.size(8.dp).background(statusColor, CircleShape))
          Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(6.dp),
          ) {
            Text(
              text = record.eventType.label,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            )
          }
          Text(
            text = record.widgetTitle,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Text(
          text = "${record.latencyMs}ms",
          style =
            MaterialTheme.typography.labelMedium.copy(
              fontFamily = JetBrainsMonoFamily,
              fontWeight = FontWeight.Bold,
            ),
          color = statusColor,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = record.providerOrEndpoint,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        val rightMeta =
          if (record.eventType == TelemetryEventType.AI_GENERATION && record.totalTokens > 0) {
            "${record.totalTokens} tok • $timeLabel"
          } else {
            timeLabel
          }
        Text(
          text = rightMeta,
          style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      if (!record.success && !record.errorMessage.isNullOrBlank()) {
        Text(
          text = record.errorMessage,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.error,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

private fun formatTokens(count: Int): String =
  if (count >= 10_000) String.format(Locale.US, "%.1fk", count / 1000.0) else count.toString()
