package com.example.model

import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

object WidgetEngine {

  private val PLACEHOLDER_REGEX = Regex("\\{\\{\\s*([a-zA-Z0-9_.-]+)\\s*\\}\\}")
  private val NUMBER_FORMAT = DecimalFormat("#,##0.##")

  fun usesTimePlaceholders(blueprint: WidgetBlueprint): Boolean =
    nodeUsesTimePlaceholders(blueprint.root)

  private fun nodeUsesTimePlaceholders(node: WidgetNode): Boolean =
    when (node) {
      is WidgetNode.ColumnNode -> node.children.any { nodeUsesTimePlaceholders(it) }
      is WidgetNode.RowNode -> node.children.any { nodeUsesTimePlaceholders(it) }
      is WidgetNode.TextNode -> containsTimePlaceholder(node.text)
      is WidgetNode.BadgeNode -> containsTimePlaceholder(node.text)
      is WidgetNode.ButtonNode -> containsTimePlaceholder(node.label)
      is WidgetNode.CheckboxRowNode ->
        containsTimePlaceholder(node.label) || containsTimePlaceholder(node.subtitle.orEmpty())
      is WidgetNode.SpacerNode,
      is WidgetNode.DividerNode,
      is WidgetNode.ProgressBarNode -> false
    }

  private fun containsTimePlaceholder(text: String): Boolean {
    if (!text.contains("{{")) return false
    return PLACEHOLDER_REGEX.findAll(text).any { match ->
      val token = match.groupValues[1]
      token == "time_now" || token == "date_today"
    }
  }

