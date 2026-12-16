package com.example.model

enum class WidgetSizePreset(val label: String, val gridLabel: String, val widthDp: Int, val heightDp: Int) {
  COMPACT_2X2("Compact", "2×2", 168, 168),
  WIDE_4X2("Wide", "4×2", 320, 168),
  LARGE_4X4("Large", "4×4", 320, 320),
}

enum class WidgetCategory(val label: String) {
  PRODUCTIVITY("Productivity"),
  WEATHER("Weather"),
  AESTHETICS("Aesthetics"),
  FINANCE("Finance"),
  HEALTH("Health"),
  DEVELOPER("Developer"),
  GENERAL("General");

  companion object {
    fun fromString(raw: String?): WidgetCategory? {
      if (raw.isNullOrBlank()) return null
      val normalized = raw.trim().uppercase()
      return entries.firstOrNull {
        it.name == normalized || it.label.uppercase() == normalized
      }
    }

    fun infer(
      title: String,
      description: String,
      prompt: String,
      dataSourceUrl: String? = null,
    ): WidgetCategory {
      val hay = "$title $description $prompt ${dataSourceUrl.orEmpty()}".lowercase()
      return when {
        listOf("weather", "open-meteo", "temperature", "forecast", "wind", "rain", "humidity")
          .any { it in hay } -> WEATHER
        listOf("btc", "bitcoin", "eth", "ethereum", "crypto", "coingecko", "frankfurter", "fx", "stock", "currency", "price")
          .any { it in hay } -> FINANCE
        listOf("hydration", "water", "sleep", "workout", "habit", "health", "steps", "meditation", "calories")
          .any { it in hay } -> HEALTH
        listOf("deploy", "pr ", "prs", "git", "lint", "bug", "ci", "cd", "devops", "server", "api", "latency")
          .any { it in hay } -> DEVELOPER
        listOf("quote", "adviceslip", "aesthetic", "clock", "vibe", "ritual", "affirmation", "minimalist", "cyberpunk", "neon")
          .any { it in hay } -> AESTHETICS
        listOf("checklist", "task", "focus", "pomodoro", "todo", "launch", "priority", "mits", "release", "session", "timer")
          .any { it in hay } -> PRODUCTIVITY
        else -> GENERAL
      }
    }
  }
}

data class WidgetTheme(
  val backgroundColor: String = "#0E1117",
  val surfaceColor: String = "#171B24",
  val accentColor: String = "#00E5FF",
  val textColor: String = "#F5F7FA",
  val secondaryTextColor: String = "#9BA3B4",
  val completionColor: String = "#103B2C",
  val completionAccentColor: String = "#2EE59D",
  val cornerRadiusDp: Int = 22,
)

enum class WidgetThemePreset(
  val displayName: String,
  val theme: WidgetTheme,
) {
  OLED_BLACK(
    displayName = "OLED Black",
    theme =
      WidgetTheme(
        backgroundColor = "#000000",
        surfaceColor = "#111318",
        accentColor = "#00E5FF",
        textColor = "#F5F7FA",
        secondaryTextColor = "#9BA3B4",
        completionColor = "#06291E",
        completionAccentColor = "#2EE59D",
        cornerRadiusDp = 22,
      ),
  ),
  CYBERPUNK_NEON(
    displayName = "Cyberpunk Neon",
    theme =
      WidgetTheme(
        backgroundColor = "#0A0418",
        surfaceColor = "#180B30",
        accentColor = "#FF2A85",
        textColor = "#F8F3FF",
        secondaryTextColor = "#C69CFF",
        completionColor = "#092536",
        completionAccentColor = "#00F0FF",
        cornerRadiusDp = 20,
      ),
  ),
  MINIMALIST_LIGHT(
    displayName = "Minimalist Light",
    theme =
      WidgetTheme(
        backgroundColor = "#F7F8FA",
        surfaceColor = "#E9EDF4",
        accentColor = "#111827",
        textColor = "#0F172A",
        secondaryTextColor = "#475569",
        completionColor = "#E6F7F0",
        completionAccentColor = "#059669",
        cornerRadiusDp = 22,
      ),
  );

  companion object {
    fun fromTheme(theme: WidgetTheme): WidgetThemePreset? {
      return entries.firstOrNull { preset ->
        preset.theme.backgroundColor.equals(theme.backgroundColor, ignoreCase = true) &&
          preset.theme.accentColor.equals(theme.accentColor, ignoreCase = true)
      }
    }
  }
}

sealed interface WidgetStateValue {
  data class BoolVal(val value: Boolean) : WidgetStateValue

  data class NumVal(val value: Double) : WidgetStateValue

  data class StrVal(val value: String) : WidgetStateValue
}

data class WidgetDataSource(
  val url: String,
  val refreshIntervalMinutes: Int = 30,
  val jsonBindings: Map<String, String> = emptyMap(),
)

