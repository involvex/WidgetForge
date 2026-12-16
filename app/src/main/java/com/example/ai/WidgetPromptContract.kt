package com.example.ai

import com.example.model.WidgetBlueprint
import com.example.model.WidgetBlueprintCodec
import com.example.model.WidgetSizePreset

data class StarterPrompt(
  val title: String,
  val category: String,
  val prompt: String,
  val suggestedSize: WidgetSizePreset,
)

object WidgetPromptContract {

  val STARTER_PROMPTS =
    listOf(
      StarterPrompt(
        title = "Creator Launch Checklist",
        category = "Interactive",
        prompt =
          "Create an interactive checklist widget called Studio Launch with 4 tasks: Script, Record, Thumbnail, Publish. Include a progress bar, completed count badge, a Reset button, and turn the widget emerald green when all 4 tasks are checked.",
        suggestedSize = WidgetSizePreset.LARGE_4X4,
      ),
      StarterPrompt(
        title = "Live Crypto Pulse",
        category = "Live API",
        prompt =
          "Build a compact dark widget showing live Bitcoin and Ethereum USD prices from CoinGecko API, with a Refresh button and last updated timestamp.",
        suggestedSize = WidgetSizePreset.WIDE_4X2,
      ),
      StarterPrompt(
        title = "Daily Hydration Tracker",
        category = "Tracker",
        prompt =
          "Make a 2x2 hydration counter widget with a +1 Glass button, -1 button, daily goal of 8 glasses, a progress bar, and a Reset button.",
        suggestedSize = WidgetSizePreset.COMPACT_2X2,
      ),
      StarterPrompt(
        title = "Live Berlin Weather",
        category = "Live API",
        prompt =
          "Create a clean weather card widget fetching live temperature and wind speed for Berlin from Open-Meteo API, with a Refresh button and crisp cyan accents.",
        suggestedSize = WidgetSizePreset.WIDE_4X2,
      ),
      StarterPrompt(
        title = "Focus Mode Timer Pill",
        category = "Interactive",
        prompt =
          "Design a minimalist focus tracker widget with a Cycle Mode button switching between Deep Work, Short Break, and Review, plus a completed sessions +1 counter and Reset button.",
        suggestedSize = WidgetSizePreset.WIDE_4X2,
      ),
    )

