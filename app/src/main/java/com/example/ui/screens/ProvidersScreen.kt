package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.AiProviderType
import com.example.data.ProviderEndpointUrlPolicy
import com.example.data.ProviderProfile
import com.example.data.ProviderSettingsState
import com.example.ui.viewmodel.ProviderTestStatus
import dev.involvex.BuildConfig

@Composable
fun ProvidersScreen(
  settings: ProviderSettingsState,
  testStatuses: Map<AiProviderType, ProviderTestStatus>,
  onSelectProvider: (AiProviderType) -> Unit,
  onSaveProfile: (ProviderProfile) -> Unit,
  onTestProvider: (ProviderProfile) -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier.fillMaxSize()) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Text("AI Providers", style = MaterialTheme.typography.headlineSmall)
      Text(
        text =
          "Use built-in Gemini with zero setup, or bring your own OpenAI, Anthropic, Gemini, or self-hosted endpoint.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      items(AiProviderType.entries, key = { it.name }) { type ->
        val profile = settings.profiles[type] ?: ProviderProfile(type)
        val isActive = settings.activeProvider == type
        val testStatus = testStatuses[type] ?: ProviderTestStatus.Idle

        ProviderCard(
          profile = profile,
          isActive = isActive,
          testStatus = testStatus,
          onSelect = { onSelectProvider(type) },
          onSave = onSaveProfile,
          onTest = onTestProvider,
        )
      }
    }
  }
}

@Composable
private fun ProviderCard(
  profile: ProviderProfile,
  isActive: Boolean,
  testStatus: ProviderTestStatus,
  onSelect: () -> Unit,
  onSave: (ProviderProfile) -> Unit,
  onTest: (ProviderProfile) -> Unit,
) {
  var apiKey by remember(profile.type, profile.apiKey) { mutableStateOf(profile.apiKey) }
  var baseUrl by remember(profile.type, profile.baseUrl) { mutableStateOf(profile.baseUrl) }
  var modelId by remember(profile.type, profile.modelId) { mutableStateOf(profile.modelId) }
  var showKey by remember { mutableStateOf(false) }

  val borderColor =
    if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline

  Card(
    onClick = onSelect,
    colors =
      CardDefaults.cardColors(
        containerColor =
          if (isActive) MaterialTheme.colorScheme.surfaceVariant
          else MaterialTheme.colorScheme.surface
      ),
    border = BorderStroke(if (isActive) 1.5.dp else 1.dp, borderColor),
    shape = RoundedCornerShape(18.dp),
    modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp).testTag("provider_card_${profile.type.name}"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          modifier = Modifier.weight(1f),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          RadioButton(
            selected = isActive,
            onClick = onSelect,
            modifier = Modifier.testTag("provider_radio_${profile.type.name}"),
          )
          Column {
            Text(profile.type.displayName, style = MaterialTheme.typography.titleMedium)
            Text(
              text = profile.type.subtitle,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        if (isActive) {
          Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(8.dp),
          ) {
            Text(
              text = "ACTIVE",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }
        }
      }

      AnimatedVisibility(visible = isActive) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          if (profile.type != AiProviderType.BUILT_IN_GEMINI) {
            OutlinedTextField(
              value = modelId,
              onValueChange = { modelId = it },
              label = { Text("Model ID") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("provider_model_${profile.type.name}"),
            )

            if (
              profile.type == AiProviderType.CUSTOM_OPENAI_COMPATIBLE ||
                profile.type == AiProviderType.OPENAI ||
                profile.type == AiProviderType.ANTHROPIC
            ) {
              OutlinedTextField(
                value = baseUrl,
                onValueChange = { baseUrl = it },
                label = { Text("Base URL") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("provider_url_${profile.type.name}"),
              )
              val urlError =
                ProviderEndpointUrlPolicy.validationError(
                  url = baseUrl,
                  allowHttp = BuildConfig.DEBUG,
                )
              if (urlError != null) {
                Text(
                  text = urlError,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.error,
                )
              }
            }

            OutlinedTextField(
              value = apiKey,
              onValueChange = { apiKey = it },
              label = {
                Text(
                  if (profile.type == AiProviderType.CUSTOM_OPENAI_COMPATIBLE) {
                    "API Key (optional for local Ollama)"
                  } else {
                    "API Key"
                  }
                )
              },
              singleLine = true,
              leadingIcon = {
                Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(18.dp))
              },
              trailingIcon = {
                IconButton(onClick = { showKey = !showKey }) {
                  Icon(
                    imageVector =
                      if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    contentDescription = if (showKey) "Hide API key" else "Show API key",
                  )
                }
              },
              visualTransformation =
                if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
              modifier = Modifier.fillMaxWidth().testTag("provider_key_${profile.type.name}"),
            )
          }

          val editedProfile =
            profile.copy(
              apiKey = apiKey,
              baseUrl = baseUrl,
              modelId = modelId,
            )
          val urlError =
            if (profile.type == AiProviderType.BUILT_IN_GEMINI) {
              null
            } else {
              ProviderEndpointUrlPolicy.validationError(
                url = baseUrl,
                allowHttp = BuildConfig.DEBUG,
              )
            }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            if (profile.type != AiProviderType.BUILT_IN_GEMINI) {
              Button(
                onClick = { onSave(editedProfile) },
                enabled = urlError == null,
                modifier =
                  Modifier.weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("provider_save_${profile.type.name}"),
                shape = RoundedCornerShape(12.dp),
              ) {
                Text("Save")
              }
            }
            OutlinedButton(
              onClick = { onTest(editedProfile) },
              enabled = testStatus !is ProviderTestStatus.Testing && urlError == null,
              modifier =
                Modifier.weight(1f)
                  .heightIn(min = 48.dp)
                  .testTag("provider_test_${profile.type.name}"),
              shape = RoundedCornerShape(12.dp),
            ) {
              if (testStatus is ProviderTestStatus.Testing) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Testing…")
              } else {
                Text("Test Connection")
              }
            }
          }

          when (testStatus) {
            is ProviderTestStatus.Success -> {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.CheckCircle,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.secondary,
                  modifier = Modifier.size(16.dp),
                )
                Text(
                  text = testStatus.message,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.secondary,
                )
              }
            }
            is ProviderTestStatus.Failure -> {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.ErrorOutline,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.error,
                  modifier = Modifier.size(16.dp),
                )
                Text(
                  text = testStatus.message,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.error,
                )
              }
            }
            else -> Unit
          }
        }
      }
    }
  }
}
