package com.example.glance

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.Button
import androidx.glance.ButtonDefaults
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.CheckBox
import androidx.glance.appwidget.CheckboxDefaults
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontFamily
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.MainActivity
import com.example.data.PinnedWidgetRuntime
import com.example.data.WidgetRepository
import com.example.model.ButtonStyle
import com.example.model.NodeAlign
import com.example.model.TextTone
import com.example.model.WidgetAction
import com.example.model.WidgetBlueprintCodec
import com.example.model.WidgetEngine
import com.example.model.WidgetNode
import com.example.model.WidgetStateValue

private const val TAG = "ForgeGlanceWidget"

class ForgeGlanceWidget(
  private val slotClass: String = WideWidgetReceiver::class.java.name,
  private val previewRuntime: PinnedWidgetRuntime? = null,
) : GlanceAppWidget() {

  override val sizeMode: SizeMode = SizeMode.Exact

  override suspend fun provideGlance(context: Context, id: GlanceId) {
    val runtime =
      previewRuntime
        ?: runCatching {
            val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
            WidgetRepository.getInstance(context).getPinnedRuntime(appWidgetId)
          }
          .getOrNull()

    provideContent {
      if (runtime == null) {
        UnconfiguredSlotContent()
      } else {
        ForgeWidgetRoot(runtime = runtime, slotClass = slotClass)
      }
    }
  }
}

@Composable
private fun UnconfiguredSlotContent() {
  Box(
    modifier =
      GlanceModifier.fillMaxSize()
        .background(ColorProvider(Color(0xFF0D0E12)))
        .cornerRadius(22.dp)
        .padding(14.dp)
        .clickable(actionStartActivity<MainActivity>()),
    contentAlignment = Alignment.Center,
  ) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Text(
        text = "WidgetForge",
        style =
          TextStyle(
            color = ColorProvider(Color(0xFF00E5FF)),
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
          ),
      )
      Spacer(modifier = GlanceModifier.height(4.dp))
      Text(
        text = "Tap to create or pick a widget",
        style =
          TextStyle(
            color = ColorProvider(Color(0xFF9BA3B4)),
            fontSize = 12.sp,
          ),
      )
    }
  }
}

private data class ResolvedGlancePalette(
  val background: Color,
  val surface: Color,
  val accent: Color,
  val textPrimary: Color,
  val textSecondary: Color,
)

@Composable
private fun ForgeWidgetRoot(
  runtime: PinnedWidgetRuntime,
  slotClass: String,
) {
  val bp = runtime.blueprint
  val completed = WidgetEngine.isCompletionActive(bp, runtime.state)
  val palette =
    ResolvedGlancePalette(
      background =
        parseHexColor(
          if (completed) bp.theme.completionColor else bp.theme.backgroundColor,
          Color(0xFF0E1117),
        ),
      surface = parseHexColor(bp.theme.surfaceColor, Color(0xFF171B24)),
      accent =
        parseHexColor(
          if (completed) bp.theme.completionAccentColor else bp.theme.accentColor,
          Color(0xFF00E5FF),
        ),
      textPrimary = parseHexColor(bp.theme.textColor, Color(0xFFF5F7FA)),
      textSecondary = parseHexColor(bp.theme.secondaryTextColor, Color(0xFF9BA3B4)),
    )

  val cornerRadius =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      bp.theme.cornerRadiusDp.dp
    } else {
      bp.theme.cornerRadiusDp.dp
    }

  Box(
    modifier =
      GlanceModifier.fillMaxSize()
        .background(ColorProvider(palette.background))
        .cornerRadius(cornerRadius)
  ) {
    RenderGlanceNode(
      node = bp.root,
      runtime = runtime,
      palette = palette,
      slotClass = slotClass,
      modifier = GlanceModifier.fillMaxSize(),
    )
  }
}

