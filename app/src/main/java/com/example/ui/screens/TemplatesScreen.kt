package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.PromptTemplate
import com.example.ai.PromptTemplateCatalog
import com.example.ai.TemplateCategory
import com.example.model.PrebuiltTemplateCatalog
import com.example.model.PrebuiltWidgetTemplate
import com.example.model.WidgetCategory
import com.example.ui.components.PrebuiltTemplateCard
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.rememberStudioHaptics

private enum class TemplatesSubTab(val label: String) {
  READY_LAYOUTS("Ready Layouts"),
  AI_PROMPTS("AI Prompts"),
}

@Composable
fun TemplatesScreen(
  onUsePrebuiltTemplate: (PrebuiltWidgetTemplate) -> Unit,
  onPinPrebuiltTemplate: (PrebuiltWidgetTemplate) -> Unit,
  onPrefillPrompt: (PromptTemplate) -> Unit,
  onPrefillAndGenerate: (PromptTemplate) -> Unit,
  modifier: Modifier = Modifier,
) {
  val haptics = rememberStudioHaptics()
  var activeSubTab by rememberSaveable { mutableStateOf(TemplatesSubTab.READY_LAYOUTS) }
  var selectedPrebuiltCategoryName by rememberSaveable { mutableStateOf<String?>(null) }
  var selectedPromptCategory by rememberSaveable { mutableStateOf(TemplateCategory.ALL) }
  var searchQuery by rememberSaveable { mutableStateOf("") }

  val selectedPrebuiltCategory =
    remember(selectedPrebuiltCategoryName) {
      selectedPrebuiltCategoryName?.let { WidgetCategory.fromString(it) }
    }

  val featuredTemplates = remember { PrebuiltTemplateCatalog.featuredTemplates() }
  val filteredPrebuilt =
    remember(selectedPrebuiltCategory, searchQuery) {
      PrebuiltTemplateCatalog.filter(category = selectedPrebuiltCategory, query = searchQuery)
    }
  val filteredPrompts =
    remember(selectedPromptCategory, searchQuery) {
      PromptTemplateCatalog.ALL_TEMPLATES.filter { template ->
        val matchesCategory =
          selectedPromptCategory == TemplateCategory.ALL || template.category == selectedPromptCategory
        val q = searchQuery.trim().lowercase()
        val matchesQuery =
          q.isEmpty() ||
            template.title.lowercase().contains(q) ||
            template.summary.lowercase().contains(q) ||
            template.tags.any { it.lowercase().contains(q) }
        matchesCategory && matchesQuery
      }
    }

  BackHandler(enabled = activeSubTab == TemplatesSubTab.AI_PROMPTS) {
    activeSubTab = TemplatesSubTab.READY_LAYOUTS
  }

  Column(modifier = modifier.fillMaxSize()) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = "Templates",
          style = MaterialTheme.typography.headlineSmall,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
          text =
            if (activeSubTab == TemplatesSubTab.READY_LAYOUTS) {
              "Preview ready-made crypto, weather, and note widgets — load or pin in one tap."
            } else {
              "Browse curated AI prompts by category and tap to pre-fill the Studio."
            },
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      TemplatesSubTabBar(
        activeTab = activeSubTab,
        readyCount = PrebuiltTemplateCatalog.ALL_TEMPLATES.size,
        promptCount = PromptTemplateCatalog.ALL_TEMPLATES.size,
        onSelectTab = { tab ->
          if (activeSubTab != tab) {
            haptics.tick()
            activeSubTab = tab
          }
        },
      )

      OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        modifier = Modifier.fillMaxWidth().testTag("templates_search_input"),
        placeholder = {
          Text(
            text = "Search crypto, weather, quick notes, habits…",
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
              onClick = { searchQuery = "" },
              modifier = Modifier.testTag("templates_clear_search"),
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
        if (activeSubTab == TemplatesSubTab.READY_LAYOUTS) {
          val allSelected = selectedPrebuiltCategory == null
          FilterChip(
            selected = allSelected,
            onClick = {
              haptics.tick()
              selectedPrebuiltCategoryName = null
            },
            label = { Text("All (${PrebuiltTemplateCatalog.ALL_TEMPLATES.size})") },
            modifier = Modifier.heightIn(min = 48.dp).testTag("prebuilt_cat_ALL"),
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
              ),
          )
          PrebuiltTemplateCatalog.AVAILABLE_CATEGORIES.forEach { category ->
            val count =
              remember(category) {
                PrebuiltTemplateCatalog.ALL_TEMPLATES.count { it.category == category }
              }
            val selected = selectedPrebuiltCategory == category
            FilterChip(
              selected = selected,
              onClick = {
                haptics.tick()
                selectedPrebuiltCategoryName = category.name
              },
              label = { Text("${category.label} ($count)") },
              modifier = Modifier.heightIn(min = 48.dp).testTag("prebuilt_cat_${category.name}"),
              colors =
                FilterChipDefaults.filterChipColors(
                  selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                  selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            )
          }
        } else {
          TemplateCategory.entries.forEach { category ->
            val selected = category == selectedPromptCategory
            FilterChip(
              selected = selected,
              onClick = {
                haptics.tick()
                selectedPromptCategory = category
              },
              label = { Text(category.label) },
              modifier = Modifier.heightIn(min = 48.dp).testTag("template_cat_${category.name}"),
              colors =
                FilterChipDefaults.filterChipColors(
                  selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                  selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            )
          }
        }
      }
    }

    if (activeSubTab == TemplatesSubTab.READY_LAYOUTS) {
      val showFeaturedStrip = selectedPrebuiltCategory == null && searchQuery.isBlank()
      if (filteredPrebuilt.isEmpty()) {
        TemplatesEmptyState(
          query = searchQuery,
          onReset = {
            searchQuery = ""
            selectedPrebuiltCategoryName = null
          },
        )
      } else {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
          val columns = if (maxWidth >= 760.dp) 2 else 1
          LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
          ) {
            if (showFeaturedStrip && featuredTemplates.isNotEmpty()) {
              item(span = { GridItemSpan(maxLineSpan) }, key = "featured_header") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(
                    text = "Featured Layouts",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                  )
                  Text(
                    text = "Popular crypto, weather, and quick note starters",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              item(span = { GridItemSpan(maxLineSpan) }, key = "featured_strip") {
                LazyRow(
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                  modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                ) {
                  items(featuredTemplates, key = { "featured_${it.id}" }) { template ->
                    PrebuiltTemplateCard(
                      template = template,
                      compactWidth = true,
                      onUseLayout = { onUsePrebuiltTemplate(template) },
                      onPinLayout = { onPinPrebuiltTemplate(template) },
                      modifier = Modifier.width(324.dp),
                    )
                  }
                }
              }
              item(span = { GridItemSpan(maxLineSpan) }, key = "all_header") {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                  text = "All Ready Layouts",
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onBackground,
                )
              }
            }

            items(filteredPrebuilt, key = { it.id }) { template ->
              PrebuiltTemplateCard(
                template = template,
                onUseLayout = { onUsePrebuiltTemplate(template) },
                onPinLayout = { onPinPrebuiltTemplate(template) },
              )
            }
          }
        }
      }
    } else {
      if (filteredPrompts.isEmpty()) {
        TemplatesEmptyState(
          query = searchQuery,
          onReset = {
            searchQuery = ""
            selectedPromptCategory = TemplateCategory.ALL
          },
        )
      } else {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
          val columns = if (maxWidth >= 680.dp) 2 else 1
          LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
          ) {
            items(filteredPrompts, key = { it.id }) { template ->
              PromptTemplateCard(
                template = template,
                onPrefill = { onPrefillPrompt(template) },
                onGenerateNow = { onPrefillAndGenerate(template) },
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun TemplatesSubTabBar(
  activeTab: TemplatesSubTab,
  readyCount: Int,
  promptCount: Int,
  onSelectTab: (TemplatesSubTab) -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(14.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    modifier = modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(4.dp),
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      TemplatesSubTab.entries.forEach { tab ->
        val selected = activeTab == tab
        val bgColor by
          animateColorAsState(
            targetValue =
              if (selected) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent,
            animationSpec = tween(durationMillis = 180),
            label = "templates_subtab_bg",
          )
        val borderColor by
          animateColorAsState(
            targetValue =
              if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
              else Color.Transparent,
            animationSpec = tween(durationMillis = 180),
            label = "templates_subtab_border",
          )
        val icon =
          when (tab) {
            TemplatesSubTab.READY_LAYOUTS -> Icons.Rounded.GridView
            TemplatesSubTab.AI_PROMPTS -> Icons.Rounded.AutoAwesome
          }
        val count =
          when (tab) {
            TemplatesSubTab.READY_LAYOUTS -> readyCount
            TemplatesSubTab.AI_PROMPTS -> promptCount
          }
        val tag =
          when (tab) {
            TemplatesSubTab.READY_LAYOUTS -> "templates_subtab_ready"
            TemplatesSubTab.AI_PROMPTS -> "templates_subtab_prompts"
          }

        Surface(
          onClick = { onSelectTab(tab) },
          color = bgColor,
          shape = RoundedCornerShape(10.dp),
          border = BorderStroke(1.dp, borderColor),
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag(tag),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = icon,
              contentDescription = null,
              tint =
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = tab.label,
              style = MaterialTheme.typography.labelLarge,
              color =
                if (selected) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.width(6.dp))
            Surface(
              color =
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                else MaterialTheme.colorScheme.surfaceVariant,
              shape = RoundedCornerShape(99.dp),
            ) {
              Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                color =
                  if (selected) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun TemplatesEmptyState(
  query: String,
  onReset: () -> Unit,
) {
  Box(
    modifier = Modifier.fillMaxSize().padding(24.dp),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(
        imageVector = Icons.Rounded.Search,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(36.dp),
      )
      Text(
        text =
          if (query.isNotBlank()) "No templates match \"$query\"."
          else "No templates in this category yet.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      TextButton(
        onClick = onReset,
        modifier = Modifier.heightIn(min = 48.dp).testTag("templates_reset_filters"),
      ) {
        Text("Reset Filters")
      }
    }
  }
}

@Composable
private fun PromptTemplateCard(
  template: PromptTemplate,
  onPrefill: () -> Unit,
  onGenerateNow: () -> Unit,
) {
  val accentColor =
    remember(template.accentHex) {
      runCatching { Color(android.graphics.Color.parseColor(template.accentHex)) }
        .getOrDefault(Color(0xFF00E5FF))
    }

  Card(
    onClick = onPrefill,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    shape = RoundedCornerShape(18.dp),
    modifier = Modifier.fillMaxWidth().testTag("template_card_${template.id}"),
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
          Box(modifier = Modifier.size(10.dp).background(accentColor, CircleShape))
          Text(
            text = template.title,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(8.dp),
          ) {
            Text(
              text = template.category.label,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }
          Surface(
            color = accentColor.copy(alpha = 0.16f),
            shape = RoundedCornerShape(8.dp),
          ) {
            Text(
              text = template.suggestedSize.gridLabel,
              style = MaterialTheme.typography.labelSmall,
              color = accentColor,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }
        }
      }

      Text(
        text = template.summary,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )

      Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = "\"${template.prompt}\"",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 3,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.padding(10.dp),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedButton(
          onClick = onPrefill,
          modifier =
            Modifier.weight(1f).heightIn(min = 48.dp).testTag("template_prefill_${template.id}"),
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
          Text("Use Prompt", maxLines = 1)
        }
        Button(
          onClick = onGenerateNow,
          modifier =
            Modifier.weight(1f).heightIn(min = 48.dp).testTag("template_generate_${template.id}"),
          shape = RoundedCornerShape(12.dp),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
        ) {
          Icon(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("Generate", maxLines = 1)
        }
      }
    }
  }
}
