package com.example.model

import java.util.UUID

data class PrebuiltWidgetTemplate(
  val id: String,
  val title: String,
  val subtitle: String,
  val category: WidgetCategory,
  val tags: List<String>,
  val featured: Boolean = false,
  val createBlueprint: () -> WidgetBlueprint,
)

object PrebuiltTemplateCatalog {

  val ALL_TEMPLATES: List<PrebuiltWidgetTemplate> =
    listOf(
      // ── FEATURED ────────────────────────────────────────────────────────────────
      PrebuiltWidgetTemplate(
        id = "prebuilt_crypto_pulse",
        title = "Crypto Tracker",
        subtitle = "Live BTC & ETH USD spot prices via CoinGecko with 15m sync.",
        category = WidgetCategory.FINANCE,
        tags = listOf("Crypto", "BTC", "ETH", "CoinGecko", "Live API", "Finance"),
        featured = true,
        createBlueprint = {
          WidgetBlueprint(
            id = "prebuilt_crypto_pulse",
            title = "Crypto Tracker",
            description = "Live Bitcoin & Ethereum spot prices in USD",
            prompt =
              "Wide 4x2 OLED dark crypto tracker fetching live Bitcoin and Ethereum USD prices from CoinGecko API with monospace numbers and Refresh button.",
            sizePreset = WidgetSizePreset.WIDE_4X2,
            category = WidgetCategory.FINANCE,
            theme = WidgetThemePreset.OLED_BLACK.theme,
            initialState = emptyMap(),
            dataSource =
              WidgetDataSource(
                url =
                  "https://api.coingecko.com/api/v3/simple/price?ids=bitcoin,ethereum&vs_currencies=usd",
                refreshIntervalMinutes = 15,
                jsonBindings =
                  mapOf(
                    "btc_usd" to "bitcoin.usd",
                    "eth_usd" to "ethereum.usd",
                  ),
              ),
            root =
              WidgetNode.ColumnNode(
                paddingDp = 14,
                spacingDp = 10,
                children =
                  listOf(
                    WidgetNode.RowNode(
                      spacingDp = 8,
                      children =
                        listOf(
                          WidgetNode.TextNode(
                            text = "CRYPTO PULSE",
                            fontSizeSp = 12,
                            bold = true,
                            tone = TextTone.SECONDARY,
                          ),
                          WidgetNode.SpacerNode(flexible = true),
                          WidgetNode.BadgeNode(text = "USD", accentBackground = true),
                        ),
                    ),
                    WidgetNode.RowNode(
                      spacingDp = 10,
                      children =
                        listOf(
                          WidgetNode.ColumnNode(
                            weight = 1f,
                            paddingDp = 10,
                            spacingDp = 2,
                            surfaceBackground = true,
                            cornerRadiusDp = 12,
                            children =
                              listOf(
                                WidgetNode.TextNode(
                                  text = "BITCOIN · BTC",
                                  fontSizeSp = 10,
                                  bold = true,
                                  tone = TextTone.SECONDARY,
                                ),
                                WidgetNode.TextNode(
                                  text = "$\u2009{{api.btc_usd}}",
                                  fontSizeSp = 18,
                                  bold = true,
                                  monospace = true,
                                  tone = TextTone.PRIMARY,
                                  maxLines = 1,
                                ),
                              ),
                          ),
                          WidgetNode.ColumnNode(
                            weight = 1f,
                            paddingDp = 10,
                            spacingDp = 2,
                            surfaceBackground = true,
                            cornerRadiusDp = 12,
                            children =
                              listOf(
                                WidgetNode.TextNode(
                                  text = "ETHEREUM · ETH",
                                  fontSizeSp = 10,
                                  bold = true,
                                  tone = TextTone.SECONDARY,
                                ),
                                WidgetNode.TextNode(
                                  text = "$\u2009{{api.eth_usd}}",
                                  fontSizeSp = 18,
                                  bold = true,
                                  monospace = true,
                                  tone = TextTone.ACCENT,
                                  maxLines = 1,
                                ),
                              ),
                          ),
                        ),
                    ),
                    WidgetNode.RowNode(
                      spacingDp = 8,
                      children =
                        listOf(
                          WidgetNode.TextNode(
                            text = "Updated {{last_updated}}",
                            fontSizeSp = 11,
                            monospace = true,
                            tone = TextTone.SECONDARY,
                            weight = 1f,
                            maxLines = 1,
                          ),
                          WidgetNode.ButtonNode(
                            label = "Refresh",
                            style = ButtonStyle.GHOST,
                            action = WidgetAction.RefreshApi,
                          ),
                        ),
                    ),
                  ),
              ),
          )
        },
      ),
      PrebuiltWidgetTemplate(
        id = "prebuilt_weather_live",
        title = "Live Weather Card",
        subtitle = "Real-time temperature & wind speed powered by Open-Meteo.",
        category = WidgetCategory.WEATHER,
        tags = listOf("Weather", "Temperature", "Wind", "Open-Meteo", "Live API"),
        featured = true,
        createBlueprint = {
          WidgetBlueprint(
            id = "prebuilt_weather_live",
            title = "Live Weather Card",
            description = "Live Berlin temperature and wind speed",
            prompt =
              "Wide 4x2 OLED dark weather widget fetching live temperature and wind speed for Berlin from Open-Meteo API with bold readout and Refresh button.",
            sizePreset = WidgetSizePreset.WIDE_4X2,
            category = WidgetCategory.WEATHER,
            theme = WidgetThemePreset.OLED_BLACK.theme,
            initialState = emptyMap(),
            dataSource =
              WidgetDataSource(
                url =
                  "https://api.open-meteo.com/api/v1/forecast?latitude=52.52&longitude=13.41&current=temperature_2m,wind_speed_10m",
                refreshIntervalMinutes = 30,
                jsonBindings =
                  mapOf(
                    "temp_c" to "current.temperature_2m",
                    "wind_kmh" to "current.wind_speed_10m",
                  ),
              ),
            root =
              WidgetNode.ColumnNode(
                paddingDp = 14,
                spacingDp = 10,
                children =
                  listOf(
                    WidgetNode.RowNode(
                      spacingDp = 8,
                      children =
                        listOf(
                          WidgetNode.ColumnNode(
                            weight = 1f,
                            spacingDp = 2,
                            children =
                              listOf(
                                WidgetNode.TextNode(
                                  text = "BERLIN",
                                  fontSizeSp = 11,
                                  bold = true,
                                  tone = TextTone.SECONDARY,
                                ),
                                WidgetNode.TextNode(
                                  text = "{{date_today}}",
                                  fontSizeSp = 12,
                                  tone = TextTone.SECONDARY,
                                  maxLines = 1,
                                ),
                              ),
                          ),
                          WidgetNode.BadgeNode(
                            text = "Wind {{api.wind_kmh}} km/h",
                            accentBackground = true,
                          ),
                        ),
                    ),
                    WidgetNode.RowNode(
                      spacingDp = 12,
                      children =
                        listOf(
                          WidgetNode.TextNode(
                            text = "{{api.temp_c}}°C",
                            fontSizeSp = 32,
                            bold = true,
                            monospace = true,
                            tone = TextTone.PRIMARY,
                            weight = 1f,
                            maxLines = 1,
                          ),
                          WidgetNode.ButtonNode(
                            label = "Refresh",
                            style = ButtonStyle.SECONDARY,
                            action = WidgetAction.RefreshApi,
                          ),
                        ),
                    ),
                    WidgetNode.TextNode(
                      text = "Open-Meteo · Updated {{last_updated}}",
                      fontSizeSp = 11,
                      monospace = true,
                      tone = TextTone.SECONDARY,
                      maxLines = 1,
                    ),
                  ),
              ),
          )
        },
      ),
      PrebuiltWidgetTemplate(
        id = "prebuilt_quick_notes",
        title = "Quick Notes Board",
        subtitle = "Pinned scratchpad with tag cycler and checkable reminders.",
        category = WidgetCategory.PRODUCTIVITY,
        tags = listOf("Notes", "Quick Notes", "Scratchpad", "Checklist", "Reminders"),
        featured = true,
        createBlueprint = {
          WidgetBlueprint(
            id = "prebuilt_quick_notes",
            title = "Quick Notes Board",
            description = "Pinned quick notes with interactive reminder checkboxes",
            prompt =
              "Large 4x4 quick notes widget with category cycler, highlighted note card, 3 pinned reminder checkboxes, progress bar, Edit button, and Reset button.",
            sizePreset = WidgetSizePreset.LARGE_4X4,
            category = WidgetCategory.PRODUCTIVITY,
            theme = WidgetThemePreset.OLED_BLACK.theme,
            initialState =
              mapOf(
                "board" to WidgetStateValue.StrVal("Inbox"),
                "n1" to WidgetStateValue.BoolVal(false),
                "n2" to WidgetStateValue.BoolVal(false),
                "n3" to WidgetStateValue.BoolVal(false),
              ),
            completionCondition = CompletionCondition(allBooleansTrue = true),
            root =
              WidgetNode.ColumnNode(
                paddingDp = 14,
                spacingDp = 10,
                children =
                  listOf(
                    WidgetNode.RowNode(
                      spacingDp = 8,
                      children =
                        listOf(
                          WidgetNode.TextNode(
                            text = "QUICK NOTES",
                            fontSizeSp = 12,
                            bold = true,
                            tone = TextTone.PRIMARY,
                            weight = 1f,
                          ),
                          WidgetNode.BadgeNode(
                            text = "{{state.board}}",
                            accentBackground = true,
                          ),
                          WidgetNode.BadgeNode(
                            text = "{{completed_count}}/{{total_count}}",
                            accentBackground = false,
                          ),
                        ),
                    ),
                    WidgetNode.ColumnNode(
                      paddingDp = 10,
                      spacingDp = 4,
                      surfaceBackground = true,
                      cornerRadiusDp = 12,
                      children =
                        listOf(
                          WidgetNode.TextNode(
                            text = "Pinned Note",
                            fontSizeSp = 10,
                            bold = true,
                            tone = TextTone.ACCENT,
                          ),
                          WidgetNode.TextNode(
                            text = "Tap Edit in Studio to personalize your daily memo or reminder.",
                            fontSizeSp = 12,
                            tone = TextTone.PRIMARY,
                            maxLines = 2,
                          ),
                        ),
                    ),
                    WidgetNode.ProgressBarNode(heightDp = 6),
                    WidgetNode.CheckboxRowNode(
                      label = "Reply to team message",
                      stateKey = "n1",
                      subtitle = "Before lunch",
                    ),
                    WidgetNode.CheckboxRowNode(
                      label = "Draft tomorrow's plan",
                      stateKey = "n2",
                      subtitle = "Top 3 priorities",
                    ),
                    WidgetNode.CheckboxRowNode(
                      label = "Pick up groceries",
                      stateKey = "n3",
                      subtitle = "Coffee & fruit",
                    ),
                    WidgetNode.RowNode(
                      spacingDp = 8,
                      children =
                        listOf(
                          WidgetNode.ButtonNode(
                            label = "Tag",
                            style = ButtonStyle.SECONDARY,
                            weight = 1f,
                            fillWidth = true,
                            action =
                              WidgetAction.CycleOption(
                                key = "board",
                                options = listOf("Inbox", "Ideas", "Errands"),
                              ),
                          ),
                          WidgetNode.ButtonNode(
                            label = "Edit",
                            style = ButtonStyle.PRIMARY,
                            weight = 1f,
                            fillWidth = true,
                            action = WidgetAction.OpenStudio,
                          ),
                          WidgetNode.ButtonNode(
                            label = "Reset",
                            style = ButtonStyle.GHOST,
                            action = WidgetAction.ResetAllState,
                          ),
                        ),
                    ),
                  ),
              ),
          )
        },
      ),

      // ── ADDITIONAL POPULAR LAYOUTS ──────────────────────────────────────────────
      PrebuiltWidgetTemplate(
        id = "prebuilt_btc_mini",
        title = "BTC Spot Tile",
        subtitle = "Neon 2×2 Bitcoin spot price ticker with 1-tap refresh.",
        category = WidgetCategory.FINANCE,
        tags = listOf("Crypto", "Bitcoin", "BTC", "2x2", "Neon", "Live API"),
        createBlueprint = {
          WidgetBlueprint(
            id = "prebuilt_btc_mini",
            title = "BTC Spot Tile",
            description = "Compact Bitcoin spot ticker in Cyberpunk Neon",
            prompt =
              "Compact 2x2 cyberpunk neon widget showing live Bitcoin USD price from CoinGecko with Refresh button.",
            sizePreset = WidgetSizePreset.COMPACT_2X2,
            category = WidgetCategory.FINANCE,
            theme = WidgetThemePreset.CYBERPUNK_NEON.theme,
            initialState = emptyMap(),
            dataSource =
              WidgetDataSource(
                url = "https://api.coingecko.com/api/v3/simple/price?ids=bitcoin&vs_currencies=usd",
                refreshIntervalMinutes = 15,
                jsonBindings = mapOf("btc_usd" to "bitcoin.usd"),
              ),
            root =
              WidgetNode.ColumnNode(
                paddingDp = 14,
                spacingDp = 8,
                children =
                  listOf(
                    WidgetNode.RowNode(
                      spacingDp = 6,
                      children =
                        listOf(
                          WidgetNode.TextNode(
                            text = "BTC / USD",
                            fontSizeSp = 11,
                            bold = true,
                            tone = TextTone.SECONDARY,
                            weight = 1f,
                          ),
                          WidgetNode.BadgeNode(text = "LIVE", accentBackground = true),
                        ),
                    ),
                    WidgetNode.TextNode(
                      text = "$\u2009{{api.btc_usd}}",
                      fontSizeSp = 22,
                      bold = true,
                      monospace = true,
                      tone = TextTone.PRIMARY,
                      maxLines = 1,
                    ),
                    WidgetNode.TextNode(
                      text = "Sync {{last_updated}}",
                      fontSizeSp = 11,
                      monospace = true,
                      tone = TextTone.SECONDARY,
                      maxLines = 1,
                    ),
                    WidgetNode.ButtonNode(
                      label = "Refresh",
                      style = ButtonStyle.PRIMARY,
                      fillWidth = true,
                      action = WidgetAction.RefreshApi,
                    ),
                  ),
              ),
          )
        },
      ),
      PrebuiltWidgetTemplate(
        id = "prebuilt_weather_mini",
        title = "Minimal Weather Tile",
        subtitle = "Clean light 2×2 tile tracking live Tokyo temperature.",
        category = WidgetCategory.WEATHER,
        tags = listOf("Weather", "Tokyo", "Light", "Minimal", "2x2", "Live API"),
        createBlueprint = {
          WidgetBlueprint(
            id = "prebuilt_weather_mini",
            title = "Minimal Weather Tile",
            description = "Minimalist light 2×2 Tokyo weather readout",
            prompt =
              "Compact 2x2 minimalist light weather tile showing live Tokyo temperature from Open-Meteo API.",
            sizePreset = WidgetSizePreset.COMPACT_2X2,
            category = WidgetCategory.WEATHER,
            theme = WidgetThemePreset.MINIMALIST_LIGHT.theme,
            initialState = emptyMap(),
            dataSource =
              WidgetDataSource(
                url =
                  "https://api.open-meteo.com/api/v1/forecast?latitude=35.68&longitude=139.76&current=temperature_2m",
                refreshIntervalMinutes = 30,
                jsonBindings = mapOf("temp_c" to "current.temperature_2m"),
              ),
            root =
              WidgetNode.ColumnNode(
                paddingDp = 14,
                spacingDp = 8,
                children =
                  listOf(
                    WidgetNode.TextNode(
                      text = "TOKYO",
                      fontSizeSp = 11,
                      bold = true,
                      tone = TextTone.SECONDARY,
                    ),
                    WidgetNode.TextNode(
                      text = "{{api.temp_c}}°",
                      fontSizeSp = 36,
                      bold = true,
                      monospace = true,
                      tone = TextTone.PRIMARY,
                      maxLines = 1,
                    ),
                    WidgetNode.TextNode(
                      text = "Updated {{last_updated}}",
                      fontSizeSp = 11,
                      tone = TextTone.SECONDARY,
                      maxLines = 1,
                    ),
                    WidgetNode.ButtonNode(
                      label = "Refresh",
                      style = ButtonStyle.SECONDARY,
                      fillWidth = true,
                      action = WidgetAction.RefreshApi,
                    ),
                  ),
              ),
          )
        },
      ),
      PrebuiltWidgetTemplate(
        id = "prebuilt_sticky_note",
        title = "Sticky Note Mini",
        subtitle = "Crisp 2×2 reminder note with priority tag and done toggle.",
        category = WidgetCategory.PRODUCTIVITY,
        tags = listOf("Notes", "Sticky Note", "Memo", "Light", "2x2"),
        createBlueprint = {
          WidgetBlueprint(
            id = "prebuilt_sticky_note",
            title = "Sticky Note Mini",
            description = "Compact memo card with priority cycler",
            prompt =
              "Compact 2x2 minimalist light sticky note widget with priority badge, quick memo text, and mark-done toggle.",
            sizePreset = WidgetSizePreset.COMPACT_2X2,
            category = WidgetCategory.PRODUCTIVITY,
            theme = WidgetThemePreset.MINIMALIST_LIGHT.theme,
            initialState =
              mapOf(
                "priority" to WidgetStateValue.StrVal("Today"),
                "done" to WidgetStateValue.BoolVal(false),
              ),
            completionCondition = CompletionCondition(requiredTrueKeys = listOf("done")),
            root =
              WidgetNode.ColumnNode(
                paddingDp = 12,
                spacingDp = 6,
                children =
                  listOf(
                    WidgetNode.RowNode(
                      spacingDp = 6,
                      children =
                        listOf(
                          WidgetNode.TextNode(
                            text = "NOTE",
                            fontSizeSp = 11,
                            bold = true,
                            tone = TextTone.SECONDARY,
                            weight = 1f,
                          ),
                          WidgetNode.BadgeNode(
                            text = "{{state.priority}}",
                            accentBackground = true,
                          ),
                        ),
                    ),
                    WidgetNode.TextNode(
                      text = "Send weekend itinerary & confirm flights.",
                      fontSizeSp = 13,
                      bold = true,
                      tone = TextTone.PRIMARY,
                      maxLines = 3,
                    ),
                    WidgetNode.CheckboxRowNode(label = "Mark done", stateKey = "done"),
                    WidgetNode.ButtonNode(
                      label = "Cycle Tag",
                      style = ButtonStyle.SECONDARY,
                      fillWidth = true,
                      action =
                        WidgetAction.CycleOption(
                          key = "priority",
                          options = listOf("Today", "Later", "Pinned"),
                        ),
                    ),
                  ),
              ),
          )
        },
      ),
      PrebuiltWidgetTemplate(
        id = "prebuilt_fx_rates",
        title = "USD FX Rates",
        subtitle = "Live USD to EUR & GBP exchange rates via Frankfurter API.",
        category = WidgetCategory.FINANCE,
        tags = listOf("Finance", "FX", "Currency", "EUR", "GBP", "Live API"),
        createBlueprint = {
          WidgetBlueprint(
            id = "prebuilt_fx_rates",
            title = "USD FX Rates",
            description = "Compact USD to EUR & GBP currency snapshot",
            prompt =
              "Compact 2x2 OLED dark currency widget fetching live USD to EUR and GBP rates from Frankfurter API.",
            sizePreset = WidgetSizePreset.COMPACT_2X2,
            category = WidgetCategory.FINANCE,
            theme = WidgetThemePreset.OLED_BLACK.theme,
            initialState = emptyMap(),
            dataSource =
              WidgetDataSource(
                url = "https://api.frankfurter.app/latest?from=USD&to=EUR,GBP",
                refreshIntervalMinutes = 60,
                jsonBindings =
                  mapOf(
                    "eur" to "rates.EUR",
                    "gbp" to "rates.GBP",
                  ),
              ),
            root =
              WidgetNode.ColumnNode(
                paddingDp = 14,
                spacingDp = 8,
                children =
                  listOf(
                    WidgetNode.RowNode(
                      children =
                        listOf(
                          WidgetNode.TextNode(
                            text = "FX · 1 USD",
                            fontSizeSp = 11,
                            bold = true,
                            tone = TextTone.SECONDARY,
                            weight = 1f,
                          ),
                          WidgetNode.BadgeNode(text = "LIVE", accentBackground = true),
                        )
                    ),
                    WidgetNode.RowNode(
                      children =
                        listOf(
                          WidgetNode.TextNode(
                            text = "EUR",
                            fontSizeSp = 12,
                            bold = true,
                            tone = TextTone.SECONDARY,
                            weight = 1f,
                          ),
                          WidgetNode.TextNode(
                            text = "{{api.eur}}",
                            fontSizeSp = 16,
                            bold = true,
                            monospace = true,
                            tone = TextTone.PRIMARY,
                          ),
                        )
                    ),
                    WidgetNode.RowNode(
                      children =
                        listOf(
                          WidgetNode.TextNode(
                            text = "GBP",
                            fontSizeSp = 12,
                            bold = true,
                            tone = TextTone.SECONDARY,
                            weight = 1f,
                          ),
                          WidgetNode.TextNode(
                            text = "{{api.gbp}}",
                            fontSizeSp = 16,
                            bold = true,
                            monospace = true,
                            tone = TextTone.ACCENT,
                          ),
                        )
                    ),
                    WidgetNode.ButtonNode(
                      label = "Refresh",
                      style = ButtonStyle.GHOST,
                      fillWidth = true,
                      action = WidgetAction.RefreshApi,
                    ),
                  ),
              ),
          )
        },
      ),
      PrebuiltWidgetTemplate(
        id = "prebuilt_daily_top3",
        title = "Daily Top 3 MITs",
        subtitle = "Stay focused on your 3 most important tasks with auto-green completion.",
        category = WidgetCategory.PRODUCTIVITY,
        tags = listOf("Tasks", "Checklist", "Priorities", "Progress"),
        createBlueprint = {
          WidgetBlueprint(
            id = "prebuilt_daily_top3",
            title = "Daily Top 3 MITs",
            description = "Interactive 3-task daily focus checklist",
            prompt =
              "Large 4x4 OLED dark widget with 3 daily priority checkboxes, progress bar, completion badge, and Reset button.",
            sizePreset = WidgetSizePreset.LARGE_4X4,
            category = WidgetCategory.PRODUCTIVITY,
            theme = WidgetThemePreset.OLED_BLACK.theme,
            initialState =
              mapOf(
                "mit_1" to WidgetStateValue.BoolVal(false),
                "mit_2" to WidgetStateValue.BoolVal(false),
                "mit_3" to WidgetStateValue.BoolVal(false),
              ),
            completionCondition = CompletionCondition(allBooleansTrue = true),
            root =
              WidgetNode.ColumnNode(
                paddingDp = 14,
                spacingDp = 10,
                children =
                  listOf(
                    WidgetNode.RowNode(
                      spacingDp = 8,
                      children =
                        listOf(
                          WidgetNode.TextNode(
                            text = "TODAY'S TOP 3",
                            fontSizeSp = 13,
                            bold = true,
                            tone = TextTone.PRIMARY,
                            weight = 1f,
                          ),
                          WidgetNode.BadgeNode(
                            text = "{{completed_count}}/{{total_count}}",
                            accentBackground = true,
                          ),
                        ),
                    ),
                    WidgetNode.ProgressBarNode(heightDp = 8),
                    WidgetNode.CheckboxRowNode(
                      label = "Deep work block",
                      stateKey = "mit_1",
                      subtitle = "90 min uninterrupted",
                    ),
                    WidgetNode.CheckboxRowNode(
                      label = "Ship key deliverable",
                      stateKey = "mit_2",
                      subtitle = "Finish & review",
                    ),
                    WidgetNode.CheckboxRowNode(
                      label = "Clear inbox zero",
                      stateKey = "mit_3",
                      subtitle = "Reply to urgent threads",
                    ),
                    WidgetNode.ButtonNode(
                      label = "Reset Day",
                      style = ButtonStyle.SECONDARY,
                      fillWidth = true,
                      action = WidgetAction.ResetAllState,
                    ),
                  ),
              ),
          )
        },
      ),
      PrebuiltWidgetTemplate(
        id = "prebuilt_focus_tracker",
        title = "Focus Session Tracker",
        subtitle = "Switch focus modes and log completed deep-work blocks.",
        category = WidgetCategory.PRODUCTIVITY,
        tags = listOf("Focus", "Pomodoro", "Counter", "Timer"),
        createBlueprint = {
          WidgetBlueprint(
            id = "prebuilt_focus_tracker",
            title = "Focus Session Tracker",
            description = "Mode cycler with session counter",
            prompt =
              "Wide 4x2 focus tracker widget with mode cycler, +1/-1 session counter, and Reset button.",
            sizePreset = WidgetSizePreset.WIDE_4X2,
            category = WidgetCategory.PRODUCTIVITY,
            theme = WidgetThemePreset.OLED_BLACK.theme,
            initialState =
              mapOf(
                "mode" to WidgetStateValue.StrVal("Deep Work"),
                "sessions" to WidgetStateValue.NumVal(0.0),
              ),
            root =
              WidgetNode.ColumnNode(
                paddingDp = 14,
                spacingDp = 10,
                children =
                  listOf(
                    WidgetNode.RowNode(
                      spacingDp = 8,
                      children =
                        listOf(
                          WidgetNode.TextNode(
                            text = "FOCUS LOG",
                            fontSizeSp = 12,
                            bold = true,
                            tone = TextTone.SECONDARY,
                            weight = 1f,
                          ),
                          WidgetNode.BadgeNode(
                            text = "{{state.mode}}",
                            accentBackground = true,
                          ),
                        ),
                    ),
                    WidgetNode.RowNode(
                      spacingDp = 8,
                      children =
                        listOf(
                          WidgetNode.TextNode(
                            text = "{{state.sessions}}",
                            fontSizeSp = 30,
                            bold = true,
                            monospace = true,
                            tone = TextTone.PRIMARY,
                          ),
                          WidgetNode.TextNode(
                            text = "sessions\ntoday",
                            fontSizeSp = 12,
                            tone = TextTone.SECONDARY,
                            weight = 1f,
                          ),
                          WidgetNode.ButtonNode(
                            label = "−1",
                            style = ButtonStyle.SECONDARY,
                            action = WidgetAction.DecrementState("sessions", step = 1.0, min = 0.0),
                          ),
                          WidgetNode.ButtonNode(
                            label = "+1",
                            style = ButtonStyle.PRIMARY,
                            action = WidgetAction.IncrementState("sessions", step = 1.0, max = 16.0),
                          ),
                        ),
                    ),
                    WidgetNode.RowNode(
                      spacingDp = 8,
                      children =
                        listOf(
                          WidgetNode.ButtonNode(
                            label = "Switch Mode",
                            style = ButtonStyle.SECONDARY,
                            weight = 1f,
                            fillWidth = true,
                            action =
                              WidgetAction.CycleOption(
                                key = "mode",
                                options = listOf("Deep Work", "Short Break", "Review"),
                              ),
                          ),
                          WidgetNode.ButtonNode(
                            label = "Reset",
                            style = ButtonStyle.GHOST,
                            action = WidgetAction.ResetAllState,
                          ),
                        ),
                    ),
                  ),
              ),
          )
        },
      ),
      PrebuiltWidgetTemplate(
        id = "prebuilt_daily_wisdom",
        title = "Daily Wisdom Card",
        subtitle = "Minimal editorial quote card powered by AdviceSlip API.",
        category = WidgetCategory.AESTHETICS,
        tags = listOf("Quote", "Wisdom", "Aesthetic", "Live API", "OLED"),
        createBlueprint = {
          WidgetBlueprint(
            id = "prebuilt_daily_wisdom",
            title = "Daily Wisdom Card",
            description = "Editorial quote card pulling fresh daily advice",
            prompt =
              "Wide 4x2 pure-black editorial quote widget fetching live advice from AdviceSlip API with Refresh button.",
            sizePreset = WidgetSizePreset.WIDE_4X2,
            category = WidgetCategory.AESTHETICS,
            theme = WidgetThemePreset.OLED_BLACK.theme,
            initialState = emptyMap(),
            dataSource =
              WidgetDataSource(
                url = "https://api.adviceslip.com/advice",
                refreshIntervalMinutes = 360,
                jsonBindings = mapOf("quote" to "slip.advice"),
              ),
            root =
              WidgetNode.ColumnNode(
                paddingDp = 16,
                spacingDp = 10,
                children =
                  listOf(
                    WidgetNode.RowNode(
                      children =
                        listOf(
                          WidgetNode.TextNode(
                            text = "DAILY WISDOM",
                            fontSizeSp = 11,
                            bold = true,
                            tone = TextTone.ACCENT,
                            weight = 1f,
                          ),
                          WidgetNode.TextNode(
                            text = "{{date_today}}",
                            fontSizeSp = 11,
                            tone = TextTone.SECONDARY,
                          ),
                        )
                    ),
                    WidgetNode.TextNode(
                      text = "“{{api.quote}}”",
                      fontSizeSp = 15,
                      bold = true,
                      tone = TextTone.PRIMARY,
                      maxLines = 4,
                    ),
                    WidgetNode.RowNode(
                      children =
                        listOf(
                          WidgetNode.TextNode(
                            text = "Updated {{last_updated}}",
                            fontSizeSp = 11,
                            monospace = true,
                            tone = TextTone.SECONDARY,
                            weight = 1f,
                          ),
                          WidgetNode.ButtonNode(
                            label = "New Quote",
                            style = ButtonStyle.GHOST,
                            action = WidgetAction.RefreshApi,
                          ),
                        )
                    ),
                  ),
              ),
          )
        },
      ),
      PrebuiltWidgetTemplate(
        id = "prebuilt_hydration",
        title = "Hydration Tracker",
        subtitle = "Track 8 glasses a day with a visual progress bar and quick buttons.",
        category = WidgetCategory.HEALTH,
        tags = listOf("Health", "Water", "Hydration", "Counter", "2x2"),
        createBlueprint = {
          WidgetBlueprint(
            id = "prebuilt_hydration",
            title = "Hydration Tracker",
            description = "8-glass daily water counter with progress bar",
            prompt =
              "Compact 2x2 hydration counter widget with +1 and -1 buttons, 8-glass goal, and progress bar.",
            sizePreset = WidgetSizePreset.COMPACT_2X2,
            category = WidgetCategory.HEALTH,
            theme = WidgetThemePreset.OLED_BLACK.theme,
            initialState =
              mapOf(
                "glasses" to WidgetStateValue.NumVal(0.0),
              ),
            root =
              WidgetNode.ColumnNode(
                paddingDp = 14,
                spacingDp = 8,
                children =
                  listOf(
                    WidgetNode.RowNode(
                      children =
                        listOf(
                          WidgetNode.TextNode(
                            text = "WATER",
                            fontSizeSp = 11,
                            bold = true,
                            tone = TextTone.SECONDARY,
                            weight = 1f,
                          ),
                          WidgetNode.BadgeNode(
                            text = "{{state.glasses}}/8",
                            accentBackground = true,
                          ),
                        )
                    ),
                    WidgetNode.ProgressBarNode(
                      numeratorKey = "glasses",
                      denominatorKey = "goal",
                      maxValue = 8.0,
                      heightDp = 8,
                    ),
                    WidgetNode.RowNode(
                      spacingDp = 8,
                      children =
                        listOf(
                          WidgetNode.ButtonNode(
                            label = "−1",
                            style = ButtonStyle.SECONDARY,
                            weight = 1f,
                            fillWidth = true,
                            action = WidgetAction.DecrementState("glasses", step = 1.0, min = 0.0),
                          ),
                          WidgetNode.ButtonNode(
                            label = "+1",
                            style = ButtonStyle.PRIMARY,
                            weight = 1f,
                            fillWidth = true,
                            action = WidgetAction.IncrementState("glasses", step = 1.0, max = 8.0),
                          ),
                        ),
                    ),
                    WidgetNode.ButtonNode(
                      label = "Reset",
                      style = ButtonStyle.GHOST,
                      fillWidth = true,
                      action = WidgetAction.ResetAllState,
                    ),
                  ),
              ),
          )
        },
      ),
      PrebuiltWidgetTemplate(
        id = "prebuilt_cyber_status",
        title = "Cyberpunk Status Tile",
        subtitle = "Neon clock & vibe badge for instant status toggling.",
        category = WidgetCategory.AESTHETICS,
        tags = listOf("Clock", "Status", "Cyberpunk", "Neon", "2x2"),
        createBlueprint = {
          WidgetBlueprint(
            id = "prebuilt_cyber_status",
            title = "Cyberpunk Status Tile",
            description = "Neon 2×2 clock and current status switcher",
            prompt =
              "Compact 2x2 cyberpunk neon status tile showing live time, date, and tappable status cycler.",
            sizePreset = WidgetSizePreset.COMPACT_2X2,
            category = WidgetCategory.AESTHETICS,
            theme = WidgetThemePreset.CYBERPUNK_NEON.theme,
            initialState =
              mapOf(
                "status" to WidgetStateValue.StrVal("Locked In"),
              ),
            root =
              WidgetNode.ColumnNode(
                paddingDp = 14,
                spacingDp = 8,
                children =
                  listOf(
                    WidgetNode.TextNode(
                      text = "{{date_today}}",
                      fontSizeSp = 11,
                      bold = true,
                      tone = TextTone.SECONDARY,
                    ),
                    WidgetNode.TextNode(
                      text = "{{time_now}}",
                      fontSizeSp = 28,
                      bold = true,
                      monospace = true,
                      tone = TextTone.PRIMARY,
                      maxLines = 1,
                    ),
                    WidgetNode.BadgeNode(
                      text = "{{state.status}}",
                      accentBackground = true,
                    ),
                    WidgetNode.ButtonNode(
                      label = "Switch Vibe",
                      style = ButtonStyle.PRIMARY,
                      fillWidth = true,
                      action =
                        WidgetAction.CycleOption(
                          key = "status",
                          options = listOf("Locked In", "Flow State", "AFK"),
                        ),
                    ),
                  ),
              ),
          )
        },
      ),
    )