@Composable
private fun RenderGlanceNode(
  node: WidgetNode,
  runtime: PinnedWidgetRuntime,
  palette: ResolvedGlancePalette,
  slotClass: String,
  modifier: GlanceModifier = GlanceModifier,
) {
  when (node) {
    is WidgetNode.ColumnNode -> {
      var colMod = modifier
      if (node.fillWidth) colMod = colMod.fillMaxWidth()
      if (node.surfaceBackground) {
        colMod =
          colMod
            .background(ColorProvider(palette.surface))
            .cornerRadius(node.cornerRadiusDp.dp)
      }
      if (node.paddingDp > 0) colMod = colMod.padding(node.paddingDp.dp)
      val align =
        when (node.horizontalAlign) {
          NodeAlign.START -> Alignment.Start
          NodeAlign.CENTER -> Alignment.CenterHorizontally
          NodeAlign.END -> Alignment.End
        }
      Column(modifier = colMod, horizontalAlignment = align) {
        node.children.forEachIndexed { index, child ->
          if (child is WidgetNode.SpacerNode && child.flexible) {
            Spacer(modifier = GlanceModifier.defaultWeight())
          } else {
            val childMod =
              when (child) {
                is WidgetNode.ColumnNode ->
                  if (child.weight > 0f) GlanceModifier.defaultWeight() else GlanceModifier
                is WidgetNode.RowNode ->
                  if (child.weight > 0f) GlanceModifier.defaultWeight() else GlanceModifier
                is WidgetNode.TextNode ->
                  if (child.weight > 0f) GlanceModifier.defaultWeight() else GlanceModifier
                else -> GlanceModifier
              }
            RenderGlanceNode(child, runtime, palette, slotClass, childMod)
          }
          if (index < node.children.lastIndex && node.spacingDp > 0) {
            Spacer(modifier = GlanceModifier.height(node.spacingDp.dp))
          }
        }
      }
    }

    is WidgetNode.RowNode -> {
      var rowMod = modifier
      if (node.fillWidth) rowMod = rowMod.fillMaxWidth()
      if (node.surfaceBackground) {
        rowMod =
          rowMod
            .background(ColorProvider(palette.surface))
            .cornerRadius(node.cornerRadiusDp.dp)
      }
      if (node.paddingDp > 0) rowMod = rowMod.padding(node.paddingDp.dp)
      val align =
        when (node.verticalAlign) {
          NodeAlign.START -> Alignment.Top
          NodeAlign.CENTER -> Alignment.CenterVertically
          NodeAlign.END -> Alignment.Bottom
        }
      Row(modifier = rowMod, verticalAlignment = align) {
        node.children.forEachIndexed { index, child ->
          if (child is WidgetNode.SpacerNode && child.flexible) {
            Spacer(modifier = GlanceModifier.defaultWeight())
          } else {
            val childMod =
              when (child) {
                is WidgetNode.ColumnNode ->
                  if (child.weight > 0f) GlanceModifier.defaultWeight() else GlanceModifier
                is WidgetNode.RowNode ->
                  if (child.weight > 0f) GlanceModifier.defaultWeight() else GlanceModifier
                is WidgetNode.TextNode ->
                  if (child.weight > 0f) GlanceModifier.defaultWeight() else GlanceModifier
                is WidgetNode.ButtonNode ->
                  if (child.weight > 0f) GlanceModifier.defaultWeight() else GlanceModifier
                else -> GlanceModifier
              }
            RenderGlanceNode(child, runtime, palette, slotClass, childMod)
          }
          if (index < node.children.lastIndex && node.spacingDp > 0) {
            Spacer(modifier = GlanceModifier.width(node.spacingDp.dp))
          }
        }
      }
    }

    is WidgetNode.SpacerNode -> {
      Spacer(modifier = modifier.height(node.sizeDp.dp).width(node.sizeDp.dp))
    }

    is WidgetNode.DividerNode -> {
      Box(
        modifier =
          modifier
            .fillMaxWidth()
            .height(node.thicknessDp.dp)
            .background(ColorProvider(palette.textSecondary.copy(alpha = 0.25f)))
      ) {}
    }

    is WidgetNode.TextNode -> {
      val resolvedText =
        WidgetEngine.interpolate(
          template = node.text,
          state = runtime.state,
          apiData = runtime.apiData,
          lastFetchedAt = runtime.lastApiFetchAt,
        )
      val color =
        when (node.tone) {
          TextTone.PRIMARY -> palette.textPrimary
          TextTone.SECONDARY -> palette.textSecondary
          TextTone.ACCENT -> palette.accent
          TextTone.ON_ACCENT -> Color(0xFF061014)
        }
      Text(
        text = resolvedText,
        modifier = modifier,
        maxLines = node.maxLines,
        style =
          TextStyle(
            color = ColorProvider(color),
            fontSize = node.fontSizeSp.sp,
            fontWeight = if (node.bold) FontWeight.Bold else FontWeight.Normal,
            fontFamily = if (node.monospace) FontFamily.Monospace else FontFamily.SansSerif,
          ),
      )
    }

    is WidgetNode.BadgeNode -> {
      val resolvedText =
        WidgetEngine.interpolate(
          template = node.text,
          state = runtime.state,
          apiData = runtime.apiData,
          lastFetchedAt = runtime.lastApiFetchAt,
        )
      val bg = if (node.accentBackground) palette.accent.copy(alpha = 0.2f) else palette.surface
      val fg = if (node.accentBackground) palette.accent else palette.textSecondary
      Box(
        modifier =
          modifier
            .background(ColorProvider(bg))
            .cornerRadius(10.dp)
            .padding(horizontal = 8.dp, vertical = 4.dp)
      ) {
        Text(
          text = resolvedText,
          maxLines = 1,
          style =
            TextStyle(
              color = ColorProvider(fg),
              fontSize = 11.sp,
              fontWeight = FontWeight.Bold,
            ),
        )
      }
    }

    is WidgetNode.ProgressBarNode -> {
      val progress = WidgetEngine.evaluateProgress(node, runtime.state)
      LinearProgressIndicator(
        progress = progress,
        modifier = modifier.fillMaxWidth().height(node.heightDp.dp),
        color = ColorProvider(palette.accent),
        backgroundColor = ColorProvider(palette.surface),
      )
    }

    is WidgetNode.ButtonNode -> {
      val resolvedLabel =
        WidgetEngine.interpolate(
          template = node.label,
          state = runtime.state,
          apiData = runtime.apiData,
          lastFetchedAt = runtime.lastApiFetchAt,
        )
      val (bg, fg) =
        when (node.style) {
          ButtonStyle.PRIMARY -> palette.accent to Color(0xFF061014)
          ButtonStyle.SECONDARY -> palette.surface to palette.textPrimary
          ButtonStyle.GHOST -> palette.background to palette.accent
        }
      var btnMod = modifier
      if (node.fillWidth) btnMod = btnMod.fillMaxWidth()
      Button(
        text = resolvedLabel,
        onClick =
          actionRunCallback<WidgetActionCallback>(
            actionParametersOf(
              WidgetActionCallback.KEY_APP_WIDGET_ID to runtime.appWidgetId,
              WidgetActionCallback.KEY_ACTION_JSON to WidgetBlueprintCodec.actionToJson(node.action),
              WidgetActionCallback.KEY_SLOT_CLASS to slotClass,
            )
          ),
        modifier = btnMod,
        colors =
          ButtonDefaults.buttonColors(
            backgroundColor = ColorProvider(bg),
            contentColor = ColorProvider(fg),
          ),
        maxLines = 1,
      )
    }

    is WidgetNode.CheckboxRowNode -> {
      val checked = (runtime.state[node.stateKey] as? WidgetStateValue.BoolVal)?.value ?: false
      val toggleAction = WidgetAction.ToggleState(node.stateKey)
      CheckBox(
        checked = checked,
        onCheckedChange =
          actionRunCallback<WidgetActionCallback>(
            actionParametersOf(
              WidgetActionCallback.KEY_APP_WIDGET_ID to runtime.appWidgetId,
              WidgetActionCallback.KEY_ACTION_JSON to WidgetBlueprintCodec.actionToJson(toggleAction),
              WidgetActionCallback.KEY_SLOT_CLASS to slotClass,
            )
          ),
        modifier = modifier.fillMaxWidth(),
        text = node.label,
        style =
          TextStyle(
            color =
              ColorProvider(
                if (checked) palette.textSecondary else palette.textPrimary
              ),
            fontSize = 13.sp,
            fontWeight = if (checked) FontWeight.Normal else FontWeight.Medium,
          ),
        colors =
          CheckboxDefaults.colors(
            checkedColor = ColorProvider(palette.accent),
            uncheckedColor = ColorProvider(palette.textSecondary),
          ),
        maxLines = 1,
      )
    }
  }
}

