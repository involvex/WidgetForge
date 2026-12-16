package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.providerDataStore by preferencesDataStore(name = "ai_providers_prefs")

enum class AiProviderType(
  val displayName: String,
  val subtitle: String,
  val requiresKey: Boolean,
  val defaultBaseUrl: String,
  val defaultModel: String,
) {
  BUILT_IN_GEMINI(
    displayName = "Built-in Gemini",
    subtitle = "Firebase AI Logic • No API key needed",
    requiresKey = false,
    defaultBaseUrl = "",
    defaultModel = "gemini-4-hydrogen",
  ),
  OPENAI(
    displayName = "OpenAI",
    subtitle = "GPT-4o / o-series via your API key",
    requiresKey = true,
    defaultBaseUrl = "https://api.openai.com/v1",
    defaultModel = "gpt-4o-mini",
  ),
  ANTHROPIC(
    displayName = "Anthropic Claude",
    subtitle = "Claude Sonnet / Haiku via your API key",
    requiresKey = true,
    defaultBaseUrl = "https://api.anthropic.com/v1",
    defaultModel = "claude-sonnet-4-5",
  ),
  GEMINI_BYOK(
    displayName = "Gemini API Key",
    subtitle = "Direct Google AI Studio key",
    requiresKey = true,
    defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta",
    defaultModel = "gemini-2.5-flash",
  ),
  CUSTOM_OPENAI_COMPATIBLE(
    displayName = "Custom Endpoint",
    subtitle = "OpenRouter, Groq, Ollama, or self-hosted",
    requiresKey = false,
    defaultBaseUrl = "https://openrouter.ai/api/v1",
    defaultModel = "openai/gpt-4o-mini",
  ),
}

data class ProviderProfile(
  val type: AiProviderType,
  val apiKey: String = "",
  val baseUrl: String = type.defaultBaseUrl,
  val modelId: String = type.defaultModel,
)

data class ProviderSettingsState(
  val activeProvider: AiProviderType = AiProviderType.BUILT_IN_GEMINI,
  val profiles: Map<AiProviderType, ProviderProfile> =
    AiProviderType.entries.associateWith { ProviderProfile(it) },
  val pendingPinBlueprintId: String? = null,
) {
  val activeProfile: ProviderProfile
    get() = profiles[activeProvider] ?: ProviderProfile(activeProvider)
}

class ProviderPreferences(private val context: Context) {

  private val activeProviderKey = stringPreferencesKey("active_provider")
  private val pendingPinKey = stringPreferencesKey("pending_pin_blueprint_id")

  private fun apiKeyPref(type: AiProviderType) = stringPreferencesKey("key_${type.name}")

  private fun baseUrlPref(type: AiProviderType) = stringPreferencesKey("url_${type.name}")

  private fun modelPref(type: AiProviderType) = stringPreferencesKey("model_${type.name}")

  val settingsFlow: Flow<ProviderSettingsState> =
    context.providerDataStore.data.map { prefs ->
      val activeName = prefs[activeProviderKey] ?: AiProviderType.BUILT_IN_GEMINI.name
      val active =
        runCatching { AiProviderType.valueOf(activeName) }
          .getOrDefault(AiProviderType.BUILT_IN_GEMINI)
      val profiles =
        AiProviderType.entries.associateWith { type ->
          ProviderProfile(
            type = type,
            apiKey = prefs[apiKeyPref(type)].orEmpty(),
            baseUrl = prefs[baseUrlPref(type)]?.ifBlank { type.defaultBaseUrl } ?: type.defaultBaseUrl,
            modelId = prefs[modelPref(type)]?.ifBlank { type.defaultModel } ?: type.defaultModel,
          )
        }
      ProviderSettingsState(
        activeProvider = active,
        profiles = profiles,
        pendingPinBlueprintId = prefs[pendingPinKey]?.ifBlank { null },
      )
    }

  suspend fun setActiveProvider(type: AiProviderType) {
    context.providerDataStore.edit { prefs -> prefs[activeProviderKey] = type.name }
  }

  suspend fun updateProfile(profile: ProviderProfile) {
    context.providerDataStore.edit { prefs ->
      prefs[apiKeyPref(profile.type)] = profile.apiKey.trim()
      prefs[baseUrlPref(profile.type)] = profile.baseUrl.trim()
      prefs[modelPref(profile.type)] = profile.modelId.trim()
    }
  }

  suspend fun setPendingPinBlueprintId(blueprintId: String?) {
    context.providerDataStore.edit { prefs ->
      if (blueprintId == null) {
        prefs.remove(pendingPinKey)
      } else {
        prefs[pendingPinKey] = blueprintId
      }
    }
  }

  suspend fun consumePendingPinBlueprintId(): String? {
    val current = settingsFlow.first().pendingPinBlueprintId
    setPendingPinBlueprintId(null)
    return current
  }
}
