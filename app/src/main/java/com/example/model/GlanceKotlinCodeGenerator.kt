package com.example.model

import java.util.Locale

data class GlanceCodeOptions(
  val packageName: String = "com.example.widgets",
  val includeReceiverAndCallbacks: Boolean = true,
)

object GlanceKotlinCodeGenerator {

  fun suggestedClassName(title: String): String {
    val words =
      title
        .trim()
        .split(Regex("[^A-Za-z0-9]+"))
        .filter { it.isNotBlank() }
    val raw =
      if (words.isEmpty()) {
        "CustomGlanceWidget"
      } else {
        words.joinToString("") { part ->
          part.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(Locale.US) else ch.toString()
          }
        }
      }
    val safeStart = if (raw.first().isDigit()) "Widget$raw" else raw
    return if (safeStart.endsWith("Widget", ignoreCase = true)) {
      safeStart
    } else {
      "${safeStart}Widget"
    }
  }

  fun suggestedFileName(blueprint: WidgetBlueprint): String =
    "${suggestedClassName(blueprint.title)}.kt"

  fun generate(
    blueprint: WidgetBlueprint,
    options: GlanceCodeOptions = GlanceCodeOptions(),
  ): String {
    val pkg =
      options.packageName
        .trim()
        .ifBlank { "com.example.widgets" }
        .replace(Regex("[^A-Za-z0-9._]"), "")
        .trim('.')
        .ifBlank { "com.example.widgets" }
    val className = suggestedClassName(blueprint.title)
    val receiverName = "${className}Receiver"

    val usedNodes = collectNodes(blueprint.root)
    val usedActions = collectActions(blueprint.root)
    val hasCompletion = blueprint.completionCondition != null
    val hasDataSource = blueprint.dataSource != null

    val imports =
      buildSet {
        add("import android.content.Context")
        if (options.includeReceiverAndCallbacks && usedActions.any { it is WidgetAction.OpenUrl || it is WidgetAction.OpenStudio }) {
          add("import android.content.Intent")
        }
        if (options.includeReceiverAndCallbacks && usedActions.any { it is WidgetAction.OpenUrl }) {
          add("import android.net.Uri")
        }
        add("import androidx.compose.runtime.Composable")
        add("import androidx.compose.ui.graphics.Color")
        add("import androidx.compose.ui.unit.DpSize")
        add("import androidx.compose.ui.unit.dp")
        add("import androidx.compose.ui.unit.sp")
        add("import androidx.datastore.preferences.core.Preferences")
        if (blueprint.initialState.any { it.value is WidgetStateValue.BoolVal }) {
          add("import androidx.datastore.preferences.core.booleanPreferencesKey")
        }
        if (blueprint.initialState.any { it.value is WidgetStateValue.NumVal }) {
          add("import androidx.datastore.preferences.core.doublePreferencesKey")
        }
        if (blueprint.initialState.any { it.value is WidgetStateValue.StrVal } || hasDataSource) {
          add("import androidx.datastore.preferences.core.stringPreferencesKey")
        }
        add("import androidx.glance.GlanceId")
        add("import androidx.glance.GlanceModifier")
        add("import androidx.glance.LocalSize")
        add("import androidx.glance.appwidget.GlanceAppWidget")
        if (options.includeReceiverAndCallbacks) {
          add("import androidx.glance.appwidget.GlanceAppWidgetReceiver")
        }
        add("import androidx.glance.appwidget.SizeMode")
        add("import androidx.glance.appwidget.cornerRadius")
        add("import androidx.glance.appwidget.provideContent")
        if (options.includeReceiverAndCallbacks) {
          add("import androidx.glance.appwidget.state.updateAppWidgetState")
        }
        add("import androidx.glance.background")
        add("import androidx.glance.currentState")
        add("import androidx.glance.layout.Alignment")
        add("import androidx.glance.layout.Box")
        add("import androidx.glance.layout.fillMaxSize")
        add("import androidx.glance.state.PreferencesGlanceStateDefinition")
        add("import androidx.glance.unit.ColorProvider")

        if (usedNodes.any { it is WidgetNode.ColumnNode }) {
          add("import androidx.glance.layout.Column")
          add("import androidx.glance.layout.fillMaxWidth")
          add("import androidx.glance.layout.padding")
        }
        if (usedNodes.any { it is WidgetNode.RowNode }) {
          add("import androidx.glance.layout.Row")
          add("import androidx.glance.layout.fillMaxWidth")
          add("import androidx.glance.layout.padding")
        }
        if (usedNodes.any { it is WidgetNode.SpacerNode || it is WidgetNode.ColumnNode || it is WidgetNode.RowNode }) {
          add("import androidx.glance.layout.Spacer")
          add("import androidx.glance.layout.height")
          add("import androidx.glance.layout.width")
        }
        if (usedNodes.any { it is WidgetNode.DividerNode }) {
          add("import androidx.glance.layout.fillMaxWidth")
          add("import androidx.glance.layout.height")
        }
        if (usedNodes.any { it is WidgetNode.TextNode || it is WidgetNode.BadgeNode }) {
          add("import androidx.glance.text.FontFamily")
          add("import androidx.glance.text.FontWeight")
          add("import androidx.glance.text.Text")
          add("import androidx.glance.text.TextStyle")
        }
        if (usedNodes.any { it is WidgetNode.BadgeNode }) {
          add("import androidx.glance.layout.padding")
        }
        if (usedNodes.any { it is WidgetNode.ProgressBarNode }) {
          add("import androidx.glance.appwidget.LinearProgressIndicator")
          add("import androidx.glance.layout.fillMaxWidth")
          add("import androidx.glance.layout.height")
        }
        if (usedNodes.any { it is WidgetNode.ButtonNode }) {
          add("import androidx.glance.Button")
          add("import androidx.glance.ButtonDefaults")
          add("import androidx.glance.layout.fillMaxWidth")
        }
        if (usedNodes.any { it is WidgetNode.CheckboxRowNode }) {
          add("import androidx.glance.appwidget.CheckBox")
          add("import androidx.glance.appwidget.CheckboxDefaults")
          add("import androidx.glance.layout.fillMaxWidth")
        }
        if (options.includeReceiverAndCallbacks && usedActions.isNotEmpty()) {
          add("import androidx.glance.action.ActionParameters")
          add("import androidx.glance.action.actionParametersOf")
          add("import androidx.glance.appwidget.action.ActionCallback")
          add("import androidx.glance.appwidget.action.actionRunCallback")
        }
      }.sorted()

    val sb = StringBuilder()
    sb.appendLine("// Generated by WidgetForge • ${blueprint.title} (${blueprint.sizePreset.label} ${blueprint.sizePreset.gridLabel})")
    sb.appendLine("package $pkg")
    sb.appendLine()
    imports.forEach { sb.appendLine(it) }
    sb.appendLine()

    // State keys object
    if (blueprint.initialState.isNotEmpty() || hasDataSource) {
      sb.appendLine("object ${className}Keys {")
      blueprint.initialState.forEach { (key, value) ->
        val prop = sanitizeIdentifier(key).uppercase(Locale.US)
        when (value) {
          is WidgetStateValue.BoolVal -> sb.appendLine("  val $prop = booleanPreferencesKey(\"${escapeKotlinString(key)}\")")
          is WidgetStateValue.NumVal -> sb.appendLine("  val $prop = doublePreferencesKey(\"${escapeKotlinString(key)}\")")
          is WidgetStateValue.StrVal -> sb.appendLine("  val $prop = stringPreferencesKey(\"${escapeKotlinString(key)}\")")
        }
      }
      blueprint.dataSource?.jsonBindings?.keys?.forEach { apiKey ->
        val prop = "API_${sanitizeIdentifier(apiKey).uppercase(Locale.US)}"
        sb.appendLine("  val $prop = stringPreferencesKey(\"api_${escapeKotlinString(apiKey)}\")")
      }
      sb.appendLine("}")
      sb.appendLine()
    }

    // GlanceAppWidget class
    sb.appendLine("class $className : GlanceAppWidget() {")
    sb.appendLine()
    sb.appendLine("  override val stateDefinition = PreferencesGlanceStateDefinition")
    sb.appendLine()
    sb.appendLine("  override val sizeMode: SizeMode = SizeMode.Responsive(")
    sb.appendLine("    setOf(")
    sb.appendLine("      DpSize(110.dp, 110.dp),")
    sb.appendLine("      DpSize(240.dp, 110.dp),")
    sb.appendLine("      DpSize(240.dp, 240.dp),")
    sb.appendLine("    )")
    sb.appendLine("  )")
    sb.appendLine()
    sb.appendLine("  override suspend fun provideGlance(context: Context, id: GlanceId) {")
    val dataSource = blueprint.dataSource
    if (dataSource != null) {
      sb.appendLine(
        "    // Live API Source: ${dataSource.url} (refresh every ${dataSource.refreshIntervalMinutes}m)"
      )
      if (dataSource.jsonBindings.isNotEmpty()) {
        val bindingsSummary =
          dataSource.jsonBindings.entries.joinToString(", ") { "${it.key} -> ${it.value}" }
        sb.appendLine("    // JSON Bindings: $bindingsSummary")
      }
    }
    sb.appendLine("    provideContent {")
    sb.appendLine("      val prefs = currentState<Preferences>()")
    sb.appendLine("      ${className}Content(prefs = prefs)")
    sb.appendLine("    }")
    sb.appendLine("  }")
    sb.appendLine("}")
    sb.appendLine()

    // Composable Content
    sb.appendLine("@Composable")
    sb.appendLine("fun ${className}Content(prefs: Preferences) {")
    sb.appendLine("  val currentSize = LocalSize.current")
    sb.appendLine("  val isCompact = currentSize.width < 185.dp || currentSize.height < 165.dp")
    sb.appendLine()

    // State bindings
    blueprint.initialState.forEach { (key, value) ->
      val varName = "state_${sanitizeIdentifier(key)}"
      val keyProp = "${className}Keys.${sanitizeIdentifier(key).uppercase(Locale.US)}"
      when (value) {
        is WidgetStateValue.BoolVal ->
          sb.appendLine("  val $varName = prefs[$keyProp] ?: ${value.value}")
        is WidgetStateValue.NumVal ->
          sb.appendLine("  val $varName = prefs[$keyProp] ?: ${formatDoubleLiteral(value.value)}")
        is WidgetStateValue.StrVal ->
          sb.appendLine("  val $varName = prefs[$keyProp] ?: \"${escapeKotlinString(value.value)}\"")
      }
    }

    blueprint.dataSource?.jsonBindings?.forEach { (apiKey, _) ->
      val varName = "api_${sanitizeIdentifier(apiKey)}"
      val keyProp = "${className}Keys.API_${sanitizeIdentifier(apiKey).uppercase(Locale.US)}"
      sb.appendLine("  val $varName = prefs[$keyProp] ?: \"--\"")
    }

    val boolKeys =
      blueprint.initialState
        .filterValues { it is WidgetStateValue.BoolVal }
        .keys
        .toList()
    if (boolKeys.isNotEmpty() || hasCompletion) {
      sb.appendLine()
      val boolVars = boolKeys.map { "state_${sanitizeIdentifier(it)}" }
      if (boolVars.isNotEmpty()) {
        val countExpr = boolVars.joinToString(" + ") { "if ($it) 1 else 0" }
        sb.appendLine("  val completedCount = $countExpr")
        sb.appendLine("  val totalCount = ${boolVars.size}")
      } else {
        sb.appendLine("  val completedCount = 0")
        sb.appendLine("  val totalCount = 0")
      }
      val completionExpr =
        when {
          blueprint.completionCondition?.requiredTrueKeys?.isNotEmpty() == true ->
            blueprint.completionCondition.requiredTrueKeys.joinToString(" && ") { reqKey ->
              if (reqKey in boolKeys) "state_${sanitizeIdentifier(reqKey)}" else "false"
            }
          blueprint.completionCondition?.allBooleansTrue == true && boolVars.isNotEmpty() ->
            boolVars.joinToString(" && ")
          else -> "false"
        }
      sb.appendLine("  val isCompleted = $completionExpr")
    }

    sb.appendLine()
    // Palette tokens
    val theme = blueprint.theme
    if (hasCompletion) {
      sb.appendLine("  val bgColor = if (isCompleted) Color(${hexToArgbLiteral(theme.completionColor)}) else Color(${hexToArgbLiteral(theme.backgroundColor)})")
      sb.appendLine("  val accentColor = if (isCompleted) Color(${hexToArgbLiteral(theme.completionAccentColor)}) else Color(${hexToArgbLiteral(theme.accentColor)})")
    } else {
      sb.appendLine("  val bgColor = Color(${hexToArgbLiteral(theme.backgroundColor)})")
      sb.appendLine("  val accentColor = Color(${hexToArgbLiteral(theme.accentColor)})")
    }
    sb.appendLine("  val surfaceColor = Color(${hexToArgbLiteral(theme.surfaceColor)})")
    sb.appendLine("  val textPrimary = Color(${hexToArgbLiteral(theme.textColor)})")
    sb.appendLine("  val textSecondary = Color(${hexToArgbLiteral(theme.secondaryTextColor)})")
    sb.appendLine("  val onAccent = ${contrastColorLiteral(theme.accentColor)}")
    sb.appendLine()

    sb.appendLine("  Box(")
    sb.appendLine("    modifier = GlanceModifier")
    sb.appendLine("      .fillMaxSize()")
    sb.appendLine("      .background(ColorProvider(bgColor))")
    sb.appendLine("      .cornerRadius(${theme.cornerRadiusDp}.dp)")
    sb.appendLine("  ) {")
    emitNode(
      sb = sb,
      node = blueprint.root,
      blueprint = blueprint,
      className = className,
      includeCallbacks = options.includeReceiverAndCallbacks,
      indent = 4,
      modifierExpr = "GlanceModifier.fillMaxSize()",
    )
    sb.appendLine("  }")
    sb.appendLine("}")

    if (options.includeReceiverAndCallbacks) {
      if (usedActions.isNotEmpty()) {
        sb.appendLine()
        emitActionCallbacks(sb, blueprint, className, usedActions)
      }
      sb.appendLine()
      sb.appendLine("class $receiverName : GlanceAppWidgetReceiver() {")
      sb.appendLine("  override val glanceAppWidget: GlanceAppWidget = $className()")
      sb.appendLine("}")
    }

    return sb.toString()
  }

  private fun emitNode(
    sb: StringBuilder,
    node: WidgetNode,
    blueprint: WidgetBlueprint,
    className: String,
    includeCallbacks: Boolean,
    indent: Int,
    modifierExpr: String,
  ) {
    val pad = " ".repeat(indent)
    when (node) {
      is WidgetNode.ColumnNode -> {
        val mod = buildContainerModifier(modifierExpr, node.fillWidth, node.surfaceBackground, node.cornerRadiusDp, node.paddingDp)
        val align =
          when (node.horizontalAlign) {
            NodeAlign.START -> "Alignment.Start"
            NodeAlign.CENTER -> "Alignment.CenterHorizontally"
            NodeAlign.END -> "Alignment.End"
          }
        sb.appendLine("${pad}Column(")
        sb.appendLine("${pad}  modifier = $mod,")
        sb.appendLine("${pad}  horizontalAlignment = $align,")
        sb.appendLine("${pad}) {")
        node.children.forEachIndexed { idx, child ->
          if (child is WidgetNode.SpacerNode && child.flexible) {
            sb.appendLine("${pad}  Spacer(modifier = GlanceModifier.defaultWeight())")
          } else {
            val childMod = weightModifier(child)
            emitNode(sb, child, blueprint, className, includeCallbacks, indent + 2, childMod)
          }
          if (idx < node.children.lastIndex && node.spacingDp > 0) {
            sb.appendLine("${pad}  Spacer(modifier = GlanceModifier.height(${node.spacingDp}.dp))")
          }
        }
        sb.appendLine("${pad}}")
      }

      is WidgetNode.RowNode -> {
        val mod = buildContainerModifier(modifierExpr, node.fillWidth, node.surfaceBackground, node.cornerRadiusDp, node.paddingDp)
        val align =
          when (node.verticalAlign) {
            NodeAlign.START -> "Alignment.Top"
            NodeAlign.CENTER -> "Alignment.CenterVertically"
            NodeAlign.END -> "Alignment.Bottom"
          }
        sb.appendLine("${pad}Row(")
        sb.appendLine("${pad}  modifier = $mod,")
        sb.appendLine("${pad}  verticalAlignment = $align,")
        sb.appendLine("${pad}) {")
        node.children.forEachIndexed { idx, child ->
          if (child is WidgetNode.SpacerNode && child.flexible) {
            sb.appendLine("${pad}  Spacer(modifier = GlanceModifier.defaultWeight())")
          } else {
            val childMod = weightModifier(child)
            emitNode(sb, child, blueprint, className, includeCallbacks, indent + 2, childMod)
          }
          if (idx < node.children.lastIndex && node.spacingDp > 0) {
            sb.appendLine("${pad}  Spacer(modifier = GlanceModifier.width(${node.spacingDp}.dp))")
          }
        }
        sb.appendLine("${pad}}")
      }

      is WidgetNode.SpacerNode -> {
        sb.appendLine("${pad}Spacer(modifier = $modifierExpr.height(${node.sizeDp}.dp).width(${node.sizeDp}.dp))")
      }

      is WidgetNode.DividerNode -> {
        sb.appendLine("${pad}Box(")
        sb.appendLine("${pad}  modifier = $modifierExpr")
        sb.appendLine("${pad}    .fillMaxWidth()")
        sb.appendLine("${pad}    .height(${node.thicknessDp}.dp)")
        sb.appendLine("${pad}    .background(ColorProvider(textSecondary.copy(alpha = 0.25f)))")
        sb.appendLine("${pad}) {}")
      }

      is WidgetNode.TextNode -> {
        val colorVar =
          when (node.tone) {
            TextTone.PRIMARY -> "textPrimary"
            TextTone.SECONDARY -> "textSecondary"
            TextTone.ACCENT -> "accentColor"
            TextTone.ON_ACCENT -> "onAccent"
          }
        val textExpr = templateToKotlinExpression(node.text, blueprint)
        sb.appendLine("${pad}Text(")
        sb.appendLine("${pad}  text = $textExpr,")
        if (modifierExpr != "GlanceModifier") {
          sb.appendLine("${pad}  modifier = $modifierExpr,")
        }
        sb.appendLine("${pad}  maxLines = ${node.maxLines},")
        sb.appendLine("${pad}  style = TextStyle(")
        sb.appendLine("${pad}    color = ColorProvider($colorVar),")
        sb.appendLine("${pad}    fontSize = (if (isCompact) ${(node.fontSizeSp - 1).coerceAtLeast(10)} else ${node.fontSizeSp}).sp,")
        sb.appendLine("${pad}    fontWeight = ${if (node.bold) "FontWeight.Bold" else "FontWeight.Normal"},")
        sb.appendLine("${pad}    fontFamily = ${if (node.monospace) "FontFamily.Monospace" else "FontFamily.SansSerif"},")
        sb.appendLine("${pad}  ),")
        sb.appendLine("${pad})")
      }

      is WidgetNode.BadgeNode -> {
        val bgExpr = if (node.accentBackground) "accentColor.copy(alpha = 0.2f)" else "surfaceColor"
        val fgExpr = if (node.accentBackground) "accentColor" else "textSecondary"
        val textExpr = templateToKotlinExpression(node.text, blueprint)
        sb.appendLine("${pad}Box(")
        sb.appendLine("${pad}  modifier = $modifierExpr")
        sb.appendLine("${pad}    .background(ColorProvider($bgExpr))")
        sb.appendLine("${pad}    .cornerRadius(10.dp)")
        sb.appendLine("${pad}    .padding(horizontal = 8.dp, vertical = 4.dp)")
        sb.appendLine("${pad}) {")
        sb.appendLine("${pad}  Text(")
        sb.appendLine("${pad}    text = $textExpr,")
        sb.appendLine("${pad}    maxLines = 1,")
        sb.appendLine("${pad}    style = TextStyle(color = ColorProvider($fgExpr), fontSize = 11.sp, fontWeight = FontWeight.Bold),")
        sb.appendLine("${pad}  )")
        sb.appendLine("${pad}}")
      }

      is WidgetNode.ProgressBarNode -> {
        val progressExpr =
          if (node.numeratorKey == "bool_true_count" || node.denominatorKey == "bool_total_count") {
            "if (totalCount > 0) completedCount.toFloat() / totalCount.toFloat() else 0f"
          } else {
            val numVar =
              if (blueprint.initialState.containsKey(node.numeratorKey)) {
                "state_${sanitizeIdentifier(node.numeratorKey)}.toFloat()"
              } else {
                "0f"
              }
            val denExpr =
              if (blueprint.initialState.containsKey(node.denominatorKey)) {
                "state_${sanitizeIdentifier(node.denominatorKey)}.toFloat().coerceAtLeast(1f)"
              } else {
                "${formatDoubleLiteral(node.maxValue)}f"
              }
            "($numVar / $denExpr).coerceIn(0f, 1f)"
          }
        sb.appendLine("${pad}LinearProgressIndicator(")
        sb.appendLine("${pad}  progress = $progressExpr,")
        sb.appendLine("${pad}  modifier = $modifierExpr.fillMaxWidth().height(${node.heightDp}.dp),")
        sb.appendLine("${pad}  color = ColorProvider(accentColor),")
        sb.appendLine("${pad}  backgroundColor = ColorProvider(surfaceColor),")
        sb.appendLine("${pad})")
      }

      is WidgetNode.ButtonNode -> {
        val (bgVar, fgVar) =
          when (node.style) {
            ButtonStyle.PRIMARY -> "accentColor" to "onAccent"
            ButtonStyle.SECONDARY -> "surfaceColor" to "textPrimary"
            ButtonStyle.GHOST -> "bgColor" to "accentColor"
          }
        val mod = if (node.fillWidth) "$modifierExpr.fillMaxWidth()" else modifierExpr
        val labelExpr = templateToKotlinExpression(node.label, blueprint)
        val onClickExpr =
          if (includeCallbacks) {
            actionCallbackInvocation(node.action, className)
          } else {
            "{ /* TODO: hook up ${node.action::class.simpleName} */ }"
          }
        sb.appendLine("${pad}Button(")
        sb.appendLine("${pad}  text = $labelExpr,")
        sb.appendLine("${pad}  onClick = $onClickExpr,")
        if (mod != "GlanceModifier") {
          sb.appendLine("${pad}  modifier = $mod,")
        }
        sb.appendLine("${pad}  colors = ButtonDefaults.buttonColors(")
        sb.appendLine("${pad}    backgroundColor = ColorProvider($bgVar),")
        sb.appendLine("${pad}    contentColor = ColorProvider($fgVar),")
        sb.appendLine("${pad}  ),")
        sb.appendLine("${pad}  maxLines = 1,")
        sb.appendLine("${pad})")
      }

      is WidgetNode.CheckboxRowNode -> {
        val stateVar =
          if (blueprint.initialState.containsKey(node.stateKey)) {
            "state_${sanitizeIdentifier(node.stateKey)}"
          } else {
            "false"
          }
        val onToggleExpr =
          if (includeCallbacks) {
            actionCallbackInvocation(WidgetAction.ToggleState(node.stateKey), className)
          } else {
            "{ /* TODO: toggle ${node.stateKey} */ }"
          }
        sb.appendLine("${pad}CheckBox(")
        sb.appendLine("${pad}  checked = $stateVar,")
        sb.appendLine("${pad}  onCheckedChange = $onToggleExpr,")
        sb.appendLine("${pad}  modifier = $modifierExpr.fillMaxWidth(),")
        sb.appendLine("${pad}  text = \"${escapeKotlinString(node.label)}\",")
        sb.appendLine("${pad}  style = TextStyle(")
        sb.appendLine("${pad}    color = ColorProvider(if ($stateVar) textSecondary else textPrimary),")
        sb.appendLine("${pad}    fontSize = 13.sp,")
        sb.appendLine("${pad}    fontWeight = if ($stateVar) FontWeight.Normal else FontWeight.Medium,")
        sb.appendLine("${pad}  ),")
        sb.appendLine("${pad}  colors = CheckboxDefaults.colors(")
        sb.appendLine("${pad}    checkedColor = ColorProvider(accentColor),")
        sb.appendLine("${pad}    uncheckedColor = ColorProvider(textSecondary),")
        sb.appendLine("${pad}  ),")
        sb.appendLine("${pad}  maxLines = 1,")
        sb.appendLine("${pad})")
      }
    }
  }

  private fun actionCallbackInvocation(action: WidgetAction, className: String): String {
    return when (action) {
      is WidgetAction.ToggleState ->
        "actionRunCallback<${className}ActionCallback>(actionParametersOf(${className}ActionCallback.KEY_TYPE to \"toggle\", ${className}ActionCallback.KEY_TARGET to \"${escapeKotlinString(action.key)}\"))"
      is WidgetAction.IncrementState ->
        "actionRunCallback<${className}ActionCallback>(actionParametersOf(${className}ActionCallback.KEY_TYPE to \"increment\", ${className}ActionCallback.KEY_TARGET to \"${escapeKotlinString(action.key)}\"))"
      is WidgetAction.DecrementState ->
        "actionRunCallback<${className}ActionCallback>(actionParametersOf(${className}ActionCallback.KEY_TYPE to \"decrement\", ${className}ActionCallback.KEY_TARGET to \"${escapeKotlinString(action.key)}\"))"
      is WidgetAction.CycleOption ->
        "actionRunCallback<${className}ActionCallback>(actionParametersOf(${className}ActionCallback.KEY_TYPE to \"cycle\", ${className}ActionCallback.KEY_TARGET to \"${escapeKotlinString(action.key)}\"))"
      is WidgetAction.SetState ->
        "actionRunCallback<${className}ActionCallback>(actionParametersOf(${className}ActionCallback.KEY_TYPE to \"set\", ${className}ActionCallback.KEY_TARGET to \"${escapeKotlinString(action.key)}\"))"
      WidgetAction.ResetAllState ->
        "actionRunCallback<${className}ActionCallback>(actionParametersOf(${className}ActionCallback.KEY_TYPE to \"reset\"))"
      WidgetAction.RefreshApi ->
        "actionRunCallback<${className}ActionCallback>(actionParametersOf(${className}ActionCallback.KEY_TYPE to \"refresh_api\"))"
      is WidgetAction.OpenUrl ->
        "actionRunCallback<${className}ActionCallback>(actionParametersOf(${className}ActionCallback.KEY_TYPE to \"open_url\", ${className}ActionCallback.KEY_TARGET to \"${escapeKotlinString(action.url)}\"))"
      WidgetAction.OpenStudio ->
        "actionRunCallback<${className}ActionCallback>(actionParametersOf(${className}ActionCallback.KEY_TYPE to \"open_app\"))"
    }
  }

  private fun emitActionCallbacks(
    sb: StringBuilder,
    blueprint: WidgetBlueprint,
    className: String,
    usedActions: List<WidgetAction>,
  ) {
    sb.appendLine("class ${className}ActionCallback : ActionCallback {")
    sb.appendLine("  override suspend fun onAction(")
    sb.appendLine("    context: Context,")
    sb.appendLine("    glanceId: GlanceId,")
    sb.appendLine("    parameters: ActionParameters,")
    sb.appendLine("  ) {")
    sb.appendLine("    val actionType = parameters[KEY_TYPE] ?: return")
    sb.appendLine("    val targetKey = parameters[KEY_TARGET].orEmpty()")
    sb.appendLine()

    val hasUrlAction = usedActions.any { it is WidgetAction.OpenUrl }
    if (hasUrlAction) {
      sb.appendLine("    if (actionType == \"open_url\" && targetKey.isNotBlank()) {")
      sb.appendLine("      val uri = Uri.parse(targetKey)")
      sb.appendLine("      val scheme = uri.scheme?.lowercase()")
      sb.appendLine("      if (scheme == \"http\" || scheme == \"https\") {")
      sb.appendLine("        context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))")
      sb.appendLine("      }")
      sb.appendLine("      return")
      sb.appendLine("    }")
      sb.appendLine()
    }

    val hasOpenAppAction = usedActions.any { it is WidgetAction.OpenStudio }
    if (hasOpenAppAction) {
      sb.appendLine("    if (actionType == \"open_app\") {")
      sb.appendLine("      context.packageManager.getLaunchIntentForPackage(context.packageName)?.let { launch ->")
      sb.appendLine("        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)")
      sb.appendLine("        context.startActivity(launch)")
      sb.appendLine("      }")
      sb.appendLine("      return")
      sb.appendLine("    }")
      sb.appendLine()
    }

    sb.appendLine("    updateAppWidgetState(context, glanceId) { prefs ->")
    sb.appendLine("      when (actionType) {")

    val toggleKeys =
      usedActions.filterIsInstance<WidgetAction.ToggleState>().map { it.key }.distinct()
    if (toggleKeys.isNotEmpty()) {
      sb.appendLine("        \"toggle\" -> when (targetKey) {")
      toggleKeys.forEach { key ->
        val keyProp = "${className}Keys.${sanitizeIdentifier(key).uppercase(Locale.US)}"
        val defaultVal = (blueprint.initialState[key] as? WidgetStateValue.BoolVal)?.value ?: false
        sb.appendLine("          \"${escapeKotlinString(key)}\" -> prefs[$keyProp] = !(prefs[$keyProp] ?: $defaultVal)")
      }
      sb.appendLine("        }")
    }

    val incActions = usedActions.filterIsInstance<WidgetAction.IncrementState>().distinctBy { it.key }
    if (incActions.isNotEmpty()) {
      sb.appendLine("        \"increment\" -> when (targetKey) {")
      incActions.forEach { act ->
        val keyProp = "${className}Keys.${sanitizeIdentifier(act.key).uppercase(Locale.US)}"
        val defaultVal = (blueprint.initialState[act.key] as? WidgetStateValue.NumVal)?.value ?: 0.0
        val nextExpr = "(prefs[$keyProp] ?: ${formatDoubleLiteral(defaultVal)}) + ${formatDoubleLiteral(act.step)}"
        val bounded = act.max?.let { "$nextExpr.coerceAtMost(${formatDoubleLiteral(it)})" } ?: nextExpr
        sb.appendLine("          \"${escapeKotlinString(act.key)}\" -> prefs[$keyProp] = ($bounded)")
      }
      sb.appendLine("        }")
    }

    val decActions = usedActions.filterIsInstance<WidgetAction.DecrementState>().distinctBy { it.key }
    if (decActions.isNotEmpty()) {
      sb.appendLine("        \"decrement\" -> when (targetKey) {")
      decActions.forEach { act ->
        val keyProp = "${className}Keys.${sanitizeIdentifier(act.key).uppercase(Locale.US)}"
        val defaultVal = (blueprint.initialState[act.key] as? WidgetStateValue.NumVal)?.value ?: 0.0
        val nextExpr = "(prefs[$keyProp] ?: ${formatDoubleLiteral(defaultVal)}) - ${formatDoubleLiteral(act.step)}"
        val bounded = act.min?.let { "$nextExpr.coerceAtLeast(${formatDoubleLiteral(it)})" } ?: nextExpr
        sb.appendLine("          \"${escapeKotlinString(act.key)}\" -> prefs[$keyProp] = ($bounded)")
      }
      sb.appendLine("        }")
    }

    val cycleActions = usedActions.filterIsInstance<WidgetAction.CycleOption>().distinctBy { it.key }
    if (cycleActions.isNotEmpty()) {
      sb.appendLine("        \"cycle\" -> when (targetKey) {")
      cycleActions.forEach { act ->
        val keyProp = "${className}Keys.${sanitizeIdentifier(act.key).uppercase(Locale.US)}"
        val optionsList = act.options.joinToString(", ") { "\"${escapeKotlinString(it)}\"" }
        val defaultVal = (blueprint.initialState[act.key] as? WidgetStateValue.StrVal)?.value ?: act.options.firstOrNull().orEmpty()
        sb.appendLine("          \"${escapeKotlinString(act.key)}\" -> {")
        sb.appendLine("            val options = listOf($optionsList)")
        sb.appendLine("            val current = prefs[$keyProp] ?: \"${escapeKotlinString(defaultVal)}\"")
        sb.appendLine("            val nextIdx = (options.indexOf(current) + 1) % options.size.coerceAtLeast(1)")
        sb.appendLine("            if (options.isNotEmpty()) prefs[$keyProp] = options[nextIdx]")
        sb.appendLine("          }")
      }
      sb.appendLine("        }")
    }

    if (usedActions.any { it is WidgetAction.ResetAllState }) {
      sb.appendLine("        \"reset\" -> prefs.clear()")
    }
    if (usedActions.any { it is WidgetAction.RefreshApi }) {
      sb.appendLine("        \"refresh_api\" -> { /* Trigger your WorkManager / API sync here */ }")
    }

    sb.appendLine("      }")
    sb.appendLine("    }")
    sb.appendLine("    $className().update(context, glanceId)")
    sb.appendLine("  }")
    sb.appendLine()
    sb.appendLine("  companion object {")
    sb.appendLine("    val KEY_TYPE = ActionParameters.Key<String>(\"action_type\")")
    sb.appendLine("    val KEY_TARGET = ActionParameters.Key<String>(\"action_target\")")
    sb.appendLine("  }")
    sb.appendLine("}")
  }

  private fun buildContainerModifier(
    base: String,
    fillWidth: Boolean,
    surfaceBackground: Boolean,
    cornerRadiusDp: Int,
    paddingDp: Int,
  ): String {
    val parts = mutableListOf(base)
    if (fillWidth && "fillMaxSize" !in base) parts.add(".fillMaxWidth()")
    if (surfaceBackground) {
      parts.add(".background(ColorProvider(surfaceColor))")
      parts.add(".cornerRadius(${cornerRadiusDp}.dp)")
    }
    if (paddingDp > 0) parts.add(".padding(${paddingDp}.dp)")
    return parts.joinToString("")
  }

  private fun weightModifier(node: WidgetNode): String {
    val w =
      when (node) {
        is WidgetNode.ColumnNode -> node.weight
        is WidgetNode.RowNode -> node.weight
        is WidgetNode.TextNode -> node.weight
        is WidgetNode.ButtonNode -> node.weight
        else -> 0f
      }
    return if (w > 0f) "GlanceModifier.defaultWeight()" else "GlanceModifier"
  }

  private fun templateToKotlinExpression(template: String, blueprint: WidgetBlueprint): String {
    val regex = Regex("\\{\\{\\s*([A-Za-z0-9_.]+)\\s*\\}\\}")
    val converted =
      regex.replace(escapeKotlinString(template)) { match ->
        val token = match.groupValues[1]
        when {
          token == "completed_count" -> "\$completedCount"
          token == "total_count" -> "\$totalCount"
          token == "last_updated" -> "Live"
          token.startsWith("state.") -> {
            val key = token.removePrefix("state.")
            if (blueprint.initialState.containsKey(key)) {
              "\${state_${sanitizeIdentifier(key)}}"
            } else {
              "--"
            }
          }
          token.startsWith("api.") -> {
            val key = token.removePrefix("api.")
            if (blueprint.dataSource?.jsonBindings?.containsKey(key) == true) {
              "\${api_${sanitizeIdentifier(key)}}"
            } else {
              "--"
            }
          }
          else -> "--"
        }
      }
    return "\"$converted\""
  }

  private fun collectNodes(root: WidgetNode): List<WidgetNode> {
    val result = mutableListOf<WidgetNode>()
    fun walk(node: WidgetNode) {
      result.add(node)
      when (node) {
        is WidgetNode.ColumnNode -> node.children.forEach(::walk)
        is WidgetNode.RowNode -> node.children.forEach(::walk)
        else -> Unit
      }
    }
    walk(root)
    return result
  }

  private fun collectActions(root: WidgetNode): List<WidgetAction> {
    return collectNodes(root).mapNotNull { node ->
      when (node) {
        is WidgetNode.ButtonNode -> node.action
        is WidgetNode.CheckboxRowNode -> WidgetAction.ToggleState(node.stateKey)
        else -> null
      }
    }
  }

  private fun sanitizeIdentifier(raw: String): String {
    val cleaned = raw.replace(Regex("[^A-Za-z0-9_]"), "_").trim('_')
    val base = if (cleaned.isEmpty()) "value" else cleaned
    return if (base.first().isDigit()) "k_$base" else base
  }

  private fun escapeKotlinString(raw: String): String =
    raw
      .replace("\\", "\\\\")
      .replace("\"", "\\\"")
      .replace("\n", "\\n")
      .replace("\r", "")
      .replace("$", "\\$")

  private fun formatDoubleLiteral(value: Double): String =
    if (value % 1.0 == 0.0) "${value.toLong()}.0" else value.toString()

  private fun hexToArgbLiteral(hex: String): String {
    val clean = hex.trim().removePrefix("#").uppercase(Locale.US)
    return when (clean.length) {
      6 -> "0xFF$clean"
      8 -> "0x$clean"
      else -> "0xFF0E1117"
    }
  }

  private fun contrastColorLiteral(hex: String): String {
    val clean = hex.trim().removePrefix("#")
    if (clean.length != 6 && clean.length != 8) return "Color(0xFFFFFFFF)"
    val offset = if (clean.length == 8) 2 else 0
    val r = clean.substring(offset, offset + 2).toIntOrNull(16) ?: 0
    val g = clean.substring(offset + 2, offset + 4).toIntOrNull(16) ?: 229
    val b = clean.substring(offset + 4, offset + 6).toIntOrNull(16) ?: 255
    val luminance = (0.299 * r + 0.587 * g + 0.114 * b) / 255.0
    return if (luminance > 0.55) "Color(0xFF061014)" else "Color(0xFFFFFFFF)"
  }
}