  val AVAILABLE_CATEGORIES: List<WidgetCategory> =
    ALL_TEMPLATES.map { it.category }.distinct()

  fun featuredTemplates(): List<PrebuiltWidgetTemplate> =
    ALL_TEMPLATES.filter { it.featured }

  fun filter(
    category: WidgetCategory? = null,
    query: String = "",
  ): List<PrebuiltWidgetTemplate> {
    val q = query.trim().lowercase()
    return ALL_TEMPLATES.filter { template ->
      val matchesCategory = category == null || template.category == category
      val matchesQuery =
        q.isEmpty() ||
          template.title.lowercase().contains(q) ||
          template.subtitle.lowercase().contains(q) ||
          template.category.label.lowercase().contains(q) ||
          template.tags.any { it.lowercase().contains(q) }
      matchesCategory && matchesQuery
    }
  }

  fun instantiateBlueprint(
    template: PrebuiltWidgetTemplate,
    nowMillis: Long = System.currentTimeMillis(),
    idFactory: () -> String = { UUID.randomUUID().toString() },
  ): WidgetBlueprint {
    return template.createBlueprint().copy(
      id = idFactory(),
      createdAt = nowMillis,
      updatedAt = nowMillis,
    )
  }

  fun matchesSavedCopy(
    blueprint: WidgetBlueprint,
    template: PrebuiltWidgetTemplate,
  ): Boolean {
    val source = template.createBlueprint()
    return blueprint.prompt == source.prompt &&
      blueprint.title == source.title &&
      blueprint.dataSource?.url == source.dataSource?.url
  }

  fun findSavedCopy(
    template: PrebuiltWidgetTemplate,
    saved: List<WidgetBlueprint>,
  ): WidgetBlueprint? = saved.firstOrNull { matchesSavedCopy(it, template) }

  fun resolveSavedOrInstantiate(
    template: PrebuiltWidgetTemplate,
    saved: List<WidgetBlueprint>,
    nowMillis: Long = System.currentTimeMillis(),
    idFactory: () -> String = { UUID.randomUUID().toString() },
  ): WidgetBlueprint =
    findSavedCopy(template, saved)
      ?: instantiateBlueprint(template, nowMillis = nowMillis, idFactory = idFactory)
}
