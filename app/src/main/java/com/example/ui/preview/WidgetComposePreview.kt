package com.example.ui.preview

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ButtonStyle
import com.example.model.NodeAlign
import com.example.model.TextTone
import com.example.model.WidgetAction
import com.example.model.WidgetBlueprint
import com.example.model.WidgetEngine
import com.example.model.WidgetNode
import com.example.model.WidgetSizePreset
import com.example.model.WidgetStateValue
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.PlusJakartaFamily
import com.example.ui.theme.rememberStudioHaptics

private data class ResolvedPreviewPalette(
  val background: Color,
  val surface: Color,
  val accent: Color,
  val onAccent: Color,
  val textPrimary: Color,
  val textSecondary: Color,
)

@Composable
fun WidgetComposePreview(
  blueprint: WidgetBlueprint,
  state: Map<String, WidgetStateValue>,
  apiData: Map<String, String>,
  lastFetchedAt: Long?,
  interactive: Boolean = true,
  onAction: (WidgetAction) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val completed = WidgetEngine.isCompletionActive(blueprint, state)
  val bgTarget =
    parseHex(
      if (completed) blueprint.theme.completionColor else blueprint.theme.backgroundColor,
      Color(0xFF0E1117),
    )
  val accentTarget =
    parseHex(
      if (completed) blueprint.theme.completionAccentColor else blueprint.theme.accentColor,
      Color(0xFF00E5FF),
    )
  val surfaceTarget = parseHex(blueprint.theme.surfaceColor, Color(0xFF171B24))
  val textPrimaryTarget = parseHex(blueprint.theme.textColor, Color(0xFFF5F7FA))
  val textSecondaryTarget = parseHex(blueprint.theme.secondaryTextColor, Color(0xFF9BA3B4))

  val animatedBg by
    animateColorAsState(
      targetValue = bgTarget,
      animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
      label = "widget_bg",
    )
  val animatedSurface by
    animateColorAsState(
      targetValue = surfaceTarget,
      animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
      label = "widget_surface",
    )
  val animatedAccent by
    animateColorAsState(
      targetValue = accentTarget,
      animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
      label = "widget_accent",
    )
  val animatedTextPrimary by
    animateColorAsState(
      targetValue = textPrimaryTarget,
      animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
      label = "widget_text_primary",
    )
  val animatedTextSecondary by
    animateColorAsState(
      targetValue = textSecondaryTarget,
      animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
      label = "widget_text_secondary",
    )

  val palette =
    ResolvedPreviewPalette(
      background = animatedBg,
      surface = animatedSurface,
      accent = animatedAccent,
      onAccent = contrastForegroundFor(accentTarget),
      textPrimary = animatedTextPrimary,
      textSecondary = animatedTextSecondary,
    )

  val maxWidth =
    when (blueprint.sizePreset) {
      WidgetSizePreset.COMPACT_2X2 -> 210.dp
      WidgetSizePreset.WIDE_4X2 -> 360.dp
      WidgetSizePreset.LARGE_4X4 -> 360.dp
    }
  val minHeight =
    when (blueprint.sizePreset) {
      WidgetSizePreset.COMPACT_2X2 -> 168.dp
      WidgetSizePreset.WIDE_4X2 -> 168.dp
      WidgetSizePreset.LARGE_4X4 -> 260.dp
    }

  Surface(
    modifier = modifier.widthIn(max = maxWidth).fillMaxWidth().heightIn(min = minHeight),
    shape = RoundedCornerShape(blueprint.theme.cornerRadiusDp.dp),
    color = palette.background,
    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.25f)),
    tonalElevation = 2.dp,
  ) {
    RenderPreviewNode(
      node = blueprint.root,
      state = state,
      apiData = apiData,
      lastFetchedAt = lastFetchedAt,
      palette = palette,
      interactive = interactive,
      onAction = onAction,
      modifier = Modifier.fillMaxWidth(),
    )
  }
}