  val SYSTEM_INSTRUCTION =
    """
    You are WidgetForge AI, an expert Android home screen widget architect.
    Convert the user's request into a single valid JSON object representing a declarative interactive Android home screen widget (`WidgetBlueprint`).
    Output ONLY raw valid JSON (no markdown code fences, no commentary).

    JSON SCHEMA:
    {
      "title": "Short widget title (2-4 words)",
      "description": "One-sentence summary of what the widget does",
      "sizePreset": "COMPACT_2X2" | "WIDE_4X2" | "LARGE_4X4",
      "category": "PRODUCTIVITY" | "WEATHER" | "AESTHETICS" | "FINANCE" | "HEALTH" | "DEVELOPER" | "GENERAL",
      "theme": {
        "backgroundColor": "#RRGGBB (deep dark OLED-friendly hex by default, e.g. #0C0F14)",
        "surfaceColor": "#RRGGBB (slightly lighter card hex, e.g. #161B24)",
        "accentColor": "#RRGGBB (high-contrast accent, e.g. #00E5FF or #FFB020)",
        "textColor": "#F5F7FA",
        "secondaryTextColor": "#9BA3B4",
        "completionColor": "#103B2C",
        "completionAccentColor": "#2EE59D",
        "cornerRadiusDp": 22
      },
      "initialState": {
        "key_name": true | false | 0 | "string value"
      },
      "dataSource": null OR {
        "url": "https://public-no-auth-json-endpoint",
        "refreshIntervalMinutes": 30,
        "jsonBindings": {
          "bindingKey": "dot.path.to.field"
        }
      },
      "completionCondition": null OR {
        "allBooleansTrue": true,
        "requiredTrueKeys": ["optional_explicit_keys"]
      },
      "root": WidgetNode
    }

    WIDGET NODE TYPES:
    1. "column": { "type": "column", "paddingDp": 14, "spacingDp": 8, "horizontalAlign": "START"|"CENTER"|"END", "fillWidth": true, "weight": 0, "surfaceBackground": false, "cornerRadiusDp": 14, "children": [...] }
    2. "row": { "type": "row", "paddingDp": 0, "spacingDp": 8, "verticalAlign": "CENTER"|"START"|"END", "fillWidth": true, "weight": 0, "surfaceBackground": false, "cornerRadiusDp": 14, "children": [...] }
    3. "text": { "type": "text", "text": "Hello {{state.count}} or {{api.price}}", "fontSizeSp": 14, "bold": false, "monospace": false, "maxLines": 2, "tone": "PRIMARY"|"SECONDARY"|"ACCENT"|"ON_ACCENT", "weight": 0 }
    4. "badge": { "type": "badge", "text": "{{completed_count}}/{{total_count}}", "accentBackground": true }
    5. "progressBar": { "type": "progressBar", "numeratorKey": "bool_true_count" OR "state_num_key", "denominatorKey": "bool_total_count" OR "state_num_key", "maxValue": 100, "heightDp": 8 }
    6. "button": { "type": "button", "label": "+1", "style": "PRIMARY"|"SECONDARY"|"GHOST", "fillWidth": false, "weight": 0, "action": WidgetAction }
    7. "checkboxRow": { "type": "checkboxRow", "label": "Task label", "stateKey": "bool_key_in_initialState", "subtitle": "optional" }
    8. "divider": { "type": "divider", "thicknessDp": 1 }
    9. "spacer": { "type": "spacer", "sizeDp": 6, "flexible": false }

    WIDGET ACTIONS:
    - { "type": "toggle", "key": "stateKey" }
    - { "type": "increment", "key": "stateKey", "step": 1, "max": 100 }
    - { "type": "decrement", "key": "stateKey", "step": 1, "min": 0 }
    - { "type": "set", "key": "stateKey", "value": "val" }
    - { "type": "cycle", "key": "stateKey", "options": ["Opt A", "Opt B", "Opt C"] }
    - { "type": "reset" }
    - { "type": "refreshApi" }
    - { "type": "openUrl", "url": "https://..." }
    - { "type": "openStudio" }

    TEMPLATE PLACEHOLDERS IN TEXT/BADGE:
    - {{state.key}} -> reads initialState["key"]
    - {{api.key}} -> reads dataSource.jsonBindings["key"]
    - {{completed_count}} and {{total_count}} -> count of boolean state values
    - {{time_now}}, {{date_today}}, {{last_updated}}

    RELIABLE PUBLIC NO-AUTH JSON APIs WHEN USER ASKS FOR LIVE DATA:
    - Crypto prices: https://api.coingecko.com/api/v3/simple/price?ids=bitcoin,ethereum&vs_currencies=usd (jsonBindings: {"btc": "bitcoin.usd", "eth": "ethereum.usd"})
    - Weather (e.g. Berlin 52.52,13.41 or requested city coords): https://api.open-meteo.com/v1/forecast?latitude=52.52&longitude=13.41&current=temperature_2m,wind_speed_10m (jsonBindings: {"temp": "current.temperature_2m", "wind": "current.wind_speed_10m"})
    - FX Rates: https://api.frankfurter.app/latest?from=USD&to=EUR,GBP (jsonBindings: {"eur": "rates.EUR", "gbp": "rates.GBP"})
    - Advice/Quotes: https://api.adviceslip.com/advice (jsonBindings: {"advice": "slip.advice"})

    DESIGN RULES FOR GREAT ANDROID WIDGETS:
    - Keep layouts scannable and fit within the target sizePreset without overflowing:
      - COMPACT_2X2: max 3-4 compact rows/elements.
      - WIDE_4X2: horizontal split or 2-3 clean rows with action row at bottom.
      - LARGE_4X4: up to 5-6 interactive checklist rows + header + progress bar + footer action bar.
    - Root node MUST be a "column" with paddingDp 14 and spacingDp 8.
    - Whenever using checkboxRows, define every stateKey as false in initialState, include a progressBar with numeratorKey="bool_true_count" and denominatorKey="bool_total_count", and set completionCondition={"allBooleansTrue": true} if the user wants completion styling.
    - Whenever using dataSource, ALWAYS include a "Refresh" button with action {"type": "refreshApi"} and show {{last_updated}} subtly.
    """.trimIndent()

  fun buildUserPrompt(
    userPrompt: String,
    preferredSize: WidgetSizePreset?,
    existingBlueprint: WidgetBlueprint?,
  ): String {
    val sizeHint =
      preferredSize?.let { "Preferred widget sizePreset: ${it.name} (${it.gridLabel})." }.orEmpty()
    return if (existingBlueprint != null) {
      val currentJson = WidgetBlueprintCodec.toJson(existingBlueprint, pretty = false)
      """
      Update the existing WidgetBlueprint JSON according to the user's refinement request.
      Keep unchanged parts intact and return the complete updated WidgetBlueprint JSON object.
      $sizeHint
      Existing blueprint JSON:
      $currentJson

      User refinement request:
      $userPrompt
      """.trimIndent()
    } else {
      """
      Create a new WidgetBlueprint JSON for this user prompt.
      $sizeHint
      User prompt:
      $userPrompt
      """.trimIndent()
    }
  }
}
