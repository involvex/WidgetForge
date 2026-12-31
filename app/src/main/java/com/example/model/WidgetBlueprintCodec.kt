package com.example.model

import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

object WidgetBlueprintCodec {

  fun toJson(blueprint: WidgetBlueprint, pretty: Boolean = true): String {
    val rootObj =
      JSONObject().apply {
        put("schemaVersion", 1)
        put("id", blueprint.id)
        put("title", blueprint.title)
        put("description", blueprint.description)
        put("prompt", blueprint.prompt)
        put("sizePreset", blueprint.sizePreset.name)
        put("category", blueprint.category.name)
        put("theme", themeToJson(blueprint.theme))
        put("initialState", stateMapToJsonObject(blueprint.initialState))
        if (blueprint.dataSource != null) {
          put("dataSource", dataSourceToJson(blueprint.dataSource))
        }
        if (blueprint.completionCondition != null) {
          put("completionCondition", completionConditionToJson(blueprint.completionCondition))
        }
        put("root", nodeToJson(blueprint.root))
        put("createdAt", blueprint.createdAt)
        put("updatedAt", blueprint.updatedAt)
      }
    return if (pretty) rootObj.toString(2) else rootObj.toString()
  }

  fun fromJson(rawJson: String, fallbackPrompt: String = ""): Result<WidgetBlueprint> {
    return runCatching {
      val cleaned = extractJsonObjectString(rawJson)
      val obj = JSONObject(cleaned)
      val id = obj.optString("id").ifBlank { UUID.randomUUID().toString() }
      val title = obj.optString("title").ifBlank { "Custom AI Widget" }
      val description = obj.optString("description").ifBlank { "Generated interactive widget" }
      val prompt = obj.optString("prompt").ifBlank { fallbackPrompt }
      val sizePreset = parseSizePreset(obj.optString("sizePreset", "WIDE_4X2"))
      val theme = parseTheme(obj.optJSONObject("theme"))
      val initialState = parseStateMap(obj.optJSONObject("initialState"))
      val dataSource = parseDataSource(obj.optJSONObject("dataSource"))
      val category =
        WidgetCategory.fromString(obj.optString("category"))
          ?: WidgetCategory.infer(title, description, prompt, dataSource?.url)
      val completionCondition = parseCompletionCondition(obj.optJSONObject("completionCondition"))
      val rootObj = obj.optJSONObject("root") ?: error("Widget blueprint missing 'root' node")
      val root = parseNode(rootObj)
      val now = System.currentTimeMillis()
      WidgetBlueprint(
        id = id,
        title = title,
        description = description,
        prompt = prompt,
        sizePreset = sizePreset,
        category = category,
        theme = theme,
        initialState = initialState,
        dataSource = dataSource,
        completionCondition = completionCondition,
        root = root,
        createdAt = obj.optLong("createdAt", now).let { if (it > 0L) it else now },
        updatedAt = obj.optLong("updatedAt", now).let { if (it > 0L) it else now },
      )
    }
  }

  fun stateMapToJson(state: Map<String, WidgetStateValue>): String {
    val obj = JSONObject()
    state.forEach { (key, value) ->
      when (value) {
        is WidgetStateValue.BoolVal -> obj.put(key, value.value)
        is WidgetStateValue.NumVal -> obj.put(key, value.value)
        is WidgetStateValue.StrVal -> obj.put(key, value.value)
      }
    }
    return obj.toString()
  }

  fun stateMapFromJson(rawJson: String): Map<String, WidgetStateValue> {
    if (rawJson.isBlank()) return emptyMap()
    return runCatching { parseStateMap(JSONObject(rawJson)) }.getOrDefault(emptyMap())
  }

  fun stringMapToJson(map: Map<String, String>): String {
    val obj = JSONObject()
    map.forEach { (k, v) -> obj.put(k, v) }
    return obj.toString()
  }

  fun stringMapFromJson(rawJson: String): Map<String, String> {
    if (rawJson.isBlank()) return emptyMap()
    return runCatching {
      val obj = JSONObject(rawJson)
      val result = mutableMapOf<String, String>()
      val keys = obj.keys()
      while (keys.hasNext()) {
        val k = keys.next()
        result[k] = obj.optString(k, "")
      }
      result
    }.getOrDefault(emptyMap())
  }