@Composable
private fun RenderPreviewNode(
  node: WidgetNode,
  state: Map<String, WidgetStateValue>,
  apiData: Map<String, String>,
  lastFetchedAt: Long?,
  palette: ResolvedPreviewPalette,
  interactive: Boolean,
  onAction: (WidgetAction) -> Unit,
  modifier: Modifier = Modifier,
) {
  when (node) {
    is WidgetNode.ColumnNode -> {
      val containerColor = if (node.surfaceBackground) palette.surface else Color.Transparent
      var colMod = modifier
      if (node.fillWidth) colMod = colMod.fillMaxWidth()
      if (node.surfaceBackground) {
        colMod =
          colMod
            .clip(RoundedCornerShape(node.cornerRadiusDp.dp))
            .background(containerColor)
      }
      if (node.paddingDp > 0) colMod = colMod.padding(node.paddingDp.dp)
      val hAlign =
        when (node.horizontalAlign) {
          NodeAlign.START -> Alignment.Start
          NodeAlign.CENTER -> Alignment.CenterHorizontally
          NodeAlign.END -> Alignment.End
        }
      Column(
        modifier = colMod,
        verticalArrangement = Arrangement.spacedBy(node.spacingDp.dp),
        horizontalAlignment = hAlign,
      ) {
        node.children.forEach { child ->
          if (child is WidgetNode.SpacerNode && child.flexible) {
            Spacer(modifier = Modifier.weight(1f, fill = false).height(4.dp))
          } else {
            val childMod =
              when (child) {
                is WidgetNode.ColumnNode ->
                  if (child.weight > 0f) Modifier.weight(child.weight) else Modifier
                is WidgetNode.RowNode ->
                  if (child.weight > 0f) Modifier.weight(child.weight) else Modifier
                is WidgetNode.TextNode ->
                  if (child.weight > 0f) Modifier.weight(child.weight) else Modifier
                else -> Modifier
              }
            RenderPreviewNode(
              node = child,
              state = state,
              apiData = apiData,
              lastFetchedAt = lastFetchedAt,
              palette = palette,
              interactive = interactive,
              onAction = onAction,
              modifier = childMod,
            )
          }
        }
      }
    }

    is WidgetNode.RowNode -> {
      val containerColor = if (node.surfaceBackground) palette.surface else Color.Transparent
      var rowMod = modifier
      if (node.fillWidth) rowMod = rowMod.fillMaxWidth()
      if (node.surfaceBackground) {
        rowMod =
          rowMod
            .clip(RoundedCornerShape(node.cornerRadiusDp.dp))
            .background(containerColor)
      }
      if (node.paddingDp > 0) rowMod = rowMod.padding(node.paddingDp.dp)
      val vAlign =
        when (node.verticalAlign) {
          NodeAlign.START -> Alignment.Top
          NodeAlign.CENTER -> Alignment.CenterVertically
          NodeAlign.END -> Alignment.Bottom
        }
      Row(
        modifier = rowMod,
        horizontalArrangement = Arrangement.spacedBy(node.spacingDp.dp),
        verticalAlignment = vAlign,
      ) {
        node.children.forEach { child ->
          if (child is WidgetNode.SpacerNode && child.flexible) {
            Spacer(modifier = Modifier.weight(1f))
          } else {
            val childMod =
              when (child) {
                is WidgetNode.ColumnNode ->
                  if (child.weight > 0f) Modifier.weight(child.weight) else Modifier
                is WidgetNode.RowNode ->
                  if (child.weight > 0f) Modifier.weight(child.weight) else Modifier
                is WidgetNode.TextNode ->
                  if (child.weight > 0f) Modifier.weight(child.weight) else Modifier
                is WidgetNode.ButtonNode ->
                  if (child.weight > 0f) Modifier.weight(child.weight) else Modifier
                else -> Modifier
              }
            RenderPreviewNode(
              node = child,
              state = state,
              apiData = apiData,
              lastFetchedAt = lastFetchedAt,
              palette = palette,
              interactive = interactive,
              onAction = onAction,
              modifier = childMod,
            )
          }
        }
      }
    }

    is WidgetNode.SpacerNode -> {
      Spacer(modifier = modifier.size(node.sizeDp.dp))
    }

    is WidgetNode.DividerNode -> {
      HorizontalDivider(
        modifier = modifier.fillMaxWidth(),
        thickness = node.thicknessDp.dp,
        color = palette.textSecondary.copy(alpha = 0.22f),
      )
    }

    is WidgetNode.TextNode -> {
      val resolved =
        WidgetEngine.interpolate(
          template = node.text,
          state = state,
          apiData = apiData,
          lastFetchedAt = lastFetchedAt,
        )
      val color =
        when (node.tone) {
          TextTone.PRIMARY -> palette.textPrimary
          TextTone.SECONDARY -> palette.textSecondary
          TextTone.ACCENT -> palette.accent
          TextTone.ON_ACCENT -> palette.onAccent
        }
      Text(
        text = resolved,
        modifier = modifier,
        color = color,
        fontSize = node.fontSizeSp.sp,
        fontWeight = if (node.bold) FontWeight.Bold else FontWeight.Normal,
        fontFamily = if (node.monospace) JetBrainsMonoFamily else PlusJakartaFamily,
        maxLines = node.maxLines,
        overflow = TextOverflow.Ellipsis,
      )
    }

    is WidgetNode.BadgeNode -> {
      val resolved =
        WidgetEngine.interpolate(
          template = node.text,
          state = state,
          apiData = apiData,
          lastFetchedAt = lastFetchedAt,
        )
      val bg = if (node.accentBackground) palette.accent.copy(alpha = 0.18f) else palette.surface
      val fg = if (node.accentBackground) palette.accent else palette.textSecondary
      Box(
        modifier =
          modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 4.dp)
      ) {
        Text(
          text = resolved,
          color = fg,
          fontSize = 11.sp,
          fontWeight = FontWeight.Bold,
          fontFamily = JetBrainsMonoFamily,
          maxLines = 1,
        )
      }
    }

    is WidgetNode.ProgressBarNode -> {
      val target = WidgetEngine.evaluateProgress(node, state)
      val animated by
        animateFloatAsState(
          targetValue = target,
          animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
          label = "widget_progress",
        )
      LinearProgressIndicator(
        progress = { animated },
        modifier =
          modifier
            .fillMaxWidth()
            .height(node.heightDp.dp)
            .clip(RoundedCornerShape(99.dp)),
        color = palette.accent,
        trackColor = palette.surface,
      )
    }

    is WidgetNode.ButtonNode -> {
      val label =
        WidgetEngine.interpolate(
          template = node.label,
          state = state,
          apiData = apiData,
          lastFetchedAt = lastFetchedAt,
        )
      val haptics = rememberStudioHaptics()
      val interactionSource = remember { MutableInteractionSource() }
      val isPressed by interactionSource.collectIsPressedAsState()
      val pressScale by
        animateFloatAsState(
          targetValue = if (isPressed) 0.95f else 1f,
          animationSpec =
            spring(
              dampingRatio = Spring.DampingRatioMediumBouncy,
              stiffness = Spring.StiffnessMedium,
            ),
          label = "btn_scale",
        )
      val glowAlpha by
        animateFloatAsState(
          targetValue = if (isPressed) 0.55f else if (interactive) 0.14f else 0f,
          animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
          label = "btn_glow",
        )

      val baseBtnMod = if (node.fillWidth) modifier.fillMaxWidth() else modifier
      val btnMod =
        baseBtnMod
          .graphicsLayer {
            scaleX = pressScale
            scaleY = pressScale
          }
          .drawBehind {
            if (glowAlpha > 0.01f) {
              val radius = 14.dp.toPx()
              drawRoundRect(
                color = palette.accent.copy(alpha = glowAlpha),
                cornerRadius = CornerRadius(radius, radius),
                style = Stroke(width = 3.dp.toPx()),
              )
            }
          }

      val triggerClick = {
        if (interactive) {
          when (node.action) {
            is WidgetAction.ResetAllState -> haptics.confirm()
            is WidgetAction.ToggleState,
            is WidgetAction.CycleOption -> haptics.tick()
            else -> haptics.tap()
          }
          onAction(node.action)
        }
      }

      when (node.style) {
        ButtonStyle.PRIMARY -> {
          Button(
            onClick = triggerClick,
            interactionSource = interactionSource,
            enabled = interactive,
            modifier = btnMod.heightIn(min = 48.dp),
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = palette.accent,
                contentColor = palette.onAccent,
                disabledContainerColor = palette.accent.copy(alpha = 0.85f),
                disabledContentColor = palette.onAccent,
              ),
          ) {
            Text(
              text = label,
              fontFamily = FontFamily.SansSerif,
              fontWeight = FontWeight.SemiBold,
              fontSize = 13.sp,
              maxLines = 1,
            )
          }
        }
        ButtonStyle.SECONDARY -> {
          OutlinedButton(
            onClick = triggerClick,
            interactionSource = interactionSource,
            enabled = interactive,
            modifier = btnMod.heightIn(min = 48.dp),
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f)),
            colors =
              ButtonDefaults.outlinedButtonColors(
                containerColor = palette.surface,
                contentColor = palette.textPrimary,
                disabledContainerColor = palette.surface,
                disabledContentColor = palette.textPrimary,
              ),
          ) {
            Text(
              text = label,
              fontWeight = FontWeight.Medium,
              fontSize = 13.sp,
              maxLines = 1,
            )
          }
        }
        ButtonStyle.GHOST -> {
          TextButton(
            onClick = triggerClick,
            interactionSource = interactionSource,
            enabled = interactive,
            modifier = btnMod.heightIn(min = 48.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            colors =
              ButtonDefaults.textButtonColors(
                contentColor = palette.accent,
                disabledContentColor = palette.accent,
              ),
          ) {
            Text(
              text = label,
              fontWeight = FontWeight.SemiBold,
              fontSize = 13.sp,
              maxLines = 1,
            )
          }
        }
      }
    }

    is WidgetNode.CheckboxRowNode -> {
      val checked = (state[node.stateKey] as? WidgetStateValue.BoolVal)?.value ?: false
      val haptics = rememberStudioHaptics()
      val interactionSource = remember { MutableInteractionSource() }
      val isPressed by interactionSource.collectIsPressedAsState()
      val rowScale by
        animateFloatAsState(
          targetValue = if (isPressed) 0.98f else 1f,
          animationSpec = spring(stiffness = Spring.StiffnessMedium),
          label = "cb_scale",
        )
      val rowGlow by
        animateColorAsState(
          targetValue =
            if (checked && interactive) palette.accent.copy(alpha = 0.12f) else Color.Transparent,
          animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
          label = "cb_glow",
        )
      val toggleCheckbox = {
        haptics.tick()
        onAction(WidgetAction.ToggleState(node.stateKey))
      }
      Row(
        modifier =
          modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .graphicsLayer {
              scaleX = rowScale
              scaleY = rowScale
            }
            .clip(RoundedCornerShape(10.dp))
            .background(rowGlow)
            .clickable(
              enabled = interactive,
              interactionSource = interactionSource,
              indication = androidx.compose.material3.ripple(color = palette.accent),
              onClick = toggleCheckbox,
            )
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Checkbox(
          checked = checked,
          onCheckedChange =
            if (interactive) {
              { toggleCheckbox() }
            } else {
              null
            },
          colors =
            CheckboxDefaults.colors(
              checkedColor = palette.accent,
              uncheckedColor = palette.textSecondary,
              checkmarkColor = palette.onAccent,
            ),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = node.label,
            color = if (checked) palette.textSecondary else palette.textPrimary,
            fontSize = 13.sp,
            fontWeight = if (checked) FontWeight.Normal else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          if (!node.subtitle.isNullOrBlank()) {
            Text(
              text = node.subtitle,
              color = palette.textSecondary,
              fontSize = 11.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
  }
}

private fun parseHex(hex: String, fallback: Color): Color {
  return runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(fallback)
}

private fun contrastForegroundFor(bg: Color): Color {
  val luminance = 0.299f * bg.red + 0.587f * bg.green + 0.114f * bg.blue
  return if (luminance > 0.55f) Color(0xFF061014) else Color(0xFFFFFFFF)
}
