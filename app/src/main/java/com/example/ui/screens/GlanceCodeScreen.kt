package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.GlanceCodeOptions
import com.example.model.GlanceKotlinCodeGenerator
import com.example.model.WidgetBlueprint
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.rememberStudioHaptics

@Composable
fun GlanceCodeScreen(
  blueprint: WidgetBlueprint,
  onBack: () -> Unit,
  onShowMessage: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val clipboard = LocalClipboardManager.current
  val haptics = rememberStudioHaptics()

  BackHandler { onBack() }

  var packageName by rememberSaveable(blueprint.id) { mutableStateOf("com.example.widgets") }
  var includeReceiverAndCallbacks by rememberSaveable(blueprint.id) { mutableStateOf(true) }
  var isTweakMode by rememberSaveable(blueprint.id) { mutableStateOf(false) }

  val generatedCode =
    remember(blueprint, packageName, includeReceiverAndCallbacks) {
      GlanceKotlinCodeGenerator.generate(
        blueprint = blueprint,
        options =
          GlanceCodeOptions(
            packageName = packageName,
            includeReceiverAndCallbacks = includeReceiverAndCallbacks,
          ),
      )
    }

  var editableCode by remember(blueprint.id) { mutableStateOf(generatedCode) }
  var hasManualEdits by rememberSaveable(blueprint.id) { mutableStateOf(false) }

  LaunchedEffect(generatedCode) {
    if (!hasManualEdits) {
      editableCode = generatedCode
    }
  }

  val fileName = remember(blueprint.title) { GlanceKotlinCodeGenerator.suggestedFileName(blueprint) }
  val activeCode = if (hasManualEdits || isTweakMode) editableCode else generatedCode
  val lineCount = remember(activeCode) { activeCode.lines().size }

  val saveKotlinLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/x-kotlin")) { uri ->
      if (uri != null) {
        val saved =
          runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
              out.write(activeCode.toByteArray(Charsets.UTF_8))
            }
          }.isSuccess
        onShowMessage(if (saved) "Exported $fileName" else "Failed to export Kotlin file")
      }
    }

  Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    // Top App Bar
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      IconButton(
        onClick = {
          haptics.tick()
          onBack()
        },
        modifier = Modifier.testTag("glance_code_back_button"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
          contentDescription = "Back",
          tint = MaterialTheme.colorScheme.onBackground,
        )
      }

      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = fileName,
          style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
          color = MaterialTheme.colorScheme.onBackground,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text =
            "${blueprint.title} • $lineCount lines" +
              if (hasManualEdits) " • Modified" else "",
          style = MaterialTheme.typography.bodySmall,
          color =
            if (hasManualEdits) MaterialTheme.colorScheme.tertiary
            else MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Code,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = "Glance",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }
    }

    // Mode + Generator Options Bar
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        FilterChip(
          selected = !isTweakMode,
          onClick = {
            haptics.tick()
            isTweakMode = false
          },
          leadingIcon = {
            Icon(
              imageVector = Icons.Rounded.Visibility,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
          },
          label = { Text("View Code") },
          modifier = Modifier.heightIn(min = 48.dp).testTag("glance_code_mode_view"),
          colors =
            FilterChipDefaults.filterChipColors(
              selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
              selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
        )

        FilterChip(
          selected = isTweakMode,
          onClick = {
            haptics.tick()
            isTweakMode = true
          },
          leadingIcon = {
            Icon(
              imageVector = Icons.Rounded.Edit,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
          },
          label = { Text("Tweak Kotlin") },
          modifier = Modifier.heightIn(min = 48.dp).testTag("glance_code_mode_tweak"),
          colors =
            FilterChipDefaults.filterChipColors(
              selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
              selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ),
        )

        FilterChip(
          selected = includeReceiverAndCallbacks,
          onClick = {
            haptics.tick()
            includeReceiverAndCallbacks = !includeReceiverAndCallbacks
            hasManualEdits = false
          },
          label = { Text("Receiver & Actions") },
          modifier = Modifier.heightIn(min = 48.dp).testTag("glance_code_toggle_receiver"),
          colors =
            FilterChipDefaults.filterChipColors(
              selectedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
              selectedLabelColor = MaterialTheme.colorScheme.primary,
            ),
        )

        if (hasManualEdits) {
          OutlinedButton(
            onClick = {
              haptics.confirm()
              hasManualEdits = false
              editableCode = generatedCode
              onShowMessage("Restored generated Glance code")
            },
            modifier = Modifier.heightIn(min = 48.dp).testTag("glance_code_reset_button"),
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 12.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.RestartAlt,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text("Reset")
          }
        }
      }

      OutlinedTextField(
        value = packageName,
        onValueChange = {
          packageName = it
          hasManualEdits = false
        },
        label = { Text("Target Kotlin Package") },
        singleLine = true,
        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
        modifier = Modifier.fillMaxWidth().testTag("glance_code_package_input"),
        shape = RoundedCornerShape(12.dp),
        colors =
          OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
          ),
      )
    }

    // Main Code Surface
    Box(
      modifier =
        Modifier.weight(1f)
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
      if (isTweakMode) {
        OutlinedTextField(
          value = editableCode,
          onValueChange = {
            editableCode = it
            hasManualEdits = (it != generatedCode)
          },
          textStyle =
            MaterialTheme.typography.bodySmall.copy(
              fontFamily = JetBrainsMonoFamily,
              fontSize = 12.sp,
              lineHeight = 18.sp,
            ),
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.fillMaxSize().testTag("glance_code_editor_input"),
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedBorderColor = MaterialTheme.colorScheme.secondary,
              unfocusedBorderColor = MaterialTheme.colorScheme.outline,
              focusedContainerColor = MaterialTheme.colorScheme.surface,
              unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            ),
        )
      } else {
        GlanceSyntaxCodeViewer(
          code = activeCode,
          modifier = Modifier.fillMaxSize().testTag("glance_code_viewer"),
        )
      }
    }

    // Sticky Bottom Copy / Share / Export Bar
    Surface(
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedButton(
          onClick = {
            haptics.confirm()
            clipboard.setText(AnnotatedString(activeCode))
            onShowMessage("Copied $fileName to clipboard")
          },
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("glance_code_copy_button"),
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(horizontal = 10.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
          Icon(
            imageVector = Icons.Rounded.ContentCopy,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("Copy", maxLines = 1)
        }

        OutlinedButton(
          onClick = {
            haptics.tap()
            val shareIntent =
              Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, fileName)
                putExtra(Intent.EXTRA_TEXT, activeCode)
              }
            context.startActivity(Intent.createChooser(shareIntent, "Share $fileName"))
          },
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("glance_code_share_button"),
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(horizontal = 10.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
          Icon(
            imageVector = Icons.Rounded.Share,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("Share", maxLines = 1)
        }

        Button(
          onClick = {
            haptics.confirm()
            saveKotlinLauncher.launch(fileName)
          },
          modifier = Modifier.weight(1.25f).heightIn(min = 48.dp).testTag("glance_code_export_button"),
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(horizontal = 12.dp),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
        ) {
          Icon(
            imageVector = Icons.Rounded.FileDownload,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("Export .kt", maxLines = 1)
        }
      }
    }
  }
}

