package com.example

import com.example.model.CompletionCondition
import com.example.model.GlanceCodeOptions
import com.example.model.GlanceKotlinCodeGenerator
import com.example.model.PollingIntervalHelper
import com.example.model.PollingUnit
import com.example.model.PrebuiltTemplateCatalog
import com.example.model.TelemetryAggregator
import com.example.model.TelemetryEventType
import com.example.model.TelemetryRecord
import com.example.model.WidgetAction
import com.example.model.WidgetBlueprint
import com.example.model.WidgetCategory
import com.example.model.WidgetEngine
import com.example.model.WidgetNode
import com.example.model.WidgetSizePreset
import com.example.model.WidgetStateValue
import com.example.model.WidgetTheme
import com.example.model.WidgetThemePreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetEngineTest {

  @Test
  fun checklistActionsAndCompletionConditionUpdateProgressAndState() {
    val blueprint =
      WidgetBlueprint(
        id = "test-1",
        title = "Launch Checklist",
        description = "2 launch tasks",
        prompt = "test",
        sizePreset = WidgetSizePreset.LARGE_4X4,
        theme = WidgetTheme(),
        initialState =
          mapOf(
            "t1" to WidgetStateValue.BoolVal(false),
            "t2" to WidgetStateValue.BoolVal(false),
          ),
        completionCondition = CompletionCondition(allBooleansTrue = true),
        root =
          WidgetNode.ColumnNode(
            children =
              listOf(
                WidgetNode.TextNode(text = "{{completed_count}}/{{total_count}} done"),
                WidgetNode.ProgressBarNode(),
                WidgetNode.CheckboxRowNode(label = "QA", stateKey = "t1"),
                WidgetNode.CheckboxRowNode(label = "Ship", stateKey = "t2"),
              )
          ),
      )

    var state = blueprint.initialState
    assertFalse(WidgetEngine.isCompletionActive(blueprint, state))
    assertEquals(
      "0/2 done",
      WidgetEngine.interpolate("{{completed_count}}/{{total_count}} done", state, emptyMap()),
    )

    state = WidgetEngine.applyAction(WidgetAction.ToggleState("t1"), blueprint, state)
    assertFalse(WidgetEngine.isCompletionActive(blueprint, state))
    assertEquals(0.5f, WidgetEngine.evaluateProgress(WidgetNode.ProgressBarNode(), state), 0.001f)

    state = WidgetEngine.applyAction(WidgetAction.ToggleState("t2"), blueprint, state)
    assertTrue(WidgetEngine.isCompletionActive(blueprint, state))
    assertEquals(1.0f, WidgetEngine.evaluateProgress(WidgetNode.ProgressBarNode(), state), 0.001f)
    assertEquals(
      "2/2 done",
      WidgetEngine.interpolate("{{completed_count}}/{{total_count}} done", state, emptyMap()),
    )

    state = WidgetEngine.applyAction(WidgetAction.ResetAllState, blueprint, state)
    assertFalse(WidgetEngine.isCompletionActive(blueprint, state))
    assertEquals(WidgetStateValue.BoolVal(false), state["t1"])
  }

  @Test
  fun counterAndCycleActionsRespectBoundsAndInterpolation() {
    val blueprint =
      WidgetBlueprint(
        id = "test-2",
        title = "Hydration",
        description = "Water counter",
        prompt = "test",
        sizePreset = WidgetSizePreset.COMPACT_2X2,
        theme = WidgetTheme(),
        initialState =
          mapOf(
            "glasses" to WidgetStateValue.NumVal(1.0),
            "mode" to WidgetStateValue.StrVal("Focus"),
          ),
        root = WidgetNode.ColumnNode(),
      )

    var state = blueprint.initialState
    state = WidgetEngine.applyAction(WidgetAction.IncrementState("glasses", step = 1.0, max = 2.0), blueprint, state)
    assertEquals("2", WidgetEngine.interpolate("{{state.glasses}}", state, emptyMap()))

    state = WidgetEngine.applyAction(WidgetAction.IncrementState("glasses", step = 1.0, max = 2.0), blueprint, state)
    assertEquals("2", WidgetEngine.interpolate("{{state.glasses}}", state, emptyMap()))

    state =
      WidgetEngine.applyAction(
        WidgetAction.CycleOption("mode", listOf("Focus", "Break", "Done")),
        blueprint,
        state,
      )
    assertEquals("Break", WidgetEngine.interpolate("{{state.mode}}", state, emptyMap()))
  }

  @Test
  fun promptTemplateCatalogIncludesWeatherProductivityAndAesthetics() {
    val categories = com.example.ai.PromptTemplateCatalog.ALL_TEMPLATES.map { it.category }.toSet()
    assertTrue(com.example.ai.TemplateCategory.WEATHER in categories)
    assertTrue(com.example.ai.TemplateCategory.PRODUCTIVITY in categories)
    assertTrue(com.example.ai.TemplateCategory.AESTHETICS in categories)
    assertTrue(com.example.ai.PromptTemplateCatalog.ALL_TEMPLATES.all { it.prompt.isNotBlank() })
  }

  @Test
  fun presetThemeSelectionMatchesAndResolvesAllThreeThemes() {
    assertEquals(3, WidgetThemePreset.entries.size)
    WidgetThemePreset.entries.forEach { preset ->
      assertEquals(preset, WidgetThemePreset.fromTheme(preset.theme))
      assertEquals(
        preset,
        WidgetThemePreset.fromTheme(
          preset.theme.copy(
            backgroundColor = preset.theme.backgroundColor.lowercase(),
            accentColor = preset.theme.accentColor.lowercase(),
          )
        ),
      )
    }
    assertNull(
      WidgetThemePreset.fromTheme(
        WidgetTheme(backgroundColor = "#123456", accentColor = "#654321")
      )
    )
  }

  @Test
  fun widgetCategoryInferenceAndParsing() {
    assertEquals(WidgetCategory.WEATHER, WidgetCategory.fromString("weather"))
    assertEquals(WidgetCategory.AESTHETICS, WidgetCategory.fromString("Aesthetics"))
    assertNull(WidgetCategory.fromString("unknown"))

    assertEquals(
      WidgetCategory.WEATHER,
      WidgetCategory.infer("Berlin Sky", "Live temp", "open-meteo weather card"),
    )
    assertEquals(
      WidgetCategory.FINANCE,
      WidgetCategory.infer("BTC Pulse", "Spot USD", "coingecko bitcoin ticker"),
    )
    assertEquals(
      WidgetCategory.PRODUCTIVITY,
      WidgetCategory.infer("Daily MITs", "3 tasks", "interactive checklist"),
    )
    assertEquals(
      WidgetCategory.GENERAL,
      WidgetCategory.infer("My Counter", "Simple tally", "tap +1 button"),
    )
  }

  @Test
  fun pollingIntervalHelperFormatsAndNormalizes() {
    assertEquals("Manual only", PollingIntervalHelper.formatLabel(0))
    assertEquals("Every 15m", PollingIntervalHelper.formatLabel(15))
    assertEquals("Every 45m", PollingIntervalHelper.formatLabel(45))
    assertEquals("Every 1h", PollingIntervalHelper.formatLabel(60))
    assertEquals("Every 1h 30m", PollingIntervalHelper.formatLabel(90))
    assertEquals("Every 6h", PollingIntervalHelper.formatLabel(360))

    assertEquals(0, PollingIntervalHelper.normalizeMinutes(0, PollingUnit.MINUTES))
    assertEquals(15, PollingIntervalHelper.normalizeMinutes(5, PollingUnit.MINUTES))
    assertEquals(45, PollingIntervalHelper.normalizeMinutes(45, PollingUnit.MINUTES))
    assertEquals(120, PollingIntervalHelper.normalizeMinutes(2, PollingUnit.HOURS))
    assertEquals(1440, PollingIntervalHelper.normalizeMinutes(48, PollingUnit.HOURS))
  }

  @Test
  fun telemetryAggregatorComputesLatencyTokensAndSyncRate() {
    val emptySummary = TelemetryAggregator.summarize(emptyList())
    assertNull(emptySummary.avgApiLatencyMs)
    assertNull(emptySummary.syncSuccessRatePercent)
    assertEquals(0, emptySummary.totalTokens)

    val records =
      listOf(
        TelemetryRecord(
          id = 1L,
          eventType = TelemetryEventType.AI_GENERATION,
          widgetId = "w1",
          widgetTitle = "Weather Pro",
          providerOrEndpoint = "Built-in Gemini",
          latencyMs = 1200,
          promptTokens = 400,
          outputTokens = 300,
          totalTokens = 700,
          success = true,
          timestamp = 1000L,
        ),
        TelemetryRecord(
          id = 2L,
          eventType = TelemetryEventType.API_PREVIEW,
          widgetId = "w1",
          widgetTitle = "Weather Pro",
          providerOrEndpoint = "api.open-meteo.com",
          latencyMs = 100,
          success = true,
          timestamp = 2000L,
        ),
        TelemetryRecord(
          id = 3L,
          eventType = TelemetryEventType.BACKGROUND_SYNC,
          widgetId = "w1",
          widgetTitle = "Weather Pro",
          providerOrEndpoint = "api.open-meteo.com",
          latencyMs = 200,
          success = true,
          timestamp = 3000L,
        ),
        TelemetryRecord(
          id = 4L,
          eventType = TelemetryEventType.BACKGROUND_SYNC,
          widgetId = "w1",
          widgetTitle = "Weather Pro",
          providerOrEndpoint = "api.open-meteo.com",
          latencyMs = 300,
          success = false,
          errorMessage = "Timeout",
          timestamp = 4000L,
        ),
      )

    val summary = TelemetryAggregator.summarize(records)
    assertEquals(200L, summary.avgApiLatencyMs)
    assertEquals(300L, summary.p95ApiLatencyMs)
    assertEquals(3, summary.apiCallCount)
    assertEquals(400, summary.totalPromptTokens)
    assertEquals(300, summary.totalOutputTokens)
    assertEquals(700, summary.totalTokens)
    assertEquals(1, summary.aiGenerationCount)
    assertEquals(1, summary.syncSuccessCount)
    assertEquals(2, summary.syncTotalCount)
    assertEquals(50, summary.syncSuccessRatePercent)

    val w1 = summary.perWidgetStats.single()
    assertEquals("Weather Pro", w1.widgetTitle)
    assertEquals(200L, w1.avgApiLatencyMs)
    assertEquals(50, w1.syncSuccessRatePercent)
    assertEquals(700, w1.totalTokens)
  }

  @Test
  fun glanceKotlinCodeGeneratorProducesValidGlanceStructure() {
    val blueprint =
      WidgetBlueprint(
        id = "bp-glance-1",
        title = "Hydration Tracker",
        description = "Daily glasses counter",
        prompt = "hydration widget",
        sizePreset = WidgetSizePreset.WIDE_4X2,
        theme = WidgetThemePreset.CYBERPUNK_NEON.theme,
        initialState =
          mapOf(
            "glasses" to WidgetStateValue.NumVal(2.0),
            "goal_met" to WidgetStateValue.BoolVal(false),
          ),
        completionCondition = CompletionCondition(requiredTrueKeys = listOf("goal_met")),
        root =
          WidgetNode.ColumnNode(
            paddingDp = 12,
            children =
              listOf(
                WidgetNode.TextNode(text = "Glasses: {{state.glasses}}"),
                WidgetNode.ButtonNode(
                  label = "+1 Glass",
                  action = WidgetAction.IncrementState("glasses", step = 1.0, max = 8.0),
                ),
                WidgetNode.CheckboxRowNode(label = "Goal met", stateKey = "goal_met"),
              ),
          ),
      )

    assertEquals("HydrationTrackerWidget", GlanceKotlinCodeGenerator.suggestedClassName(blueprint.title))
    assertEquals("HydrationTrackerWidget.kt", GlanceKotlinCodeGenerator.suggestedFileName(blueprint))

    val fullCode =
      GlanceKotlinCodeGenerator.generate(
        blueprint = blueprint,
        options = GlanceCodeOptions(packageName = "dev.acme.widgets", includeReceiverAndCallbacks = true),
      )

    assertTrue(fullCode.contains("package dev.acme.widgets"))
    assertTrue(fullCode.contains("class HydrationTrackerWidget : GlanceAppWidget()"))
    assertTrue(fullCode.contains("class HydrationTrackerWidgetReceiver : GlanceAppWidgetReceiver()"))
    assertTrue(fullCode.contains("class HydrationTrackerWidgetActionCallback : ActionCallback"))
    assertTrue(fullCode.contains("Glasses: \${state_glasses}"))
    assertTrue(fullCode.contains("coerceAtMost(8.0)"))
    assertTrue(fullCode.contains("Color(0xFFFF2A85)"))

    val uiOnlyCode =
      GlanceKotlinCodeGenerator.generate(
        blueprint = blueprint,
        options = GlanceCodeOptions(packageName = "dev.acme.widgets", includeReceiverAndCallbacks = false),
      )
    assertFalse(uiOnlyCode.contains("GlanceAppWidgetReceiver"))
    assertFalse(uiOnlyCode.contains("ActionCallback"))
  }

  @Test
  fun prebuiltTemplateCatalogProvidesValidCryptoWeatherAndNotesLayouts() {
    val all = PrebuiltTemplateCatalog.ALL_TEMPLATES
    assertTrue(all.size >= 10)
    assertEquals(all.size, all.map { it.id }.toSet().size)

    val featuredIds = PrebuiltTemplateCatalog.featuredTemplates().map { it.id }.toSet()
    assertTrue("prebuilt_crypto_pulse" in featuredIds)
    assertTrue("prebuilt_weather_live" in featuredIds)
    assertTrue("prebuilt_quick_notes" in featuredIds)

    assertTrue(PrebuiltTemplateCatalog.filter(query = "crypto").isNotEmpty())
    assertTrue(PrebuiltTemplateCatalog.filter(query = "weather").isNotEmpty())
    assertTrue(PrebuiltTemplateCatalog.filter(query = "quick notes").isNotEmpty())
    assertTrue(
      PrebuiltTemplateCatalog.filter(category = WidgetCategory.FINANCE).all {
        it.category == WidgetCategory.FINANCE
      }
    )

    all.forEach { template ->
      val bp1 = PrebuiltTemplateCatalog.instantiateBlueprint(template, nowMillis = 100L) { "id-1" }
      val bp2 = PrebuiltTemplateCatalog.instantiateBlueprint(template, nowMillis = 200L) { "id-2" }
      assertEquals("id-1", bp1.id)
      assertEquals("id-2", bp2.id)
      assertEquals(100L, bp1.createdAt)
      assertEquals(200L, bp2.updatedAt)
      val ds = bp1.dataSource
      if (ds != null) {
        assertTrue(ds.url.startsWith("https://"))
        assertTrue(ds.jsonBindings.isNotEmpty())
      }
    }

    val quickNotes = all.first { it.id == "prebuilt_quick_notes" }.createBlueprint()
    var state = quickNotes.initialState
    state =
      WidgetEngine.applyAction(
        WidgetAction.CycleOption("board", listOf("Inbox", "Ideas", "Errands")),
        quickNotes,
        state,
      )
    assertEquals("Ideas", WidgetEngine.interpolate("{{state.board}}", state, emptyMap()))
    state = WidgetEngine.applyAction(WidgetAction.ToggleState("n1"), quickNotes, state)
    assertEquals(
      "1/3",
      WidgetEngine.interpolate("{{completed_count}}/{{total_count}}", state, emptyMap()),
    )
    assertFalse(WidgetEngine.isCompletionActive(quickNotes, state))
    state = WidgetEngine.applyAction(WidgetAction.ToggleState("n2"), quickNotes, state)
    state = WidgetEngine.applyAction(WidgetAction.ToggleState("n3"), quickNotes, state)
    assertTrue(WidgetEngine.isCompletionActive(quickNotes, state))
  }

  @Test
  fun prebuiltTemplateResolveReusesSavedCopyAndInstantiatesWhenMissing() {
    val template = PrebuiltTemplateCatalog.ALL_TEMPLATES.first { it.id == "prebuilt_quick_notes" }
    val savedCopy =
      PrebuiltTemplateCatalog.instantiateBlueprint(template, nowMillis = 50L) { "saved-notes" }
    val other =
      PrebuiltTemplateCatalog.instantiateBlueprint(
        PrebuiltTemplateCatalog.ALL_TEMPLATES.first { it.id == "prebuilt_crypto_pulse" },
        nowMillis = 40L,
      ) { "saved-crypto" }

    val reused =
      PrebuiltTemplateCatalog.resolveSavedOrInstantiate(
        template = template,
        saved = listOf(other, savedCopy),
        nowMillis = 90L,
      ) { "fresh-notes" }
    assertEquals("saved-notes", reused.id)
    assertEquals(savedCopy.title, reused.title)

    val created =
      PrebuiltTemplateCatalog.resolveSavedOrInstantiate(
        template = template,
        saved = listOf(other),
        nowMillis = 90L,
      ) { "fresh-notes" }
    assertEquals("fresh-notes", created.id)
    assertEquals(90L, created.createdAt)
    assertTrue(PrebuiltTemplateCatalog.matchesSavedCopy(created, template))
    assertFalse(PrebuiltTemplateCatalog.matchesSavedCopy(other, template))

    val customized = savedCopy.copy(title = "My Notes")
    assertFalse(PrebuiltTemplateCatalog.matchesSavedCopy(customized, template))
  }

  @Test
  fun detectsTimePlaceholdersInNestedNodes() {
    val clock =
      WidgetBlueprint(
        id = "clock",
        title = "Clock",
        description = "time",
        prompt = "clock",
        sizePreset = WidgetSizePreset.COMPACT_2X2,
        theme = WidgetTheme(),
        initialState = emptyMap(),
        root =
          WidgetNode.ColumnNode(
            children =
              listOf(
                WidgetNode.RowNode(
                  children =
                    listOf(
                      WidgetNode.TextNode(text = "Updated {{ last_updated }}"),
                      WidgetNode.BadgeNode(text = "{{date_today}}"),
                    )
                ),
                WidgetNode.TextNode(text = "{{time_now}}"),
              )
          ),
      )
    val staticWidget =
      clock.copy(
        id = "static",
        root = WidgetNode.TextNode(text = "Hello {{state.name}}"),
      )

    assertTrue(WidgetEngine.usesTimePlaceholders(clock))
    assertFalse(WidgetEngine.usesTimePlaceholders(staticWidget))
    assertTrue(
      WidgetEngine.usesTimePlaceholders(
        PrebuiltTemplateCatalog.ALL_TEMPLATES
          .first { it.id == "prebuilt_cyber_status" }
          .createBlueprint()
      )
    )
  }
}
