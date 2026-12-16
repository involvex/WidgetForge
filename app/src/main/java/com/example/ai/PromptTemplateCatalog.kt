package com.example.ai

import com.example.model.WidgetSizePreset

enum class TemplateCategory(val label: String) {
  ALL("All"),
  WEATHER("Weather"),
  PRODUCTIVITY("Productivity"),
  AESTHETICS("Aesthetics"),
  FINANCE("Finance"),
  HEALTH("Health"),
  DEVELOPER("Developer"),
}

data class PromptTemplate(
  val id: String,
  val title: String,
  val category: TemplateCategory,
  val summary: String,
  val prompt: String,
  val suggestedSize: WidgetSizePreset,
  val accentHex: String,
  val tags: List<String>,
)

object PromptTemplateCatalog {

  val ALL_TEMPLATES: List<PromptTemplate> =
    listOf(
      // WEATHER
      PromptTemplate(
        id = "weather_berlin_live",
        title = "Live Local Weather Card",
        category = TemplateCategory.WEATHER,
        summary = "Real-time temperature, wind speed, and manual refresh from Open-Meteo.",
        prompt =
          "Create a wide 4x2 OLED dark weather widget fetching live temperature and wind speed for Berlin from Open-Meteo API, with a bold temperature readout, cyan accents, a Refresh button, and last updated timestamp.",
        suggestedSize = WidgetSizePreset.WIDE_4X2,
        accentHex = "#00E5FF",
        tags = listOf("Live API", "Open-Meteo", "Refresh"),
      ),
      PromptTemplate(
        id = "weather_compact_temp",
        title = "Minimalist 2×2 Weather Tile",
        category = TemplateCategory.WEATHER,
        summary = "Glanceable 2×2 tile displaying current °C and refresh action.",
        prompt =
          "Design a compact 2x2 dark weather tile showing live Tokyo temperature from Open-Meteo API in large bold typography, a subtle last updated label, and a compact Refresh button.",
        suggestedSize = WidgetSizePreset.COMPACT_2X2,
        accentHex = "#38BDF8",
        tags = listOf("2×2", "Live API", "Minimal"),
      ),
      PromptTemplate(
        id = "weather_forecast_checklist",
        title = "Commute & Weather Pack List",
        category = TemplateCategory.WEATHER,
        summary = "Combines live outdoor temperature with a daily gear checklist.",
        prompt =
          "Build a 4x4 widget that shows live San Francisco temperature and wind speed from Open-Meteo API at the top with a Refresh button, plus a 3-item commute checklist (Umbrella, Jacket, Water bottle) and a Reset button.",
        suggestedSize = WidgetSizePreset.LARGE_4X4,
        accentHex = "#00E5FF",
        tags = listOf("Live API", "Checklist"),
      ),

      // PRODUCTIVITY
      PromptTemplate(
        id = "prod_launch_checklist",
        title = "Creator Launch Checklist",
        category = TemplateCategory.PRODUCTIVITY,
        summary = "4-step production tracker with progress bar that turns green on completion.",
        prompt =
          "Create an interactive checklist widget called Studio Launch with 4 tasks: Script, Record, Thumbnail, Publish. Include a progress bar, completed count badge, a Reset button, and turn the widget emerald green when all 4 tasks are checked.",
        suggestedSize = WidgetSizePreset.LARGE_4X4,
        accentHex = "#2EE59D",
        tags = listOf("Checklist", "Progress", "Auto-Theme"),
      ),
      PromptTemplate(
        id = "prod_pomodoro_focus",
        title = "Focus Mode & Session Counter",
        category = TemplateCategory.PRODUCTIVITY,
        summary = "Cycle between Deep Work, Short Break, and Review while logging completed blocks.",
        prompt =
          "Design a wide 4x2 focus tracker widget with a Cycle Mode button switching between Deep Work, Short Break, and Review, a +1 Session counter button, a Reset button, and high-contrast amber accents.",
        suggestedSize = WidgetSizePreset.WIDE_4X2,
        accentHex = "#FFB020",
        tags = listOf("Cycle", "Counter", "Focus"),
      ),
      PromptTemplate(
        id = "prod_top3_priorities",
        title = "Daily Top 3 MITs",
        category = TemplateCategory.PRODUCTIVITY,
        summary = "Keep your three Most Important Tasks front and center on your home screen.",
        prompt =
          "Make a 4x4 minimalist OLED dark widget titled Today's Top 3 with 3 interactive checkboxes (Deep Work Block, Ship Feature, Inbox Zero), a progress bar, {{completed_count}}/{{total_count}} badge, and a Reset button.",
        suggestedSize = WidgetSizePreset.LARGE_4X4,
        accentHex = "#00E5FF",
        tags = listOf("Tasks", "Progress"),
      ),
      PromptTemplate(
        id = "prod_sprint_countdown",
        title = "Release Readiness Board",
        category = TemplateCategory.PRODUCTIVITY,
        summary = "Track QA, Release Notes, and Store Assets before shipping.",
        prompt =
          "Build a 4x2 interactive release checklist widget with 3 checkboxes (QA Pass, Changelog, Store Build), a progress bar, and a Reset button that turns emerald when all checks pass.",
        suggestedSize = WidgetSizePreset.WIDE_4X2,
        accentHex = "#2EE59D",
        tags = listOf("QA", "Ship"),
      ),

      // AESTHETICS
      PromptTemplate(
        id = "aes_oled_quote_card",
        title = "Obsidian Daily Wisdom",
        category = TemplateCategory.AESTHETICS,
        summary = "Pure black typography card pulling fresh daily advice with a Refresh button.",
        prompt =
          "Create an aesthetic pure-black 4x2 quote widget fetching live advice from AdviceSlip API, styled with clean editorial typography, soft slate secondary text, and a minimal Refresh ghost button.",
        suggestedSize = WidgetSizePreset.WIDE_4X2,
        accentHex = "#E2E8F0",
        tags = listOf("Typography", "Live API", "OLED"),
      ),
      PromptTemplate(
        id = "aes_cyber_clock_mood",
        title = "Neon Status & Vibe Pill",
        category = TemplateCategory.AESTHETICS,
        summary = "2×2 cyberpunk time & current mood selector with crisp neon cyan borders.",
        prompt =
          "Design a 2x2 cyberpunk OLED aesthetic widget showing {{date_today}} and {{time_now}} in bold monospace, plus a Cycle button to switch current status between Locked In, Chilling, and Away.",
        suggestedSize = WidgetSizePreset.COMPACT_2X2,
        accentHex = "#00E5FF",
        tags = listOf("Clock", "Aesthetic", "2×2"),
      ),
      PromptTemplate(
        id = "aes_warm_amber_affirmation",
        title = "Warm Amber Ritual Card",
        category = TemplateCategory.AESTHETICS,
        summary = "Cozy dark-espresso and amber card with 3 mindful check-ins.",
        prompt =
          "Create an aesthetic 4x2 dark obsidian widget with warm amber #FFB020 accents titled Evening Wind-Down, featuring 3 checkboxes (No Screens, Journal, Plan Tomorrow) and a gentle progress bar.",
        suggestedSize = WidgetSizePreset.WIDE_4X2,
        accentHex = "#FFB020",
        tags = listOf("Amber", "Mindful"),
      ),

      // FINANCE
      PromptTemplate(
        id = "fin_crypto_pulse",
        title = "Live Crypto Pulse (BTC / ETH)",
        category = TemplateCategory.FINANCE,
        summary = "Real-time CoinGecko USD spot prices with 1-tap refresh.",
        prompt =
          "Build a wide 4x2 OLED dark ticker widget showing live Bitcoin and Ethereum USD prices from CoinGecko API in crisp monospace numbers, with a Refresh button and last updated time.",
        suggestedSize = WidgetSizePreset.WIDE_4X2,
        accentHex = "#2EE59D",
        tags = listOf("Crypto", "Live API"),
      ),
      PromptTemplate(
        id = "fin_fx_rates",
        title = "USD → EUR & GBP FX Card",
        category = TemplateCategory.FINANCE,
        summary = "Live foreign exchange snapshot from Frankfurter API.",
        prompt =
          "Create a compact 2x2 currency widget fetching live USD to EUR and GBP rates from Frankfurter API, styled in dark obsidian with electric cyan accents and a Refresh button.",
        suggestedSize = WidgetSizePreset.COMPACT_2X2,
        accentHex = "#00E5FF",
        tags = listOf("FX", "Live API", "2×2"),
      ),

      // HEALTH
      PromptTemplate(
        id = "health_hydration",
        title = "Hydration Glass Counter",
        category = TemplateCategory.HEALTH,
        summary = "Tap +1 / -1 to track your 8-glass daily water goal.",
        prompt =
          "Make a 2x2 hydration counter widget with a +1 Glass button, -1 button, daily goal of 8 glasses, a progress bar, and a Reset button.",
        suggestedSize = WidgetSizePreset.COMPACT_2X2,
        accentHex = "#38BDF8",
        tags = listOf("Counter", "Goal", "2×2"),
      ),
      PromptTemplate(
        id = "health_daily_habits",
        title = "4-Pillar Daily Habit Ring",
        category = TemplateCategory.HEALTH,
        summary = "Read, Move, Hydrate, and Sleep checkboxes with green completion shift.",
        prompt =
          "Create a 4x4 habit tracker widget with 4 checkboxes for Reading, Movement, Water, and Sleep, a progress bar, {{completed_count}}/{{total_count}} badge, a Reset button, and turn green when all 4 are completed.",
        suggestedSize = WidgetSizePreset.LARGE_4X4,
        accentHex = "#2EE59D",
        tags = listOf("Habits", "Auto-Theme"),
      ),

      // DEVELOPER
      PromptTemplate(
        id = "dev_deploy_gate",
        title = "Pre-Deploy Sanity Gate",
        category = TemplateCategory.DEVELOPER,
        summary = "Interactive checklist for Tests, Lint, Migrations, and Tag before push.",
        prompt =
          "Build a 4x4 developer deployment widget in monospace dark theme with 4 checkboxes (Unit Tests, Lint Clean, Migrations, Release Tag), progress bar, and Reset button that turns emerald when all checks are done.",
        suggestedSize = WidgetSizePreset.LARGE_4X4,
        accentHex = "#2EE59D",
        tags = listOf("DevOps", "Monospace"),
      ),
      PromptTemplate(
        id = "dev_bug_triage_counter",
        title = "Quick Bug & PR Counter",
        category = TemplateCategory.DEVELOPER,
        summary = "2×2 quick increment/decrement counter for triaging issues or PR reviews.",
        prompt =
          "Create a 2x2 developer utility widget titled PRs Reviewed with a large monospace counter, +1 Done button, -1 button, and Reset button with cyan accents.",
        suggestedSize = WidgetSizePreset.COMPACT_2X2,
        accentHex = "#00E5FF",
        tags = listOf("Counter", "2×2"),
      ),
    )
}