@Composable
private fun GlanceSyntaxCodeViewer(
  code: String,
  modifier: Modifier = Modifier,
) {
  val keywordColor = MaterialTheme.colorScheme.primary
  val stringColor = MaterialTheme.colorScheme.secondary
  val annotationColor = MaterialTheme.colorScheme.tertiary
  val commentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
  val numberColor = Color(0xFFFFB86C)
  val baseColor = MaterialTheme.colorScheme.onSurface

  val lines = remember(code) { code.lines() }
  val lineNumbersText =
    remember(lines.size) {
      (1..lines.size).joinToString("\n") { it.toString().padStart(3, ' ') }
    }
  val highlightedCode =
    remember(code, keywordColor, stringColor, annotationColor, commentColor, numberColor, baseColor) {
      highlightKotlinCode(
        code = code,
        keywordColor = keywordColor,
        stringColor = stringColor,
        annotationColor = annotationColor,
        commentColor = commentColor,
        numberColor = numberColor,
        baseColor = baseColor,
      )
    }

  Surface(
    color = MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(16.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    modifier = modifier,
  ) {
    Row(
      modifier =
        Modifier.fillMaxSize()
          .verticalScroll(rememberScrollState())
          .padding(vertical = 12.dp),
    ) {
      Text(
        text = lineNumbersText,
        style =
          MaterialTheme.typography.bodySmall.copy(
            fontFamily = JetBrainsMonoFamily,
            fontSize = 11.5.sp,
            lineHeight = 18.sp,
          ),
        color = commentColor,
        modifier = Modifier.padding(start = 10.dp, end = 10.dp),
      )

      Box(
        modifier =
          Modifier.weight(1f)
            .horizontalScroll(rememberScrollState())
            .padding(end = 14.dp),
      ) {
        SelectionContainer {
          Text(
            text = highlightedCode,
            style =
              MaterialTheme.typography.bodySmall.copy(
                fontFamily = JetBrainsMonoFamily,
                fontSize = 11.5.sp,
                lineHeight = 18.sp,
              ),
          )
        }
      }
    }
  }
}

private val KOTLIN_TOKEN_REGEX =
  Regex(
    "//[^\\n]*|" +
      "\"(?:\\\\.|[^\"\\\\])*\"|" +
      "@[A-Za-z_][A-Za-z0-9_]*|" +
      "\\b(?:package|import|class|object|fun|val|var|override|suspend|private|when|if|else|return|true|false|null|in|is|as)\\b|" +
      "\\b0x[0-9A-Fa-f]+\\b|" +
      "\\b\\d+(?:\\.\\d+)?[fFL]?\\b"
  )

private fun highlightKotlinCode(
  code: String,
  keywordColor: Color,
  stringColor: Color,
  annotationColor: Color,
  commentColor: Color,
  numberColor: Color,
  baseColor: Color,
): AnnotatedString = buildAnnotatedString {
  append(code)
  addStyle(SpanStyle(color = baseColor), 0, code.length)

  KOTLIN_TOKEN_REGEX.findAll(code).forEach { match ->
    val token = match.value
    val style =
      when {
        token.startsWith("//") -> SpanStyle(color = commentColor)
        token.startsWith("\"") -> SpanStyle(color = stringColor)
        token.startsWith("@") -> SpanStyle(color = annotationColor, fontWeight = FontWeight.SemiBold)
        token.startsWith("0x") || token.first().isDigit() -> SpanStyle(color = numberColor)
        else -> SpanStyle(color = keywordColor, fontWeight = FontWeight.SemiBold)
      }
    addStyle(style, match.range.first, match.range.last + 1)
  }
}