class WidgetActionCallback : ActionCallback {
  override suspend fun onAction(
    context: Context,
    glanceId: GlanceId,
    parameters: ActionParameters,
  ) {
    val appWidgetId = parameters[KEY_APP_WIDGET_ID] ?: return
    val actionJson = parameters[KEY_ACTION_JSON] ?: return
    val slotClass = parameters[KEY_SLOT_CLASS] ?: WideWidgetReceiver::class.java.name
    val action = WidgetBlueprintCodec.actionFromJson(actionJson)

    when (action) {
      is WidgetAction.OpenUrl -> {
        runCatching {
          val intent =
            Intent(Intent.ACTION_VIEW, Uri.parse(action.url)).apply {
              addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
          context.startActivity(intent)
        }.onFailure { Log.w(TAG, "Failed to open URL from widget", it) }
      }
      WidgetAction.OpenStudio -> {
        val intent =
          Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
          }
        context.startActivity(intent)
      }
      else -> {
        WidgetRepository.getInstance(context).applyActionToPinnedWidget(appWidgetId, action)
        ForgeGlanceWidget(slotClass = slotClass).update(context, glanceId)
      }
    }
  }

  companion object {
    val KEY_APP_WIDGET_ID = ActionParameters.Key<Int>("app_widget_id")
    val KEY_ACTION_JSON = ActionParameters.Key<String>("action_json")
    val KEY_SLOT_CLASS = ActionParameters.Key<String>("slot_class")
  }
}

private fun parseHexColor(hex: String, fallback: Color): Color {
  return runCatching {
    Color(android.graphics.Color.parseColor(hex))
  }.getOrDefault(fallback)
}