enum class PollingUnit(val label: String) {
  MINUTES("Mins"),
  HOURS("Hours"),
}

object PollingIntervalHelper {
  const val MIN_PERIODIC_MINUTES = 15
  const val MAX_PERIODIC_MINUTES = 1440

  val PRESET_MINUTES = listOf(0, 15, 30, 60, 180, 360)

  fun normalizeMinutes(rawAmount: Int, unit: PollingUnit): Int {
    if (rawAmount <= 0) return 0
    val rawMinutes =
      when (unit) {
        PollingUnit.MINUTES -> rawAmount
        PollingUnit.HOURS -> rawAmount * 60
      }
    return rawMinutes.coerceIn(MIN_PERIODIC_MINUTES, MAX_PERIODIC_MINUTES)
  }

  fun formatLabel(minutes: Int): String {
    return when {
      minutes <= 0 -> "Manual only"
      minutes < 60 -> "Every ${minutes}m"
      minutes % 60 == 0 -> "Every ${minutes / 60}h"
      else -> "Every ${minutes / 60}h ${minutes % 60}m"
    }
  }
}

data class CompletionCondition(
  val allBooleansTrue: Boolean = false,
  val requiredTrueKeys: List<String> = emptyList(),
)

sealed interface WidgetAction {
  data class ToggleState(val key: String) : WidgetAction

  data class IncrementState(val key: String, val step: Double = 1.0, val max: Double? = null) :
    WidgetAction

  data class DecrementState(val key: String, val step: Double = 1.0, val min: Double? = 0.0) :
    WidgetAction

  data class SetState(val key: String, val value: WidgetStateValue) : WidgetAction

  data class CycleOption(val key: String, val options: List<String>) : WidgetAction

  data object ResetAllState : WidgetAction

  data object RefreshApi : WidgetAction

  data class OpenUrl(val url: String) : WidgetAction

  data object OpenStudio : WidgetAction
}

enum class NodeAlign {
  START,
  CENTER,
  END,
}

enum class TextTone {
  PRIMARY,
  SECONDARY,
  ACCENT,
  ON_ACCENT,
}

enum class ButtonStyle {
  PRIMARY,
  SECONDARY,
  GHOST,
}

sealed interface WidgetNode {
  data class ColumnNode(
    val paddingDp: Int = 0,
    val spacingDp: Int = 8,
    val horizontalAlign: NodeAlign = NodeAlign.START,
    val fillWidth: Boolean = true,
    val weight: Float = 0f,
    val surfaceBackground: Boolean = false,
    val cornerRadiusDp: Int = 14,
    val children: List<WidgetNode> = emptyList(),
  ) : WidgetNode

  data class RowNode(
    val paddingDp: Int = 0,
    val spacingDp: Int = 8,
    val verticalAlign: NodeAlign = NodeAlign.CENTER,
    val fillWidth: Boolean = true,
    val weight: Float = 0f,
    val surfaceBackground: Boolean = false,
    val cornerRadiusDp: Int = 14,
    val children: List<WidgetNode> = emptyList(),
  ) : WidgetNode

  data class SpacerNode(val sizeDp: Int = 8, val flexible: Boolean = false) : WidgetNode

  data class DividerNode(val thicknessDp: Int = 1) : WidgetNode

  data class TextNode(
    val text: String,
    val fontSizeSp: Int = 14,
    val bold: Boolean = false,
    val monospace: Boolean = false,
    val maxLines: Int = 2,
    val tone: TextTone = TextTone.PRIMARY,
    val weight: Float = 0f,
  ) : WidgetNode

  data class BadgeNode(
    val text: String,
    val accentBackground: Boolean = true,
  ) : WidgetNode

  data class ProgressBarNode(
    val numeratorKey: String = "bool_true_count",
    val denominatorKey: String = "bool_total_count",
    val maxValue: Double = 100.0,
    val heightDp: Int = 8,
  ) : WidgetNode

  data class ButtonNode(
    val label: String,
    val style: ButtonStyle = ButtonStyle.PRIMARY,
    val fillWidth: Boolean = false,
    val weight: Float = 0f,
    val action: WidgetAction,
  ) : WidgetNode

  data class CheckboxRowNode(
    val label: String,
    val stateKey: String,
    val subtitle: String? = null,
  ) : WidgetNode
}

data class WidgetBlueprint(
  val id: String,
  val title: String,
  val description: String,
  val prompt: String,
  val sizePreset: WidgetSizePreset,
  val category: WidgetCategory = WidgetCategory.GENERAL,
  val theme: WidgetTheme,
  val initialState: Map<String, WidgetStateValue>,
  val dataSource: WidgetDataSource? = null,
  val completionCondition: CompletionCondition? = null,
  val root: WidgetNode,
  val createdAt: Long = System.currentTimeMillis(),
  val updatedAt: Long = System.currentTimeMillis(),
)
