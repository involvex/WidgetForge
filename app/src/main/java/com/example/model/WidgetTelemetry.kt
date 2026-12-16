package com.example.model

import kotlin.math.roundToInt

enum class TelemetryEventType(val label: String) {
  AI_GENERATION("AI Gen"),
  API_PREVIEW("API Fetch"),
  BACKGROUND_SYNC("Bg Sync"),
}

data class TelemetryRecord(
  val id: Long = 0L,
  val eventType: TelemetryEventType,
  val widgetId: String?,
  val widgetTitle: String,
  val providerOrEndpoint: String,
  val latencyMs: Long,
  val promptTokens: Int = 0,
  val outputTokens: Int = 0,
  val totalTokens: Int = 0,
  val success: Boolean,
  val errorMessage: String? = null,
  val timestamp: Long = System.currentTimeMillis(),
)

data class WidgetTelemetryBreakdown(
  val widgetKey: String,
  val widgetId: String?,
  val widgetTitle: String,
  val avgApiLatencyMs: Long?,
  val syncSuccessCount: Int,
  val syncTotalCount: Int,
  val totalTokens: Int,
  val lastEventAt: Long,
) {
  val syncSuccessRatePercent: Int?
    get() =
      if (syncTotalCount > 0) {
        ((syncSuccessCount.toDouble() / syncTotalCount.toDouble()) * 100.0).roundToInt()
      } else {
        null
      }
}

data class TelemetrySummary(
  val avgApiLatencyMs: Long?,
  val p95ApiLatencyMs: Long?,
  val apiCallCount: Int,
  val avgAiLatencyMs: Long?,
  val totalPromptTokens: Int,
  val totalOutputTokens: Int,
  val totalTokens: Int,
  val aiGenerationCount: Int,
  val syncSuccessRatePercent: Int?,
  val syncSuccessCount: Int,
  val syncTotalCount: Int,
  val perWidgetStats: List<WidgetTelemetryBreakdown>,
)

object TelemetryAggregator {

  fun summarize(records: List<TelemetryRecord>): TelemetrySummary {
    val apiRecords =
      records.filter {
        it.eventType == TelemetryEventType.API_PREVIEW ||
          it.eventType == TelemetryEventType.BACKGROUND_SYNC
      }
    val apiLatencies = apiRecords.map { it.latencyMs }.filter { it >= 0L }.sorted()
    val avgApiLatency =
      if (apiLatencies.isNotEmpty()) apiLatencies.sum() / apiLatencies.size else null
    val p95ApiLatency =
      if (apiLatencies.isNotEmpty()) {
        val idx = ((apiLatencies.size - 1) * 0.95).roundToInt().coerceIn(0, apiLatencies.lastIndex)
        apiLatencies[idx]
      } else {
        null
      }

    val aiRecords = records.filter { it.eventType == TelemetryEventType.AI_GENERATION }
    val aiLatencies = aiRecords.map { it.latencyMs }.filter { it >= 0L }
    val avgAiLatency =
      if (aiLatencies.isNotEmpty()) aiLatencies.sum() / aiLatencies.size else null
    val totalPromptTokens = aiRecords.sumOf { it.promptTokens.coerceAtLeast(0) }
    val totalOutputTokens = aiRecords.sumOf { it.outputTokens.coerceAtLeast(0) }
    val totalTokens =
      aiRecords.sumOf { rec ->
        if (rec.totalTokens > 0) rec.totalTokens else (rec.promptTokens + rec.outputTokens)
      }

    val syncRecords = records.filter { it.eventType == TelemetryEventType.BACKGROUND_SYNC }
    val syncTotal = syncRecords.size
    val syncSuccess = syncRecords.count { it.success }
    val syncRate =
      if (syncTotal > 0) ((syncSuccess.toDouble() / syncTotal.toDouble()) * 100.0).roundToInt()
      else null

    val grouped =
      records.groupBy { rec -> rec.widgetId?.takeIf { it.isNotBlank() } ?: rec.widgetTitle }
    val perWidget =
      grouped
        .map { (key, group) ->
          val latest = group.maxByOrNull { it.timestamp } ?: group.first()
          val wApiLatencies =
            group
              .filter {
                it.eventType == TelemetryEventType.API_PREVIEW ||
                  it.eventType == TelemetryEventType.BACKGROUND_SYNC
              }
              .map { it.latencyMs }
          val wSyncs = group.filter { it.eventType == TelemetryEventType.BACKGROUND_SYNC }
          val wTokens =
            group
              .filter { it.eventType == TelemetryEventType.AI_GENERATION }
              .sumOf { rec ->
                if (rec.totalTokens > 0) rec.totalTokens else (rec.promptTokens + rec.outputTokens)
              }
          WidgetTelemetryBreakdown(
            widgetKey = key,
            widgetId = latest.widgetId,
            widgetTitle = latest.widgetTitle,
            avgApiLatencyMs =
              if (wApiLatencies.isNotEmpty()) wApiLatencies.sum() / wApiLatencies.size else null,
            syncSuccessCount = wSyncs.count { it.success },
            syncTotalCount = wSyncs.size,
            totalTokens = wTokens,
            lastEventAt = latest.timestamp,
          )
        }
        .sortedByDescending { it.lastEventAt }

    return TelemetrySummary(
      avgApiLatencyMs = avgApiLatency,
      p95ApiLatencyMs = p95ApiLatency,
      apiCallCount = apiRecords.size,
      avgAiLatencyMs = avgAiLatency,
      totalPromptTokens = totalPromptTokens,
      totalOutputTokens = totalOutputTokens,
      totalTokens = totalTokens,
      aiGenerationCount = aiRecords.size,
      syncSuccessRatePercent = syncRate,
      syncSuccessCount = syncSuccess,
      syncTotalCount = syncTotal,
      perWidgetStats = perWidget,
    )
  }
}