  fun actionToJson(action: WidgetAction): String {
    val obj = JSONObject()
    when (action) {
      is WidgetAction.ToggleState -> {
        obj.put("type", "toggle")
        obj.put("key", action.key)
      }
      is WidgetAction.IncrementState -> {
        obj.put("type", "increment")
        obj.put("key", action.key)
        obj.put("step", action.step)
        action.max?.let { obj.put("max", it) }
      }
      is WidgetAction.DecrementState -> {
        obj.put("type", "decrement")
        obj.put("key", action.key)
        obj.put("step", action.step)
        action.min?.let { obj.put("min", it) }
      }
      is WidgetAction.SetState -> {
        obj.put("type", "set")
        obj.put("key", action.key)
        when (val v = action.value) {
          is WidgetStateValue.BoolVal -> obj.put("value", v.value)
          is WidgetStateValue.NumVal -> obj.put("value", v.value)
          is WidgetStateValue.StrVal -> obj.put("value", v.value)
        }
      }
      is WidgetAction.CycleOption -> {
        obj.put("type", "cycle")
        obj.put("key", action.key)
        obj.put("options", JSONArray(action.options))
      }
      WidgetAction.ResetAllState -> obj.put("type", "reset")
      WidgetAction.RefreshApi -> obj.put("type", "refreshApi")
      is WidgetAction.OpenUrl -> {
        obj.put("type", "openUrl")
        obj.put("url", action.url)
      }
      WidgetAction.OpenStudio -> obj.put("type", "openStudio")
    }
    return obj.toString()
  }

  fun actionFromJson(rawJson: String): WidgetAction {
    return runCatching { parseAction(JSONObject(rawJson)) }.getOrDefault(WidgetAction.OpenStudio)
  }