  fun interpolate(
    template: String,
    state: Map<String, WidgetStateValue>,
    apiData: Map<String, String>,
    lastFetchedAt: Long? = null,
  ): String {
    if (!template.contains("{{")) return template
    val boolValues = state.values.filterIsInstance<WidgetStateValue.BoolVal>()
    val completedCount = boolValues.count { it.value }
    val totalCount = boolValues.size

    return PLACEHOLDER_REGEX.replace(template) { match ->
      val token = match.groupValues[1]
      when {
        token == "completed_count" -> completedCount.toString()
        token == "total_count" -> totalCount.toString()
        token == "time_now" ->
          SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        token == "date_today" ->
          SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date())
        token == "last_updated" ->
          if (lastFetchedAt != null && lastFetchedAt > 0L) {
            SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(lastFetchedAt))
          } else {
            "—"
          }
        token.startsWith("state.") -> {
          val key = token.removePrefix("state.")
          formatStateValue(state[key])
        }
        token.startsWith("api.") -> {
          val key = token.removePrefix("api.")
          apiData[key] ?: "—"
        }
        state.containsKey(token) -> formatStateValue(state[token])
        apiData.containsKey(token) -> apiData[token] ?: "—"
        else -> "—"
      }
    }
  }

  private fun formatStateValue(value: WidgetStateValue?): String =
    when (value) {
      is WidgetStateValue.BoolVal -> if (value.value) "Done" else "Pending"
      is WidgetStateValue.NumVal -> {
        val v = value.value
        if (v % 1.0 == 0.0) {
          NUMBER_FORMAT.format(v.toLong())
        } else {
          NUMBER_FORMAT.format(v)
        }
      }
      is WidgetStateValue.StrVal -> value.value
      null -> "0"
    }

  fun evaluateProgress(
    node: WidgetNode.ProgressBarNode,
    state: Map<String, WidgetStateValue>,
  ): Float {
    if (node.numeratorKey == "bool_true_count") {
      val bools = state.values.filterIsInstance<WidgetStateValue.BoolVal>()
      if (bools.isEmpty()) return 0f
      return (bools.count { it.value }.toFloat() / bools.size.toFloat()).coerceIn(0f, 1f)
    }
    val num = (state[node.numeratorKey] as? WidgetStateValue.NumVal)?.value ?: 0.0
    val denom =
      if (node.denominatorKey == "bool_total_count") {
        state.values.filterIsInstance<WidgetStateValue.BoolVal>().size.toDouble().coerceAtLeast(1.0)
      } else {
        (state[node.denominatorKey] as? WidgetStateValue.NumVal)?.value ?: node.maxValue
      }
    if (denom <= 0.0) return 0f
    return (num / denom).toFloat().coerceIn(0f, 1f)
  }

  fun isCompletionActive(
    blueprint: WidgetBlueprint,
    state: Map<String, WidgetStateValue>,
  ): Boolean {
    val cond = blueprint.completionCondition ?: return false
    if (cond.requiredTrueKeys.isNotEmpty()) {
      return cond.requiredTrueKeys.all { key ->
        (state[key] as? WidgetStateValue.BoolVal)?.value == true
      }
    }
    if (cond.allBooleansTrue) {
      val bools = state.values.filterIsInstance<WidgetStateValue.BoolVal>()
      return bools.isNotEmpty() && bools.all { it.value }
    }
    return false
  }

  fun applyAction(
    action: WidgetAction,
    blueprint: WidgetBlueprint,
    currentState: Map<String, WidgetStateValue>,
  ): Map<String, WidgetStateValue> {
    val next = currentState.toMutableMap()
    when (action) {
      is WidgetAction.ToggleState -> {
        val current = (next[action.key] as? WidgetStateValue.BoolVal)?.value ?: false
        next[action.key] = WidgetStateValue.BoolVal(!current)
      }
      is WidgetAction.IncrementState -> {
        val current = (next[action.key] as? WidgetStateValue.NumVal)?.value ?: 0.0
        val updated = current + action.step
        val clamped = action.max?.let { minOf(updated, it) } ?: updated
        next[action.key] = WidgetStateValue.NumVal(clamped)
      }
      is WidgetAction.DecrementState -> {
        val current = (next[action.key] as? WidgetStateValue.NumVal)?.value ?: 0.0
        val updated = current - action.step
        val clamped = action.min?.let { maxOf(updated, it) } ?: updated
        next[action.key] = WidgetStateValue.NumVal(clamped)
      }
      is WidgetAction.SetState -> {
        next[action.key] = action.value
      }
      is WidgetAction.CycleOption -> {
        if (action.options.isNotEmpty()) {
          val current = (next[action.key] as? WidgetStateValue.StrVal)?.value
          val idx = action.options.indexOf(current)
          val nextOption = action.options[(idx + 1) % action.options.size]
          next[action.key] = WidgetStateValue.StrVal(nextOption)
        }
      }
      WidgetAction.ResetAllState -> {
        return blueprint.initialState
      }
      WidgetAction.RefreshApi,
      is WidgetAction.OpenUrl,
      WidgetAction.OpenStudio -> Unit
    }
    return next
  }

  fun extractJsonPaths(
    rawJson: String,
    bindings: Map<String, String>,
  ): Map<String, String> {
    val trimmed = rawJson.trim()
    val root: Any =
      when {
        trimmed.startsWith("{") -> JSONObject(trimmed)
        trimmed.startsWith("[") -> JSONArray(trimmed)
        else -> return emptyMap()
      }
    val out = linkedMapOf<String, String>()
    bindings.forEach { (key, path) ->
      val extracted = resolvePath(root, path)
      if (extracted != null) {
        out[key] = extracted
      }
    }
    return out
  }

  private fun resolvePath(root: Any, path: String): String? {
    if (path.isBlank()) return null
    val segments = path.split('.')
    var current: Any? = root
    for (segment in segments) {
      if (current == null) return null
      val bracketStart = segment.indexOf('[')
      if (bracketStart >= 0 && segment.endsWith("]")) {
        val fieldName = segment.substring(0, bracketStart)
        val index = segment.substring(bracketStart + 1, segment.length - 1).toIntOrNull()
        if (fieldName.isNotEmpty()) {
          current = (current as? JSONObject)?.opt(fieldName)
        }
        current =
          if (index != null && current is JSONArray && index in 0 until current.length()) {
            current.opt(index)
          } else {
            null
          }
      } else {
        current = (current as? JSONObject)?.opt(segment)
      }
    }
    return when (current) {
      null, JSONObject.NULL -> null
      is Number -> {
        val d = current.toDouble()
        if (d % 1.0 == 0.0) NUMBER_FORMAT.format(d.toLong()) else NUMBER_FORMAT.format(d)
      }
      else -> current.toString()
    }
  }
}