  private fun extractJsonObjectString(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.startsWith("{") && trimmed.endsWith("}")) return trimmed
    val start = trimmed.indexOf('{')
    val end = trimmed.lastIndexOf('}')
    if (start >= 0 && end > start) {
      return trimmed.substring(start, end + 1)
    }
    return trimmed
  }

  private fun themeToJson(theme: WidgetTheme): JSONObject =
    JSONObject().apply {
      put("backgroundColor", theme.backgroundColor)
      put("surfaceColor", theme.surfaceColor)
      put("accentColor", theme.accentColor)
      put("textColor", theme.textColor)
      put("secondaryTextColor", theme.secondaryTextColor)
      put("completionColor", theme.completionColor)
      put("completionAccentColor", theme.completionAccentColor)
      put("cornerRadiusDp", theme.cornerRadiusDp)
    }

  private fun stateMapToJsonObject(state: Map<String, WidgetStateValue>): JSONObject =
    JSONObject().apply {
      state.forEach { (k, v) ->
        when (v) {
          is WidgetStateValue.BoolVal -> put(k, v.value)
          is WidgetStateValue.NumVal -> put(k, v.value)
          is WidgetStateValue.StrVal -> put(k, v.value)
        }
      }
    }

  private fun dataSourceToJson(ds: WidgetDataSource): JSONObject =
    JSONObject().apply {
      put("url", ds.url)
      put("refreshIntervalMinutes", ds.refreshIntervalMinutes)
      put("jsonBindings", JSONObject().apply { ds.jsonBindings.forEach { (k, v) -> put(k, v) } })
    }

  private fun completionConditionToJson(cond: CompletionCondition): JSONObject =
    JSONObject().apply {
      put("allBooleansTrue", cond.allBooleansTrue)
      put("requiredTrueKeys", JSONArray(cond.requiredTrueKeys))
    }

  private fun nodeToJson(node: WidgetNode): JSONObject {
    val obj = JSONObject()
    when (node) {
      is WidgetNode.ColumnNode -> {
        obj.put("type", "column")
        obj.put("paddingDp", node.paddingDp)
        obj.put("spacingDp", node.spacingDp)
        obj.put("horizontalAlign", node.horizontalAlign.name)
        obj.put("fillWidth", node.fillWidth)
        obj.put("weight", node.weight.toDouble())
        obj.put("surfaceBackground", node.surfaceBackground)
        obj.put("cornerRadiusDp", node.cornerRadiusDp)
        obj.put("children", JSONArray().apply { node.children.forEach { put(nodeToJson(it)) } })
      }
      is WidgetNode.RowNode -> {
        obj.put("type", "row")
        obj.put("paddingDp", node.paddingDp)
        obj.put("spacingDp", node.spacingDp)
        obj.put("verticalAlign", node.verticalAlign.name)
        obj.put("fillWidth", node.fillWidth)
        obj.put("weight", node.weight.toDouble())
        obj.put("surfaceBackground", node.surfaceBackground)
        obj.put("cornerRadiusDp", node.cornerRadiusDp)
        obj.put("children", JSONArray().apply { node.children.forEach { put(nodeToJson(it)) } })
      }
      is WidgetNode.SpacerNode -> {
        obj.put("type", "spacer")
        obj.put("sizeDp", node.sizeDp)
        obj.put("flexible", node.flexible)
      }
      is WidgetNode.DividerNode -> {
        obj.put("type", "divider")
        obj.put("thicknessDp", node.thicknessDp)
      }
      is WidgetNode.TextNode -> {
        obj.put("type", "text")
        obj.put("text", node.text)
        obj.put("fontSizeSp", node.fontSizeSp)
        obj.put("bold", node.bold)
        obj.put("monospace", node.monospace)
        obj.put("maxLines", node.maxLines)
        obj.put("tone", node.tone.name)
        obj.put("weight", node.weight.toDouble())
      }
      is WidgetNode.BadgeNode -> {
        obj.put("type", "badge")
        obj.put("text", node.text)
        obj.put("accentBackground", node.accentBackground)
      }
      is WidgetNode.ProgressBarNode -> {
        obj.put("type", "progressBar")
        obj.put("numeratorKey", node.numeratorKey)
        obj.put("denominatorKey", node.denominatorKey)
        obj.put("maxValue", node.maxValue)
        obj.put("heightDp", node.heightDp)
      }
      is WidgetNode.ButtonNode -> {
        obj.put("type", "button")
        obj.put("label", node.label)
        obj.put("style", node.style.name)
        obj.put("fillWidth", node.fillWidth)
        obj.put("weight", node.weight.toDouble())
        obj.put("action", JSONObject(actionToJson(node.action)))
      }
      is WidgetNode.CheckboxRowNode -> {
        obj.put("type", "checkboxRow")
        obj.put("label", node.label)
        obj.put("stateKey", node.stateKey)
        node.subtitle?.let { obj.put("subtitle", it) }
      }
    }
    return obj
  }

  private fun parseSizePreset(raw: String): WidgetSizePreset =
    when (raw.trim().uppercase()) {
      "COMPACT_2X2", "COMPACT", "2X2", "SMALL" -> WidgetSizePreset.COMPACT_2X2
      "LARGE_4X4", "LARGE", "4X4" -> WidgetSizePreset.LARGE_4X4
      else -> WidgetSizePreset.WIDE_4X2
    }

  private fun parseTheme(obj: JSONObject?): WidgetTheme {
    if (obj == null) return WidgetTheme()
    return WidgetTheme(
      backgroundColor = sanitizeHex(obj.optString("backgroundColor"), "#0E1117"),
      surfaceColor = sanitizeHex(obj.optString("surfaceColor"), "#171B24"),
      accentColor = sanitizeHex(obj.optString("accentColor"), "#00E5FF"),
      textColor = sanitizeHex(obj.optString("textColor"), "#F5F7FA"),
      secondaryTextColor = sanitizeHex(obj.optString("secondaryTextColor"), "#9BA3B4"),
      completionColor = sanitizeHex(obj.optString("completionColor"), "#103B2C"),
      completionAccentColor = sanitizeHex(obj.optString("completionAccentColor"), "#2EE59D"),
      cornerRadiusDp = obj.optInt("cornerRadiusDp", 22).coerceIn(8, 28),
    )
  }

  private fun sanitizeHex(raw: String?, fallback: String): String {
    val value = raw?.trim().orEmpty()
    val hex = if (value.startsWith("#")) value else if (value.isNotEmpty()) "#$value" else ""
    return if (Regex("^#[0-9A-Fa-f]{6}([0-9A-Fa-f]{2})?$").matches(hex)) hex else fallback
  }

  private fun parseStateMap(obj: JSONObject?): Map<String, WidgetStateValue> {
    if (obj == null) return emptyMap()
    val result = linkedMapOf<String, WidgetStateValue>()
    val keys = obj.keys()
    while (keys.hasNext()) {
      val k = keys.next()
      when (val v: Any? = obj.opt(k)) {
        null -> {
          // JSONObject.NULL and missing values are skipped.
        }
        is Boolean -> result[k] = WidgetStateValue.BoolVal(v)
        is Number -> result[k] = WidgetStateValue.NumVal(v.toDouble())
        is String -> result[k] = WidgetStateValue.StrVal(v)
        is JSONObject -> {
          val type = v.optString("type").lowercase()
          when (type) {
            "bool", "boolean" -> result[k] = WidgetStateValue.BoolVal(v.optBoolean("value", false))
            "num", "number", "int", "double" ->
              result[k] = WidgetStateValue.NumVal(v.optDouble("value", 0.0))
            else -> result[k] = WidgetStateValue.StrVal(v.optString("value", ""))
          }
        }
        else -> {
          // Ignore arrays and other JSON types so parsing stays backward compatible.
        }
      }
    }
    return result
  }

  private fun parseDataSource(obj: JSONObject?): WidgetDataSource? {
    if (obj == null) return null
    val url = obj.optString("url").trim()
    if (!url.startsWith("https://") && !url.startsWith("http://")) return null
    val bindingsObj = obj.optJSONObject("jsonBindings")
    val bindings = linkedMapOf<String, String>()
    if (bindingsObj != null) {
      val keys = bindingsObj.keys()
      while (keys.hasNext()) {
        val k = keys.next()
        bindings[k] = bindingsObj.optString(k, "")
      }
    }
    return WidgetDataSource(
      url = url,
      refreshIntervalMinutes = obj.optInt("refreshIntervalMinutes", 30).coerceIn(0, 1440),
      jsonBindings = bindings,
    )
  }

  private fun parseCompletionCondition(obj: JSONObject?): CompletionCondition? {
    if (obj == null) return null
    val allBool = obj.optBoolean("allBooleansTrue", false)
    val keysArr = obj.optJSONArray("requiredTrueKeys")
    val keys = buildList {
      if (keysArr != null) {
        for (i in 0 until keysArr.length()) {
          val item = keysArr.optString(i).trim()
          if (item.isNotEmpty()) add(item)
        }
      }
    }
    if (!allBool && keys.isEmpty()) return null
    return CompletionCondition(allBooleansTrue = allBool, requiredTrueKeys = keys)
  }

  private fun parseNode(obj: JSONObject): WidgetNode {
    return when (obj.optString("type").trim().lowercase()) {
      "column" -> {
        val childrenArr = obj.optJSONArray("children") ?: JSONArray()
        val children = (0 until childrenArr.length()).mapNotNull { idx ->
          childrenArr.optJSONObject(idx)?.let { parseNode(it) }
        }
        WidgetNode.ColumnNode(
          paddingDp = obj.optInt("paddingDp", 0).coerceIn(0, 32),
          spacingDp = obj.optInt("spacingDp", 8).coerceIn(0, 24),
          horizontalAlign = parseAlign(obj.optString("horizontalAlign", "START")),
          fillWidth = obj.optBoolean("fillWidth", true),
          weight = obj.optDouble("weight", 0.0).toFloat().coerceIn(0f, 10f),
          surfaceBackground = obj.optBoolean("surfaceBackground", false),
          cornerRadiusDp = obj.optInt("cornerRadiusDp", 14).coerceIn(0, 28),
          children = children,
        )
      }
      "row" -> {
        val childrenArr = obj.optJSONArray("children") ?: JSONArray()
        val children = (0 until childrenArr.length()).mapNotNull { idx ->
          childrenArr.optJSONObject(idx)?.let { parseNode(it) }
        }
        WidgetNode.RowNode(
          paddingDp = obj.optInt("paddingDp", 0).coerceIn(0, 32),
          spacingDp = obj.optInt("spacingDp", 8).coerceIn(0, 24),
          verticalAlign = parseAlign(obj.optString("verticalAlign", "CENTER")),
          fillWidth = obj.optBoolean("fillWidth", true),
          weight = obj.optDouble("weight", 0.0).toFloat().coerceIn(0f, 10f),
          surfaceBackground = obj.optBoolean("surfaceBackground", false),
          cornerRadiusDp = obj.optInt("cornerRadiusDp", 14).coerceIn(0, 28),
          children = children,
        )
      }
      "spacer" ->
        WidgetNode.SpacerNode(
          sizeDp = obj.optInt("sizeDp", 8).coerceIn(2, 64),
          flexible = obj.optBoolean("flexible", false),
        )
      "divider" -> WidgetNode.DividerNode(thicknessDp = obj.optInt("thicknessDp", 1).coerceIn(1, 4))
      "text" ->
        WidgetNode.TextNode(
          text = obj.optString("text", ""),
          fontSizeSp = obj.optInt("fontSizeSp", 14).coerceIn(10, 42),
          bold = obj.optBoolean("bold", false),
          monospace = obj.optBoolean("monospace", false),
          maxLines = obj.optInt("maxLines", 2).coerceIn(1, 8),
          tone = parseTone(obj.optString("tone", "PRIMARY")),
          weight = obj.optDouble("weight", 0.0).toFloat().coerceIn(0f, 10f),
        )
      "badge" ->
        WidgetNode.BadgeNode(
          text = obj.optString("text", ""),
          accentBackground = obj.optBoolean("accentBackground", true),
        )
      "progressbar", "progress_bar", "progress" ->
        WidgetNode.ProgressBarNode(
          numeratorKey = obj.optString("numeratorKey", "bool_true_count"),
          denominatorKey = obj.optString("denominatorKey", "bool_total_count"),
          maxValue = obj.optDouble("maxValue", 100.0).coerceAtLeast(1.0),
          heightDp = obj.optInt("heightDp", 8).coerceIn(4, 20),
        )
      "button" ->
        WidgetNode.ButtonNode(
          label = obj.optString("label", "Action"),
          style = parseButtonStyle(obj.optString("style", "PRIMARY")),
          fillWidth = obj.optBoolean("fillWidth", false),
          weight = obj.optDouble("weight", 0.0).toFloat().coerceIn(0f, 10f),
          action = parseAction(obj.optJSONObject("action")),
        )
      "checkboxrow", "checkbox_row", "checkbox", "toggle" ->
        WidgetNode.CheckboxRowNode(
          label = obj.optString("label", "Task"),
          stateKey = obj.optString("stateKey", "item_1"),
          subtitle = obj.optString("subtitle").takeIf { it.isNotBlank() },
        )
      else -> WidgetNode.TextNode(text = obj.optString("text", ""))
    }
  }

  private fun parseAlign(raw: String): NodeAlign =
    when (raw.trim().uppercase()) {
      "CENTER", "MIDDLE" -> NodeAlign.CENTER
      "END", "RIGHT", "BOTTOM" -> NodeAlign.END
      else -> NodeAlign.START
    }

  private fun parseTone(raw: String): TextTone =
    when (raw.trim().uppercase()) {
      "SECONDARY", "MUTED" -> TextTone.SECONDARY
      "ACCENT", "PRIMARY_ACCENT" -> TextTone.ACCENT
      "ON_ACCENT" -> TextTone.ON_ACCENT
      else -> TextTone.PRIMARY
    }

  private fun parseButtonStyle(raw: String): ButtonStyle =
    when (raw.trim().uppercase()) {
      "SECONDARY", "OUTLINE", "SURFACE" -> ButtonStyle.SECONDARY
      "GHOST", "TEXT" -> ButtonStyle.GHOST
      else -> ButtonStyle.PRIMARY
    }

  private fun parseAction(obj: JSONObject?): WidgetAction {
    if (obj == null) return WidgetAction.OpenStudio
    return when (obj.optString("type").trim().lowercase()) {
      "toggle", "togglestate" -> WidgetAction.ToggleState(key = obj.optString("key", "active"))
      "increment", "incrementstate", "inc" ->
        WidgetAction.IncrementState(
          key = obj.optString("key", "count"),
          step = obj.optDouble("step", 1.0),
          max = if (obj.has("max") && !obj.isNull("max")) obj.optDouble("max") else null,
        )
      "decrement", "decrementstate", "dec" ->
        WidgetAction.DecrementState(
          key = obj.optString("key", "count"),
          step = obj.optDouble("step", 1.0),
          min = if (obj.has("min") && !obj.isNull("min")) obj.optDouble("min") else 0.0,
        )
      "set", "setstate" -> {
        val v = obj.opt("value")
        val stateVal =
          when (v) {
            is Boolean -> WidgetStateValue.BoolVal(v)
            is Number -> WidgetStateValue.NumVal(v.toDouble())
            null -> WidgetStateValue.StrVal("")
            else -> WidgetStateValue.StrVal(v.toString())
          }
        WidgetAction.SetState(key = obj.optString("key", "status"), value = stateVal)
      }
      "cycle", "cycleoption" -> {
        val arr = obj.optJSONArray("options")
        val opts = buildList {
          if (arr != null) {
            for (i in 0 until arr.length()) {
              val item = arr.optString(i)
              if (item.isNotBlank()) add(item)
            }
          }
        }
        WidgetAction.CycleOption(
          key = obj.optString("key", "mode"),
          options = opts.ifEmpty { listOf("Focus", "Break", "Done") },
        )
      }
      "reset", "resetall", "resetallstate" -> WidgetAction.ResetAllState
      "refresh", "refreshapi", "fetch" -> WidgetAction.RefreshApi
      "openurl", "open_url", "url" ->
        WidgetAction.OpenUrl(
          url = WidgetOpenUrlPolicy.sanitize(obj.optString("url", WidgetOpenUrlPolicy.FALLBACK_URL))
        )
      else -> WidgetAction.OpenStudio
    }
  }
}
